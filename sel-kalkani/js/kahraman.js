/* Kahraman: kurda binen baltalı koruyucu.
   Görsel: Quaternius "Ultimate Animated Animals" kurdu + KayKit Barbarian (ikisi de CC0), three.js'te birleştirilip render edildi.
   Tek kahraman olur; ölünce 30 sn sonra köyde yeniden doğar. Altınla 5 seviyeye kadar geliştirilir.
   2. seviyede "Uluma" açılır: çevredeki canavarları dondurur ve yaralar, yakındaki askerleri iyileştirir. */
UD.kahraman={ad:'Kurt Binicisi',cost:150,hp:520,dmg:40,rate:1.2,range:.8,sp:2.15,sz:122,r:17,splash:.85,snd:'balta',F:128,anc:.6,hero:1,
  desc:'Dev kurdunun sırtında baltasını savuran koruyucu. Hızlıdır, önündeki bütün canavarlara birden vurur.'};
ADUR.kahraman=1.05;
/* ikinci kahraman: buz büyücüsü (KayKit Adventurers Mage, CC0). Uzaktan buz oku atar, vurduğunu yavaşlatır */
UD.buzbuyucu={ad:'Buz Büyücüsü',cost:150,hp:300,dmg:30,rate:1.25,range:3,sp:1.6,sz:76,r:12,ranged:1,ice:1,snd:'buz',webp:1,hero:1,
  desc:'Asasından buz oku atar, vurduğu canavarı yavaşlatır. Buz Halkası hem canavarları hem magmayı dondurur.'};
ADUR.buzbuyucu=.93;
const HEROES=['kahraman','buzbuyucu'];
const HK=()=>S&&S.heroK||'kahraman';
const HMAX=5,HUP=[0,120,190,280,400],HREV=30,HOWL={cd:18,r:2.7};
/* yetenek ağacı: 2-5. seviyelerin her birinde iki yetenekten biri seçilir */
const PERKSH={};PERKSH.kahraman={2:[['genis','Geniş Uluma','Uluma alanı %40 büyür'],['kanat','Kanatan Diş','Vurduğu canavar 4 sn kanar']],
  3:[['hiz','Rüzgâr Kurdu','%30 hızlı koşar, %20 sık vurur'],['zirh','Kalın Post','%25 az hasar alır']],
  4:[['emme','Kan Emme','Verdiği hasarın %25\'i kadar iyileşir'],['kor','Komutan','Yanındaki askerler %20 fazla vurur']],
  5:[['sars','Yer Sarsan','Her vuruş %30 ihtimalle sersemletir'],['olum','Ölümsüz','10 sn\'de geri döner']]};
PERKSH.buzbuyucu={2:[['genis','Geniş Halka','Buz Halkası alanı %40 büyür'],['zincir','Zincir Buz','Buz oku yakındaki 2 canavara sıçrar']],
  3:[['menzil','Uzak Görüş','%30 daha uzağa atar'],['zirh','Buz Kalkanı','%25 az hasar alır']],
  4:[['soguk','Derin Soğuk','Vurduğu canavar çok daha yavaşlar'],['buyu','Büyü Ustası','Büyüler %40 çabuk dolar']],
  5:[['nova','Buz Novası','6 sn\'de bir çevresini kendiliğinden dondurur'],['olum','Ölümsüz','10 sn\'de geri döner']]};
const PK=()=>PERKSH[HK()];
const perk=k=>!!(S.perks&&S.perks[k]);
for(const k of HEROES){const im=IMG['b_'+k]=new Image();im.onload=()=>{const c=document.createElement('canvas');c.width=im.naturalWidth;c.height=im.naturalHeight;c.getContext('2d').drawImage(im,0,0);SHEET[k]=c;};im.src='assets/birlik/'+k+'.webp';}
const heroAlive=()=>S.units.find(u=>u.hero&&!u.dead);
function heroStats(u){const d=UD[u.k],m=1+.2*(S.heroLv-1),r=u.max?u.hp/u.max:1;u.max=d.hp*m;u.hp=u.max*r;u.dmg=d.dmg*m;u.spm=perk('hiz')?1.3:1;u.rtm=perk('hiz')?1.2:1;}
/* kahramanın vuruşları: kanama, kan emme, sersemletme */
function heroHit(h,m,a){if(perk('kanat')){m.bleed=4;}if(perk('emme'))h.hp=Math.min(h.max,h.hp+a*.25);if(perk('sars')&&Math.random()<.3&&!m.dead){m.frzT=Math.max(m.frzT,1);txt(m.x,m.y-34,'Sersem!','#ffe08a');}}
function pickPerk(i){const L=PK()[S.heroPick];if(!L)return;const p=L[i];S.perks[p[0]]=1;S.heroPick=0;const h=heroAlive();if(h)heroStats(h);
  toast('Yeni yetenek: '+p[1]);snd('uluma',.45,1.3,h?h.x:W/2);if(h)for(let k=0;k<3;k++)part({t:'ring',x:h.x,y:h.y-10,r:20+k*12,life:.5+k*.1,c:'#bfefff'});ui(true);}
