package com.dagbeyy.kurt;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import com.k2fsa.sherpa.onnx.FeatureConfig;
import com.k2fsa.sherpa.onnx.KeywordSpotter;
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig;
import com.k2fsa.sherpa.onnx.OnlineModelConfig;
import com.k2fsa.sherpa.onnx.OnlineStream;

import java.util.ArrayDeque;

/** "Hey Barkan" sözünü telefonun içinde bekler. Ses kaydedilmez, internete gönderilmez. */
final class Dinleyen {
    interface Duyan {
        void duydu();
        void bozuldu();
    }

    private static final int HIZ = 16000, PARCA = 1600;        // 0,1 saniye
    private static final float SESSIZ = 0.0015f;
    private static final int SESSIZ_PARCA = 15, ONCEKI = 5;     // 1,5 sn sessizlikte dur, 0,5 sn geriden al

    private final Context ctx;
    private final Duyan duyan;
    private final Handler el = new Handler(Looper.getMainLooper());
    private final Object kilit = new Object();
    private boolean dinle, bitti;

    Dinleyen(Context ctx, Duyan duyan) {
        this.ctx = ctx.getApplicationContext();
        this.duyan = duyan;
        new Thread(this::calis, "hey-barkan").start();
    }

    void ayarla(boolean dinle) {
        synchronized (kilit) {
            this.dinle = dinle;
            kilit.notifyAll();
        }
    }

    void kapat() {
        synchronized (kilit) {
            bitti = true;
            kilit.notifyAll();
        }
    }

    private boolean sirada() {
        synchronized (kilit) {
            return dinle && !bitti;
        }
    }

    private void calis() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE);
        KeywordSpotter motor = null;
        try {
            while (true) {
                synchronized (kilit) {
                    while (!dinle && !bitti) kilit.wait();
                    if (bitti) return;
                }
                if (motor == null) motor = new KeywordSpotter(ctx.getAssets(), ayar());
                oturum(motor);
            }
        } catch (InterruptedException dur) {
            // Kapanıyor.
        } catch (RuntimeException | LinkageError hata) {
            el.post(duyan::bozuldu);
        } finally {
            if (motor != null) motor.release();
        }
    }

    private static KeywordSpotterConfig ayar() {
        FeatureConfig ses = new FeatureConfig();
        ses.setSampleRate(HIZ);
        ses.setFeatureDim(80);
        OnlineModelConfig m = new OnlineModelConfig();
        m.getTransducer().setEncoder("kws/encoder.onnx");
        m.getTransducer().setDecoder("kws/decoder.onnx");
        m.getTransducer().setJoiner("kws/joiner.onnx");
        m.setTokens("kws/tokens.txt");
        m.setModelType("zipformer2");
        m.setNumThreads(1);
        KeywordSpotterConfig k = new KeywordSpotterConfig();
        k.setFeatConfig(ses);
        k.setModelConfig(m);
        k.setKeywordsFile("kws/keywords.txt");
        k.setMaxActivePaths(4);
        k.setKeywordsScore(3f);
        k.setKeywordsThreshold(0.03f);
        k.setNumTrailingBlanks(1);
        return k;
    }

    @SuppressLint("MissingPermission")
    private void oturum(KeywordSpotter motor) throws InterruptedException {
        int en = AudioRecord.getMinBufferSize(HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioRecord mik = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, HIZ, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, Math.max(en, HIZ));
        OnlineStream akis = motor.createStream("");
        try {
            if (mik.getState() != AudioRecord.STATE_INITIALIZED) {
                Thread.sleep(2000);
                return;
            }
            mik.startRecording();
            short[] ham = new short[PARCA];
            ArrayDeque<float[]> onceki = new ArrayDeque<>();
            int sessiz = 0;
            while (sirada()) {
                int n = mik.read(ham, 0, PARCA);
                if (n <= 0) {   // mikrofonu başka bir uygulama almış olabilir
                    Thread.sleep(1000);
                    return;
                }
                float[] x = new float[n];
                double guc = 0;
                for (int i = 0; i < n; i++) {
                    x[i] = ham[i] / 32768f;
                    guc += x[i] * x[i];
                }
                boolean sesli = Math.sqrt(guc / n) >= SESSIZ;
                if (!sesli && ++sessiz > SESSIZ_PARCA) {   // sessiz odada işlemciyi yormaz
                    onceki.addLast(x);
                    if (onceki.size() > ONCEKI) onceki.removeFirst();
                    continue;
                }
                if (sesli) sessiz = 0;
                while (!onceki.isEmpty()) akis.acceptWaveform(onceki.removeFirst(), HIZ);
                akis.acceptWaveform(x, HIZ);
                while (motor.isReady(akis)) {
                    motor.decode(akis);
                    if (!motor.getResult(akis).getKeyword().isEmpty()) {
                        motor.reset(akis);
                        el.post(duyan::duydu);
                    }
                }
            }
        } finally {
            if (mik.getState() == AudioRecord.STATE_INITIALIZED) mik.stop();
            mik.release();
            akis.release();
        }
    }
}
