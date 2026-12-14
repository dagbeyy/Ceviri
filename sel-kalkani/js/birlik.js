/* Birlikler: askerlerimiz ve lav canavarları.
   Görseller KayKit Adventurers (CC0) modellerinden render edildi: 5 yön (batı aynalanır) × 4 animasyon (dur, yürü, saldır, öl) × 8 kare. */
const UD={
  sovalye:{ad:'Şövalye',cost:45,hp:180,dmg:18,rate:1,range:.5,sp:1.45,sz:62,r:11,snd:'kilic',desc:'Kılıç ve kalkan. Dayanıklıdır, canavarları köyden uzakta oyalar.'},
  okcu:{ad:'Okçu',cost:55,hp:90,dmg:15,rate:1.1,range:2.8,sp:1.55,sz:62,r:10,ranged:1,snd:'ok',desc:'Arbaletle uzaktan vurur. Şövalyelerin arkasında durursa çok etkili.'},
  barbar:{ad:'Barbar',cost:80,hp:260,dmg:38,rate:1.6,range:.6,sp:1.3,sz:68,r:13,splash:.75,snd:'balta',desc:'Dev baltasıyla önündeki bütün canavarlara birden vurur.'},
  mizrak:{ad:'Mızrakçı',cost:60,hp:300,dmg:14,rate:1.15,range:.8,sp:1.2,sz:66,r:12,armor:.3,pin:1,snd:'kilic',webp:1,desc:'Kalkanı hasarı %30 azaltır. Uzun mızrağıyla vurduğu canavarı yerinde tutar (yavaşlatır).'},
  rahibe:{ad:'Rahibe',cost:70,hp:110,dmg:9,rate:1.5,range:2.6,sp:1.4,sz:64,r:10,ranged:1,heal:30,snd:'evrim',webp:1,desc:'Yaralı askerleri uzaktan iyileştirir. Kimse yaralı değilse canavara kutsal ışık atar.'},
  top:{ad:'Top Arabası',cost:120,hp:170,dmg:55,rate:3.2,range:3.8,sp:.75,sz:64,r:13,ranged:1,ball:1,splash:.95,snd:'bomba',webp:1,anc:.591,desc:'Uzağa gülle atar, düştüğü yerdeki bütün canavarlara vurur. Uçan yarasalara atamaz.'}
};
const UKEYS=['sovalye','okcu','barbar','mizrak','rahibe','top'],UKB='567ZXC',MAXU=16;
const MD={
  cin:{ad:'Lav Cini',hp:40,dmg:6,rate:.9,range:.45,sp:2.1,sz:54,r:10,gold:7,hit:1,snd:'kilic'},
  golem:{ad:'Lav Golemi',hp:320,dmg:28,rate:1.6,range:.65,sp:.8,sz:100,r:20,gold:20,hit:2,snd:'yumruk'},
  buyucu:{ad:'Ateş Büyücüsü',hp:85,dmg:15,rate:2.3,range:2.6,sp:1.15,sz:62,r:11,gold:14,hit:1,ranged:1,snd:'atestopu'},
  /* uçar: setlerin ve ormanın üstünden geçer, kimseyle oyalanmadan köye dalar */
  yarasa:{ad:'Ateş Yarasası',hp:34,dmg:5,rate:.8,range:.4,sp:2.5,sz:60,r:9,gold:6,hit:1,fly:1,snd:'kilic',webp:1},
  /* toprağın altından ilerler: görünmez ve vurulamaz, askere ya da köye yaklaşınca yüzeye çıkar */
  solucan:{ad:'Lav Solucanı',hp:190,dmg:18,rate:1.5,range:.6,sp:1.25,sz:70,r:15,gold:16,hit:2,proc:1,snd:'yumruk'},
  /* ölünce iki küçük balçığa bölünür */
  balcik:{ad:'Magma Balçığı',hp:120,dmg:10,rate:1.3,range:.45,sp:.95,sz:70,r:14,gold:9,hit:1,split:'balcikK',snd:'tiss',webp:1},
  balcikK:{ad:'Küçük Balçık',hp:48,dmg:6,rate:1.1,range:.4,sp:1.45,sz:44,r:9,gold:3,hit:1,sheet:'balcik',snd:'tiss'}
};
/* saldırı animasyonlarının süresi (sn) ve vuruş anı */
const ADUR={sovalye:1,okcu:1.07,barbar:1.63,cin:1.6,golem:1.47,buyucu:.93,mizrak:.83,rahibe:1.21,top:1,yarasa:.6,solucan:1,balcik:1.2,balcikK:1.2};
for(const k in MD)ED[k]={r:MD[k].r,gold:MD[k].gold,hit:MD[k].hit};
/* sayfalar yüklenince bir kez tuvale kopyalanır: tarayıcı her çizimde resmi yeniden çözmesin */
const SHEET={};
for(const k of[...UKEYS,...Object.keys(MD)]){const d=UD[k]||MD[k];if(d.sheet||d.proc)continue;const im=IMG['b_'+k]=new Image();
  im.onload=()=>{const c=document.createElement('canvas');c.width=im.naturalWidth;c.height=im.naturalHeight;c.getContext('2d').drawImage(im,0,0);SHEET[k]=c;};
  im.src='assets/birlik/'+k+(d.webp?'.webp':'.png');}
/* hedef alınabilir canavar: toprak altındaki solucan görünmez */
const seen=m=>!m.dead&&!m.under;
const foes=()=>S.mons.length?S.enemies.concat(S.mons):S.enemies;
const defOf=u=>u.mon?MD[u.k]:UD[u.k];
const atkDur=u=>Math.min(ADUR[u.k],defOf(u).rate*.95);
const isTower=o=>o&&o.cx!=null;
/* orman: askerlere siper (az hasar), okçulara yükseklik (uzun menzil), canavarları yavaşlatır.
   Ormandaki asker canavarlardan gizlenir: canavar onu ancak çok yaklaşınca fark eder, ilk vuruş pusu olur (2 kat) */
