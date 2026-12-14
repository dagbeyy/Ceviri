/* Köylüler ve ekonomi.
   Köylüler evlerden çıkıp ormanda odun keser, taş ocağında taş kırar ve eve taşır.
   Canavar ya da lav yaklaşınca panikleyip en güvenli eve kaçar, bir süre saklanır.
   Görseller: Quaternius "LowPoly Animated Characters" işçi kadın ve erkek (CC0). */
UD.koyluE={ad:'Köylü',hp:45,dmg:0,rate:1,range:.3,sp:.95,sz:54,r:8,vil:1};
UD.koyluK={ad:'Köylü',hp:45,dmg:0,rate:1,range:.3,sp:.95,sz:54,r:8,vil:1};
for(const k of['koyluE','koyluK']){const im=IMG['b_'+k]=new Image();
  im.onload=()=>{const c=document.createElement('canvas');c.width=im.naturalWidth;c.height=im.naturalHeight;c.getContext('2d').drawImage(im,0,0);SHEET[k]=c;};im.src='assets/birlik/'+k+'.webp';}
const VCAP=6,VREV=35;
/* kaynak bedelleri: {cost, wood, stone} */
const canPay=d=>S.gold>=(d.cost||0)&&S.wood>=(d.wood||0)&&S.stone>=(d.stone||0);
function pay(d){S.gold-=d.cost||0;S.wood-=d.wood||0;S.stone-=d.stone||0;}
const costTxt=d=>[d.cost?d.cost+' altın':'',d.wood?d.wood+' odun':'',d.stone?d.stone+' taş':''].filter(Boolean).join(' + ');
const lack=d=>S.gold<(d.cost||0)?'Yeterli altın yok':S.wood<(d.wood||0)?'Yeterli odun yok: köylüler ormandan getirir':'Yeterli taş yok: köylüler taş ocağından, kanallar soğuyan lavdan getirir';
/* taş ocakları: köye yakın iki boş kare */
function makeQuarries(){const L=[];
  for(const half of[0,1]){let best=null,bs=-1;
    for(let x=VC-6;x<=VC-3;x++)for(let y=half?ROWS/2+1:1;y<(half?ROWS-1:ROWS/2-1);y++){
      if(!canBuild(x,y)||FOREST.has(x+','+y)||L.some(q=>Math.abs(q.cx-x)+Math.abs(q.cy-y)<3))continue;
      const[q]=nearPath(x*T+T/2,y*T+T/2);if(q<T*1.4)continue;const s=q+hash(x,y,3)*30;if(s>bs){bs=s;best={cx:x,cy:y,x:x*T+T/2,y:y*T+T/2};}}
    if(best)L.push(best);}
  return L;}
const isQuarry=(x,y)=>S.quarries&&S.quarries.some(q=>q.cx===x&&q.cy===y);
function addVill(h){
  const hs=S.houses.filter(o=>o.burnt<.6);if(!hs.length)return;h=h||hs[Math.random()*hs.length|0];
  const k=Math.random()<.5?'koyluE':'koyluK',n=S.vill.filter(v=>!v.dead).length;
  const v=newUnit(k,h.x-10,h.y+16,{vil:1,home:h,job:n%2?'stone':'wood',ph:'go',hp:45,max:45,carry:0,wt:0,hide:0,scare:0});
  v.st='walk';S.vill.push(v);vTarget(v);return v;}
/* iş yeri: odun için köye en yakın güvenli orman karesi, taş için taş ocağı */
function vTarget(v){
  const danger=(x,y)=>S.mons.some(m=>seen(m)&&Math.hypot(m.x-x,m.y-y)<T*3.2);
  if(v.job==='stone'&&S.quarries.length){let b=null,bd=1e9;for(const q of S.quarries){const d=Math.hypot(q.x-v.home.x,q.y-v.home.y);if(d<bd&&!danger(q.x,q.y)){bd=d;b=q;}}
    if(b){v.tx=b.x+(Math.random()-.5)*26;v.ty=b.y+14+(Math.random()-.5)*10;v.wx=b.x;v.wy=b.y;return true;}}
  let b=null,bd=1e9;for(const f of FOREST){const[fx,fy]=f.split(',').map(Number),x=fx*T+T/2,y=fy*T+T/2;if(fx<VC*.45)continue;
    const d=Math.hypot(x-v.home.x,y-v.home.y)+hash(fx,fy,9)*T*2;if(d<bd&&!danger(x,y)){bd=d;b=[x,y];}}
  if(!b)return false;v.tx=b[0]+(Math.random()-.5)*20;v.ty=b[1]+18;v.wx=b[0];v.wy=b[1];return true;}