function makeHero(){
  const hs=S.houses.filter(h=>h.burnt<1),h=hs.length?hs[hs.length/2|0]:{x:W-T*.5,y:EY};
  const u=newUnit(HK(),h.x-20,h.y+10,{hero:1});heroStats(u);u.hp=u.max;
  u.px=W-T*3;u.py=h.y;u.order='move';S.units.push(u);
  for(let i=0;i<3;i++)part({t:'ring',x:u.x,y:u.y-10,r:24+i*14,life:.5+i*.15,c:'#ffd34d'});
  if(u.k==='kahraman')snd('hirlama',.5,1.5,u.x);else snd('evrim',.5,1.3,u.x);txt(u.x,u.y-60,UD[u.k].ad+'!','#ffd34d');return u;
}
/* kahraman düğmesi: yoksa çağır, varsa seç ve kamerayı ona götür */
function heroBtn(){
  if(!S.started||S.over)return;
  const h=heroAlive();
  if(h){selectUnits([h]);goTo(h.x,h.y);return;}
  if(S.heroLv){toast('Kahraman '+Math.ceil(S.heroT)+' sn sonra yeniden doğacak');return;}
  if(S.gold<UD[HK()].cost){toast('Yeterli altın yok');return;}
  S.gold-=UD[HK()].cost;S.heroLv=1;S.howlT=0;selectUnits([makeHero()]);snd('para',.5,1);ui(true);
}
function heroUp(){
  const h=heroAlive();if(!h)return;
  if(S.heroLv>=HMAX){toast('Kahraman en üst seviyede');return;}
  const c=HUP[S.heroLv];if(S.gold<c){toast('Yeterli altın yok');return;}
  S.gold-=c;S.heroLv++;heroStats(h);h.hp=Math.min(h.max,h.hp+h.max*.25);
  for(let i=0;i<3;i++)part({t:'ring',x:h.x,y:h.y-10,r:22+i*14,life:.5+i*.15,c:'#ffd34d'});
  txt(h.x,h.y-62,'Seviye '+S.heroLv+'!','#ffd34d');snd('evrim',.5,1.1,h.x);if(h.k==='kahraman')snd('hirlama',.45,1.4,h.x);
  S.heroPick=S.heroLv;
  toast(S.heroLv===2?abName()+' (E) açıldı! Bir yetenek seç':'Bir yetenek seç');selectUnits([h]);ui(true);
}
function howl(){
  const h=heroAlive();if(!h)return;
  if(S.heroLv<2){toast(abName()+' 2. seviyede açılır');return;}
  if(S.howlT>0){toast(abName()+' '+Math.ceil(S.howlT)+' sn sonra hazır');return;}
  if(h.k==='buzbuyucu'){iceRing(h,1);return;}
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
    if(!S.heroDead){S.heroDead=1;S.heroT=perk('olum')?10:HREV;toast(UD[HK()].ad+' düştü! '+S.heroT+' sn sonra geri dönecek');S.slow=1.1;S.shake=.3;snd(HK()==='kahraman'?'uluma':'tas',.6,.8,h?h.x:W);}
    S.heroT-=dt;if(S.heroT<=0){S.heroDead=0;makeHero();ui(true);}
    return;}
  if(h.st==='idle'&&!h.tg&&S.t-(h.lastHit||-9)>3)h.hp=Math.min(h.max,h.hp+dt*14);
  if(h.k==='buzbuyucu'){
    if(perk('nova')){S.novaT=(S.novaT||6)-dt;if(S.novaT<=0){S.novaT=6;if(S.mons.some(m=>seen(m)&&Math.hypot(m.x-h.x,m.y-h.y)<T*1.7))iceRing(h,.5);}}
    if(Math.random()<dt*5)part({x:h.x+Math.cos(h.a)*12+(Math.random()-.5)*6,y:h.y-36+(Math.random()-.5)*6,vx:(Math.random()-.5)*14,vy:-14,c:Math.random()<.5?'#bfefff':'#ffffff',r:1.3,life:.5});}
}
/* seviye yıldızları ve ad */
function drawHeroTag(g,u,D){
  const y=u.y-D*.56,lv=S.heroLv;
  g.fillStyle='#ffd34d';g.strokeStyle='#2a1c06';g.lineWidth=1;
  for(let i=0;i<lv;i++){const x=u.x+(i-(lv-1)/2)*7;g.beginPath();for(let k=0;k<10;k++){const a=-Math.PI/2+k*Math.PI/5,r=k%2?1.6:3.6;g.lineTo(x+Math.cos(a)*r,y-6+Math.sin(a)*r);}g.closePath();g.fill();g.stroke();}
}
function heroPanel(){
  const h=heroAlive();if(!h)return'';
  const c=HUP[S.heroLv],howlOk=S.heroLv>=2,pk=PK()[S.heroPick];
  const have=Object.keys(S.perks||{}).map(k=>(Object.values(PK()).flat().find(p=>p[0]===k)||[,k])[1]);
  return `<div class="hero"><b>${UD[h.k].ad} · Seviye ${S.heroLv}</b><span>Can ${Math.ceil(h.hp)}/${Math.ceil(h.max)} · Hasar ${Math.round(h.dmg)} · ${h.kills||0} canavar</span></div>
  ${pk?`<p class="pick">Yetenek seç:</p><div class="btns perks">${pk.map((p,i)=>`<button class="b go" id="pk${i}"><b>${p[1]}</b><small>${p[2]}</small></button>`).join('')}</div>`:have.length?`<p class="pick">Yetenekler: ${have.join(', ')}</p>`:''}
  <div class="btns"><button class="b ice" id="hup" ${S.heroLv>=HMAX||S.gold<c||pk?'disabled':''}>${S.heroLv>=HMAX?'En üst seviye':'Geliştir · '+c}</button>
  <button class="b aim" id="howl" ${!howlOk||S.howlT>0?'disabled':''}>${!howlOk?abName()+' (Sv 2)':S.howlT>0?abName()+' · '+Math.ceil(S.howlT):abName()+' (E)'}</button></div>`;
}
function heroBind(){if($('pk0')){$('pk0').onclick=()=>pickPerk(0);$('pk1').onclick=()=>pickPerk(1);}if($('hup'))$('hup').onclick=heroUp;if($('howl'))$('howl').onclick=howl;}