const inWood=(x,y)=>FOREST.has(Math.floor(x/T)+','+Math.floor(y/T));
const rangeOf=u=>{const d=defOf(u);return d.range*(!u.mon&&d.ranged&&u.wood?1.3:1)*(u.hero&&d.ice&&perk('menzil')?1.3:1);};
const reachOf=(u,t)=>rangeOf(u)*T+(isTower(t)?20:t.r)+u.r*.5;
/* rütbeler: canavar öldürdükçe asker terfi eder, her rütbe can ve hasara +%15 */
const RANKS=[[0,'Er'],[3,'Onbaşı'],[7,'Çavuş'],[12,'Yüzbaşı'],[20,'Komutan']];
function promote(u){
  if(u.hero){u.kills=(u.kills||0)+1;return;}
  u.kills=(u.kills||0)+1;let r=0;while(r<RANKS.length-1&&u.kills>=RANKS[r+1][0])r++;
  if(r<=(u.rank||0))return;
  const d=UD[u.k],m=1+.15*r,old=u.max;u.rank=r;u.max=uhp(u.k)*m;u.dmg=d.dmg*m;u.hp=Math.min(u.max,u.hp+(u.max-old)+u.max*.3);
  txt(u.x,u.y-44,RANKS[r][1]+'!','#ffd34d');snd('evrim',.35,1.3,u.x);
  for(let i=0;i<2;i++)part({t:'ring',x:u.x,y:u.y-10,r:18+i*12,life:.45+i*.15,c:'#ffd34d'});
  ui(true);
}

