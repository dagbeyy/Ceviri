/* Hava ve gündüz-gece.
   Bir gün 150 sn sürer. Gece karanlık çöker, ormandaki canavarlar ancak çok yakından görülür; evlerin, lavın ve ateşin ışığı parlar.
   Bazı dalgalarda yağmur yağar: magma yavaşlar, yangınlar çabuk söner, su taretleri güçlenir. */
const DAY=150;
/* karanlık: 0 gündüz, 1 gece yarısı */
function dark(){const t=(S.tod||0)%1;
  if(t<.55)return 0;if(t<.68)return (t-.55)/.13;if(t<.9)return 1;return 1-(t-.9)/.1;}
const isNight=()=>dark()>.6;
function stepWeather(dt){
  const was=isNight();S.tod=(S.tod||.08)+dt/DAY;const now=isNight();
  if(now&&!was){toast('Gece çöktü: ormandaki canavarlar ancak çok yakından görülür');snd('uluma',.3,.8,0);}
  if(!now&&was)toast('Gün doğdu');
  if(S.rain>0){S.rain-=dt;
    if(Math.random()<dt*.06){S.flash=Math.max(S.flash||0,.1);snd('gurleme',.35,.6+Math.random()*.3,Math.random()*W);}
    if(S.rain<=0)toast('Yağmur dindi');}
  /* yağmurda yangınlar söner */
  if(S.rain>0)for(const h of S.houses)if(h.fire>0)h.fire=Math.max(0,h.fire-dt*.05);
}
/* dalga başında yağmur ihtimali */
function rainRoll(){if(S.wave>=3&&!(S.rain>0)&&Math.random()<.28){S.rain=40;toast('Yağmur başladı: magma yavaşlar, yangınlar söner, su taretleri güçlenir');snd('su',.4,.7,W/2);}}
const rainK=()=>S.rain>0?.82:1;
/* gece: canavar ormandaysa ve uzaksa görünmez */
const hidN=(m,u)=>isNight()&&m.wood&&Math.hypot(m.x-u.x,m.y-u.y)>T*1.5;
/* ekran üstü: karanlık örtü, ışıklar, yağmur */
const LAMP=(()=>{const c=document.createElement('canvas');c.width=c.height=64;const g=c.getContext('2d'),r=g.createRadialGradient(32,32,0,32,32,32);
  r.addColorStop(0,'rgba(255,210,130,.9)');r.addColorStop(.4,'rgba(255,170,80,.35)');r.addColorStop(1,'rgba(255,140,40,0)');g.fillStyle=r;g.fillRect(0,0,64,64);return c;})();
let rainP=null;
function drawWeather(g,tm){
  const n=dark(),rn=S.rain>0?Math.min(1,S.rain/3,(40-S.rain)/3+.2):0;if(n<=0&&rn<=0)return;
  const L=-ox/sc-20,Tp=-oy/sc-20,Wd=vw/sc+40,Hd=vh/sc+40;
  const a=n*.58+rn*.18;
  g.fillStyle='rgba(8,16,44,'+a+')';g.fillRect(L,Tp,Wd,Hd);
  if(n>.05){g.globalCompositeOperation='lighter';
    /* ev pencereleri */
    for(const h of S.houses)if(h.burnt<.6){g.globalAlpha=n*(.55+.1*Math.sin(tm*2+h.y));g.drawImage(LAMP,h.x-34,h.y-30,68,60);}
    /* lav, yanan evler, canavarlar, kanal çukurları, volkan */
    g.globalAlpha=n*.9;
    for(const e of S.enemies)if(!e.dead){const R=ED[e.k].r*3.2+20;g.drawImage(GLOWC,e.x-R,e.y-R,R*2,R*2);}
    for(const m of S.mons)if(seen(m)&&!m.dead&&m.k!=='yarasa'){const R=MD[m.k].sz*.7;g.drawImage(GLOWC,m.x-R,m.y-R*1.1,R*2,R*2);}
    for(const h of S.houses)if(h.fire>.05){const R=50+h.fire*60;g.drawImage(GLOWC,h.x-R,h.y-R,R*2,R*2);}
    for(const c of S.chans)if(c.fill>0){const R=40;g.drawImage(GLOWC,c.x-R,c.y-R,R*2,R*2);}
    {const R=vU()*2.4;g.drawImage(GLOWC,vX()-R,LY-.6*vU()-R,R*2,R*2);}
    for(const t of S.towers){g.globalAlpha=n*.35;g.drawImage(LAMP,t.x-22,t.y-26,44,44);}
    const hh=S.units.find(u=>u.hero&&!u.dead);if(hh){g.globalAlpha=n*.4;g.drawImage(LAMP,hh.x-40,hh.y-50,80,80);}
    g.globalCompositeOperation='source-over';g.globalAlpha=1;}
  if(rn>0){/* yağmur çizgileri: görünen alana göre */
    if(!rainP){rainP=[];for(let i=0;i<260;i++)rainP.push([Math.random(),Math.random(),.6+Math.random()*.4]);}
    g.strokeStyle='rgba(190,210,235,'+(.35*rn)+')';g.lineWidth=1.2;g.beginPath();
    for(const p of rainP){const y=(p[1]+tm*1.3*p[2])%1,x=(p[0]+tm*.18)%1,X=L+x*Wd,Y=Tp+y*Hd;g.moveTo(X,Y);g.lineTo(X-5,Y+16*p[2]);}
    g.stroke();}
}
