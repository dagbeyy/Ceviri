/* Boss: Lav Titanı. Her 5. dalgada volkanın yanından çıkar. Görseli lav golemi sayfasının büyütülmüş hali.
   Canı %66'nın altına inince kükrer, yer sarsar ve yanına lav cinleri çağırır; %33'ün altında öfkelenir (hızlanır, sık vurur).
   Çok az donar ve yavaşlar. Yenilince bol altın, odun ve taş bırakır. */
MD.titan={ad:'Lav Titanı',hp:950,dmg:32,rate:2,range:.8,sp:.62,sz:170,r:30,gold:160,hit:6,sheet:'golem',snd:'yumruk',boss:1};
ED.titan={r:30,gold:160,hit:6};ADUR.titan=1.47;
const bossOf=()=>S.mons.find(m=>m.k==='titan'&&!m.dead);
function spawnTitan(n){
  const y=LY+(Math.random()<.5?-1:1)*T*2.8,m=addMon('titan',-T*.8,Math.max(T,Math.min(H-T,y)),n,{boss:1,ph:0,slamT:5,aware:1});
  S.shake=.5;toast('⚠ '+MD.titan.ad+' geliyor!');snd('gurleme',.9,.5,0);snd('hirlama',.7,.4,0);
  for(let i=0;i<24;i++)part({t:'flame',x:m.x+(Math.random()-.5)*60,y:m.y-Math.random()*50,vx:(Math.random()-.5)*80,vy:-40-Math.random()*60,r:2+Math.random()*2,life:.8});
}
/* titanın çevresindeki askerlere ve taretlere yer sarsıntısı */
function slam(m,R,dm){
  for(const u of S.units)if(!u.dead){const q=Math.hypot(u.x-m.x,u.y-m.y);if(q<R){damage(u,dm,m);const k=(R-q)/R*26;u.x+=(u.x-m.x)/(q||1)*k;u.y+=(u.y-m.y)/(q||1)*k;}}
  for(const t of S.towers)if(t.hp>0&&Math.hypot(t.x-m.x,t.y-m.y)<R)damage(t,dm*.6,m);
  for(let i=0;i<3;i++)part({t:'ring',x:m.x,y:m.y,r:R*(.4+i*.3),life:.45+i*.12,c:i%2?'#ff8a2a':'#ffd34d'});
  for(let i=0;i<18;i++){const a=Math.random()*6.28,v=60+Math.random()*120;part({x:m.x+Math.cos(a)*20,y:m.y+Math.sin(a)*10,vx:Math.cos(a)*v,vy:Math.sin(a)*v*.6-30,c:i%3?'#5b4232':'#ff8a2a',r:2+Math.random()*2,life:.7});}
  S.shake=Math.max(S.shake,.3);snd('yumruk',.8,.45,m.x);
}
function stepBoss(dt){
  const m=bossOf();
  if(!m){$('boss').hidden=true;return;}
  /* donmaya ve yavaşlamaya dirençli */
  if(m.frzT>.45)m.frzT=.45;if(m.slowT>0)m.slow=Math.max(m.slow,.65);
  const r=m.hp/m.max;
  if(m.ph<1&&r<.66){m.ph=1;slam(m,T*2.2,20*monMul(m.n)/1.5);toast(MD.titan.ad+' kükrüyor! Lav cinleri geliyor');snd('hirlama',.8,.5,m.x);
    for(let i=0;i<4;i++){const a=i/4*6.28,c=addMon('cin',m.x+Math.cos(a)*T*1.2,m.y+Math.sin(a)*T*.8,m.n,{aware:1});c.hit=.2;}}
  if(m.ph<2&&r<.33){m.ph=2;m.spm=1.6;m.rtm=1.5;slam(m,T*2.6,26*monMul(m.n)/1.5);toast(MD.titan.ad+' öfkelendi!');snd('gurleme',.8,.6,m.x);
    for(let i=0;i<3;i++){const a=i/3*6.28+.5,c=addMon('cin',m.x+Math.cos(a)*T*1.3,m.y+Math.sin(a)*T*.9,m.n,{aware:1});c.hit=.2;}}
  m.slamT-=dt*(m.ph>=2?1.5:1);
  if(m.slamT<=0&&m.frzT<=0){m.slamT=7;if(S.units.some(u=>!u.dead&&Math.hypot(u.x-m.x,u.y-m.y)<T*1.6))slam(m,T*1.6,14*monMul(m.n)/1.5);}
  /* öfkeliyken ardında yanan iz bırakır */
  if(m.ph>=2&&Math.random()<dt*14)part({t:'fire',x:m.x+(Math.random()-.5)*30,y:m.y+4,vx:0,vy:-20,r:3+Math.random()*2,life:.7});
  const b=$('boss');if(b.hidden){b.hidden=false;}
  const w=Math.max(0,r*100).toFixed(1)+'%';if(b.dataset.w!==w){b.dataset.w=w;$('bossF').style.width=w;}
  const ph=m.ph>=2?' · Öfkeli!':'';if(b.dataset.p!==ph){b.dataset.p=ph;$('bossN').textContent=MD.titan.ad+ph;b.classList.toggle('rage',m.ph>=2);}
}
function bossDown(m){
  const g=Math.round(40+m.n*8);S.gold+=g;S.wood+=25;S.stone+=25;S.bossKills=(S.bossKills||0)+1;
  toast(MD.titan.ad+' yenildi! +'+(MD.titan.gold+g)+' altın, +25 odun, +25 taş');snd('zafer',.7,.8);
  for(let i=0;i<4;i++)part({t:'ring',x:m.x,y:m.y-20,r:30+i*24,life:.6+i*.15,c:i%2?'#ffd34d':'#ff8a2a'});
  for(let i=0;i<30;i++){const a=Math.random()*6.28,v=60+Math.random()*160;part({x:m.x,y:m.y-30,vx:Math.cos(a)*v,vy:Math.sin(a)*v,c:i%3?'#ffd34d':'#ffffff',r:2+Math.random()*2.5,life:.9});}
  S.shake=.5;$('boss').hidden=true;
}
/* titanın çevresindeki öfke parıltısı: çizimden önce */
function drawBossGlow(g){
  const m=S.mons.find(m=>m.k==='titan'&&(!m.dead||m.dt<1.5));if(!m)return;
  const pu=.6+.4*Math.sin(S.t*(m.ph>=2?9:4)),R=MD.titan.sz*(m.ph>=2?.8:.65);
  g.globalCompositeOperation='lighter';g.globalAlpha=(m.dead?Math.max(0,1-m.dt):1)*(.55+.35*pu);g.drawImage(GLOWC,m.x-R,m.y-R*.75,R*2,R*1.2);
  g.globalCompositeOperation='source-over';g.globalAlpha=1;
}