function makeMons(n){
  const L=[],add=(k,c,g)=>{for(let i=0;i<c;i++)L.push([k,g]);};
  add('cin',1+Math.floor(n*.65),1.6);
  if(n>=4)add('golem',Math.floor((n-1)/3),3.2);
  if(n>=6)add('buyucu',Math.floor((n-3)/2.5),2.1);
  if(n>=5)add('yarasa',1+Math.floor((n-5)/2),.9);
  if(n>=8)add('balcik',Math.floor((n-5)/3),2.6);
  if(n>=9)add('solucan',Math.floor((n-6)/3.5),3.4);
  for(let i=L.length-1;i>0;i--){const j=Math.random()*(i+1)|0;[L[i],L[j]]=[L[j],L[i]];}
  /* boss: her 5. dalgada (günlük 'Titanlar' kuralında her 3. dalgada) */
  if(n%(isMod('titan')?3:5)===0)L.splice(L.length/3|0,0,['titan',3]);
  return L;
}
function newUnit(k,x,y,o){
  const d=UD[k]||MD[k];
  return Object.assign({k,x,y,hp:d.hp,max:d.hp,dmg:d.dmg,a:-Math.PI/2,st:'idle',at:0,f:Math.random()*8,cd:Math.random()*.5,tg:null,think:0,
    r:d.r,dead:false,dt:0,hit:0,px:x,py:y,order:null,sel:false},o);
}
/* canavar ormanın kenarından çıkar: sol (lav gölünden uzak), üst ya da alt kenar */
function spawnMon(k,n){
  if(k==='titan')return spawnTitan(n);
  const d=MD[k],m=Math.pow(1.08,n-1);let x,y;const r=Math.random();
  if(r<.4){x=-T*.6;y=T+Math.random()*(H-2*T);if(Math.abs(y-LY)<T*2.2)y=y<LY?LY-T*2.6:LY+T*2.6;}
  else{x=T*1.5+Math.random()*W*.55;y=r<.7?-T*.7:H+T*.7;}
  /* 3. dalgadan sonra bazıları haritanın ortasındaki ormanlardan çıkar (askerlerin yakınından değil) */
  if(n>=3&&Math.random()<.3){const F=[...FOREST].map(f=>f.split(',').map(Number)).filter(([fx,fy])=>fx<VC*.6&&!S.units.some(u=>!u.dead&&Math.hypot(u.x-fx*T,u.y-fy*T)<T*4.5));
    if(F.length){const f=F[Math.random()*F.length|0];x=f[0]*T+T/2;y=f[1]*T+T/2;
      for(let i=0;i<14;i++)part({t:'flame',x:x+(Math.random()-.5)*30,y:y-Math.random()*20,vx:(Math.random()-.5)*50,vy:-30-Math.random()*40,r:1.4+Math.random()*1.4,life:.6});}}
  addMon(k,x,y,n);
  if(k==='golem')snd('hirlama',.5,.55,Math.max(0,x));
  if(k==='yarasa'&&Math.random()<.4)snd('ruzgar',.25,1.8,Math.max(0,x));
}
function addMon(k,x,y,n,o){
  const d=MD[k],m=monMul(n);
  const hy=S.houses.length?S.houses[Math.random()*S.houses.length|0].y:EY;
  const u=newUnit(k,x,y,Object.assign({mon:1,n,hp:d.hp*m*DIFF().hp,max:d.hp*m*DIFF().hp,dmg:d.dmg*Math.pow(1.04,n-1),st:'walk',slow:1,slowT:0,frzT:0,gy:hy,d:-1e4,under:!!d.proc,up:0},o));
  S.mons.push(u);seeEnc(k);return u;
}
/* sonsuz modda 20. dalgadan sonra canavarlar daha hızlı güçlenir */
const monMul=n=>Math.pow(1.08,Math.min(n,MAXW)-1)*Math.pow(1.13,Math.max(0,n-MAXW));
function buyUnit(k){
  if(!S.started||S.over)return;
  if(isMod('askersiz')){toast('Bugünün kuralı: asker çağrılamaz');return;}
  const d=UD[k],alive=S.units.filter(u=>!u.dead&&!u.hero).length;
  if(alive>=MAXU){toast('En fazla '+MAXU+' asker olabilir');return;}
  const c=ucost(k);if(S.gold<c){toast('Yeterli altın yok');return;}
  S.gold-=c;
  const hs=S.houses.filter(h=>h.burnt<1),h=hs.length?hs[Math.random()*hs.length|0]:{x:W-T*.5,y:EY};
  const u=newUnit(k,h.x-10,h.y+18);u.max=u.hp=uhp(k);
  /* toplanma yeri: köyün önü; seçili asker varsa onların yanına */
  const s=S.units.filter(o=>o.sel&&!o.dead);
  if(s.length){u.px=s[0].px+(Math.random()-.5)*40;u.py=s[0].py+(Math.random()-.5)*40;}
  else{const i=alive;u.px=W-T*2.3-(i%3)*26-(Math.random()*10);u.py=H/2+((i/3|0)%5-2)*30+(Math.random()-.5)*8;}
  u.order='move';S.units.push(u);
  part({t:'ring',x:u.x,y:u.y,r:22,life:.4,c:'#ffd34d'});snd('para',.5,1,u.x);snd('adim',.4,1,u.x);
  txt(u.x,u.y-30,d.ad,'#ffe9a8');ui(true);
}
/* hasar */
function hurtUnit(u,a,src){
  if(u.dead)return;
  if(!u.mon&&u.wood)a*=.75;
  if(!u.mon&&UD[u.k].armor)a*=1-UD[u.k].armor;
  if(u.hero&&perk('zirh'))a*=.75;
  if(u.mon)u.aware=1;
  u.hp-=a;u.hit=.12;u.lastHit=S.t;
  /* saldırıya uğrayan asker (emirle yürümüyorsa) saldırgana döner */
  if(!u.mon&&!u.hold&&src&&src.mon&&!src.dead&&!u.order&&(!u.tg||u.tg.dead)){u.tg=src;u.forced=1;}
  if(u.hp>0)return;
  u.hp=0;u.dead=true;u.dt=0;u.st='dead';u.sel=false;
  if(u.mon){
    const d=MD[u.k];S.gold+=d.gold;if(u.boss)bossDown(u);txt(u.x,u.y-24,'+'+d.gold,'#ffd34d');S.kills=(S.kills||0)+1;if(isNight())S.nightKills=(S.nightKills||0)+1;
    if(d.split)for(let i=0;i<2;i++){const c=addMon(d.split,u.x+(i?12:-12),u.y+(Math.random()-.5)*14,u.n,{gy:u.gy,aware:1});c.hit=.15;}
    if(src&&!src.mon&&!src.dead&&UD[src.k])promote(src);
    for(let i=0;i<12;i++)part({t:'flame',x:u.x+(Math.random()-.5)*d.r*2,y:u.y-6-Math.random()*d.r,vx:(Math.random()-.5)*40,vy:-30-Math.random()*30,r:1.2+Math.random()*1.4,life:.6});
    for(let i=0;i<4;i++)part({t:'steam',x:u.x+(Math.random()-.5)*16,y:u.y-10,vx:(Math.random()-.5)*16,vy:-35,c:'#d8dde0',r:6,life:.9});
    snd('tiss',.3,u.k==='golem'?.6:1.1,u.x);
  }else if(u.vil){S.villLost=true;txt(u.x,u.y-30,'Köylü öldü!','#ff8a8a');snd('gurleme',.15,1.9,u.x);}
  else{noteUnit(u);txt(u.x,u.y-30,UD[u.k].ad+' düştü','#ff8a8a');snd('gurleme',.18,1.6,u.x);ui(true);}
}
function damage(tg,a,src){
  if(tg.wall){hurtWall(tg,a,src);return;}
  if(isTower(tg)){if(tg.hp<=0)return;tg.hp=Math.max(0,tg.hp-a*.55);
    part({t:'fire',x:tg.x+(Math.random()-.5)*20,y:tg.y,vx:0,vy:-25,r:3,life:.5});
    if(tg.hp<=0){toast(TD[tg.k].ad+' canavarlar tarafından yakıldı!');snd('alev',.5,1.2,tg.x);ui(true);}return;}
  if(src&&!src.mon&&tg.mon&&!tg.dead)noteDmg(src,Math.min(a,tg.hp));
  hurtUnit(tg,a,src);
  if(src&&src.hero&&tg.mon)heroHit(src,tg,a);
  if(S.parts.length<230&&a>=2)part({t:'num',x:tg.x+(Math.random()-.5)*12,y:tg.y-30,vx:(Math.random()-.5)*24,vy:-42,life:.65,s:String(Math.round(a)),c:tg.mon?'#fff2c0':'#ff8080'});
  if(src&&src.k==='golem')S.shake=Math.max(S.shake,.07);
  const c=src&&src.mon?'#ff6a1f':'#f3f3f3';
  for(let i=0;i<3;i++)part({x:tg.x+(Math.random()-.5)*8,y:tg.y-14,vx:(Math.random()-.5)*110,vy:(Math.random()-.5)*90-20,c,r:.7+Math.random()*.7,life:.25});
}
/* vuruş anı: yakın dövüş hasar verir, uzaktan saldıranlar mermi atar */
function strike(u){
  const d=defOf(u),tg=u.atg;if(!tg||tg.dead||(isTower(tg)&&tg.hp<=0))return;
  let dm=u.dmg;
  if(!u.mon&&!u.hero&&S.bld.demirci)dm*=1.15;
  if(!u.mon&&!u.hero&&perk('kor')){const h=heroAlive();if(h&&Math.hypot(h.x-u.x,h.y-u.y)<T*3)dm*=1.2;}
  if(u.hero&&Math.random()<.2)snd('hirlama',.3,1.4,u.x);
  if(!u.mon&&u.wood&&tg.mon&&!tg.aware){dm*=2;tg.aware=1;txt(tg.x,tg.y-36,'Pusu!','#b9f27a');}
  if(d.heal&&!tg.mon){const a=Math.min(d.heal*(1+.15*(u.rank||0)),tg.max-tg.hp);tg.hp+=a;if(a>1)txt(tg.x,tg.y-34,'+'+Math.round(a),'#9dff9a');
    for(let i=0;i<6;i++)part({t:'steam',x:tg.x+(Math.random()-.5)*18,y:tg.y-8-Math.random()*14,vx:0,vy:-28,c:'#b8ffb0',r:3,life:.7});
    part({t:'ring',x:tg.x,y:tg.y-6,r:16,life:.45,c:'#9dff9a'});snd('evrim',.18,1.8,u.x);return;}
  if(d.ranged){
    const fire=!!u.mon;
    if(d.ball){const tx=tg.x,ty=tg.y-4;S.bolts.push({ball:1,x:u.x+Math.cos(u.a)*20,y:u.y-12,sx:u.x,sy:u.y-12,tx,ty,d0:Math.max(1,Math.hypot(tx-u.x,ty-u.y)),tg,dmg:dm,sp:360,src:u,a:u.a,fix:1});
      for(let i=0;i<8;i++)part({t:'steam',x:u.x+Math.cos(u.a)*26,y:u.y-14,vx:Math.cos(u.a)*40+(Math.random()-.5)*30,vy:-20-Math.random()*20,c:'#cfcac2',r:6,life:.8});
      snd('bomba',.35,1.5,u.x);return;}
    S.bolts.push({fire,holy:!!d.heal,ice:!!d.ice,x:u.x+Math.cos(u.a)*(d.ice?20:12),y:u.y-(d.ice?30:14),tg,dmg:dm,sp:fire?330:d.ice?560:620,src:u,a:u.a});
    snd(d.snd,fire?.32:d.heal?.15:.4,fire?1.2:d.heal?2.2:1.1,u.x);return;
  }
  if(d.pin&&tg.mon&&!MD[tg.k].fly){tg.slow=Math.min(tg.slowT>0?tg.slow:1,.35);tg.slowT=Math.max(tg.slowT,1.3);}
  if(d.splash){for(const m of S.mons)if(seen(m)&&Math.hypot(m.x-tg.x,m.y-tg.y)<d.splash*T)damage(m,m===tg?dm:u.dmg,u);}
  else damage(tg,dm,u);
  if(u.k==='titan')for(const o of S.units)if(!o.dead&&o!==tg&&Math.hypot(o.x-tg.x,o.y-tg.y)<T*.95)damage(o,dm*.45,u);
  snd(d.snd,u.k==='golem'?.5:.32,u.k==='cin'?1.4:u.k==='barbar'?.9:1,u.x);
}
/* ortak hareket/saldırı: hedef varsa menzile kadar yürü ve vur; yoksa (gx,gy) noktasına yürü */
function fight(u,dt,f,gx,gy){
  const d=defOf(u);
  if(u.st==='atk'){u.at+=dt*f;const ad=atkDur(u);
    if(!u.done&&u.at>=ad*(d.ranged?.55:.45)){u.done=1;strike(u);}
    if(u.at>=ad)u.st='idle';return false;}
  u.cd-=dt*f;
  let tx,ty,reach;
  if(u.tg){tx=u.tg.x;ty=u.tg.y;reach=reachOf(u,u.tg);}
  else{tx=gx;ty=gy;reach=3;}
  const dx=tx-u.x,dy=ty-u.y,dist=Math.hypot(dx,dy);
  if(dist>reach){
    const s=Math.min(d.sp*(u.spm||1)*T*f*dt*(u.mon&&u.wood?.65:1),dist-reach*.85);
    if(s>0){u.x+=dx/dist*s;u.y+=dy/dist*s;}
    u.a=Math.atan2(dy,dx);u.st=f>0?'walk':'idle';u.f+=dt*f*7.5*Math.min(1.4,d.sp/1.4);return false;}
  if(!u.tg){u.st='idle';return true;}
  u.a=Math.atan2(dy,dx);
  if(u.cd<=0){u.st='atk';u.at=0;u.done=0;u.cd=d.rate/(u.rtm||1);u.atg=u.tg;}else u.st='idle';
  return true;
}
function stepUnits(dt){
  for(const u of S.units){
    if(u.dead){u.dt+=dt;continue;}
    const d=UD[u.k];u.hit=Math.max(0,u.hit-dt);u.wood=inWood(u.x,u.y);
    /* lav yolunda duran asker yanar */
    const[pd,pi]=pathNear(u.x,u.y);
    if(pd<T*.55&&WW[pi]>3){hurtUnit(u,22*dt);if(Math.random()<dt*8)part({t:'fire',x:u.x+(Math.random()-.5)*14,y:u.y-4,vx:0,vy:-30,r:3,life:.5});if(u.dead)continue;}
    if(u.order==='move'){if(fight(u,dt,1,u.px,u.py))u.order=null;continue;}
    u.think-=dt;
    if(u.think<=0){u.think=.22+Math.random()*.1;
      /* sabit duran asker yerinden ayrılmaz: sadece menziline gireni vurur */
      const leash=u.hold?0:T*3.4;
      if(u.tg&&(u.tg.dead||u.tg.under||(!u.forced&&(u.hold?Math.hypot(u.tg.x-u.x,u.tg.y-u.y)>reachOf(u,u.tg)+4:Math.hypot(u.tg.x-u.px,u.tg.y-u.py)>leash))))u.tg=null;
      if(d.heal&&u.tg&&!u.tg.mon&&u.tg.hp>=u.tg.max-.5)u.tg=null;
      /* rahibe önce en çok yaralı askere bakar */
      if(!u.tg&&d.heal){let bw=.9;for(const a of S.units)if(a!==u&&!a.dead&&a.hp/a.max<bw){const q=Math.hypot(a.x-u.x,a.y-u.y);
        if(u.hold?q<=reachOf(u,a):q<rangeOf(u)*T+T*1.5&&Math.hypot(a.x-u.px,a.y-u.py)<leash+T){bw=a.hp/a.max;u.tg=a;}}}
      if(!u.tg){u.forced=0;let best=u.hold?1e9:d.ranged?rangeOf(u)*T+T*.4:T*2.4;
        for(const m of S.mons)if(seen(m)&&!(d.ball&&MD[m.k].fly)&&!hidN(m,u)){const q=Math.hypot(m.x-u.x,m.y-u.y);if(u.hold?q<=reachOf(u,m)&&q<best:q<best&&Math.hypot(m.x-u.px,m.y-u.py)<leash){best=q;u.tg=m;}}}}
    if(u.hold&&u.tg&&!u.forced&&u.st!=='atk'&&Math.hypot(u.tg.x-u.x,u.tg.y-u.y)>reachOf(u,u.tg)+4)u.tg=null;
    if(u.tg||u.st==='atk')fight(u,dt,1);
    else if(Math.hypot(u.px-u.x,u.py-u.y)>5)fight(u,dt,1,u.px,u.py);
    else{u.st='idle';if(S.t-(u.lastHit||-9)>3)u.hp=Math.min(u.max,u.hp+dt*6);}
  }
}
function stepMons(dt){
  for(const m of S.mons){
    if(m.dead){m.dt+=dt;continue;}
    const d=MD[m.k];m.slowT-=dt;m.frzT-=dt;m.hit=Math.max(0,m.hit-dt);m.wood=!d.fly&&inWood(m.x,m.y);
    const f=m.frzT>0?0:m.slowT>0?m.slow:1;
    /* toprak altındaki solucan: yaklaşınca yüzeye çıkar */
    if(m.under){fight(m,dt,f,W+T*.3,m.gy);
      if(Math.random()<dt*7)part({x:m.x+(Math.random()-.5)*14,y:m.y-2,vx:(Math.random()-.5)*40,vy:-25-Math.random()*25,c:'#6b4a2c',r:1.2+Math.random(),life:.45});
      m.think-=dt;if(m.think<=0){m.think=.2;
        if(m.x>W-T*3||S.units.some(u=>!u.dead&&Math.hypot(u.x-m.x,u.y-m.y)<T*1.15)||S.towers.some(t=>t.hp>0&&Math.hypot(t.x-m.x,t.y-m.y)<T*.9)){
          m.under=false;m.up=0;m.aware=1;S.shake=Math.max(S.shake||0,.15);snd('yumruk',.5,.5,m.x);
          for(let i=0;i<16;i++)part({x:m.x+(Math.random()-.5)*20,y:m.y-4,vx:(Math.random()-.5)*120,vy:-60-Math.random()*80,c:i%3?'#6b4a2c':'#ff8a2a',r:1.4+Math.random()*1.6,life:.7});}}
      continue;}
    m.up+=dt;
    /* yarasa: yolundaki askere dalar (kısa menzil), yoksa köye uçar */
    if(d.fly){m.think-=dt;if(m.think<=0){m.think=.3;if(m.tg&&(m.tg.dead||Math.hypot(m.tg.x-m.x,m.tg.y-m.y)>T*1.6))m.tg=null;
        if(!m.tg)for(const u of S.units)if(!u.dead&&!u.wood&&Math.hypot(u.x-m.x,u.y-m.y)<T*1.1){m.tg=u;break;}}
      if(m.tg||m.st==='atk')fight(m,dt,f);else fight(m,dt,f,W+T*.3,m.gy);
      if(m.x>W-T*.55){m.dead=true;m.dt=99;S.lives-=d.hit;S.shake=.2;txt(W-80,m.y-20,'-'+d.hit,'#ff8a8a');ignite(d.hit);snd('gurleme',.3,1.3,W);}
      continue;}
    if(m.k==='solucan'&&m.up<.5)continue;
    m.think-=dt;
    if(m.think<=0){m.think=.25+Math.random()*.15;
      if(m.tg&&(m.tg.dead||m.tg.hide||(m.tg.wall&&m.tg.hp<=0)||(isTower(m.tg)&&(m.tg.hp<=0||!S.towers.includes(m.tg)))))m.tg=null;
      let best=d.ranged?d.range*T+T*.5:T*2.2,tg=null;
      for(const u of S.units)if(!u.dead){const q=Math.hypot(u.x-m.x,u.y-m.y);if(q<best&&(!u.wood||q<T*1.25||u.lastHit>S.t-2)){best=q;tg=u;}}
      if(!tg)for(const v of S.vill)if(!v.dead&&!v.hide){const q=Math.hypot(v.x-m.x,v.y-m.y);if(q<best*.8){best=q;tg=v;}}
      if(tg)m.aware=1;
      if(!tg){let bt=d.ranged?d.range*T:T*1.4;for(const t of S.towers)if(t.hp>0){const q=Math.hypot(t.x-m.x,t.y-m.y);if(q<bt){bt=q;tg=t;}}}
      /* köyün önündeki set yolunu kesiyorsa önce onu kır */
      if(!tg)tg=wallBlock(m);
      if(tg||m.st!=='atk')m.tg=tg;}
    if(m.tg||m.st==='atk')fight(m,dt,f);
    else fight(m,dt,f,W+T*.3,m.gy);
    /* setin içinden geçemez */
    for(const w of S.walls)if(w.hp>0&&Math.abs(m.y-w.y)<T*WLEN/2+m.r*.4&&m.x>w.x-m.r-6&&m.x<w.x+8)m.x=w.x-m.r-6;
    if(S.parts.length<260&&Math.random()<dt*(m.k==='golem'?6:m.k==='cin'?1.5:3)*Math.min(1,12/S.mons.length))part({t:'flame',x:m.x+(Math.random()-.5)*d.r,y:m.y-d.sz*(.15+Math.random()*.25),vx:(Math.random()-.5)*10,vy:-22,r:.7+Math.random()*(m.k==='golem'?1.2:.7),life:.4+Math.random()*.2});
    if(m.x>W-T*.55){m.dead=true;m.dt=99;S.lives-=d.hit;S.shake=.3;txt(W-80,m.y-20,'-'+d.hit,'#ff8a8a');ignite(d.hit);snd('gurleme',.4,1,W);}
  }
  /* ayrışma: birbirinin içine girmesinler */
  const L=S.units.concat(S.mons).filter(u=>!u.dead&&!u.under&&!(u.mon&&MD[u.k].fly));
  for(let i=0;i<L.length;i++)for(let j=i+1;j<L.length;j++){const a=L[i],b=L[j],dx=b.x-a.x,dy=b.y-a.y,q=Math.hypot(dx,dy),m=(a.r+b.r)*.85;
    if(q<m&&q>.01){const p=(m-q)/2/q;a.x-=dx*p;a.y-=dy*p;b.x+=dx*p;b.y+=dy*p;}}
  for(const b of S.bolts){
    const tg=b.tg;if(b.fix){}else if(!tg.dead&&!((isTower(tg)||tg.wall)&&tg.hp<=0)){b.tx=tg.x;b.ty=tg.y-10;}else if(b.tx==null){b.done=true;continue;}
    const dx=b.tx-b.x,dy=b.ty-b.y,q=Math.hypot(dx,dy),mv=b.sp*dt;b.a=Math.atan2(dy,dx);
    if(b.fire&&Math.random()<dt*40)part({t:'flame',x:b.x,y:b.y,vx:0,vy:-10,r:1.2,life:.3});
    if(q<=mv+4){b.done=true;
      if(b.ball){const R=UD.top.splash*T;for(const m of S.mons)if(seen(m)&&!MD[m.k].fly){const k=Math.hypot(m.x-b.tx,m.y-b.ty);if(k<R)damage(m,b.dmg*(k<R*.4?1:.7),b.src);}
        S.shake=Math.max(S.shake||0,.12);snd('bomba',.4,1.2,b.tx);part({t:'ring',x:b.tx,y:b.ty,r:R*.8,life:.35,c:'#ffb040'});
        for(let i=0;i<14;i++)part({t:i%2?'flame':'steam',x:b.tx+(Math.random()-.5)*18,y:b.ty-4,vx:(Math.random()-.5)*110,vy:-30-Math.random()*70,c:'#8a7d70',r:i%2?1.6+Math.random():7,life:.6+Math.random()*.4});}
      else if(b.fire){for(const u of S.units)if(!u.dead&&Math.hypot(u.x-b.tx,u.y-b.ty-10)<T*.6)damage(u,b.dmg,b.src);if(isTower(tg)||tg.wall)damage(tg,b.dmg,b.src);
        for(let i=0;i<10;i++)part({t:'flame',x:b.tx+(Math.random()-.5)*10,y:b.ty+8,vx:(Math.random()-.5)*80,vy:(Math.random()-.5)*60-15,r:1.4+Math.random(),life:.45});}
      else if(b.ice)iceHit(b);
      else if(!tg.dead)damage(tg,b.dmg,b.src);}
    else{b.x+=dx/q*mv;b.y+=dy/q*mv;}
  }
  S.bolts=S.bolts.filter(b=>!b.done);
  S.units=S.units.filter(u=>!u.dead||u.dt<3);
  S.mons=S.mons.filter(m=>!m.dead||m.dt<2.4);
}
/* ---------- seçim ve emirler ---------- */
const selU=()=>S.units.filter(u=>u.sel&&!u.dead);
function unitAt(w,list,rad){let b=null,bd=rad||22;for(const u of list){if(u.dead||u.under)continue;const q=Math.hypot(u.x-w[0],u.y-(u.hero?22:10)-w[1])-(u.hero?16:0);if(q<bd){bd=q;b=u;}}return b;}
function selectUnits(L,add){if(!add)for(const u of S.units)u.sel=false;for(const u of L)u.sel=true;
  if(L.length){S.sel=null;S.build=null;S.selW=null;S.wallMode=false;S.aiming=null;S.merging=null;snd('tik',.35,1.2);}ui(true);}
