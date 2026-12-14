/* Köy setleri: evlerin önüne ve lavın köye girdiği yere altınla set çekilir.
   1 Ahşap çit, 2 Taş duvar, 3 Dikenli kale duvarı. Canavarlar seti kırmadan eve geçemez;
   girişteki set köye ulaşan lavı kendisi karşılar (köy can kaybetmez, set hasar alır).
   Görseller: Poly Haven bark_brown_02, defense_wall, castle_wall_varriation dokularıyla three.js'te render edildi (CC0). */
const WD=[null,{ad:'Ahşap Çit',cost:70,hp:260},{ad:'Taş Duvar',cost:110,hp:620},{ad:'Kale Duvarı',cost:170,hp:1150,thorn:7}];
const WLEN=1.5,LAVAHIT=45;
IMG.b_set=Object.assign(new Image(),{src:'assets/set.webp'});
/* set yerleri: her evin önü ve lav girişi */
function wallSlots(){
  const L=S.houses.map(h=>({y:h.y,gate:false}));
  if(!L.some(s=>Math.abs(s.y-EY)<T*.9))L.push({y:EY,gate:true});
  else for(const s of L)if(Math.abs(s.y-EY)<T*.9)s.gate=true;
  return L.map(s=>Object.assign(s,{x:VC*T-6}));
}
const wallAt=y=>S.walls.find(w=>w.hp>0&&Math.abs(w.y-y)<T*.8);
function wallMode(){if(!S.started||S.over)return;const on=!S.wallMode;clearSel();S.wallMode=on;if(on)toast('Set çekilecek evin önüne dokun');ui(true);}
function wallTap(w){
  /* set kurma kipi: en yakın boş yere kur */
  if(S.wallMode){
    if(w[0]<VC*T-T*2.2){toast('Set sadece köyün önüne çekilir');return true;}
    let best=null,bd=T*.9;for(const s of S.slots){const q=Math.abs(s.y-w[1]);if(q<bd&&!wallAt(s.y)){bd=q;best=s;}}
    if(!best){toast(wallAt(w[1])?'Burada zaten set var':'Buraya set çekilemez');return true;}
    if(S.gold<WD[1].cost){toast('Yeterli altın yok');return true;}
    S.gold-=WD[1].cost;const nw={wall:1,x:best.x,y:best.y,gate:best.gate,lv:1,hp:WD[1].hp,max:WD[1].hp,r:12,spent:WD[1].cost,hit:0};
    S.walls=S.walls.filter(o=>!(o.hp<=0&&Math.abs(o.y-best.y)<T*.8));S.walls.push(nw);S.selW=nw;S.wallMode=false;
    for(let i=0;i<8;i++)part({t:'steam',x:nw.x+(Math.random()-.5)*20,y:nw.y+(Math.random()-.5)*T*1.4,vx:(Math.random()-.5)*20,vy:-15,c:'rgba(150,130,100,.4)',r:6,life:.8});
    snd('kur',.55,.8,nw.x);ui(true);return true;}
  /* var olan sete dokununca seç */
  const s=S.walls.find(o=>o.hp>0&&Math.abs(o.x-w[0])<T*.55&&Math.abs(o.y-w[1])<T*WLEN/2+6);
  if(s){S.selW=s;S.sel=null;S.build=null;for(const u of S.units)u.sel=false;snd('tik',.35);ui(true);return true;}
  return false;
}
const wallRep=w=>Math.ceil((w.max-w.hp)/w.max*w.spent*.45);
function wallUp(){const w=S.selW;if(!w||w.lv>=3)return;const d=WD[w.lv+1];if(S.gold<d.cost){toast('Yeterli altın yok');return;}
  S.gold-=d.cost;w.spent+=d.cost;const r=w.hp/w.max;w.lv++;w.max=d.hp;w.hp=Math.max(w.hp,w.max*Math.max(r,.6));
  part({t:'ring',x:w.x,y:w.y,r:34,life:.45,c:'#ffd34d'});txt(w.x,w.y-T,d.ad+'!','#ffd34d');snd('kur',.6,.7,w.x);ui(true);}
