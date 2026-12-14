/* Birlikler: askerlerimiz ve lav canavarları.
   Görseller KayKit Adventurers (CC0) modellerinden render edildi: 5 yön (batı aynalanır) × 4 animasyon (dur, yürü, saldır, öl) × 8 kare. */
const UD={
  sovalye:{ad:'Şövalye',cost:45,hp:180,dmg:18,rate:1,range:.5,sp:1.45,sz:62,r:11,snd:'kilic',desc:'Kılıç ve kalkan. Dayanıklıdır, canavarları köyden uzakta oyalar.'},
  okcu:{ad:'Okçu',cost:55,hp:90,dmg:15,rate:1.1,range:2.8,sp:1.55,sz:62,r:10,ranged:1,snd:'ok',desc:'Arbaletle uzaktan vurur. Şövalyelerin arkasında durursa çok etkili.'},
  barbar:{ad:'Barbar',cost:80,hp:260,dmg:38,rate:1.6,range:.6,sp:1.3,sz:68,r:13,splash:.75,snd:'balta',desc:'Dev baltasıyla önündeki bütün canavarlara birden vurur.'}
};
const UKEYS=['sovalye','okcu','barbar'],MAXU=16;
const MD={
  cin:{ad:'Lav Cini',hp:40,dmg:6,rate:.9,range:.45,sp:2.1,sz:54,r:10,gold:7,hit:1,snd:'kilic'},
  golem:{ad:'Lav Golemi',hp:320,dmg:28,rate:1.6,range:.65,sp:.8,sz:100,r:20,gold:20,hit:2,snd:'yumruk'},
  buyucu:{ad:'Ateş Büyücüsü',hp:85,dmg:15,rate:2.3,range:2.6,sp:1.15,sz:62,r:11,gold:14,hit:1,ranged:1,snd:'atestopu'}
};
/* saldırı animasyonlarının süresi (sn) ve vuruş anı */
const ADUR={sovalye:1,okcu:1.07,barbar:1.63,cin:1.6,golem:1.47,buyucu:.93};
for(const k in MD)ED[k]={r:MD[k].r,gold:MD[k].gold,hit:MD[k].hit};
/* sayfalar yüklenince bir kez tuvale kopyalanır: tarayıcı her çizimde resmi yeniden çözmesin */
const SHEET={};
for(const k of[...UKEYS,...Object.keys(MD)]){const im=IMG['b_'+k]=new Image();
  im.onload=()=>{const c=document.createElement('canvas');c.width=im.naturalWidth;c.height=im.naturalHeight;c.getContext('2d').drawImage(im,0,0);SHEET[k]=c;};
  im.src='assets/birlik/'+k+'.png';}
const foes=()=>S.mons.length?S.enemies.concat(S.mons):S.enemies;
const defOf=u=>u.mon?MD[u.k]:UD[u.k];
const atkDur=u=>Math.min(ADUR[u.k],defOf(u).rate*.95);
const isTower=o=>o&&o.cx!=null;
/* orman: askerlere siper (az hasar), okçulara yükseklik (uzun menzil), canavarları yavaşlatır.
   Ormandaki asker canavarlardan gizlenir: canavar onu ancak çok yaklaşınca fark eder, ilk vuruş pusu olur (2 kat) */
const inWood=(x,y)=>FOREST.has(Math.floor(x/T)+','+Math.floor(y/T));
const rangeOf=u=>{const d=defOf(u);return d.range*(!u.mon&&d.ranged&&u.wood?1.3:1);};
const reachOf=(u,t)=>rangeOf(u)*T+(isTower(t)?20:t.r)+u.r*.5;
/* rütbeler: canavar öldürdükçe asker terfi eder, her rütbe can ve hasara +%15 */
const RANKS=[[0,'Er'],[3,'Onbaşı'],[7,'Çavuş'],[12,'Yüzbaşı'],[20,'Komutan']];
function promote(u){
  if(u.hero){u.kills=(u.kills||0)+1;return;}
  u.kills=(u.kills||0)+1;let r=0;while(r<RANKS.length-1&&u.kills>=RANKS[r+1][0])r++;
  if(r<=(u.rank||0))return;
  const d=UD[u.k],m=1+.15*r,old=u.max;u.rank=r;u.max=d.hp*m;u.dmg=d.dmg*m;u.hp=Math.min(u.max,u.hp+(u.max-old)+u.max*.3);
  txt(u.x,u.y-44,RANKS[r][1]+'!','#ffd34d');snd('evrim',.35,1.3,u.x);
  for(let i=0;i<2;i++)part({t:'ring',x:u.x,y:u.y-10,r:18+i*12,life:.45+i*.15,c:'#ffd34d'});
  ui(true);
}

