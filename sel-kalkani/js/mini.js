/* Küçük harita ve uyarılar.
   Köşede bütün dünya görünür: lav, canavarlar, askerler, taretler ve kameranın baktığı yer.
   Küçük haritaya dokunmak ya da sürüklemek kamerayı oraya götürür.
   Köy ya da askerler tehlikedeyse üstte dokunulabilir bir uyarı çıkar. */
const MN=$('mini'),MG=MN.getContext('2d'),ALB=$('alert');
let MBG=null,mnT=0,camGo=null,ALERT=null;const alCD={};
const miniW=()=>$('app').classList.contains('cmp')?128:188;
function miniBG(w,h){
  const c=document.createElement('canvas');c.width=Math.round(w*dpr);c.height=Math.round(h*dpr);
  const g=c.getContext('2d'),k=c.width/W;
  g.fillStyle='#4e9a3e';g.fillRect(0,0,c.width,c.height);
  g.fillStyle='#2c6427';g.beginPath();
  for(const f of FOREST){const[x,y]=f.split(',').map(Number),cx=(x+.5)*T*k,cy=(y+.5)*T*k;g.moveTo(cx+T*k*.72,cy);g.arc(cx,cy,T*k*.72,0,6.28);}g.fill();
  g.fillStyle='#6db35a';g.fillRect(VC*T*k,0,c.width,c.height);
  g.lineJoin=g.lineCap='round';g.strokeStyle='#8a6a48';g.lineWidth=T*.85*k;
  g.beginPath();PP.forEach((p,i)=>i?g.lineTo(p[0]*k,p[1]*k):g.moveTo(p[0]*k,p[1]*k));g.stroke();
  g.fillStyle='#c2361b';g.beginPath();g.ellipse(0,LY*k,T*1.1*k,T*1.5*k,0,0,6.28);g.fill();
  MBG={c,w,h,k,pp:PP,dpr};
}
function drawMini(){
  const w=miniW(),h=Math.round(w*H/W);
  if(!MBG||MBG.w!==w||MBG.pp!==PP||MBG.dpr!==dpr)miniBG(w,h);
  if(MN.width!==MBG.c.width||MN.height!==MBG.c.height){MN.width=MBG.c.width;MN.height=MBG.c.height;MN.style.width=w+'px';MN.style.height=h+'px';}
  const g=MG,k=MBG.k,R=Math.max(2,dpr*1.9);
  g.drawImage(MBG.c,0,0);
  for(const o of S.houses){g.fillStyle=o.burnt>=1?'#2a2320':o.fire>.05?'#ff7a2f':'#c94a3a';g.fillRect(o.x*k-R,o.y*k-R,R*2,R*2);}
  g.fillStyle='#d8f3ff';for(const t of S.towers)g.fillRect(t.x*k-R*1.1,t.y*k-R*1.1,R*2.2,R*2.2);
  g.fillStyle='#ff6a1f';for(const e of S.enemies){g.beginPath();g.arc(e.x*k,e.y*k,Math.max(R,ED[e.k].r*k*1.3),0,6.28);g.fill();}
  for(const m of S.mons)if(!m.dead){g.fillStyle='#3a0d05';g.beginPath();g.arc(m.x*k,m.y*k,R*1.45,0,6.28);g.fill();g.fillStyle=m.k==='golem'?'#ffb03a':'#ff3a1a';g.beginPath();g.arc(m.x*k,m.y*k,R,0,6.28);g.fill();}
  for(const w of S.walls)if(w.hp>0){g.fillStyle=['','#b08850','#c8c8c8','#f2e6c8'][w.lv];g.fillRect(w.x*k-R*.8,(w.y-T*.75)*k,R*1.6,T*1.5*k);}
  for(const u of S.units)if(u.hero&&!u.dead){g.fillStyle='#2a1c06';g.beginPath();g.arc(u.x*k,u.y*k,R*2.1,0,6.28);g.fill();g.fillStyle='#ffd34d';g.beginPath();g.arc(u.x*k,u.y*k,R*1.5,0,6.28);g.fill();}
  for(const u of S.units)if(!u.dead&&!u.hero){g.fillStyle='#0b2a10';g.beginPath();g.arc(u.x*k,u.y*k,R*1.45,0,6.28);g.fill();g.fillStyle=u.sel?'#ffffff':'#7ef08a';g.beginPath();g.arc(u.x*k,u.y*k,R,0,6.28);g.fill();}
  if(ALERT&&((performance.now()/250)|0)%2){g.strokeStyle='#ff4a3a';g.lineWidth=dpr*1.5;g.beginPath();g.arc(ALERT.x*k,ALERT.y*k,8*dpr,0,6.28);g.stroke();}
  /* kameranın gördüğü alan */
  const x0=-ox/sc,y0=(VT-oy)/sc,x1=(vw-ox)/sc,y1=(vh-oy)/sc;
  g.strokeStyle='#ffffffdd';g.lineWidth=dpr*1.2;g.strokeRect(Math.max(0,x0*k)+.5,Math.max(0,y0*k)+.5,Math.min(MN.width,x1*k)-Math.max(0,x0*k)-1,Math.min(MN.height,y1*k)-Math.max(0,y0*k)-1);
}
/* küçük haritadaki dokunuş: oyun dünyasında bir nokta */
function miniPos(e){
  const r=MN.getBoundingClientRect(),w=miniW(),h=Math.round(w*H/W);
  const lx=ROT?e.clientY-r.top:e.clientX-r.left,ly=ROT?r.right-e.clientX:e.clientY-r.top;
  return[Math.max(0,Math.min(W,lx/w*W)),Math.max(0,Math.min(H,ly/h*H))];
}
let mnDrag=false;
function miniGo(e){const[x,y]=miniPos(e);camAnim=null;camGo=null;CX=x;CY=y;cam();camBusy=performance.now();}
MN.addEventListener('pointerdown',e=>{e.preventDefault();e.stopPropagation();try{MN.setPointerCapture(e.pointerId);}catch(_){}mnDrag=true;
  /* tüm harita görünüyorsa önce yakınlaş */
  if(Z<1.4){const[x,y]=miniPos(e);camAnim=null;Z=Math.max(Z,startZ());CX=x;CY=y;cam();camBusy=performance.now();}else miniGo(e);});
