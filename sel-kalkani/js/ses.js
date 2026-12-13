/* Görseller ve ses */
/* ---------- çizim ---------- */
/* gerçekçi görseller: CC0 dokular ve 3D modellerden render edilmiş görseller (kaynaklar: assets/KAYNAKLAR.md) */
const IMG={};
for(const n of['cimen','toprak','kaya_zemin'])IMG[n]=Object.assign(new Image(),{src:'assets/'+n+'.jpg'});
for(const n of['kurt','ayi','kartal','karga'])IMG['h_'+n]=Object.assign(new Image(),{src:'assets/hayvan/'+n+'.png'});
for(const n of['ev_kirmizi','ev_turuncu','ev_gri','ev_kiremit','ev_yanik','agac_cam_a','agac_cam_b','agac_yaprak_a','agac_yaprak_b','kaya_a','kaya_b','kaya_c','kaya_gri','kaya_volkan'])IMG[n]=Object.assign(new Image(),{src:'assets/'+n+'.png'});
/* ses: CC0 efektler ve müzik (kaynaklar: assets/KAYNAKLAR.md) */
const AU={ctx:null,buf:{},last:{},n:{},loops:{},sfx:true,mus:true};
try{AU.sfx=localStorage.getItem('magmaSes')!=='0';AU.mus=localStorage.getItem('magmaMuzik')!=='0';}catch(e){}
const SFX=['karga','uluma','hirlama','kartal','lav','ates','su','ruzgar','buz','tas','bomba','gurleme','tiss','alev','evrim','zafer','tik','kur','kilic','balta','ok','yumruk','atestopu','para','adim','muzik'];
function auInit(){
  if(AU.ctx){if(AU.ctx.state==='suspended')AU.ctx.resume();return;}
  const AC=window.AudioContext||window.webkitAudioContext;if(!AC)return;
  const c=AU.ctx=new AC();AU.out=c.createDynamicsCompressor();AU.out.connect(c.destination);
  AU.fx=c.createGain();AU.fx.gain.value=AU.sfx?1:0;AU.fx.connect(AU.out);
  AU.mg=c.createGain();AU.mg.gain.value=AU.mus?1:0;AU.mg.connect(AU.out);
  for(const n of SFX)fetch('assets/ses/'+n+'.mp3').then(r=>r.arrayBuffer()).then(b=>c.decodeAudioData(b)).then(d=>{AU.buf[n]=d;
    if(n==='lav'||n==='ates'||n==='su'||n==='muzik'){const s=c.createBufferSource(),gn=c.createGain();s.buffer=d;s.loop=true;s.loopStart=.03;s.loopEnd=d.duration-.03;
      gn.gain.value=0;s.connect(gn);gn.connect(n==='muzik'?AU.mg:AU.fx);s.start(0,.03);AU.loops[n]=gn;}}).catch(()=>{});
}
/* tek seferlik ses: aynı sesin üst üste binmesi sınırlanır, sağ-sol konuma göre çalınır */
const GAP={kilic:.05,balta:.06,ok:.05,yumruk:.08,atestopu:.1,adim:.15,buz:.07,tiss:.06,tas:.08,bomba:.08,ruzgar:.12,kur:.05,tik:.04};
function snd(n,v,rate,x){
  const c=AU.ctx;if(!c||!AU.sfx||!AU.buf[n])return;
  const t=c.currentTime;if(t-(AU.last[n]||-9)<(GAP[n]||.1)||(AU.n[n]||0)>=4)return;AU.last[n]=t;
  const s=c.createBufferSource(),gn=c.createGain();s.buffer=AU.buf[n];s.playbackRate.value=(rate||1)*(.94+Math.random()*.12);gn.gain.value=v;
  let node=gn;if(x!=null&&c.createStereoPanner){const p=c.createStereoPanner();p.pan.value=Math.max(-.8,Math.min(.8,(x/W*2-1)*.7));gn.connect(p);node=p;}
  s.connect(gn);node.connect(AU.fx);AU.n[n]=(AU.n[n]||0)+1;s.onended=()=>AU.n[n]--;s.start();
}
function auTick(){
  const c=AU.ctx;if(!c)return;const t=c.currentTime,run=S.started&&!S.over&&!S.paused,L=AU.loops;
  const set=(n,v)=>{if(L[n])L[n].gain.setTargetAtTime(v,t,.25);};
  let lava=0;for(const e of S.enemies)lava+=EV[e.k][0];
  let fire=0;for(let i=0;i<NS;i+=6)if(ER[i]>.15&&WET[i]>0)fire+=ER[i];for(const h of S.houses)fire+=h.fire*6;
  let spray=0;for(const t2 of S.towers)if(TD[t2.k].b==='spray'&&t2.on)spray++;
  set('lav',run?Math.min(.55,lava*.006):0);set('ates',run?Math.min(.5,fire*.04):0);set('su',run?Math.min(.35,spray*.12):0);
  set('muzik',S.started&&!S.over?(S.paused?.06:.2):.1);
}
function auBtns(){
  const sp='<svg viewBox="0 0 24 24" fill="currentColor"><path d="M4 9h4l5-4v14l-5-4H4z"/>'+(AU.sfx?'<path d="M16 8.5a5 5 0 0 1 0 7M18.5 6a8.5 8.5 0 0 1 0 12" stroke="currentColor" stroke-width="2" fill="none" stroke-linecap="round"/>':'<path d="M16 9l5 6M21 9l-5 6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>')+'</svg>';
  const mu='<svg viewBox="0 0 24 24" fill="currentColor"><path d="M9 17V6l11-2v11" stroke="currentColor" stroke-width="2" fill="none"/><circle cx="6.5" cy="17.5" r="2.8"/><circle cx="17.5" cy="15.5" r="2.8"/>'+(AU.mus?'':'<path d="M3 3l18 18" stroke="currentColor" stroke-width="2.4"/>')+'</svg>';
  $('snd').innerHTML=sp;$('mus').innerHTML=mu;$('snd').classList.toggle('off',!AU.sfx);$('mus').classList.toggle('off',!AU.mus);
  $('snd').setAttribute('aria-pressed',AU.sfx);$('mus').setAttribute('aria-pressed',AU.mus);
}
function togSfx(){AU.sfx=!AU.sfx;try{localStorage.setItem('magmaSes',AU.sfx?'1':'0')}catch(e){}auInit();if(AU.fx)AU.fx.gain.value=AU.sfx?1:0;auBtns();toast(AU.sfx?'Ses efektleri açık':'Ses efektleri kapalı');}
function togMus(){AU.mus=!AU.mus;try{localStorage.setItem('magmaMuzik',AU.mus?'1':'0')}catch(e){}auInit();if(AU.mg)AU.mg.gain.value=AU.mus?1:0;auBtns();toast(AU.mus?'Müzik açık':'Müzik kapalı');}
const TREES=['agac_cam_a','agac_cam_b','agac_yaprak_a','agac_yaprak_b'],ROCKS=['kaya_a','kaya_b','kaya_c','kaya_gri'];
const ok=n=>IMG[n].complete&&IMG[n].naturalWidth>0;
/* volkan: 3B dağ modelinden render edilmiş görsel (her karede çizilir, arka plan karolarına girmez) */
IMG.b_volkan=Object.assign(new Image(),{src:'assets/volkan.webp'});
function pat(g,n,k){if(!ok(n))return null;const c=g.__p||(g.__p={}),key=n+k;
  if(!c[key]){const p=g.createPattern(IMG[n],'repeat');if(p&&p.setTransform)p.setTransform(new DOMMatrix().scaleSelf(k,k));c[key]=p;}return c[key];}
function spr(g,n,x,y,size,rot){if(!ok(n))return false;g.save();g.translate(x,y);if(rot)g.rotate(rot);g.drawImage(IMG[n],-size/2,-size/2,size,size);g.restore();return true;}
const HSPR={'#d94b3d':'ev_kirmizi','#e0773a':'ev_turuncu','#c83c52':'ev_kiremit'};
function drawHouse(g,x,y,c,h){
  const n=HSPR[c]||'ev_gri',sz=84;
  if(ok(n)){
    if(!h||h.burnt<1)g.drawImage(IMG[n],x+3-sz/2,y+6-sz/2,sz,sz);
    if(h&&h.burnt>0&&ok('ev_yanik')){g.globalAlpha=Math.min(1,h.burnt*1.15);g.drawImage(IMG.ev_yanik,x+3-sz/2,y+6-sz/2,sz,sz);g.globalAlpha=1;}
    return;}
  drawHouse0(g,x,y,c);
}