function selectAll(k){selectUnits(S.units.filter(u=>!u.dead&&(!k||u.k===k)));const n=selU().length;toast(n?n+' asker seçildi':'Hiç askerin yok');}
function deselectUnits(){for(const u of S.units)u.sel=false;ui(true);}
/* seçili askerleri dizilişle bir noktaya gönder */
function moveSel(x,y){
  const L=selU();if(!L.length)return;
  L.sort((a,b)=>(UD[a.k].ranged?1:0)-(UD[b.k].ranged?1:0));
  const n=L.length,cols=Math.ceil(Math.sqrt(n)),sp=26;
  /* okçular arkada (köy tarafında) durur */
  L.forEach((u,i)=>{const r=i/cols|0,c=i%cols;u.px=Math.min(W-T*.9,x+(r-(Math.ceil(n/cols)-1)/2)*sp);u.py=y+(c-(cols-1)/2)*sp;u.order='move';u.tg=null;u.forced=0;});
  part({t:'ring',x,y,r:18,life:.5,c:'#7ef08a'});snd('adim',.45,1,x);
}
function attackSel(m){const L=selU();for(const u of L){u.tg=m;u.forced=1;u.order=null;if(!u.hold){u.px=u.x;u.py=u.y;}}
  part({t:'ring',x:m.x,y:m.y-10,r:20,life:.5,c:'#ff6b6b'});snd('kilic',.25,1.3,m.x);}
