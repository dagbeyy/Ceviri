/* Kamera ve dokunma/fare hareketleri */
/* kamera: yakınlaştırma (1x tüm harita, en çok 4.8x) ve kaydırma.
   Büyük dünyada oyun, birimlerin rahat görüneceği bir yakınlıkta başlar. */
const startZ=()=>Math.max(1,Math.min(ZMAX,(vw>900?.95:.62)/sc0));
const ZMAX=4.8,ptrs=new Map();let gest=null;
/* kameranın 'ev' noktası: geniş ekranda biraz sola kayar ki sol kenardaki volkan görünsün (köy yine ekranda kalır) */
let HX0=W/2;
function zoomAt(f,sx,sy){
  const wx=(sx-ox)/sc,wy=(sy-oy)/sc;
  Z=Math.max(1,Math.min(ZMAX,Z*f));sc=sc0*Z;
  CX=wx-(sx-vcx)/sc;CY=wy-(sy-vcy)/sc;cam();
}
function zoomBy(f){camGo=null;camAnim={z:Math.max(1,Math.min(ZMAX,Z*f)),sx:vcx,sy:vcy};}
C.addEventListener('wheel',e=>{e.preventDefault();camAnim=null;camGo=null;camBusy=performance.now();
  const q=cpos(e);zoomAt(Math.exp(-Math.max(-120,Math.min(120,e.deltaY*(e.deltaMode?33:1)))*.0018),q[0],q[1]);},{passive:false});