function makeMons(n){
  const L=[],add=(k,c,g)=>{for(let i=0;i<c;i++)L.push([k,g]);};
  add('cin',1+Math.floor(n*.65),1.6);
  if(n>=4)add('golem',Math.floor((n-1)/3),3.2);
  if(n>=6)add('buyucu',Math.floor((n-3)/2.5),2.1);
  for(let i=L.length-1;i>0;i--){const j=Math.random()*(i+1)|0;[L[i],L[j]]=[L[j],L[i]];}
  return L;
}
function newUnit(k,x,y,o){
  const d=UD[k]||MD[k];
  return Object.assign({k,x,y,hp:d.hp,max:d.hp,dmg:d.dmg,a:-Math.PI/2,st:'idle',at:0,f:Math.random()*8,cd:Math.random()*.5,tg:null,think:0,
    r:d.r,dead:false,dt:0,hit:0,px:x,py:y,order:null,sel:false},o);
}
/* canavar ormanın kenarından çıkar: sol (lav gölünden uzak), üst ya da alt kenar */
function spawnMon(k,n){
  const d=MD[k],m=Math.pow(1.08,n-1);let x,y;const r=Math.random();
  if(r<.4){x=-T*.6;y=T+Math.random()*(H-2*T);if(Math.abs(y-LY)<T*2.2)y=y<LY?LY-T*2.6:LY+T*2.6;}
  else{x=T*1.5+Math.random()*W*.55;y=r<.7?-T*.7:H+T*.7;}
  /* 3. dalgadan sonra bazıları haritanın ortasındaki ormanlardan çıkar (askerlerin yakınından değil) */
  if(n>=3&&Math.random()<.3){const F=[...FOREST].map(f=>f.split(',').map(Number)).filter(([fx,fy])=>fx<VC*.6&&!S.units.some(u=>!u.dead&&Math.hypot(u.x-fx*T,u.y-fy*T)<T*4.5));
    if(F.length){const f=F[Math.random()*F.length|0];x=f[0]*T+T/2;y=f[1]*T+T/2;
      for(let i=0;i<14;i++)part({t:'flame',x:x+(Math.random()-.5)*30,y:y-Math.random()*20,vx:(Math.random()-.5)*50,vy:-30-Math.random()*40,r:1.4+Math.random()*1.4,life:.6});}}
  const hy=S.houses.length?S.houses[Math.random()*S.houses.length|0].y:EY;
  S.mons.push(newUnit(k,x,y,{mon:1,n,hp:d.hp*m,max:d.hp*m,dmg:d.dmg*Math.pow(1.04,n-1),st:'walk',slow:1,slowT:0,frzT:0,gy:hy,d:-1e4}));
  if(k==='golem')snd('hirlama',.5,.55,Math.max(0,x));
}
function buyUnit(k){
  if(!S.started||S.over)return;
  const d=UD[k],alive=S.units.filter(u=>!u.dead&&!u.hero).length;
  if(alive>=MAXU){toast('En fazla '+MAXU+' asker olabilir');return;}
  if(S.gold<d.cost){toast('Yeterli altın yok');return;}
  S.gold-=d.cost;
  const hs=S.houses.filter(h=>h.burnt<1),h=hs.length?hs[Math.random()*hs.length|0]:{x:W-T*.5,y:EY};
  const u=newUnit(k,h.x-10,h.y+18);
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
  if(u.mon)u.aware=1;
  u.hp-=a;u.hit=.12;u.lastHit=S.t;
  /* saldırıya uğrayan asker (emirle yürümüyorsa) saldırgana döner */
  if(!u.mon&&!u.hold&&src&&src.mon&&!src.dead&&!u.order&&(!u.tg||u.tg.dead)){u.tg=src;u.forced=1;}
  if(u.hp>0)return;
  u.hp=0;u.dead=true;u.dt=0;u.st='dead';u.sel=false;
  if(u.mon){
    const d=MD[u.k];S.gold+=d.gold;txt(u.x,u.y-24,'+'+d.gold,'#ffd34d');
    if(src&&!src.mon&&!src.dead&&UD[src.k])promote(src);
    for(let i=0;i<12;i++)part({t:'flame',x:u.x+(Math.random()-.5)*d.r*2,y:u.y-6-Math.random()*d.r,vx:(Math.random()-.5)*40,vy:-30-Math.random()*30,r:1.2+Math.random()*1.4,life:.6});
    for(let i=0;i<4;i++)part({t:'steam',x:u.x+(Math.random()-.5)*16,y:u.y-10,vx:(Math.random()-.5)*16,vy:-35,c:'#d8dde0',r:6,life:.9});
    snd('tiss',.3,u.k==='golem'?.6:1.1,u.x);
  }else{txt(u.x,u.y-30,UD[u.k].ad+' düştü','#ff8a8a');snd('gurleme',.18,1.6,u.x);ui(true);}
}
function damage(tg,a,src){
  if(tg.wall){hurtWall(tg,a,src);return;}
  if(isTower(tg)){if(tg.hp<=0)return;tg.hp=Math.max(0,tg.hp-a*.55);
    part({t:'fire',x:tg.x+(Math.random()-.5)*20,y:tg.y,vx:0,vy:-25,r:3,life:.5});
    if(tg.hp<=0){toast(TD[tg.k].ad+' canavarlar tarafından yakıldı!');snd('alev',.5,1.2,tg.x);ui(true);}return;}
  hurtUnit(tg,a,src);
  const c=src&&src.mon?'#ff6a1f':'#f3f3f3';
  for(let i=0;i<3;i++)part({x:tg.x+(Math.random()-.5)*8,y:tg.y-14,vx:(Math.random()-.5)*110,vy:(Math.random()-.5)*90-20,c,r:.7+Math.random()*.7,life:.25});
}
/* vuruş anı: yakın dövüş hasar verir, uzaktan saldıranlar mermi atar */
function strike(u){
  const d=defOf(u),tg=u.atg;if(!tg||tg.dead||(isTower(tg)&&tg.hp<=0))return;
  let dm=u.dmg;
  if(!u.mon&&u.wood&&tg.mon&&!tg.aware){dm*=2;tg.aware=1;txt(tg.x,tg.y-36,'Pusu!','#b9f27a');}
  if(d.ranged){
    const fire=!!u.mon;
    S.bolts.push({fire,x:u.x+Math.cos(u.a)*12,y:u.y-14,tg,dmg:dm,sp:fire?330:620,src:u,a:u.a});
    snd(d.snd,fire?.32:.4,fire?1.2:1.1,u.x);return;
  }
  if(d.splash){for(const m of S.mons)if(!m.dead&&Math.hypot(m.x-tg.x,m.y-tg.y)<d.splash*T)damage(m,m===tg?dm:u.dmg,u);}
  else damage(tg,dm,u);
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
    const s=Math.min(d.sp*T*f*dt*(u.mon&&u.wood?.65:1),dist-reach*.85);
    if(s>0){u.x+=dx/dist*s;u.y+=dy/dist*s;}
    u.a=Math.atan2(dy,dx);u.st=f>0?'walk':'idle';u.f+=dt*f*7.5*Math.min(1.4,d.sp/1.4);return false;}
  if(!u.tg){u.st='idle';return true;}
  u.a=Math.atan2(dy,dx);
  if(u.cd<=0){u.st='atk';u.at=0;u.done=0;u.cd=d.rate;u.atg=u.tg;}else u.st='idle';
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
      if(u.tg&&(u.tg.dead||(!u.forced&&(u.hold?Math.hypot(u.tg.x-u.x,u.tg.y-u.y)>reachOf(u,u.tg)+4:Math.hypot(u.tg.x-u.px,u.tg.y-u.py)>leash))))u.tg=null;
      if(!u.tg){u.forced=0;let best=u.hold?1e9:d.ranged?rangeOf(u)*T+T*.4:T*2.4;
        for(const m of S.mons)if(!m.dead){const q=Math.hypot(m.x-u.x,m.y-u.y);if(u.hold?q<=reachOf(u,m)&&q<best:q<best&&Math.hypot(m.x-u.px,m.y-u.py)<leash){best=q;u.tg=m;}}}}
    if(u.hold&&u.tg&&!u.forced&&u.st!=='atk'&&Math.hypot(u.tg.x-u.x,u.tg.y-u.y)>reachOf(u,u.tg)+4)u.tg=null;
    if(u.tg||u.st==='atk')fight(u,dt,1);
    else if(Math.hypot(u.px-u.x,u.py-u.y)>5)fight(u,dt,1,u.px,u.py);
    else{u.st='idle';if(S.t-(u.lastHit||-9)>3)u.hp=Math.min(u.max,u.hp+dt*6);}
  }
}
function stepMons(dt){
  for(const m of S.mons){
    if(m.dead){m.dt+=dt;continue;}
    const d=MD[m.k];m.slowT-=dt;m.frzT-=dt;m.hit=Math.max(0,m.hit-dt);m.wood=inWood(m.x,m.y);
    const f=m.frzT>0?0:m.slowT>0?m.slow:1;
    m.think-=dt;
    if(m.think<=0){m.think=.25+Math.random()*.15;
      if(m.tg&&(m.tg.dead||(m.tg.wall&&m.tg.hp<=0)||(isTower(m.tg)&&(m.tg.hp<=0||!S.towers.includes(m.tg)))))m.tg=null;
      let best=d.ranged?d.range*T+T*.5:T*2.2,tg=null;
      for(const u of S.units)if(!u.dead){const q=Math.hypot(u.x-m.x,u.y-m.y);if(q<best&&(!u.wood||q<T*1.25||u.lastHit>S.t-2)){best=q;tg=u;}}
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
  const L=S.units.concat(S.mons).filter(u=>!u.dead);
  for(let i=0;i<L.length;i++)for(let j=i+1;j<L.length;j++){const a=L[i],b=L[j],dx=b.x-a.x,dy=b.y-a.y,q=Math.hypot(dx,dy),m=(a.r+b.r)*.85;
    if(q<m&&q>.01){const p=(m-q)/2/q;a.x-=dx*p;a.y-=dy*p;b.x+=dx*p;b.y+=dy*p;}}
  for(const b of S.bolts){
    const tg=b.tg;if(!tg.dead&&!((isTower(tg)||tg.wall)&&tg.hp<=0)){b.tx=tg.x;b.ty=tg.y-10;}else if(b.tx==null){b.done=true;continue;}
    const dx=b.tx-b.x,dy=b.ty-b.y,q=Math.hypot(dx,dy),mv=b.sp*dt;b.a=Math.atan2(dy,dx);
    if(b.fire&&Math.random()<dt*40)part({t:'flame',x:b.x,y:b.y,vx:0,vy:-10,r:1.2,life:.3});
    if(q<=mv+4){b.done=true;
      if(b.fire){for(const u of S.units)if(!u.dead&&Math.hypot(u.x-b.tx,u.y-b.ty-10)<T*.6)damage(u,b.dmg,b.src);if(isTower(tg)||tg.wall)damage(tg,b.dmg,b.src);
        for(let i=0;i<10;i++)part({t:'flame',x:b.tx+(Math.random()-.5)*10,y:b.ty+8,vx:(Math.random()-.5)*80,vy:(Math.random()-.5)*60-15,r:1.4+Math.random(),life:.45});}
      else if(!tg.dead)damage(tg,b.dmg,b.src);}
    else{b.x+=dx/q*mv;b.y+=dy/q*mv;}
  }
  S.bolts=S.bolts.filter(b=>!b.done);
  S.units=S.units.filter(u=>!u.dead||u.dt<3);
  S.mons=S.mons.filter(m=>!m.dead||m.dt<2.4);
}
/* ---------- seçim ve emirler ---------- */
const selU=()=>S.units.filter(u=>u.sel&&!u.dead);
function unitAt(w,list,rad){let b=null,bd=rad||22;for(const u of list){if(u.dead)continue;const q=Math.hypot(u.x-w[0],u.y-(u.hero?22:10)-w[1])-(u.hero?16:0);if(q<bd){bd=q;b=u;}}return b;}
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
function drawUnit(g,u,M){
  const sh=SHEET[u.k];if(!sh)return;const d=defOf(u),D=d.sz,F=d.F||96,AN=d.anc||.618;
  let k=Math.round((Math.PI/2-u.a)/(Math.PI/4));k=((k%8)+8)%8;const mir=k>4,dir=mir?8-k:k;
  const row=u.dead?3:u.st==='atk'?2:u.st==='walk'?1:0;
  const fr=row===3?Math.min(7,u.dt/.8*7|0):row===2?Math.min(7,u.at/atkDur(u)*8|0):row===1?(u.f|0)%8:((S.t*7.5+u.x*.1)|0)%8;
  const al=u.dead?Math.max(0,1-Math.max(0,u.dt-(u.mon?1.4:2))/.9):1;if(al<=0)return;
  g.globalAlpha=al;
  if(!u.mon){g.fillStyle='rgba(0,0,0,.22)';g.beginPath();g.ellipse(u.x+2,u.y+2,D*.2,D*.1,0,0,6.28);g.fill();}
  if(u.mon&&u.frzT>0){g.fillStyle='rgba(200,240,255,.45)';g.beginPath();g.ellipse(u.x,u.y-D*.15,D*.26,D*.36,0,0,6.28);g.fill();}
  if(u.sel){g.strokeStyle='#7ef08a';g.lineWidth=1.6;g.beginPath();g.ellipse(u.x,u.y+1,D*.19,D*.095,0,0,6.28);g.stroke();}
  /* save/restore yerine doğrudan dönüşüm: çok sayıda birlikte çok daha hızlı */
  g.setTransform(mir?-M.a:M.a,0,0,M.d,M.e+M.a*u.x,M.f+M.d*u.y);
  g.drawImage(sh,fr*F,(dir*4+row)*F,F,F,-D/2,-D*AN,D,D);
  if(u.hit>0){g.globalCompositeOperation='lighter';g.globalAlpha=al*u.hit*4;g.drawImage(sh,fr*F,(dir*4+row)*F,F,F,-D/2,-D*AN,D,D);g.globalCompositeOperation='source-over';}
  g.setTransform(M);g.globalAlpha=1;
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
function drawUnits(g){
  /* seçili askerlerin gideceği yer */
  for(const u of S.units)if(u.sel&&!u.dead&&u.order==='move'){g.strokeStyle='rgba(126,240,138,.5)';g.setLineDash([4,5]);g.lineWidth=1.5;g.beginPath();g.moveTo(u.x,u.y);g.lineTo(u.px,u.py);g.stroke();g.setLineDash([]);
    g.fillStyle='rgba(126,240,138,.7)';circ(g,u.px,u.py,3);}
  drawWalls(g);
  /* canavarların altındaki lav parıltısı: hepsi tek seferde */
  g.globalCompositeOperation='lighter';
  for(const m of S.mons)if(m.k!=='cin'&&(!m.dead||m.dt<1)){const R=MD[m.k].sz*.55;g.globalAlpha=m.dead?1-m.dt:1;g.drawImage(GLOWC,m.x-R,m.y-R*.55,R*2,R*1.1);}
  g.globalCompositeOperation='source-over';g.globalAlpha=1;
  for(const u of S.units)if(u.hold&&!u.dead){const x=u.px+7,y=u.py+4;g.strokeStyle='#3a2a1a';g.lineWidth=1.2;g.beginPath();g.moveTo(x,y);g.lineTo(x,y-13);g.stroke();
    g.fillStyle=u.sel?'#7ef08a':'#e8c547';g.beginPath();g.moveTo(x,y-13);g.lineTo(x+7,y-10.5);g.lineTo(x,y-8);g.fill();}
  const L=S.units.concat(S.mons).sort((a,b)=>(a.dead?-1:0)-(b.dead?-1:0)||a.y-b.y);
  const M=g.getTransform();
  for(const u of L)drawUnit(g,u,M);
  for(const b of S.bolts){
    if(b.fire){g.globalCompositeOperation='lighter';g.drawImage(GLOWC,b.x-14,b.y-14,28,28);g.globalCompositeOperation='source-over';g.fillStyle='#ffd34d';circ(g,b.x,b.y,4);g.fillStyle='#fff6c8';circ(g,b.x,b.y,2);}
    else{g.save();g.translate(b.x,b.y);g.rotate(b.a);g.strokeStyle='#5a3d22';g.lineWidth=2;g.beginPath();g.moveTo(-9,0);g.lineTo(5,0);g.stroke();g.fillStyle='#d9d9d9';g.beginPath();g.moveTo(8,0);g.lineTo(4,-2.5);g.lineTo(4,2.5);g.fill();g.restore();}
  }
}
/* seçim kutusu ve sürükleyerek emir çizgisi */
function drawSelUI(g){
  if(S.box){const[a,b,c,d]=S.box;g.fillStyle='rgba(126,240,138,.12)';g.strokeStyle='#7ef08a';g.lineWidth=1.5;g.fillRect(Math.min(a,c),Math.min(b,d),Math.abs(c-a),Math.abs(d-b));g.strokeRect(Math.min(a,c),Math.min(b,d),Math.abs(c-a),Math.abs(d-b));}
  if(S.ordLine){const[a,b,c,d]=S.ordLine;const m=unitAt([c,d],S.mons,26);g.strokeStyle=m?'#ff6b6b':'#7ef08a';g.lineWidth=3;g.setLineDash([8,6]);g.beginPath();g.moveTo(a,b);g.lineTo(c,d);g.stroke();g.setLineDash([]);
    g.beginPath();g.arc(c,d,m?16:10,0,6.28);g.stroke();}
}
