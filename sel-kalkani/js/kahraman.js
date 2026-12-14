/* Kahraman: kurda binen baltalı koruyucu.
   Görsel: Quaternius "Ultimate Animated Animals" kurdu + KayKit Barbarian (ikisi de CC0), three.js'te birleştirilip render edildi.
   Tek kahraman olur; ölünce 30 sn sonra köyde yeniden doğar. Altınla 5 seviyeye kadar geliştirilir.
   2. seviyede "Uluma" açılır: çevredeki canavarları dondurur ve yaralar, yakındaki askerleri iyileştirir. */
UD.kahraman={ad:'Kurt Binicisi',cost:150,hp:520,dmg:40,rate:1.2,range:.8,sp:2.15,sz:122,r:17,splash:.85,snd:'balta',F:128,anc:.6,hero:1,
  desc:'Dev kurdunun sırtında baltasını savuran koruyucu. Hızlıdır, önündeki bütün canavarlara birden vurur.'};
ADUR.kahraman=1.05;
const HMAX=5,HUP=[0,120,190,280,400],HREV=30,HOWL={cd:18,r:2.7};
/* yetenek ağacı: 2-5. seviyelerin her birinde iki yetenekten biri seçilir */
const PERKS={2:[['genis','Geniş Uluma','Uluma alanı %40 büyür'],['kanat','Kanatan Diş','Vurduğu canavar 4 sn kanar']],
  3:[['hiz','Rüzgâr Kurdu','%30 hızlı koşar, %20 sık vurur'],['zirh','Kalın Post','%25 az hasar alır']],
  4:[['emme','Kan Emme','Verdiği hasarın %25\'i kadar iyileşir'],['kor','Komutan','Yanındaki askerler %20 fazla vurur']],
  5:[['sars','Yer Sarsan','Her vuruş %30 ihtimalle sersemletir'],['olum','Ölümsüz','10 sn\'de geri döner']]};
const perk=k=>!!(S.perks&&S.perks[k]);
{const im=IMG.b_kahraman=new Image();im.onload=()=>{const c=document.createElement('canvas');c.width=im.naturalWidth;c.height=im.naturalHeight;c.getContext('2d').drawImage(im,0,0);SHEET.kahraman=c;};im.src='assets/birlik/kahraman.webp';}
const heroAlive=()=>S.units.find(u=>u.hero&&!u.dead);
function heroStats(u){const d=UD.kahraman,m=1+.2*(S.heroLv-1),r=u.max?u.hp/u.max:1;u.max=d.hp*m;u.hp=u.max*r;u.dmg=d.dmg*m;u.spm=perk('hiz')?1.3:1;u.rtm=perk('hiz')?1.2:1;}
/* kahramanın vuruşları: kanama, kan emme, sersemletme */
function heroHit(h,m,a){if(perk('kanat')){m.bleed=4;}if(perk('emme'))h.hp=Math.min(h.max,h.hp+a*.25);if(perk('sars')&&Math.random()<.3&&!m.dead){m.frzT=Math.max(m.frzT,1);txt(m.x,m.y-34,'Sersem!','#ffe08a');}}
function pickPerk(i){const L=PERKS[S.heroPick];if(!L)return;const p=L[i];S.perks[p[0]]=1;S.heroPick=0;const h=heroAlive();if(h)heroStats(h);
  toast('Yeni yetenek: '+p[1]);snd('uluma',.45,1.3,h?h.x:W/2);if(h)for(let k=0;k<3;k++)part({t:'ring',x:h.x,y:h.y-10,r:20+k*12,life:.5+k*.1,c:'#bfefff'});ui(true);}
