/* Hayvanlar */
/* hayvanlar: 3D modellerden render edilmiş 8 karelik yürüme/uçma görselleri */
const AN={kurt:{len:38,sp:30,run:95,img:'kurt'},ayi:{len:46,sp:20,run:70,img:'ayi'},kartal:{len:60,img:'kartal'},karga:{len:34,img:'karga'}};
/* yola uzaklık ızgarası: her 10 pikselde en yakın yol noktası */
const AG=10,AX0=-6*T,AY0=-5*T,AGW=Math.ceil((W+12*T)/AG),AGH=Math.ceil((H+10*T)/AG);let AD=null,AI=null;
function animalGrid(){
  AD=new Float32Array(AGW*AGH).fill(1e4);AI=new Int16Array(AGW*AGH);
  for(let i=0;i<NS;i+=2){const[x,y]=PP[i],gx=Math.round((x-AX0)/AG),gy=Math.round((y-AY0)/AG),r=13;
    for(let yy=gy-r;yy<=gy+r;yy++)for(let xx=gx-r;xx<=gx+r;xx++){if(xx<0||yy<0||xx>=AGW||yy>=AGH)continue;
      const d=Math.hypot(AX0+xx*AG-x,AY0+yy*AG-y),c=yy*AGW+xx;if(d<AD[c]){AD[c]=d;AI[c]=i;}}}
}
function pathNear(x,y){const gx=Math.round((x-AX0)/AG),gy=Math.round((y-AY0)/AG);if(gx<0||gy<0||gx>=AGW||gy>=AGH)return[1e4,0];const c=gy*AGW+gx;return[AD[c],AI[c]];}
function landOk(x,y){
  if(x<20||x>(VC-.3)*T||y<FIT0.T-T*1.5||y>FIT0.B+T*1.5)return false;
  if(Math.abs(x)<T*1.6&&Math.abs(y-LY)<T*2)return false;
  if(pathNear(x,y)[0]<48)return false;
  for(const t of S.towers)if(Math.hypot(t.x-x,t.y-y)<34)return false;
  return true;
}
function randLand(near,r){for(let k=0;k<40;k++){const x=near?near.x+(Math.random()-.5)*r*2:20+Math.random()*((VC-.5)*T),y=near?near.y+(Math.random()-.5)*r*2:FIT0.T+Math.random()*(FIT0.B-FIT0.T);if(landOk(x,y))return{x,y};}return null;}
function makeAnimals(){
  const L=[];const add=(k,o)=>L.push(Object.assign({k,a:Math.random()*6.28,f:Math.random()*8,state:'idle',wait:Math.random()*3,tx:0,ty:0,spd:0,flee:0},o));
  for(let pk=0;pk<2;pk++){const den=randLand();if(den)for(let i=0;i<3;i++){const q=randLand(den,50)||den;add('kurt',{x:q.x,y:q.y,pack:i?L[L.length-i]:null,leader:!i});}}
  for(let i=0;i<4;i++){const q=randLand();if(q)add('ayi',{x:q.x,y:q.y,wait:2+Math.random()*4});}
  add('kartal',{x:W*.5,y:H*.4,cx:W*(.3+Math.random()*.4),cy:H*(.3+Math.random()*.4),rad:140+Math.random()*80,dir:1,alt:1,ang:Math.random()*6.28});
  add('kartal',{x:W*.5,y:H*.6,cx:W*(.3+Math.random()*.4),cy:H*(.3+Math.random()*.4),rad:110+Math.random()*60,dir:-1,alt:.8,ang:Math.random()*6.28});
  S.animals=L;S.crowT=4+Math.random()*6;
}
/* lav yakındaysa: yola dik yönde kaç */
function lavaThreat(x,y){const[d,i]=pathNear(x,y);if(d>130)return null;
  for(let j=Math.max(0,i-30);j<=Math.min(NS-1,i+30);j++)if(WW[j]>2){const p=PP[i],s=(x-p[0])*p[2]+(y-p[1])*p[3]>=0?1:-1;return{nx:p[2]*s,ny:p[3]*s,d};}
  return null;}