C.addEventListener('pointermove',e=>{
  const w=world(e);S.hw=w;S.hover=[Math.floor(w[0]/T),Math.floor(w[1]/T)];
  if(!ptrs.has(e.pointerId)||!gest)return;
  ptrs.set(e.pointerId,cpos(e));
  if(gest.box){S.box[2]=w[0];S.box[3]=w[1];gest.moved=true;return;}
  if(gest.ord){const q=cpos(e),dx=q[0]-gest.x,dy=q[1]-gest.y;if(Math.hypot(dx,dy)>8){gest.moved=true;S.ordLine=[gest.ord.x,gest.ord.y-6,w[0],w[1]];}return;}
  if(gest.pinch&&ptrs.size>=2){
    const[a,b]=[...ptrs.values()],d=Math.hypot(a[0]-b[0],a[1]-b[1]),mx=(a[0]+b[0])/2,my=(a[1]+b[1])/2;
    Z=Math.max(1,Math.min(ZMAX,gest.z0*d/gest.d0));sc=sc0*Z;CX=gest.wx-(mx-vcx)/sc;CY=gest.wy-(my-vcy)/sc;cam();camBusy=performance.now();
  }else if(!gest.pinch){
    const q=cpos(e),dx=q[0]-gest.x,dy=q[1]-gest.y;
    if(!gest.moved&&Math.hypot(dx,dy)>(e.pointerType==='mouse'?6:12))gest.moved=true;
    if(gest.moved){CX=gest.cx-dx/sc;CY=gest.cy-dy/sc;cam();C.style.cursor='grabbing';}
  }
});
C.addEventListener('pointerleave',e=>{if(e.pointerType==='mouse'){S.hover=null;S.hw=null;}});
C.addEventListener('contextmenu',e=>{e.preventDefault();if(selU().length&&S.started&&!S.over){orderAt(world(e));ui(true);}else clearSel();});
C.addEventListener('pointerdown',e=>{
  if(e.button===2)return;
  try{C.setPointerCapture(e.pointerId);}catch(_){}
  ptrs.set(e.pointerId,cpos(e));camAnim=null;camGo=null;
  if(ptrs.size===1){
    const q0=cpos(e);gest={x:q0[0],y:q0[1],cx:CX,cy:CY,moved:false};
    const w=world(e);
    if(S.started&&!S.over){
      /* seçili askerden sürüklemek: gideceği yeri çiz */
      const u=unitAt(w,selU(),24);
      if(u)gest.ord=u;
      /* Shift + sürükle ya da basılı tutup sürükle: kutuyla seçim */
      else if(e.shiftKey){gest.box=1;S.box=[w[0],w[1],w[0],w[1]];}
      else{const g0=gest;setTimeout(()=>{if(gest===g0&&!g0.moved&&ptrs.size===1){g0.box=1;S.box=[w[0],w[1],w[0],w[1]];if(navigator.vibrate)navigator.vibrate(15);}},420);}
    }
  }
  else if(ptrs.size===2){S.box=null;S.ordLine=null;const[a,b]=[...ptrs.values()],mx=(a[0]+b[0])/2,my=(a[1]+b[1])/2;
    gest={pinch:true,moved:true,d0:Math.max(20,Math.hypot(a[0]-b[0],a[1]-b[1])),z0:Z,wx:(mx-ox)/sc,wy:(my-oy)/sc};}
});
const endPtr=e=>{
  if(!ptrs.has(e.pointerId))return;
  ptrs.delete(e.pointerId);C.style.cursor='';
  const g=gest;
  if(g&&g.box&&S.box){const[a,b,c,d]=S.box,x0=Math.min(a,c),x1=Math.max(a,c),y0=Math.min(b,d),y1=Math.max(b,d);S.box=null;
    if(e.type==='pointerup'){const L=S.units.filter(u=>!u.dead&&u.x>=x0-8&&u.x<=x1+8&&u.y-10>=y0-14&&u.y-10<=y1+14);
      if(L.length){selectUnits(L,e.shiftKey);toast(L.length+' asker seçildi');}else if(x1-x0<12&&y1-y0<12)tap(e);}
    ptrs.delete(e.pointerId);gest=null;C.style.cursor='';return;}
  if(g&&g.ord&&g.moved&&S.ordLine){const w=world(e);S.ordLine=null;if(e.type==='pointerup'){orderAt(w);ui(true);}
    ptrs.delete(e.pointerId);gest=null;C.style.cursor='';return;}
  S.ordLine=null;
  if(ptrs.size===0)gest=null;
  else if(ptrs.size===1){const[p]=[...ptrs.values()];gest={x:p[0],y:p[1],cx:CX,cy:CY,moved:true};}
  if(e.type==='pointerup'&&g&&!g.moved&&ptrs.size===0)tap(e);
};
C.addEventListener('pointerup',endPtr);C.addEventListener('pointercancel',endPtr);
function tap(e){
  if(S.over)return;
  if($('app').classList.contains('tray')){$('app').classList.remove('tray');}
  const w=world(e),x=Math.floor(w[0]/T),y=Math.floor(w[1]/T);S.hover=[x,y];S.hw=w;
  if(S.merging){
    const o=towerAt(x,y);
    if(o&&canMerge(S.merging,o)){merge(S.merging,o);return;}
    if(o&&o!==S.merging){toast(TD[o.k].ev?'Evrimleşmiş taret birleşemez':o.lv<3?'O taret henüz 3. seviye değil':'Sadece yanındaki taretle birleşebilir');return;}
    S.merging=null;ui(true);if(!o)return;
  }
  if(S.spell&&S.started){castAt(w);return;}
  if(S.chanMode&&S.started){chanTap(w);return;}
  if(S.aiming){
    const t=S.aiming,R=st(t).range;let dx=w[0]-t.x,dy=w[1]-t.y;const d=Math.hypot(dx,dy);
    if(d>R){dx*=R/d;dy*=R/d;}
    t.aim=[t.x+dx,t.y+dy];S.aiming=null;toast('Hedef bölgesi ayarlandı');ui(true);return;
  }
  /* askerler: dokun seç, çift dokun aynı türün hepsini seç; seçiliyken haritaya dokun: git ya da saldır */
  const un=unitAt(w,S.units,22),now=performance.now();
  if(un&&!S.build){
    if(tap.last&&tap.last.k===un.k&&now-tap.last.t<350){tap.last=null;selectAll(un.k);return;}
    tap.last={k:un.k,t:now};
    if(e.shiftKey){un.sel=!un.sel;ui(true);return;}
    if(un.sel&&selU().length===1){deselectUnits();return;}
    selectUnits([un]);return;
  }
  if(S.wallMode&&S.started){wallTap(w);return;}
  if(selU().length&&!S.build&&S.started){orderAt(w);ui(true);return;}
  if(!S.build&&S.started&&wallTap(w))return;
  if(!S.build&&S.started&&chanSel(w))return;
  if(!S.build&&S.started&&bldAt(w)){clearSel();S.villP=true;snd('tik',.35);ui(true);return;}
  const tw=towerAt(x,y);
  if(tw){S.sel=tw;S.build=null;S.selW=null;snd('tik',.35);ui(true);return;}
  if(S.build){
    const d=TD[S.build],c=tcost(S.build);
    if(!canBuild(x,y)){toast('Buraya kurulamaz');return;}
    if(S.gold<c){toast('Yeterli altın yok');return;}
    S.gold-=c;snd('kur',.55,1,x*T);
    S.towers.push({k:S.build,cx:x,cy:y,x:x*T+T/2,y:y*T+T/2,lv:1,spent:c,cd:0,a:-1.57,spin:0,fl:0,aim:null,hp:100,near:nearOf(x*T+T/2,y*T+T/2)});
    part({t:'ring',x:x*T+T/2,y:y*T+T/2,r:30,life:.35,c:'#ffffff'});
    ui(true);
  }else clearSel();
}
$('zin').onclick=()=>zoomBy(1.5);$('zout').onclick=()=>zoomBy(1/1.5);$('zfit').onclick=()=>{camGo=null;camAnim={z:1,sx:vcx,sy:vcy,home:true};};
chips.addEventListener('click',e=>{const b=e.target.closest('.chip');if(b)pick(b.dataset.k);});
$('next').onclick=startWave;
$('fix').onclick=repairAll;
$('spd').onclick=()=>{S.speed=S.speed%4+1;ui();};
$('pause').onclick=()=>{S.paused=!S.paused;ui();};
$('snd').onclick=togSfx;$('mus').onclick=togMus;auBtns();
addEventListener('pointerdown',auInit,{capture:true});addEventListener('keydown',auInit,{capture:true});
$('ovE').onclick=()=>{S.over=false;S.endless=true;$('ov').hidden=true;$('ovE').hidden=true;toast('Sonsuz mod! Canavarlar her dalgada daha güçlü');ui(true);};
$('ovC').onclick=()=>{if(!loadGame())return;$('ovE').hidden=true;$('ovC').hidden=true;$('ovS').hidden=true;$('ov').hidden=true;camAnim=null;Z=startZ();CX=HX0;CY=H/2;cam();S.started=true;toast('Kayıt yüklendi: dalga '+S.wave);ui(true);};
function go(daily){if(!startRun(daily))return;$('ovE').hidden=true;$('ovC').hidden=true;$('ovS').hidden=true;
  setTimeout(()=>toast(daily?'Bugünün kuralı: '+modOf(S.daily.m)[1]:'Haritayı sürükleyerek kaydırabilirsin'),daily?600:2500);
  $('ov').hidden=true;camAnim=null;Z=startZ();CX=HX0;CY=H/2;cam();S.started=true;ui(true);}