function makeHero(){
  const hs=S.houses.filter(h=>h.burnt<1),h=hs.length?hs[hs.length/2|0]:{x:W-T*.5,y:EY};
  const u=newUnit('kahraman',h.x-20,h.y+10,{hero:1});heroStats(u);u.hp=u.max;
  u.px=W-T*3;u.py=h.y;u.order='move';S.units.push(u);
  for(let i=0;i<3;i++)part({t:'ring',x:u.x,y:u.y-10,r:24+i*14,life:.5+i*.15,c:'#ffd34d'});
  snd('hirlama',.5,1.5,u.x);txt(u.x,u.y-60,'Kurt Binicisi!','#ffd34d');return u;
}
/* kahraman düğmesi: yoksa çağır, varsa seç ve kamerayı ona götür */
function heroBtn(){
  if(!S.started||S.over)return;
  const h=heroAlive();
  if(h){selectUnits([h]);goTo(h.x,h.y);return;}
  if(S.heroLv){toast('Kahraman '+Math.ceil(S.heroT)+' sn sonra yeniden doğacak');return;}
  if(S.gold<UD.kahraman.cost){toast('Yeterli altın yok');return;}
  S.gold-=UD.kahraman.cost;S.heroLv=1;S.howlT=0;selectUnits([makeHero()]);snd('para',.5,1);ui(true);
}
function heroUp(){
  const h=heroAlive();if(!h)return;
  if(S.heroLv>=HMAX){toast('Kahraman en üst seviyede');return;}
  const c=HUP[S.heroLv];if(S.gold<c){toast('Yeterli altın yok');return;}
  S.gold-=c;S.heroLv++;heroStats(h);h.hp=Math.min(h.max,h.hp+h.max*.25);
  for(let i=0;i<3;i++)part({t:'ring',x:h.x,y:h.y-10,r:22+i*14,life:.5+i*.15,c:'#ffd34d'});
  txt(h.x,h.y-62,'Seviye '+S.heroLv+'!','#ffd34d');snd('evrim',.5,1.1,h.x);snd('hirlama',.45,1.4,h.x);
  S.heroPick=S.heroLv;
  toast(S.heroLv===2?'Uluma (E) açıldı! Bir yetenek seç':'Bir yetenek seç');selectUnits([h]);ui(true);
}
function howl(){
  const h=heroAlive();if(!h)return;
  if(S.heroLv<2){toast('Uluma 2. seviyede açılır');return;}
  if(S.howlT>0){toast('Uluma '+Math.ceil(S.howlT)+' sn sonra hazır');return;}
  S.howlT=HOWL.cd;const R=HOWL.r*T*(1+.08*(S.heroLv-2))*(perk('genis')?1.4:1),dm=25+15*S.heroLv;
  for(const m of S.mons)if(seen(m)&&Math.hypot(m.x-h.x,m.y-h.y)<R){m.frzT=Math.max(m.frzT,1.4+.15*S.heroLv);hurtUnit(m,dm,h);txt(m.x,m.y-30,'-'+dm,'#bfefff');}
  for(const u of S.units)if(!u.dead&&!u.hero&&Math.hypot(u.x-h.x,u.y-h.y)<R*1.1){u.hp=Math.min(u.max,u.hp+u.max*.25);part({t:'ring',x:u.x,y:u.y-10,r:14,life:.4,c:'#7ef08a'});}
  for(let i=0;i<4;i++)part({t:'ring',x:h.x,y:h.y-10,r:R*(.35+i*.22),life:.5+i*.12,c:i%2?'#bfefff':'#ffffff'});
  S.shake=.15;snd('uluma',.8,1,h.x);snd('hirlama',.4,.7,h.x);ui(true);
}
/* her adımda: uluma bekleme süresi, yeniden doğma, kahramanın hızlı iyileşmesi */
function stepHero(dt){
  if(!S.heroLv)return;
  S.howlT=Math.max(0,(S.howlT||0)-dt);
  for(const m of S.mons)if(m.bleed>0&&!m.dead){m.bleed-=dt;hurtUnit(m,7*dt,heroAlive());if(Math.random()<dt*6)part({x:m.x+(Math.random()-.5)*10,y:m.y-12,vx:(Math.random()-.5)*20,vy:20,c:'#c0202a',r:1.3,life:.5});}
  const h=S.units.find(u=>u.hero);
  if(!h||h.dead){
    if(!S.heroDead){S.heroDead=1;S.heroT=perk('olum')?10:HREV;toast('Kurt Binicisi düştü! '+S.heroT+' sn sonra geri dönecek');S.slow=1.1;S.shake=.3;snd('uluma',.6,.8,h?h.x:W);}
    S.heroT-=dt;if(S.heroT<=0){S.heroDead=0;makeHero();ui(true);}
    return;}
  if(h.st==='idle'&&!h.tg&&S.t-(h.lastHit||-9)>3)h.hp=Math.min(h.max,h.hp+dt*14);
}
/* seviye yıldızları ve ad */
function drawHeroTag(g,u,D){
  const y=u.y-D*.56,lv=S.heroLv;
  g.fillStyle='#ffd34d';g.strokeStyle='#2a1c06';g.lineWidth=1;
  for(let i=0;i<lv;i++){const x=u.x+(i-(lv-1)/2)*7;g.beginPath();for(let k=0;k<10;k++){const a=-Math.PI/2+k*Math.PI/5,r=k%2?1.6:3.6;g.lineTo(x+Math.cos(a)*r,y-6+Math.sin(a)*r);}g.closePath();g.fill();g.stroke();}
}
function heroPanel(){
  const h=heroAlive();if(!h)return'';
  const c=HUP[S.heroLv],howlOk=S.heroLv>=2,pk=PERKS[S.heroPick];
  const have=Object.keys(S.perks||{}).map(k=>Object.values(PERKS).flat().find(p=>p[0]===k)[1]);
  return `<div class="hero"><b>Kurt Binicisi · Seviye ${S.heroLv}</b><span>Can ${Math.ceil(h.hp)}/${Math.ceil(h.max)} · Hasar ${Math.round(h.dmg)} · ${h.kills||0} canavar</span></div>
  ${pk?`<p class="pick">Yetenek seç:</p><div class="btns perks">${pk.map((p,i)=>`<button class="b go" id="pk${i}"><b>${p[1]}</b><small>${p[2]}</small></button>`).join('')}</div>`:have.length?`<p class="pick">Yetenekler: ${have.join(', ')}</p>`:''}
  <div class="btns"><button class="b ice" id="hup" ${S.heroLv>=HMAX||S.gold<c||pk?'disabled':''}>${S.heroLv>=HMAX?'En üst seviye':'Geliştir · '+c}</button>
  <button class="b aim" id="howl" ${!howlOk||S.howlT>0?'disabled':''}>${!howlOk?'Uluma (Sv 2)':S.howlT>0?'Uluma · '+Math.ceil(S.howlT):'Uluma (E)'}</button></div>`;
}
function heroBind(){if($('pk0')){$('pk0').onclick=()=>pickPerk(0);$('pk1').onclick=()=>pickPerk(1);}if($('hup'))$('hup').onclick=heroUp;if($('howl'))$('howl').onclick=howl;}
