/* Taret davranışları, evrim ve birleştirme */
/* yavaşlatma: dev lav seli (tsunami) daha az etkilenir */
function chill(e,v,dur){const boss=e.k==='tsunami';v=boss?Math.max(v,.7):v;e.slow=e.slowT>0?Math.min(e.slow,v):v;e.slowT=Math.max(e.slowT,dur);}
function shove(e,d){if(e.mon){e.x=Math.max(-T,e.x-d*.45);return;}const m=e.k==='tsunami'?.25:e.k==='dalga'?.5:e.k==='dev'?.65:1;e.d=Math.max(0,e.d-d*m);e.ci=CORN.findIndex(c=>c.d>e.d);if(e.ci<0)e.ci=CORN.length;}
/* tipi: menzildeki her şeyi sürekli yavaşlatır ve soğutur */
function aura(t,dt){
  const s=st(t);t.on=false;
  for(const e of foes()){if(e.dead||!inZone(t,e,s.range))continue;t.on=true;chill(e,s.slow,.35);hurt(e,s.dmg*dt);}
  const n=dt*(t.on?40:8);
  for(let i=0;i<n||Math.random()<n-i;i++){const a=Math.random()*6.28,r=Math.sqrt(Math.random())*s.range;
    part({x:t.x+Math.cos(a)*r,y:t.y+Math.sin(a)*r,vx:-Math.sin(a)*70,vy:Math.cos(a)*70,c:Math.random()<.5?'#ffffff':'#cfefff',r:1.5+Math.random()*1.5,life:.6});break;}
}
function step(dt){
  S.t+=dt;
  for(let i=S.spawns.length-1;i>=0;i--)if(S.spawns[i].t<=S.t){const s=S.spawns[i];if(MD[s.k])spawnMon(s.k,s.n);else spawn(s.k,s.n,0);S.spawns.splice(i,1);}
  for(const e of S.enemies){
    if(e.dead)continue;
    e.slowT-=dt;e.frzT-=dt;
    const f=e.frzT>0?0:e.slowT>0?e.slow:1;
    const d0=e.d;e.d+=ED[e.k].sp*T*f*dt*rainK()*lavaK();damHold(e,d0);chanDivert(e,d0);if(e.dead)continue;
    {const ps=e.ps,hl=EV[e.k][1],mv=ED[e.k].sp*T*f*dt*.7;
     for(let j=0;j<ps.length;j+=5){ps[j]+=mv*ps[j+3];if(ps[j]>hl){ps[j]-=2*hl;const v=Math.random()+Math.random()-1;ps[j+1]=v;ps[j+3]=.35+.85*(1-v*v)+Math.random()*.15;}}}
    const p=posAt(e.d);e.x=p[0];e.y=p[1];
    if(e.ci<CORN.length&&e.d>=CORN[e.ci].d){splashAt(CORN[e.ci],EV[e.k][0],Math.round(EV[e.k][0]/4));e.ci++;}
    if((e.k==='dalga'||e.k==='tsunami')&&f&&Math.random()<dt*4){const i=Math.min(NS-1,Math.round(e.d/WS)),q=PP[i],s=Math.random()<.5?1:-1,w=EV[e.k][0];
      drop(q[0]+q[2]*w*s,q[1]+q[3]*w*s,q[2]*s*30+(Math.random()-.5)*25,q[3]*s*30+(Math.random()-.5)*25,50+Math.random()*50);}
    if(e.d>=LEN&&gateAbsorb(ED[e.k].hit,e.y)){e.dead=true;continue;}
    if(e.d>=LEN){e.dead=true;S.lives-=ED[e.k].hit;S.shake=.35;txt(W-90,e.y-20,'-'+ED[e.k].hit,'#ff8a8a');ignite(ED[e.k].hit);snd('gurleme',.35+ED[e.k].hit*.06,1,W);}
  }
  /* köşelerde sürekli sıçrama, kenarlarda aşınma */
  for(const c of CORN){const w=WW[c.i];if(w>5&&Math.random()<dt*w*.15)splashAt(c,w*.5,1);}
  for(let i=0;i<NS;i++){
    const w=WW[i];
    if(w<3){if(WET[i]>0)WET[i]=Math.max(0,WET[i]-dt*.07);continue;}
    WET[i]=1;
    const o=ER[i];ER[i]=Math.min(1,o+dt*.0045*(w/18)*CF[i]);
    if((ER[i]*24|0)>(o*24|0))erode(i);
    if(ER[i]>.15&&Math.random()<dt*.5*ER[i]){const p=PP[i],s=Math.random()<.5?1:-1,off=30+ER[i]*12;part({t:'fire',x:p[0]+p[2]*off*s,y:p[1]+p[3]*off*s,vx:0,vy:-20,r:2.5+ER[i]*2.5,life:.5});}
  }
  for(const t of S.towers){
    const ef=eff(t);if(!ef){t.on=false;continue;}
    const b=TD[t.k].b;DSRC=t;
    t.cd-=dt;t.spin+=dt*(b==='pulse'?4:b==='aura'?2.5:t.k==='hortum'?6:0);
    if(b==='spray'){flame(t,dt*ef);continue;}
    if(b==='aura'){aura(t,dt*ef);continue;}
    if(t.cd>0)continue;
    const s=st(t),tg=pickTarget(t,s.range);
    if(!tg)continue;
    t.a=Math.atan2(tg.y-t.y,tg.x-t.x);t.cd=s.rate/ef;t.fl=.12;
    if(b==='pulse'){
      t.spin+=3;snd('ruzgar',TD[t.k].ev?.5:.35,TD[t.k].ev?.8:1,t.x);
      for(const e of foes()){if(e.dead||Math.hypot(e.x-t.x,e.y-t.y)>s.range+ED[e.k].r*.5)continue;
        const cold=e.frzT>0||e.slowT>0;shove(e,s.push);hurt(e,s.dmg*(cold?s.cold:1));}
      const wet=s.cold>1;
      part({t:'ring',x:t.x,y:t.y,r:s.range,life:.45,c:wet?'#8fd0ff':'#e9fff4'});
      if(TD[t.k].ev)part({t:'ring',x:t.x,y:t.y,r:s.range*.6,life:.35,c:wet?'#4aa3e6':'#bff5dc'});
      if(wet)for(let i=0;i<18;i++){const a=Math.random()*6.28,v=120+Math.random()*160;part({t:'jet',x:t.x,y:t.y,vx:Math.cos(a)*v,vy:Math.sin(a)*v,r:3,life:.35});}
    }else if(b==='lob'){
      const col=t.k==='balon'?'#3c9cf0':t.k==='cig'?'#ffffff':t.k==='hortum'?'#bff5dc':'#4aa3e6';
      for(let i=0;i<s.n;i++){const a=Math.random()*6.28,r=i?T*(.5+Math.random()*.5):0;
        S.shots.push({k:'bomba',col,big:TD[t.k].ev,sx:t.x,sy:t.y-10,tx:tg.x+Math.cos(a)*r,ty:tg.y+Math.sin(a)*r,x:t.x,y:t.y,t:-i*.12,dur:.75,
          dmg:s.dmg,sp:s.splash,slow:s.slow,frz:s.frz?s.frzT:0,push:s.push,cold:s.cold,from:t.k,tw:t});}
    }else{
      t.n=(t.n||0)+1;
      const two=t.k==='kutup',ox2=two?Math.cos(t.a+1.57)*(t.n%2?5:-5):0,oy2=two?Math.sin(t.a+1.57)*(t.n%2?5:-5):0;
      snd('buz',.16,two?1.25:1.1,t.x);
      S.shots.push({k:'buz',x:t.x+Math.cos(t.a)*24+ox2,y:t.y+Math.sin(t.a)*24+oy2,tg,dmg:s.dmg,slow:s.slow,frz:s.frz&&t.n%s.frz===0?s.frzT:0,sp:two?720:560,tw:t,area:s.area||0});
    }
  }
  DSRC=null;
  for(const s of S.shots){
    DSRC=s.tw||null;
    if(s.k==='bomba'){
      s.t+=dt;if(s.t<0)continue;const p=Math.min(1,s.t/s.dur);
      s.x=s.sx+(s.tx-s.sx)*p;s.y=s.sy+(s.ty-s.sy)*p-Math.sin(p*Math.PI)*T*1.3;
      if(Math.random()<.6)part({x:s.x,y:s.y,c:'#d9f6ff',r:3,life:.3,vy:-10});
      if(p>=1){
        s.done=true;
        for(const e of foes())if(!e.dead&&Math.hypot(e.x-s.tx,e.y-s.ty)<=s.sp){
          const cold=e.frzT>0||e.slowT>0;hurt(e,s.dmg*(cold?s.cold:1));
          if(s.slow&&e.k!=='tsunami')chill(e,s.slow,1.4);
          if(s.frz){e.frzT=Math.max(e.frzT,e.k==='tsunami'?.35:s.frz);}
          if(s.push)shove(e,s.push);
        }
        if(s.frz){txt(s.tx,s.ty-26,'Çığ!','#ffffff');snd('tas',.5,.8,s.tx);}
        snd(s.from==='balon'?'tiss':'bomba',s.from==='balon'?.6:.42,s.from==='balon'?.7:s.from==='havan'?1.15:1,s.tx);
        part({t:'ring',x:s.tx,y:s.ty,r:s.sp,life:.4,c:s.from==='balon'?'#8fd0ff':s.from==='hortum'?'#e9fff4':'#bfefff'});
        if(s.push)part({t:'ring',x:s.tx,y:s.ty,r:s.sp*.55,life:.5,c:'#bff5dc'});
        for(let i=0;i<14;i++){const a=Math.random()*6.28,v=50+Math.random()*120;part({x:s.tx,y:s.ty,vx:Math.cos(a)*v,vy:Math.sin(a)*v,c:i%2?'#e6fbff':s.from==='balon'?'#3c9cf0':'#7fd4ff',r:3+Math.random()*3,life:.6});}
        if(s.from==='balon')for(let i=0;i<6;i++)part({t:'steam',x:s.tx+(Math.random()-.5)*s.sp,y:s.ty+(Math.random()-.5)*s.sp*.6,vx:0,vy:-35,c:'#eef3f6',r:7,life:1});
      }
      continue;
    }
    const tg=s.tg;
    if(!tg.dead){s.tx=tg.x;s.ty=tg.y;}
    const dx=s.tx-s.x,dy=s.ty-s.y,d=Math.hypot(dx,dy),mv=s.sp*dt;
    if(d<=mv+4){
      s.done=true;if(tg.dead)continue;
      hurt(tg,s.dmg);
      const boss=tg.k==='tsunami';
      tg.slow=boss?Math.max(s.slow,.7):s.slow;tg.slowT=1.6;
      if(s.frz){tg.frzT=boss?.3:s.frz;txt(tg.x,tg.y-24,'Taşlaştı!','#c8f4ff');snd('tas',.4,1,tg.x);}
      for(let i=0;i<5;i++)part({x:tg.x,y:tg.y,vx:(Math.random()-.5)*80,vy:(Math.random()-.5)*80,c:'#e6fbff',r:2,life:.4});
      if(s.area){for(const e of foes())if(e!==tg&&!e.dead&&Math.hypot(e.x-tg.x,e.y-tg.y)<s.area){chill(e,s.slow,1.4);hurt(e,s.dmg*.4);}
        part({t:'ring',x:tg.x,y:tg.y,r:s.area,life:.35,c:'#e6fbff'});}
    }else{s.x+=dx/d*mv;s.y+=dy/d*mv;}
  }
  DSRC=null;
  S.shots=S.shots.filter(s=>!s.done);
  for(const q of S.drops){
    q.x+=q.vx*dt;q.y+=q.vy*dt;q.z+=q.vz*dt;q.vz-=650*dt;
    if(q.z<=0){
      q.done=true;
      const cx=Math.floor(q.x/T),cy=Math.floor(q.y/T);
      for(const t of S.towers)if(t.hp>0&&Math.hypot(t.x-q.x,t.y-q.y)<24)t.hp=Math.max(.01,t.hp-4);
      if(BLOCK.has(cx+','+cy)||cx<0)part({t:'ring',x:q.x,y:q.y,r:6,life:.3,c:'#ffb03a'});
      else{if(q.x<W&&q.y>0&&q.y<H){E.fillStyle='rgba(35,20,12,.14)';circ(E,q.x,q.y,q.r+1.5);}if(S.wets.length<200)S.wets.push({x:q.x,y:q.y,r:q.r+1,life:1.5});}
    }
  }
  S.drops=S.drops.filter(q=>!q.done);
  for(const w of S.wets)w.life-=dt;S.wets=S.wets.filter(w=>w.life>0);
  for(const p of S.parts){p.life-=dt;p.x+=p.vx*dt;p.y+=p.vy*dt;if(p.t==='dot'){p.vx*=.92;p.vy*=.92;}else if(p.t==='jet'){p.vx*=.95;p.vy*=.95;}else if(p.t==='fire'||p.t==='flame'){p.vy-=30*dt;}else if(p.t==='ember')p.vy+=150*dt;}
  S.parts=S.parts.filter(p=>p.life>0);
  S.enemies=S.enemies.filter(e=>!e.dead);
  S.shake=Math.max(0,S.shake-dt);
  for(const t of S.towers)t.fl=Math.max(0,(t.fl||0)-dt);
  stepUnits(dt);stepMons(dt);
  burnTowers(dt);burnHouses(dt);stepAnimals(dt);volcanoFx(dt);stepHero(dt);stepWalls(dt);stepSpells(dt);stepChans(dt);stepVill(dt);stepWeather(dt);stepBoss(dt);stepEvents(dt);if(isMod('gece'))S.tod=.75;
  if(S.lives<=0){S.lives=0;end(false);return;}
  if(S.active&&!S.spawns.length&&!S.enemies.length&&!S.mons.length){
    S.active=false;const b=(20+S.wave*3)*(isMod('fakir')?2:1);S.gold+=b;if(S.rain>0)S.rainWin=true;saveGame();if(S.wave<MAXW||S.endless)rollEventClear();
    if(S.wave>best&&!S.daily){best=S.wave;setBest(MAP,best);}
    if(S.wave>=MAXW&&!S.endless){end(true);return;}
    if(S.endless&&S.wave%5===0){S.lives=Math.min(S.maxL,S.lives+2);toast('Sonsuz mod: dalga '+S.wave+' geride! +'+b+' altın, köy +2 can');snd('zafer',.45);return;}
    toast('Dalga '+S.wave+' durduruldu! +'+b+' altın');snd('zafer',.45);
  }
}
const score=()=>Math.round((S.wave*100+(S.kills||0)*5+S.lives*10)*DIFF().sc);
function end(win){
  S.over=true;$('boss').hidden=true;snd(win?'zafer':'gurleme',.8,win?.9:.7);if(win)S.won=true;clearSave();setTimeout(contBtn,0);
  let ps;
  if(S.daily)ps=endDaily();
  else{if(S.wave>best){best=S.wave;setBest(MAP,best);}
    const sc=score(),old=getScore(MAP),rec=sc>old;if(rec)setScore(MAP,sc);
    ps=' Puan: '+sc+(rec?' (yeni rekor!)':' (rekor: '+old+')');}
  $('ovS').innerHTML=endStats(win);$('ovS').hidden=false;
  $('ovT').textContent=S.daily?(win?'Günlük meydan okuma tamam!':'Günlük meydan okuma bitti'):win?'Köy kurtarıldı!':S.endless?'Sonsuz mod bitti':'Köy lavlar altında kaldı';
  $('ovP').textContent=S.daily?(win?MAXW+' dalgayı bugünün kuralıyla geçtin.':'Dalga '+S.wave+'\'e kadar dayandın.')+ps:(win?MAXW+' dalga magmanın hepsini durdurdun. Köy taş gibi soğuk ve güvende. İstersen sonsuz moda devam et: canavarlar her dalgada daha da güçlenir.':S.endless?'Sonsuz modda dalga '+S.wave+'\'e kadar dayandın. En iyi sonucun: dalga '+best+'.':'Dalga '+S.wave+' köyü bastı. En iyi sonucun: dalga '+best+'. Buzla yavaşlat, suyla soğut, yeniden dene!')+ps;
  $('ovE').hidden=!win||!!S.daily;
  $('ovD').hidden=true;drawMaps();
  $('ovB').textContent='Tekrar oyna';
  $('ov').hidden=false;ui(true);
}