function wallFix(){const w=S.selW;if(!w)return;const c=wallRep(w);if(!c)return;if(S.gold<c){toast('Yeterli altın yok');return;}S.gold-=c;w.hp=w.max;snd('kur',.4,1.3,w.x);ui(true);}
function wallSell(){const w=S.selW;if(!w)return;S.gold+=Math.floor(w.spent*.5*w.hp/w.max);S.walls=S.walls.filter(o=>o!==w);S.selW=null;ui(true);}
function hurtWall(w,a,src){
  if(w.hp<=0)return;w.hp=Math.max(0,w.hp-a);w.hit=.15;
  if(Math.random()<.5)part({t:'steam',x:w.x+(Math.random()-.5)*14,y:w.y+(Math.random()-.5)*T,vx:(Math.random()-.5)*30,vy:-20,c:'rgba(140,120,96,.45)',r:4,life:.6});
  if(WD[w.lv].thorn&&src&&src.mon&&!src.dead&&Math.hypot(src.x-w.x,src.y-w.y)<T*1.6){hurtUnit(src,WD[w.lv].thorn,null);}
  if(w.hp<=0){w.rubT=12;if(S.selW===w)S.selW=null;toast(WD[w.lv].ad+' yıkıldı!');snd('yumruk',.6,.6,w.x);S.shake=.2;
    for(let i=0;i<14;i++)part({x:w.x+(Math.random()-.5)*20,y:w.y+(Math.random()-.5)*T*1.4,vx:(Math.random()-.5)*120,vy:-60-Math.random()*60,c:'#7a6a58',r:2+Math.random()*2,life:.6});ui(true);}
}
/* canavarın önünü kesen set (evine giden yolda, köyün hemen önünde) */
function wallBlock(m){
  for(const w of S.walls)if(w.hp>0&&Math.abs(m.y-w.y)<T*WLEN/2+m.r*.6&&m.x<w.x+4&&m.x>w.x-T*1.7)return w;
  return null;
}
/* lav köye ulaşınca: girişte set varsa onu döver */
function gateAbsorb(hit,y){
  const w=S.walls.find(o=>o.hp>0&&o.gate)||S.walls.find(o=>o.hp>0&&Math.abs(o.y-y)<T*.9);
  if(!w)return false;
  hurtWall(w,hit*LAVAHIT,null);
  for(let i=0;i<8;i++)part({t:'flame',x:w.x-6+(Math.random()-.5)*10,y:w.y+(Math.random()-.5)*T,vx:-20-Math.random()*40,vy:-30-Math.random()*30,r:1.4+Math.random(),life:.5});
  txt(w.x-20,w.y-T*.9,'Set karşıladı','#ffd34d');snd('tiss',.4,.8,w.x);return true;
}
function stepWalls(dt){for(const w of S.walls){w.hit=Math.max(0,w.hit-dt);if(w.hp<=0)w.rubT-=dt;}S.walls=S.walls.filter(w=>w.hp>0||w.rubT>0);}
/* çizim: kare 128×256, set boyu 1.5 kare; zemin merkezi karede (0.5, 0.57) */
function drawWalls(g){
  const ok2=ok('b_set'),FW=128,FH=256,dw=1.524*T,dh=3.048*T;
  if(S.wallMode){for(const s of S.slots)if(!wallAt(s.y)){g.strokeStyle='rgba(255,211,77,.8)';g.setLineDash([6,5]);g.lineWidth=2;g.strokeRect(s.x-9,s.y-T*WLEN/2,18,T*WLEN);g.setLineDash([]);
    g.fillStyle='rgba(255,211,77,.18)';g.fillRect(s.x-9,s.y-T*WLEN/2,18,T*WLEN);}}
  for(const w of S.walls){
    const fr=w.hp<=0?3:w.lv-1;
    g.globalAlpha=w.hp<=0?Math.min(1,w.rubT/2):1;
    if(ok2)g.drawImage(IMG.b_set,fr*FW,0,FW,FH,w.x-dw/2,w.y-.5704*dh,dw,dh);
    else{g.fillStyle=['#7a5a3a','#6a6a6a','#c8b896','#5a5048'][fr];g.fillRect(w.x-6,w.y-T*.75,12,T*1.5);}
    if(w.hit>0&&ok2){g.globalCompositeOperation='lighter';g.globalAlpha=w.hit*3;g.drawImage(IMG.b_set,fr*FW,0,FW,FH,w.x-dw/2,w.y-.5704*dh,dw,dh);g.globalCompositeOperation='source-over';}
    g.globalAlpha=1;
    if(w.hp>0&&w.hp<w.max){const y=w.y+T*.82;g.fillStyle='#1a0d08cc';g.fillRect(w.x-18,y,36,4);g.fillStyle=w.hp/w.max>.5?'#7ef08a':w.hp/w.max>.25?'#ffb03a':'#ff4a3a';g.fillRect(w.x-18,y,36*w.hp/w.max,4);}
    if(w===S.selW){g.strokeStyle='#ffd34d';g.lineWidth=2;g.strokeRect(w.x-14,w.y-T*.8,28,T*1.6);}
  }
}
function wallPanel(){
  const w=S.selW,d=WD[w.lv],nx=WD[w.lv+1],rc=wallRep(w);
  return `<h3>${d.ad} · Seviye ${w.lv}${w.gate?' · Lav girişi':''}</h3>
  <p>${w.gate?'Köye ulaşan lavı karşılar: köy can kaybetmez, set hasar alır. ':''}Canavarlar bu evin önünden seti kırmadan geçemez.${d.thorn?' Dikenler vuran canavara '+d.thorn+' hasar yansıtır.':''}</p>
  <div class="rows"><span>Sağlam</span><b class="${w.hp<w.max*.5?'hp':''}">${Math.ceil(w.hp)}/${w.max}</b><span>Sonraki</span><b>${nx?nx.ad:'—'}</b></div>
  <div class="btns">${nx?`<button class="b ice" id="wup" ${S.gold<nx.cost?'disabled':''}>Geliştir · ${nx.cost}</button>`:''}${rc?`<button class="b go" id="wfix" ${S.gold<rc?'disabled':''}>Onar · ${rc}</button>`:''}<button class="b" id="wsell">Sat · ${Math.floor(w.spent*.5*w.hp/w.max)}</button></div>`;
}
function wallBind(){if($('wup'))$('wup').onclick=wallUp;if($('wfix'))$('wfix').onclick=wallFix;$('wsell').onclick=wallSell;}