function orderAt(w){
  const m=unitAt(w,S.mons,26);
  if(m){attackSel(m);return;}
  moveSel(w[0],w[1]);
}
/* sabit dur: seçili askerler bulundukları (ya da gittikleri) yerde nöbet tutar */
function holdSel(){const L=selU();if(!L.length)return;const on=!L.every(u=>u.hold);
  for(const u of L){u.hold=on;if(on&&!u.order){u.px=u.x;u.py=u.y;u.tg=null;u.forced=0;}}
  toast(on?'Askerler yerinde sabit duracak':'Askerler serbest, yaklaşan canavarı kovalar');snd('adim',.4,1.1,L[0].x);ui(true);}
/* ---------- çizim ---------- */
const GLOWC=(()=>{const c=document.createElement('canvas');c.width=c.height=64;const g=c.getContext('2d'),r=g.createRadialGradient(32,32,0,32,32,32);
  r.addColorStop(0,'rgba(255,120,30,.55)');r.addColorStop(.5,'rgba(255,70,10,.18)');r.addColorStop(1,'rgba(255,40,0,0)');g.fillStyle=r;g.fillRect(0,0,64,64);return c;})();
const ICEG=(()=>{const c=document.createElement('canvas');c.width=c.height=32;const g=c.getContext('2d'),r=g.createRadialGradient(16,16,0,16,16,16);
  r.addColorStop(0,'rgba(190,240,255,.9)');r.addColorStop(.5,'rgba(90,190,255,.3)');r.addColorStop(1,'rgba(60,150,255,0)');g.fillStyle=r;g.fillRect(0,0,32,32);return c;})();