$('ovB').onclick=()=>go(false);$('ovG').onclick=()=>go(true);
const de=document.documentElement,fsOk=!!(de.requestFullscreen||de.webkitRequestFullscreen);
if(!fsOk)$('fs').hidden=true;
function fs(){
  const on=document.fullscreenElement||document.webkitFullscreenElement;
  try{const r=on?(document.exitFullscreen||document.webkitExitFullscreen).call(document):(de.requestFullscreen||de.webkitRequestFullscreen).call(de);if(r&&r.catch)r.then(()=>{if(!on&&screen.orientation&&screen.orientation.lock)screen.orientation.lock('landscape').catch(()=>{});},()=>toast('Tam ekran burada açılamadı'));}catch(e){toast('Tam ekran burada açılamadı');}
}
$('fs').onclick=fs;
const fsl=()=>{$('fs').textContent=(document.fullscreenElement||document.webkitFullscreenElement)?'Küçült':'Tam ekran';};
document.addEventListener('fullscreenchange',fsl);document.addEventListener('webkitfullscreenchange',fsl);
addEventListener('resize',()=>resize());
addEventListener('keydown',e=>{
  const i='1234'.indexOf(e.key),j=e.key.length===1?UKB.indexOf(e.key.toUpperCase()):-1;
  if(i>=0)pick(KEYS[i]);
  else if(j>=0&&e.key)buyUnit(UKEYS[j]);
  else if(e.key==='8')heroBtn();
  else if(e.key==='9')wallMode();
  else if(e.key==='o'||e.key==='O')chanMode();
  else if(e.key==='v'||e.key==='V')villMode();
  else if(e.key.length===1&&SPK.some(k=>SP[k].key===e.key.toUpperCase()))spellBtn(SPK.find(k=>SP[k].key===e.key.toUpperCase()));
  else if(e.key==='e'||e.key==='E')howl();
  else if(e.key==='q'||e.key==='Q')selectAll();
  else if(e.key==='h'||e.key==='H')holdSel();
  else if(e.key===' '){e.preventDefault();startWave();}
  else if(e.key==='Escape')clearSel();
  else if(e.key==='u'||e.key==='U')upgrade();
  else if(e.key==='r'||e.key==='R')repairSel();
  else if(e.key==='s'||e.key==='S')sell();
  else if(e.key==='a'||e.key==='A')aimMode();
  else if((e.key==='f'||e.key==='F')&&fsOk)fs();
  else if(e.key==='p'||e.key==='P'){S.paused=!S.paused;ui();}
  else if(e.key==='b'||e.key==='B')mergeMode();
  else if(e.key==='m'||e.key==='M')togMus();
  else if(e.key==='n'||e.key==='N')togSfx();
  else if(e.key==='+'||e.key==='=')zoomBy(1.5);
  else if(e.key==='-'||e.key==='_')zoomBy(1/1.5);
  else if(e.key==='0')camAnim={z:1,sx:vcx,sy:vcy,home:true};
  else if(e.key.startsWith('Arrow')){e.preventDefault();const k=120/sc;CX+=e.key==='ArrowLeft'?-k:e.key==='ArrowRight'?k:0;CY+=e.key==='ArrowUp'?-k:e.key==='ArrowDown'?k:0;cam();}
});