function vMove(v,tx,ty,sp,dt){const dx=tx-v.x,dy=ty-v.y,d=Math.hypot(dx,dy);if(d<3)return true;const s=Math.min(d,sp*T*dt);v.x+=dx/d*s;v.y+=dy/d*s;v.a=Math.atan2(dy,dx);v.f+=dt*sp*6;return false;}
function stepVill(dt){
  const live=S.houses.filter(h=>h.burnt<.6);
  for(const v of S.vill){
    if(v.dead){v.dt+=dt;continue;}
    v.hit=Math.max(0,v.hit-dt);
    if(v.home.burnt>=.6){if(!live.length){v.ph='leave';}else v.home=live[Math.random()*live.length|0];}
    if(v.ph==='hide'){v.wt-=dt;if(v.wt<=0){v.hide=0;v.ph=vTarget(v)?'go':'hide';v.wt=4;v.x=v.home.x-10;v.y=v.home.y+16;}continue;}
    if(v.ph==='leave'){v.st='run';if(vMove(v,W+T,v.y,2,dt))v.dead=true,v.dt=9;continue;}
    /* tehlike: yakında canavar, yolda yaklaşan magma ya da evinde yangın */
    v.scare-=dt;
    if(v.scare<=0&&v.ph!=='run'){v.scare=.3;
      const m=S.mons.find(m=>seen(m)&&Math.hypot(m.x-v.x,m.y-v.y)<T*2.4),e=S.enemies.find(e=>!e.dead&&Math.hypot(e.x-v.x,e.y-v.y)<T*1.8);
      if(m||e||v.home.fire>.15){const dx=(m||e||v.home).x,dy=(m||e||v.home).y;
        let b=null,bd=-1;for(const h of live){const q=Math.hypot(h.x-dx,h.y-dy)-Math.hypot(h.x-v.x,h.y-v.y)*.5;if(h.fire<.1&&q>bd){bd=q;b=h;}}
        if(b){v.ph='run';v.safe=b;v.carry=0;txt(v.x,v.y-30,'!','#ffd34d');if(Math.random()<.5)snd('tik',.3,2,v.x);}}}
    if(v.ph==='run'){v.st='run';if(vMove(v,v.safe.x-10,v.safe.y+14,2.1,dt)){v.ph='hide';v.hide=1;v.wt=6;v.home=v.safe;}continue;}
    if(v.ph==='go'){v.st='walk';if(vMove(v,v.tx,v.ty,UD[v.k].sp,dt)){v.ph='work';v.wt=4.5+Math.random()*1.5;v.a=Math.atan2(v.wy-v.y,v.wx-v.x);}continue;}
    if(v.ph==='work'){v.st='atk';v.wt-=dt;
      if(Math.random()<dt*2.5)part({x:v.x+Math.cos(v.a)*12,y:v.y-12,vx:(Math.random()-.5)*60,vy:-40-Math.random()*30,c:v.job==='wood'?'#c49a5a':'#a8a098',r:1.2+Math.random(),life:.45});
      if(v.wt<=0){v.carry=v.job==='wood'?5:4;v.ph='back';}continue;}
    if(v.ph==='back'){v.st='walk';if(vMove(v,v.home.x-10,v.home.y+16,UD[v.k].sp*.9,dt)){
      if(v.job==='wood')S.wood+=v.carry;else S.stone+=v.carry;
      txt(v.x,v.y-30,'+'+v.carry+(v.job==='wood'?' odun':' taş'),v.job==='wood'?'#e0b878':'#d8d0c4');v.carry=0;
      v.ph=vTarget(v)?'go':'idle';ui();}continue;}
    if(v.ph==='idle'){v.st='idle';v.wt-=dt;if(v.wt<=0){v.wt=3;if(vTarget(v))v.ph='go';}}
  }
  S.vill=S.vill.filter(v=>!v.dead||v.dt<2);
  /* yeni köylü: sağlam ev sayısına göre */
  const n=S.vill.filter(v=>!v.dead).length,cap=Math.min(VCAP,Math.ceil(live.length/3));
  if(n<cap){S.vT=(S.vT||VREV)-dt;if(S.vT<=0){S.vT=VREV;const v=addVill();if(v)txt(v.x,v.y-30,'Yeni köylü','#e8f6c8');}}
}
function drawQuarries(g){
  for(const q of S.quarries){g.fillStyle='rgba(60,50,44,.35)';g.beginPath();g.ellipse(q.x,q.y+6,T*.42,T*.24,0,0,6.28);g.fill();
    for(let i=0;i<5;i++){const a=i*1.26,r=i?T*.2:0;spr(g,ROCKS[(i+q.cx)%4],q.x+Math.cos(a)*r,q.y+Math.sin(a)*r*.6-(i?0:4),i?22:30);}
    g.strokeStyle='#5a3d22';g.lineWidth=2;g.beginPath();g.moveTo(q.x+14,q.y+10);g.lineTo(q.x+22,q.y-2);g.stroke();g.strokeStyle='#9aa0a8';g.beginPath();g.moveTo(q.x+17,q.y-4);g.quadraticCurveTo(q.x+22,q.y-6,q.x+28,q.y-1);g.stroke();}
}
