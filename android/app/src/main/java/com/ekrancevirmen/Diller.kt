package com.ekrancevirmen

import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Ekrandaki yazının alfabesi: hangi OCR modelinin kullanılacağını belirler. */
enum class Alfabe { LATIN, CINCE, JAPONCA, KORECE, DEVANAGARI }

data class Dil(val ad: String, val kod: String, val alfabe: Alfabe = Alfabe.LATIN)

object Diller {
    /** Ekrandan okunabilen diller (ML Kit OCR'ın desteklediği alfabeler). */
    val kaynaklar = listOf(
        Dil("İngilizce", TranslateLanguage.ENGLISH),
        Dil("Japonca", TranslateLanguage.JAPANESE, Alfabe.JAPONCA),
        Dil("Korece", TranslateLanguage.KOREAN, Alfabe.KORECE),
        Dil("Çince", TranslateLanguage.CHINESE, Alfabe.CINCE),
        Dil("Almanca", TranslateLanguage.GERMAN),
        Dil("Fransızca", TranslateLanguage.FRENCH),
        Dil("İspanyolca", TranslateLanguage.SPANISH),
        Dil("İtalyanca", TranslateLanguage.ITALIAN),
        Dil("Portekizce", TranslateLanguage.PORTUGUESE),
        Dil("Felemenkçe", TranslateLanguage.DUTCH),
        Dil("Lehçe", TranslateLanguage.POLISH),
        Dil("Endonezce", TranslateLanguage.INDONESIAN),
        Dil("Vietnamca", TranslateLanguage.VIETNAMESE),
        Dil("Hintçe", TranslateLanguage.HINDI, Alfabe.DEVANAGARI),
        Dil("Türkçe", TranslateLanguage.TURKISH),
    )

    /** Çevrilebilecek diller. */
    val hedefler = listOf(
        Dil("Türkçe", TranslateLanguage.TURKISH),
        Dil("İngilizce", TranslateLanguage.ENGLISH),
        Dil("Almanca", TranslateLanguage.GERMAN),
        Dil("Fransızca", TranslateLanguage.FRENCH),
        Dil("İspanyolca", TranslateLanguage.SPANISH),
        Dil("Rusça", TranslateLanguage.RUSSIAN),
        Dil("Arapça", TranslateLanguage.ARABIC),
        Dil("Japonca", TranslateLanguage.JAPANESE),
        Dil("Korece", TranslateLanguage.KOREAN),
        Dil("Çince", TranslateLanguage.CHINESE),
        Dil("İtalyanca", TranslateLanguage.ITALIAN),
        Dil("Portekizce", TranslateLanguage.PORTUGUESE),
        Dil("Farsça", TranslateLanguage.PERSIAN),
    )

    fun kaynak(kod: String?) = kaynaklar.firstOrNull { it.kod == kod } ?: kaynaklar[0]
    fun hedef(kod: String?) = hedefler.firstOrNull { it.kod == kod } ?: hedefler[0]

    fun tanimayici(alfabe: Alfabe): TextRecognizer = when (alfabe) {
        Alfabe.LATIN -> TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        Alfabe.JAPONCA -> TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        Alfabe.KORECE -> TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        Alfabe.CINCE -> TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        Alfabe.DEVANAGARI -> TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    /** Çince/Japoncada satırlar boşluksuz birleşir. */
    fun satirAyirici(alfabe: Alfabe) =
        if (alfabe == Alfabe.CINCE || alfabe == Alfabe.JAPONCA) "" else " "
}
