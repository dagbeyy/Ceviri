/* Akışkan su ve magma */
/* akışkan su */
function wid(i,tm){const w=WW[i],m=Math.min(1,w/12);return w+Math.sin(i*.55-tm*7)*1.6*m+Math.sin(i*.21+tm*3)*1.1*m;}
function ribbon(g,a,b,k,tm){
  g.beginPath();
  for(let i=a;i<=b;i++){const p=PP[i],w=wid(i,tm)*k;g.lineTo(p[0]+p[2]*w,p[1]+p[3]*w);}
  for(let i=b;i>=a;i--){const p=PP[i],w=wid(i,tm)*k;g.lineTo(p[0]-p[2]*w,p[1]-p[3]*w);}
  g.closePath();
}
function sub(a,b,arr,fn){let i=a;while(i<=b){if(!arr[i]){i++;continue;}let j=i;while(j<=b&&arr[j])j++;fn(Math.max(a,i-1),Math.min(b,j));i=j;}}
function field(){
  WW.fill(0);WF.fill(0);WC.fill(0);
  for(const e of S.enemies){
    const[wm,hl]=EV[e.k],w=wm*(.5+.5*Math.sqrt(Math.max(0,e.hp/e.max)));
    const i0=Math.max(0,Math.floor((e.d-hl)/WS)),i1=Math.min(NS-1,Math.ceil((e.d+hl)/WS));
    for(let i=i0;i<=i1;i++){
      const x=(i*WS-e.d)/hl;if(x<=-1||x>=1)continue;
      const v=w*(x>0?Math.pow(1-x*x,.35):Math.pow(1-x*x,.8));
      if(v>WW[i]){WW[i]=v;WF[i]=e.frzT>0?1:0;WC[i]=e.slowT>0?1:0;}
    }
  }
  WT.set(WW);
  for(let i=4;i<NS-4;i++){const m=Math.min(Math.max(WT[i-2],WT[i-4]),Math.max(WT[i+2],WT[i+4]));if(m>WW[i])WW[i]=m*.96;}
}
/* magma: küçük parçacıklar piksel ızgarasında birleşir */
let WB=null;/* önceki karede dolu bölge [x0,y0,x1,y1] */
function drawWater(g,tm){
  if(WB)for(let y=WB[1];y<=WB[3];y++){const a=y*GW+WB[0],b=y*GW+WB[2]+1;DN.fill(0,a,b);DT.fill(0,a,b);DH.fill(0,a,b);DK.fill(0,a,b);MU.fill(0,a,b);}
  let x0=GW,y0=GH,x1=-1,y1=-1;
  for(const e of S.enemies){
    const[wm,hl]=EV[e.k],r=Math.max(0,e.hp/e.max),hw=wm*(.55+.45*Math.sqrt(r)),ps=e.ps;
    const tk=e.frzT>0?.13:e.slowT>0?.62:1,n=Math.ceil(ps.length/5*(.35+.65*r));
    for(let j=0;j<n;j++){
      const o=j*5,u=ps[o],x=u/hl,sh=x>0?Math.pow(Math.max(0,1-x*x),.35):Math.pow(Math.max(0,1-x*x),.8);
      const d=e.d+u;if(d<0||d>LEN)continue;
      const fi=Math.min(NS-1.001,Math.max(0,d/WS)),i0=fi|0,fr=fi-i0,p=PP[i0],q=PP[i0+1];
      const v0=Math.max(-1,Math.min(1,ps[o+1]+Math.sin(tm*(1.5+ps[o+3]*2)+ps[o+2])*.1)),v=v0*hw*sh;
      const px=p[0]+(q[0]-p[0])*fr,py=p[1]+(q[1]-p[1])*fr,nx=p[2]+(q[2]-p[2])*fr,ny=p[3]+(q[3]-p[3])*fr;
      const gx=Math.round((px+nx*v)/G),gy=Math.round((py+ny*v)/G);
      const cr=ps[o+4],h=(1-.3*Math.abs(v0))*(.92+Math.sin(tm*3+ps[o+2])*.08);
      if(gx-3<x0)x0=gx-3;if(gx+3>x1)x1=gx+3;if(gy-3<y0)y0=gy-3;if(gy+3>y1)y1=gy+3;
      for(let k=0;k<KER.length;k+=3){
        const xx=gx+KER[k],yy=gy+KER[k+1];if(xx<0||yy<0||xx>=GW||yy>=GH)continue;
        const c=yy*GW+xx,w=KER[k+2];DN[c]+=w;DT[c]+=w*cr;DH[c]+=w*h;DK[c]+=w*tk;
      }
    }
  }
  x0=Math.max(0,x0);y0=Math.max(0,y0);x1=Math.min(GW-1,x1);y1=Math.min(GH-1,y1);
  const cur=x1>=x0&&y1>=y0?[x0,y0,x1,y1]:null;
  if(!cur&&!WB)return bars(g);
  if(cur)for(let y=y0;y<=y1;y++)for(let c=y*GW+x0,ce=y*GW+x1;c<=ce;c++){
    const D=DN[c];if(D<.4)continue;
    const al=D>.8?255:((D-.4)/.4*255)|0;
    const cr=DT[c]/D,heat=DH[c]/D*Math.min(1,.42+D*.16);
    let t;
    if(cr>.56)t=.04+(1-cr)*.42;
    else if(cr>.4)t=.8+(cr-.4)*.9;
    else t=.38+heat*.62;
    t*=DK[c]/D;
    MU[c]=(LUT[Math.max(0,Math.min(255,t*255|0))]|(al<<24))>>>0;
  }
  const u=cur&&WB?[Math.min(cur[0],WB[0]),Math.min(cur[1],WB[1]),Math.max(cur[2],WB[2]),Math.max(cur[3],WB[3])]:cur||WB;
  M.putImageData(MI,0,0,u[0],u[1],u[2]-u[0]+1,u[3]-u[1]+1);
  WB=cur;
  if(cur){
    GG.clearRect(0,0,GC.width,GC.height);GG.drawImage(MC,0,0,GC.width,GC.height);
    g.save();g.globalCompositeOperation='lighter';g.globalAlpha=.45;g.drawImage(GC,-12,-12,W+24,H+24);g.restore();
    const w=x1-x0+1,h=y1-y0+1;g.drawImage(MC,x0,y0,w,h,x0*G,y0*G,w*G,h*G);
  }
  bars(g);
}
function bars(g){
  for(const e of S.enemies){
    if(e.hp>=e.max||e.k==='damla'||e.k==='akinti')continue;
    const bw=EV[e.k][0]*1.6;
    g.fillStyle='#0b1d33cc';g.fillRect(e.x-bw/2,e.y-EV[e.k][0]-12,bw,4);
    g.fillStyle=e.hp/e.max>.4?'#7ef08a':'#ff8a5a';g.fillRect(e.x-bw/2,e.y-EV[e.k][0]-12,bw*Math.max(0,e.hp/e.max),4);
  }
}
function drawAim(g,t,strong){
  if(!t.aim)return;
  const[x,y]=t.aim;
  g.globalAlpha=strong?1:.45;
  g.strokeStyle='#ffd34d';g.lineWidth=2.5;g.setLineDash([8,6]);
  g.beginPath();g.arc(x,y,AIMR,0,6.28);g.stroke();
  g.setLineDash([3,7]);g.beginPath();g.moveTo(t.x,t.y);g.lineTo(x,y);g.stroke();g.setLineDash([]);
  g.beginPath();g.moveTo(x-10,y);g.lineTo(x+10,y);g.moveTo(x,y-10);g.lineTo(x,y+10);g.stroke();
  g.fillStyle='#ffd34d18';circ(g,x,y,AIMR);
  g.globalAlpha=1;
}
function draw(){
  const g=X,tm=performance.now()/1000;
  /* her karede önce temizle: hazır olmayan karo yerinde eski kare izi kalmasın */
  g.setTransform(1,0,0,1,0,0);g.fillStyle='#4d7a33';g.fillRect(0,0,g.canvas.width,g.canvas.height);
  g.setTransform(dpr*sc,0,0,dpr*sc,dpr*ox,dpr*oy);
  if(S.shake>0)g.translate((Math.random()-.5)*S.shake*24,(Math.random()-.5)*S.shake*24);
  field();
  drawMap(g,tm);
  for(const t of S.towers)if(TD[t.k].b==='aura'&&t.on&&eff(t)){g.fillStyle='rgba(220,245,255,.08)';circ(g,t.x,t.y,st(t).range);}
  if(S.sel){const r=st(S.sel).range;g.fillStyle='#ffffff1c';g.strokeStyle='#ffffffaa';g.lineWidth=2;g.beginPath();g.arc(S.sel.x,S.sel.y,r,0,6.28);g.fill();g.stroke();}
  for(const a of S.animals)if(a.k==='kurt'||a.k==='ayi')drawAnimal(g,a);
  for(const a of S.animals)drawAnimal(g,a,true);
  for(const w of S.wets){g.fillStyle='rgba(255,'+(90+w.life*80|0)+',30,'+Math.min(.9,w.life*.6)+')';g.fillRect(w.x-w.r*.8,w.y-w.r*.8,w.r*1.6,w.r*1.6);}
  drawWater(g,tm);
  for(const t of S.towers)drawAim(g,t,t===S.sel);
  if(S.aiming&&S.hw){
    const t=S.aiming,R=st(t).range;let dx=S.hw[0]-t.x,dy=S.hw[1]-t.y;const d=Math.hypot(dx,dy);if(d>R){dx*=R/d;dy*=R/d;}
    drawAim(g,{x:t.x,y:t.y,aim:[t.x+dx,t.y+dy]},true);
  }
  for(const t of S.towers){drawTower(g,t.x,t.y,t.k,t.lv,t.a,t.spin,t.fl);
    if(t.sp){const x=t.x+19,y=t.y-19;g.fillStyle='#1a0d08cc';circ(g,x,y,7.5);g.fillStyle=t.sp===1?'#9be7ff':'#ffb03a';g.beginPath();g.moveTo(x,y-5.5);g.lineTo(x+5,y);g.lineTo(x,y+5.5);g.lineTo(x-5,y);g.fill();}
    if(t.hp<100){
      if(t.hp<=0){g.fillStyle='rgba(25,12,6,.6)';circ(g,t.x,t.y,22);g.fillStyle='#ff4a3a';g.font='800 22px Nunito, sans-serif';g.textAlign='center';g.fillText('!',t.x,t.y+8);}
      else if(t.hp<50){g.strokeStyle='#1e1410';g.lineWidth=2;g.beginPath();g.moveTo(t.x-12,t.y-10);g.lineTo(t.x-3,t.y-1);g.lineTo(t.x-8,t.y+8);g.moveTo(t.x+10,t.y-12);g.lineTo(t.x+4,t.y-3);g.stroke();}
      g.fillStyle='#1a0d08cc';g.fillRect(t.x-19,t.y+31,38,5);g.fillStyle=t.hp>60?'#7ef08a':t.hp>30?'#ffb03a':'#ff4a3a';g.fillRect(t.x-19,t.y+31,38*t.hp/100,5);
    }const b=TD[t.k].b;if(b==='spray'&&t.on){g.fillStyle='#bfefff';circ(g,t.x+Math.cos(t.a)*27,t.y+Math.sin(t.a)*27,5+Math.random()*2);}}
  drawQuarries(g);drawBuildings(g,tm);drawChans(g);drawSpellsGround(g);drawEvents(g);
  drawUnits(g);
  if(S.merging){
    const m=S.merging,pu=.5+.5*Math.sin(tm*6);
    g.strokeStyle='#ffd34d';g.lineWidth=3;g.beginPath();g.arc(m.x,m.y,27,0,6.28);g.stroke();
    for(const o of S.towers){if(!canMerge(m,o))continue;const r=recipe(m.k,o.k);
      g.setLineDash([5,6]);g.lineWidth=2.5;g.beginPath();g.moveTo(m.x,m.y);g.lineTo(o.x,o.y);g.stroke();g.setLineDash([]);
      g.strokeStyle='rgba(255,211,77,'+(.5+pu*.5)+')';g.lineWidth=3;g.beginPath();g.arc(o.x,o.y,26+pu*4,0,6.28);g.stroke();g.strokeStyle='#ffd34d';
      const ly=o.y<130?o.y+50:o.y-44;
      g.save();g.translate(o.x,ly);g.fillStyle='#0b2f4ae6';g.beginPath();g.roundRect(-46,-20,92,40,10);g.fill();
      g.scale(.5,.5);drawTower(g,-58,-2,r,1,-.6,tm*2,0);g.restore();
      g.fillStyle='#fff';g.font='800 11px Nunito, sans-serif';g.textAlign='left';
      const w=TD[r].ad.split(' ');g.fillText(w[0],o.x-12,ly-3);if(w[1])g.fillText(w[1],o.x-12,ly+10);}
  }
  if(S.build){g.strokeStyle='rgba(255,255,255,.14)';g.lineWidth=1;for(let y=0;y<ROWS;y++)for(let x=0;x<VC;x++)if(canBuild(x,y))g.strokeRect(x*T+2,y*T+2,T-4,T-4);}
  if(S.build&&S.hover){
    const[hx,hy]=S.hover,ok=canBuild(hx,hy)&&S.gold>=TD[S.build].cost,cx=hx*T+T/2,cy=hy*T+T/2;
    if(hx>=0&&hy>=0&&hx<COLS&&hy<ROWS){
      g.fillStyle=ok?'#ffffff22':'#ff3b3b33';g.strokeStyle=ok?'#ffffffcc':'#ff6b6b';g.lineWidth=2;
      g.beginPath();g.arc(cx,cy,TD[S.build].range*T,0,6.28);g.fill();g.stroke();
      g.globalAlpha=.65;drawTower(g,cx,cy,S.build,1,0,0,0);g.globalAlpha=1;
    }
  }
  for(const s of S.shots){
    if(s.k==='buz'){g.fillStyle='#e6fbff';g.strokeStyle='#5fc7ef';g.lineWidth=2;g.beginPath();g.moveTo(s.x+6,s.y);g.lineTo(s.x,s.y-6);g.lineTo(s.x-6,s.y);g.lineTo(s.x,s.y+6);g.closePath();g.fill();g.stroke();}
    else{const r=s.big?11:9;g.fillStyle='#00000025';circ(g,s.x,s.y+(s.ty-s.y)*.1+10,r*.7);g.fillStyle=s.col||'#4aa3e6';circ(g,s.x,s.y,r);g.fillStyle='#e6fbff';circ(g,s.x-2,s.y-2,r*.5);}
  }
  for(const q of S.drops){
    g.fillStyle='#00000030';g.beginPath();g.ellipse(q.x,q.y,q.r*1.2,q.r*.5,0,0,6.28);g.fill();
    g.fillStyle='#ff6a1f';g.fillRect(q.x-q.r,q.y-q.z-q.r,q.r*2,q.r*2);g.fillStyle='#ffe066';g.fillRect(q.x-q.r*.5,q.y-q.z-q.r*.5,q.r,q.r);
  }
  for(const p of S.parts){
    const a=Math.max(0,p.life/p.max);g.globalAlpha=a;
    if(p.t==='ring'){g.strokeStyle=p.c;g.lineWidth=3;g.beginPath();g.arc(p.x,p.y,Math.max(1,p.r*(1-a*.6)),0,6.28);g.stroke();}
    else if(p.t==='text'){g.fillStyle=p.c;g.font='800 18px Nunito, sans-serif';g.textAlign='center';g.strokeStyle='#0b2f4a';g.lineWidth=4;g.strokeText(p.s,p.x,p.y);g.fillText(p.s,p.x,p.y);}
    else if(p.t==='jet'){const k=1-a;g.globalAlpha=k>.7?(1-k)*2.5:.9;g.fillStyle=p.ice?(k<.4?'#ffffff':'#d8f3ff'):k<.3?'#ffffff':k<.7?'#8fd0ff':'#e6eef2';circ(g,p.x,p.y,p.r*(1+k*1.8));}
    else if(p.t==='fire'){const k=1-a;g.globalCompositeOperation=k>.75?'source-over':'lighter';g.globalAlpha=k>.75?(1-k)*2:Math.min(1,a*1.6);g.fillStyle=k<.25?'#fff2a0':k<.5?'#ffad2a':k<.75?'#ff5a1f':'#5d4f4a';circ(g,p.x,p.y,p.r*(1+k*2.6));g.globalCompositeOperation='source-over';}
    else if(p.t==='flame'){const k=1-a,R=p.r*(2.2+k*2.2);g.globalCompositeOperation='lighter';g.globalAlpha=Math.min(1,a*1.4)*.8;g.drawImage(FLM[Math.min(3,k*4|0)],p.x-R,p.y-R,R*2,R*2);g.globalCompositeOperation='source-over';}
    else if(p.t==='smoke'){const k=1-a,R=p.r*(1+k*2.4);g.globalAlpha=Math.min(1,k*5)*a*p.o;if(p.k===2)g.globalCompositeOperation='lighter';g.drawImage(SMK[p.k],p.x-R,p.y-R,R*2,R*2);g.globalCompositeOperation='source-over';}
    else if(p.t==='num'){g.font='800 13px Nunito, sans-serif';g.textAlign='center';g.strokeStyle='#1a0d08';g.lineWidth=3;g.strokeText(p.s,p.x,p.y);g.fillStyle=p.c;g.fillText(p.s,p.x,p.y);}
    else if(p.t==='steam'){g.fillStyle=p.c;circ(g,p.x,p.y,p.r*(1.6-a*.6));}
    else{g.fillStyle=p.c;circ(g,p.x,p.y,p.r);}
  }
  g.globalAlpha=1;
  for(const a of S.animals)if(a.k==='kartal'||a.k==='karga')drawAnimal(g,a);
  drawWeather(g,tm);
  drawSpellsSky(g);
  drawSelUI(g);
  if(S.flash>0){g.setTransform(1,0,0,1,0,0);g.fillStyle='rgba(235,240,255,'+S.flash*2+')';g.fillRect(0,0,C.width,C.height);}
}

