/* Oyun adımı ve köy evleri */
/* ---------- oyun adımı ---------- */
function startWave(){
  if(S.over||!S.started)return;
  if(S.wave>=MAXW&&!S.endless){toast('Tüm dalgalar yolda!');return;}
  if(S.active&&(S.enemies.length||S.mons.length)){S.gold+=15;toast('Erken çağırma +15 altın');}
  S.wave++;S.active=true;
  let t=S.t+.5;
  for(const[k,g]of makeWave(S.wave)){S.spawns.push({k,n:S.wave,t});t+=g;}
  let tm=S.t+3;for(const[k,g]of makeMons(S.wave)){S.spawns.push({k,n:S.wave,t:tm});tm+=g;}
  rainRoll();rollEventStart();S.autoT=null;kaleWave();
  if(S.wave%(isMod('titan')?3:5)===0)toast('Dalga '+S.wave+': Lav Titanı'+(S.wave%5===0?' ve dev lav seli':'')+' geliyor!');
  else if(S.endless)toast('Sonsuz mod: dalga '+S.wave);
  ui(true);
}
function inZone(t,e,R){
  const r=ED[e.k].r;
  if(Math.hypot(e.x-t.x,e.y-t.y)>R+r*.5)return false;
  return !t.aim||Math.hypot(e.x-t.aim[0],e.y-t.aim[1])<=AIMR+r;
}
function pickTarget(t,R){let tg=null;for(const e of S.enemies)if(!e.dead&&inZone(t,e,R)&&(!tg||e.d>tg.d))tg=e;
  /* magma yoksa menzildeki lav canavarına (köye en yakın olana) */
  if(!tg)for(const e of S.mons)if(seen(e)&&inZone(t,e,R)&&(!tg||e.x>tg.x))tg=e;return tg;}
/* taretin yakınındaki yol noktaları: oradaki yanık taretin sağlığını eritir */
function nearOf(x,y){const L=[];for(let i=0;i<NS;i+=2){const q=Math.hypot(PP[i][0]-x,PP[i][1]-y);if(q<95)L.push([i,Math.min(1,(95-q)/40)]);}return L;}
const eff=t=>t.hp<=0?0:t.hp<50?.5+t.hp/100:1;
const repCost=t=>Math.ceil((100-t.hp)/100*TD[t.k].cost*.5);
/* köy evleri: lav gelince alev alır, yanarak kömürleşir, ateş yan eve sıçrayabilir */
function ignite(hit){
  const L=S.houses.filter(h=>h.burnt<1&&h.fire<.9).sort((a,b)=>Math.abs(a.y-EY)-Math.abs(b.y-EY));if(!L.length)return;
  const h=L[0];if(h.fire<.05){snd('alev',.6,1,h.x);txt(h.x,h.y-40,'Ev yanıyor!','#ff9a5a');}
  h.fire=Math.min(1,h.fire+.3+hit*.15);
  for(let i=0;i<10;i++){const a=Math.random()*6.28,v=60+Math.random()*90;drop(W-12,EY+(Math.random()-.5)*30,Math.cos(a)*v*.3+(h.x-W)*.8,(h.y-EY)*.9+Math.sin(a)*v*.3,90+Math.random()*60);}
}
function burnHouses(dt){
  for(const h of S.houses){
    if(h.fire<=0)continue;
    h.burnt=Math.min(1,h.burnt+dt*.045*h.fire);
    h.fire=Math.max(0,h.fire-dt*(h.burnt>=1?.12:.018)*(S.bld.kuyu?4:1));
    h.lit+=dt;
    const f=h.fire;
    if(Math.random()<dt*f*55)part({t:'flame',x:h.x+(Math.random()-.5)*30,y:h.y-6+(Math.random()-.5)*40,vx:(Math.random()-.5)*10,vy:-25-Math.random()*25,r:1.4+f*1.8+Math.random()*1.4,life:.45+Math.random()*.35});
    if(Math.random()<dt*(f*7+(h.burnt>.3?.6:0)))part({t:'steam',x:h.x+(Math.random()-.5)*22,y:h.y-24,vx:10+Math.random()*12,vy:-24-Math.random()*16,c:Math.random()<.5?'rgba(45,40,36,.42)':'rgba(80,74,68,.34)',r:4+Math.random()*3,life:1.8});
    if(Math.random()<dt*f*4)part({x:h.x+(Math.random()-.5)*30,y:h.y-10,vx:(Math.random()-.5)*60,vy:-60-Math.random()*60,c:'#ffd34d',r:1.4,life:.8});
    if(f>.6&&!S.bld.kuyu)for(const o of S.houses)if(o!==h&&o.burnt<1&&o.fire<.3&&Math.abs(o.y-h.y)<T*1.9&&Math.random()<dt*.05)o.fire=Math.max(o.fire,.35);
  }
}