const abName=()=>HK()==='buzbuyucu'?'Buz Halkası':'Uluma';
/* buz halkası: canavarları dondurur, menzildeki magmayı da taşa çevirir. k<1: nova (küçük) */
function iceRing(h,k){
  const R=T*(k<1?1.7:2.6*(1+.08*(S.heroLv-2))*(perk('genis')?1.4:1)),dm=(k<1?18:22+14*S.heroLv),fz=k<1?.8:1.2+.15*S.heroLv;
  if(k>=1)S.howlT=HOWL.cd;
  for(const m of S.mons)if(seen(m)&&Math.hypot(m.x-h.x,m.y-h.y)<R){m.frzT=Math.max(m.frzT,fz);hurtUnit(m,dm,h);if(k>=1)txt(m.x,m.y-30,'-'+dm,'#bfefff');}
  if(k>=1)for(const e of S.enemies)if(!e.dead&&Math.hypot(e.x-h.x,e.y-h.y)<R+ED[e.k].r){e.frzT=Math.max(e.frzT,e.k==='tsunami'?.4:fz*.8);hurt(e,dm*1.5);}
  for(let i=0;i<(k<1?2:4);i++)part({t:'ring',x:h.x,y:h.y-10,r:R*(.35+i*.22),life:.5+i*.12,c:i%2?'#9be7ff':'#ffffff'});
  for(let i=0;i<(k<1?10:28);i++){const a=Math.random()*6.28,r=Math.random()*R;part({x:h.x+Math.cos(a)*r,y:h.y+Math.sin(a)*r,vx:0,vy:-20,c:i%2?'#e6fbff':'#9be7ff',r:2+Math.random()*2,life:.7});}
  S.shake=Math.max(S.shake,k<1?.05:.15);snd('tas',k<1?.35:.7,k<1?1.3:.9,h.x);snd('buz',.5,.7,h.x);ui(true);
}
/* buz oku isabeti: yavaşlatır, zincir yeteneğiyle sıçrar */
function iceHit(b){
  const tg=b.tg;if(tg.dead)return;damage(tg,b.dmg,b.src);
  const v=perk('soguk')?.35:.6;if(!tg.dead){tg.slow=Math.min(tg.slowT>0?tg.slow:1,v);tg.slowT=Math.max(tg.slowT,1.6);}
  for(let i=0;i<6;i++)part({x:tg.x,y:tg.y-12,vx:(Math.random()-.5)*80,vy:(Math.random()-.5)*80,c:'#e6fbff',r:2,life:.4});
  if(perk('zincir')&&!b.hop){let n=0;for(const m of S.mons)if(n<2&&m!==tg&&seen(m)&&Math.hypot(m.x-tg.x,m.y-tg.y)<T*1.6){n++;
    S.bolts.push({ice:1,hop:1,x:tg.x,y:tg.y-12,tg:m,dmg:b.dmg*.6,sp:700,src:b.src,a:0});}}
}