function stepAnimals(dt){
  for(const a of S.animals){
    const d=AN[a.k];
    if(a.k==='kartal'){a.ang+=dt*a.dir*(48/a.rad);a.cx+=Math.sin(S.t*.05+a.rad)*dt*6;a.cy+=Math.cos(S.t*.04+a.rad)*dt*5;
      const nx=a.cx+Math.cos(a.ang)*a.rad,ny=a.cy+Math.sin(a.ang)*a.rad*.75;a.a=Math.atan2(ny-a.y,nx-a.x);a.x=nx;a.y=ny;
      a.f+=dt*(Math.sin(S.t*.7+a.rad)>.55?9:0);if(Math.random()<dt*.012)snd('kartal',.22,1,a.x);continue;}
    if(a.k==='karga'){a.x+=Math.cos(a.a)*a.spd*dt;a.y+=Math.sin(a.a)*a.spd*dt+Math.sin(S.t*3+a.ph)*dt*8;a.f+=dt*14;
      if(a.x<FIT.L-200||a.x>FIT.R+200||a.y<FIT.T-200||a.y>FIT.B+200)a.dead=true;continue;}
    const th=lavaThreat(a.x,a.y);
    if(th&&th.d<110){if(!a.flee){a.flee=1;if(a.k==='ayi')snd('hirlama',.4,1,a.x);else if(Math.random()<.5)snd('uluma',.3,1.1,a.x);}
      a.state='walk';a.tx=a.x+th.nx*160+(Math.random()-.5)*60;a.ty=a.y+th.ny*160+(Math.random()-.5)*60;a.spd=d.run;}
    else if(a.flee&&a.state!=='walk')a.flee=0;
    if(a.state==='idle'){a.wait-=dt;a.f=0;
      if(a.wait<=0){let q=null;
        if(a.pack&&!a.pack.dead)q=randLand({x:a.pack.tx||a.pack.x,y:a.pack.ty||a.pack.y},45);
        else q=randLand(a,a.k==='ayi'?160:220);
        if(q){a.tx=q.x;a.ty=q.y;a.state='walk';a.spd=d.sp*(.85+Math.random()*.3);}else a.wait=1;}
      continue;}
    let dx=a.tx-a.x,dy=a.ty-a.y,dist=Math.hypot(dx,dy);
    if(dist<4){a.state='idle';a.flee=0;a.wait=a.k==='ayi'?3+Math.random()*7:1.5+Math.random()*5;if(a.leader&&Math.random()<.15)snd('uluma',.25,1,a.x);continue;}
    let vx=dx/dist,vy=dy/dist;
    for(const t of S.towers){const ex=a.x-t.x,ey=a.y-t.y,e=Math.hypot(ex,ey);if(e<36&&e>.1){vx+=ex/e*.9;vy+=ey/e*.9;}}
    const want=Math.atan2(vy,vx);let da=want-a.a;while(da>Math.PI)da-=6.2832;while(da<-Math.PI)da+=6.2832;a.a+=Math.max(-dt*5,Math.min(dt*5,da));
    const m=a.spd*dt;a.x+=Math.cos(a.a)*m;a.y+=Math.sin(a.a)*m;a.f+=dt*a.spd*(a.k==='ayi'?.22:.26);
    if(a.flee&&!landOk(a.x,a.y)&&pathNear(a.x,a.y)[0]>60){a.state='idle';a.wait=.5;a.flee=0;}
  }
  /* ara sıra bir karga sürüsü geçer */
  S.crowT-=dt;
  if(S.crowT<=0){S.crowT=18+Math.random()*25;const ang=Math.random()*6.28,cx=W/2+Math.cos(ang)*(W*.8),cy=H/2+Math.sin(ang)*(H*.8),dir=ang+Math.PI+(Math.random()-.5)*.6,n=3+(Math.random()*3|0);
    for(let i=0;i<n;i++)S.animals.push({k:'karga',x:cx+(Math.random()-.5)*70-Math.cos(dir)*i*26,y:cy+(Math.random()-.5)*70-Math.sin(dir)*i*26,a:dir,spd:95+Math.random()*20,f:Math.random()*8,ph:Math.random()*6});
    snd('karga',.3,1,cx);}
  S.animals=S.animals.filter(a=>!a.dead);
}
const SIL={};
function silh(n,im){if(!SIL[n]){const c=document.createElement('canvas');c.width=im.naturalWidth;c.height=im.naturalHeight;const x=c.getContext('2d');x.drawImage(im,0,0);x.globalCompositeOperation='source-in';x.fillStyle='#000';x.fillRect(0,0,c.width,c.height);SIL[n]=c;}return SIL[n];}
function drawAnimal(g,a,shadowOnly){
  const d=AN[a.k],im=IMG['h_'+d.img];if(!im||!im.complete||!im.naturalWidth)return;
  const fr=(a.f|0)%8,sz=d.len*(128/(a.k==='kurt'||a.k==='ayi'?118:a.k==='kartal'?124:110)),fly=a.k==='kartal'||a.k==='karga';
  if(fly){const off=a.k==='kartal'?34*a.alt:18;
    if(shadowOnly){const si=silh(d.img,im);g.save();g.translate(a.x+off,a.y+off*1.3);g.rotate(a.a+Math.PI/2);g.globalAlpha=.22;g.drawImage(si,fr*128,0,128,128,-sz*.45,-sz*.45,sz*.9,sz*.9);g.globalAlpha=1;g.restore();return;}
  }else{if(shadowOnly)return;g.fillStyle='rgba(0,0,0,.25)';g.beginPath();g.ellipse(a.x+3,a.y+4,sz*.26,sz*.26,0,0,6.28);g.fill();}
  g.save();g.translate(a.x,a.y);g.rotate(a.a+Math.PI/2);
  if(!fly&&a.state==='idle'){const b=1+Math.sin(S.t*2+a.x)*.015;g.scale(b,b);}
  g.drawImage(im,fr*128,0,128,128,-sz/2,-sz/2,sz,sz);g.restore();
}
function burnTowers(dt){
  for(const t of S.towers){
    if(t.hp<=0){if(Math.random()<dt*5)part({t:'steam',x:t.x+(Math.random()-.5)*16,y:t.y-8,vx:(Math.random()-.5)*10,vy:-35,c:'#4a4440',r:5,life:1});continue;}
    let h=0;for(const[i,w]of t.near){const v=ER[i]*w*(WW[i]>3?1:.12);if(v>h)h=v;}
    if(h>.05){t.hp-=dt*7*h*Math.sqrt(h);if(Math.random()<dt*h*3)part({t:'fire',x:t.x+(Math.random()-.5)*30,y:t.y+10,vx:0,vy:-25,r:3,life:.5});}
    if(t.hp<50&&Math.random()<dt*2)part({t:'steam',x:t.x,y:t.y-6,vx:(Math.random()-.5)*10,vy:-30,c:'#6a625e',r:4,life:.8});
    if(t.hp<=0){t.hp=0;toast(TD[t.k].ad+' yandı! Onarman gerek.');snd('alev',.5,1.2,t.x);ui(true);}
  }
}
function repair(t){const c=repCost(t);if(!c)return true;if(S.gold<c)return false;S.gold-=c;t.hp=100;part({t:'ring',x:t.x,y:t.y,r:28,life:.4,c:'#7ef08a'});snd('kur',.5,.8,t.x);return true;}
function repairSel(){const t=S.sel;if(!t)return;if(!repCost(t)){toast('Taret zaten sağlam');return;}if(!repair(t))toast('Yeterli altın yok');ui(true);}
function repairAll(){const L=S.towers.filter(t=>t.hp<100).sort((a,b)=>a.hp-b.hp);let n=0;for(const t of L)if(repair(t))n++;toast(n===L.length?'Tüm taretler onarıldı':'Altın yetmedi, '+n+' taret onarıldı');ui(true);}
function flame(t,dt){
  const s=st(t),tg=pickTarget(t,s.range);
  t.on=!!tg;if(!tg)return;
  let da=Math.atan2(tg.y-t.y,tg.x-t.x)-t.a;
  while(da>Math.PI)da-=6.2832;while(da<-Math.PI)da+=6.2832;
  t.a+=Math.max(-dt*7,Math.min(dt*7,da));
  for(const e of foes()){
    if(e.dead)continue;
    const dx=e.x-t.x,dy=e.y-t.y,dist=Math.hypot(dx,dy);
    if(dist>s.range+ED[e.k].r)continue;
    let a=Math.atan2(dy,dx)-t.a;while(a>Math.PI)a-=6.2832;while(a<-Math.PI)a+=6.2832;
    if(Math.abs(a)>s.cone&&dist>26)continue;
    if(s.slow)chill(e,s.slow,.5);
    const cold=e.frzT>0||e.slowT>0;
    hurt(e,s.dmg*dt*(cold?s.cold:1));
    if(Math.random()<dt*(cold?14:7))part({t:'steam',x:e.x+(Math.random()-.5)*20,y:e.y-4,vx:(Math.random()-.5)*20,vy:-30-Math.random()*30,c:'#eef3f6',r:5+Math.random()*4,life:.8});
    if(cold&&s.cold>1&&Math.random()<dt*.8)txt(e.x,e.y-24,'Buhar!','#ffffff');
  }
  const nx=t.x+Math.cos(t.a)*26,ny=t.y+Math.sin(t.a)*26,nj=s.cone>.5?5:3;
  for(let i=0;i<nj;i++){const a=t.a+(Math.random()-.5)*s.cone*.85,v=s.range*(2.4+Math.random()*1.2);
    part({t:'jet',ice:s.ice,x:nx,y:ny,vx:Math.cos(a)*v,vy:Math.sin(a)*v,r:3+Math.random()*2+(nj>3?1.5:0),life:.28+Math.random()*.12});}
}