function drawUnit(g,u,M){
  const d=defOf(u),sh=SHEET[d.sheet||u.k];if(!sh&&!d.proc)return;const D=d.sz,F=d.F||96,AN=d.anc||.618;
  let k=Math.round((Math.PI/2-u.a)/(Math.PI/4));k=((k%8)+8)%8;const mir=k>4,dir=mir?8-k:k;
  const row=u.vil?(u.dead?0:u.st==='run'?3:u.st==='atk'?2:u.st==='walk'?1:0):u.dead?3:u.st==='atk'?2:u.st==='walk'?1:0;
  const fr=u.vil?(row===2?(S.t*9|0)%8:row?(u.f|0)%8:((S.t*7.5+u.x*.1)|0)%8):row===3?Math.min(7,u.dt/.8*7|0):row===2?Math.min(7,u.at/atkDur(u)*8|0):row===1?(u.f|0)%8:((S.t*7.5+u.x*.1)|0)%8;
  let al=u.dead?Math.max(0,1-Math.max(0,u.dt-(u.mon?1.4:u.vil?.2:2))/.9):1;if(al<=0)return;
  if(u.mon&&u.wood&&!u.dead&&isNight())al*=.4;
  g.globalAlpha=al;
  if(!u.mon||d.fly){g.fillStyle='rgba(0,0,0,'+(d.fly?.16:.22)+')';g.beginPath();g.ellipse(u.x+2,u.y+2,D*.2,D*.1,0,0,6.28);g.fill();}
  if(u.mon&&u.frzT>0){g.fillStyle='rgba(200,240,255,.45)';g.beginPath();g.ellipse(u.x,u.y-D*.15,D*.26,D*.36,0,0,6.28);g.fill();}
  if(u.sel){g.strokeStyle='#7ef08a';g.lineWidth=1.6;g.beginPath();g.ellipse(u.x,u.y+1,D*.19,D*.095,0,0,6.28);g.stroke();}
  /* save/restore yerine doğrudan dönüşüm: çok sayıda birlikte çok daha hızlı */
  if(d.proc){drawWorm(g,u,D,al);if(u.under)return;}
  else{g.setTransform(mir?-M.a:M.a,0,0,M.d,M.e+M.a*u.x,M.f+M.d*u.y);
  g.drawImage(sh,fr*F,(dir*4+row)*F,F,F,-D/2,-D*AN,D,D);
  if(u.hit>0){g.globalCompositeOperation='lighter';g.globalAlpha=al*u.hit*4;g.drawImage(sh,fr*F,(dir*4+row)*F,F,F,-D/2,-D*AN,D,D);g.globalCompositeOperation='source-over';}
  g.setTransform(M);g.globalAlpha=1;}
  if(u.hero&&!u.dead)drawHeroTag(g,u,D);
  if(!u.mon&&!u.dead){
    if(u.wood){const x=u.x+D*.2,y=u.y+2;g.fillStyle='#9be36a';g.strokeStyle='#1d3a12';g.lineWidth=1;g.beginPath();g.moveTo(x-4,y+3);g.quadraticCurveTo(x-4,y-4,x+4,y-4);g.quadraticCurveTo(x+4,y+3,x-4,y+3);g.fill();g.stroke();}
    if(u.rank){const x=u.x-Math.max(20,D*.34)/2-6,y=u.y-D*.5+3;g.lineCap='round';
      for(const[c,lw]of[['#2a1c06',3.2],['#ffd34d',1.6]]){g.strokeStyle=c;g.lineWidth=lw;g.beginPath();for(let i=0;i<u.rank;i++){const yy=y-i*3.4;g.moveTo(x-3.5,yy-2.5);g.lineTo(x,yy);g.lineTo(x+3.5,yy-2.5);}g.stroke();}
      g.lineCap='butt';}
  }
  if(!u.dead&&u.hp<u.max){const w=Math.max(20,D*.34),y=u.y-D*.5;g.fillStyle='#1a0d08cc';g.fillRect(u.x-w/2,y,w,3.5);
    g.fillStyle=u.mon?'#ff8a3a':u.hp/u.max>.5?'#7ef08a':u.hp/u.max>.25?'#ffb03a':'#ff4a3a';g.fillRect(u.x-w/2,y,w*u.hp/u.max,3.5);}
}
/* lav solucanı: sprite yerine parça parça çizilir; toprak altındayken sadece kabaran toprak görünür */
function drawWorm(g,u,D,al){
  const x=u.x,y=u.y,t=S.t;
  if(u.under&&!u.dead){g.fillStyle='rgba(60,38,22,.85)';g.beginPath();g.ellipse(x,y,14,6,0,0,6.28);g.fill();
    g.fillStyle='rgba(118,84,52,.95)';g.beginPath();g.ellipse(x-2,y-2.5,9,4,0,0,6.28);g.fill();
    g.globalCompositeOperation='lighter';g.globalAlpha=.45+.3*Math.sin(t*6+x);g.drawImage(GLOWC,x-11,y-6,22,12);g.globalCompositeOperation='source-over';g.globalAlpha=1;return;}
  const rise=u.dead?Math.max(0,1-u.dt/1.1):Math.min(1,u.up/.5);if(rise<=0)return;
  const fx=Math.cos(u.a)>=0?1:-1,lg=u.st==='atk'&&!u.dead?Math.sin(Math.min(1,u.at/atkDur(u))*Math.PI):0,Hh=D*.72*rise,N=8;
  g.fillStyle='#1b100b';g.beginPath();g.ellipse(x,y,D*.24,D*.1,0,0,6.28);g.fill();
  g.globalCompositeOperation='lighter';g.globalAlpha=.7*al;g.drawImage(GLOWC,x-D*.35,y-D*.14,D*.7,D*.28);g.globalCompositeOperation='source-over';g.globalAlpha=al;
  const P=[];for(let i=0;i<=N;i++){const s=i/N;P.push([x+fx*s*s*D*.3*(1+lg*.9)+Math.sin(t*3+s*5+x)*3*s,y-s*Hh*(1-lg*.3*s)+lg*s*s*D*.1,D*.15*(1-s*.4)]);}
  for(let i=0;i<=N;i++){const[px,py,r]=P[i];g.fillStyle=i%2?'#3b2419':'#4d2f20';circ(g,px,py,r);g.fillStyle='rgba(120,80,60,.5)';circ(g,px-r*.3,py-r*.35,r*.45);
    g.fillStyle='rgba(255,'+(110+i*8)+',30,.7)';g.fillRect(px-r*.75,py+r*.35,r*1.5,1.6);}
  const[hx,hy,hr]=P[N];
  g.fillStyle='#ff7a1a';g.beginPath();g.ellipse(hx+fx*hr*.55,hy,hr*.42,hr*.5*(.55+lg*.7),0,0,6.28);g.fill();
  g.fillStyle='#fff0b0';for(let k=-1;k<=1;k+=2){g.beginPath();g.moveTo(hx+fx*hr*.3,hy+k*hr*.22-2);g.lineTo(hx+fx*hr*.75,hy+k*hr*.12);g.lineTo(hx+fx*hr*.3,hy+k*hr*.22+2);g.fill();}
  g.fillStyle='#ffd34d';circ(g,hx-fx*hr*.1,hy-hr*.5,2);
  if(u.hit>0){g.globalAlpha=al*Math.min(1,u.hit*4);g.fillStyle='#fff';for(const[px,py,r]of P)circ(g,px,py,r*.7);}
  g.globalAlpha=1;
}
function drawUnits(g){
  /* seçili askerlerin gideceği yer */
  for(const u of S.units)if(u.sel&&!u.dead&&u.order==='move'){g.strokeStyle='rgba(126,240,138,.5)';g.setLineDash([4,5]);g.lineWidth=1.5;g.beginPath();g.moveTo(u.x,u.y);g.lineTo(u.px,u.py);g.stroke();g.setLineDash([]);
    g.fillStyle='rgba(126,240,138,.7)';circ(g,u.px,u.py,3);}
  drawWalls(g);
  /* canavarların altındaki lav parıltısı: hepsi tek seferde */
  g.globalCompositeOperation='lighter';
  for(const m of S.mons)if(m.k!=='cin'&&m.k!=='yarasa'&&!m.under&&MD[m.k].sz>50&&(!m.dead||m.dt<1)){const R=MD[m.k].sz*.55;g.globalAlpha=m.dead?1-m.dt:1;g.drawImage(GLOWC,m.x-R,m.y-R*.55,R*2,R*1.1);}
  g.globalCompositeOperation='source-over';g.globalAlpha=1;
  for(const u of S.units)if(u.hold&&!u.dead){const x=u.px+7,y=u.py+4;g.strokeStyle='#3a2a1a';g.lineWidth=1.2;g.beginPath();g.moveTo(x,y);g.lineTo(x,y-13);g.stroke();
    g.fillStyle=u.sel?'#7ef08a':'#e8c547';g.beginPath();g.moveTo(x,y-13);g.lineTo(x+7,y-10.5);g.lineTo(x,y-8);g.fill();}
  const fy=u=>u.y+(u.mon&&MD[u.k].fly&&!u.dead?2000:0);
  const L=S.units.concat(S.mons,S.vill.filter(v=>!v.hide)).sort((a,b)=>(a.dead?-1:0)-(b.dead?-1:0)||fy(a)-fy(b));
  drawBossGlow(g);
  const M=g.getTransform();
  for(const u of L)drawUnit(g,u,M);
  for(const b of S.bolts){
    if(b.ball){const p=1-Math.hypot(b.tx-b.x,b.ty-b.y)/b.d0,h=Math.sin(Math.max(0,p)*Math.PI)*b.d0*.22;g.fillStyle='rgba(0,0,0,.25)';g.beginPath();g.ellipse(b.x,b.y+10,4,2,0,0,6.28);g.fill();
      g.fillStyle='#1c1c20';circ(g,b.x,b.y-h,4.5);g.fillStyle='#6a6a72';circ(g,b.x-1.4,b.y-h-1.4,1.6);}
    else if(b.ice){g.globalCompositeOperation='lighter';g.globalAlpha=.9;g.drawImage(ICEG,b.x-12,b.y-12,24,24);g.globalAlpha=1;g.globalCompositeOperation='source-over';
      g.save();g.translate(b.x,b.y);g.rotate(b.a);g.fillStyle='#e6fbff';g.beginPath();g.moveTo(8,0);g.lineTo(-3,-3);g.lineTo(-8,0);g.lineTo(-3,3);g.fill();g.restore();}
    else if(b.holy){g.globalCompositeOperation='lighter';g.globalAlpha=.8;g.drawImage(GLOWC,b.x-10,b.y-10,20,20);g.globalAlpha=1;g.globalCompositeOperation='source-over';g.fillStyle='#fffbe0';circ(g,b.x,b.y,3);}
    else if(b.fire){g.globalCompositeOperation='lighter';g.drawImage(GLOWC,b.x-14,b.y-14,28,28);g.globalCompositeOperation='source-over';g.fillStyle='#ffd34d';circ(g,b.x,b.y,4);g.fillStyle='#fff6c8';circ(g,b.x,b.y,2);}
    else{g.save();g.translate(b.x,b.y);g.rotate(b.a);g.strokeStyle='#5a3d22';g.lineWidth=2;g.beginPath();g.moveTo(-9,0);g.lineTo(5,0);g.stroke();g.fillStyle='#d9d9d9';g.beginPath();g.moveTo(8,0);g.lineTo(4,-2.5);g.lineTo(4,2.5);g.fill();g.restore();}
  }
}
/* seçim kutusu ve sürükleyerek emir çizgisi */
function drawSelUI(g){
  if(S.box){const[a,b,c,d]=S.box;g.fillStyle='rgba(126,240,138,.12)';g.strokeStyle='#7ef08a';g.lineWidth=1.5;g.fillRect(Math.min(a,c),Math.min(b,d),Math.abs(c-a),Math.abs(d-b));g.strokeRect(Math.min(a,c),Math.min(b,d),Math.abs(c-a),Math.abs(d-b));}
  if(S.ordLine){const[a,b,c,d]=S.ordLine;const m=unitAt([c,d],S.mons,26);g.strokeStyle=m?'#ff6b6b':'#7ef08a';g.lineWidth=3;g.setLineDash([8,6]);g.beginPath();g.moveTo(a,b);g.lineTo(c,d);g.stroke();g.setLineDash([]);
    g.beginPath();g.arc(c,d,m?16:10,0,6.28);g.stroke();}
}