MN.addEventListener('pointermove',e=>{if(mnDrag)miniGo(e);});
const mnEnd=()=>{mnDrag=false;};MN.addEventListener('pointerup',mnEnd);MN.addEventListener('pointercancel',mnEnd);
/* kamerayı yumuşakça bir noktaya kaydır (gerekirse yakınlaş) */
function goTo(x,y){camAnim=null;camGo={x,y,z:Math.max(Z,Math.min(ZMAX,startZ()*1.1))};}
/* tehlike taraması: köye yaklaşan canavar ya da lav, saldırı altındaki askerler */
function scanAlerts(now){
  if(ALERT&&now-ALERT.t>5000){ALERT=null;ALB.hidden=true;}
  let a=null;
  for(const m of S.mons)if(!m.dead&&m.x>W-T*5){a={k:'koy',x:m.x,y:m.y,m:'Canavarlar köye dayandı!'};break;}
  if(!a)for(const e of S.enemies)if(e.d>LEN-T*6){a={k:'lav',x:e.x,y:e.y,m:'Lav köye yaklaşıyor!'};break;}
  if(!a)for(const u of S.units)if(!u.dead&&u.hp<u.max*.35&&S.t-(u.lastHit||-9)<1){a={k:'asker',x:u.x,y:u.y,m:'Askerlerin zor durumda!'};break;}
  if(!a)return;
  /* zaten ekrandaysa uyarmaya gerek yok */
  const sx=a.x*sc+ox,sy=a.y*sc+oy;if(sx>40&&sx<vw-40&&sy>VT+30&&sy<vh-30)return;
  if(now-(alCD[a.k]||-1e9)<14000)return;
  alCD[a.k]=now;ALERT=Object.assign(a,{t:now});
  ALB.textContent='⚠ '+a.m;ALB.hidden=false;ALB.style.top=(VT+8)+'px';snd('tik',.55,.6);
}
ALB.onclick=()=>{if(ALERT)goTo(ALERT.x,ALERT.y);ALERT=null;ALB.hidden=true;};
function miniTick(dt){
  const now=performance.now();
  if(camGo){const k=1-Math.exp(-dt*7);Z+=(camGo.z-Z)*k;sc=sc0*Z;CX+=(camGo.x-CX)*k;CY+=(camGo.y-CY)*k;cam();camBusy=now;
    if(Math.hypot(camGo.x-CX,camGo.y-CY)<2&&Math.abs(camGo.z-Z)<.01)camGo=null;}
  const on=S.started&&!S.over&&$('ov').hidden;
  MN.hidden=!on;if(!on){ALB.hidden=true;return;}
  if(now-mnT<110&&!mnDrag&&!camGo)return;mnT=now;
  if(!S.paused)scanAlerts(now);
  drawMini();
}