function resize(){
  ROT=matchMedia('(pointer:coarse)').matches&&innerHeight>innerWidth;
  const app=$('app');app.classList.toggle('rot',ROT);
  vw=ROT?innerHeight:innerWidth;vh=ROT?innerWidth:innerHeight;dpr=Math.min(2,devicePixelRatio||1);
  app.style.width=vw+'px';app.style.height=vh+'px';app.classList.toggle('cmp',vh<=560||vw<=700);app.style.setProperty('--rw',innerWidth+'px');
  C.width=Math.round(vw*dpr);C.height=Math.round(vh*dpr);
  const bh=$('bar').offsetHeight,ah=vh-bh-8;app.style.setProperty('--bh',bh+'px');
  sc0=Math.min(vw/W,ah/H);VT=bh;vcx=vw/2;vcy=(bh+vh)/2;
  {const m=(vw/sc0-W)/2;VK=Math.max(1,Math.min(1.5,1+(m-1.2*T)/(4*T)));HX0=W/2-Math.max(0,Math.min(3.4*T-m,1.6*T,m));}
  FIT0={L:HX0-vcx/sc0,R:HX0+(vw-vcx)/sc0,T:H/2-vcy/sc0,B:H/2+(vh-vcy)/sc0};
  FIT={L:FIT0.L-MX,R:FIT0.R+MX,T:FIT0.T-MY,B:FIT0.B+MY};
  cam();
}
/* kamerayı uygula: görünen alan, tüm haritanın göründüğü 1x çerçevenin dışına çıkmaz */
function cam(){
  Z=Math.max(1,Math.min(ZMAX,Z));sc=sc0*Z;
  const hw=vw/2/sc,hh=(vh-VT)/2/sc,fw=vw/2/sc0,fh=(vh-VT)/2/sc0;
  CX=Math.max(W/2-fw+hw-MX,Math.min(W/2+fw-hw+MX,CX));CY=Math.max(H/2-fh+hh-MY,Math.min(H/2+fh-hh+MY,CY));
  ox=vcx-CX*sc;oy=vcy-CY*sc;
  $('zfit').disabled=Z<1.01&&Math.abs(CX-HX0)<1&&Math.abs(CY-H/2)<1;$('zin').disabled=Z>ZMAX-.01;$('zout').disabled=Z<1.01;
}
const ro=new ResizeObserver(resize);ro.observe(document.body);ro.observe($('bar'));

