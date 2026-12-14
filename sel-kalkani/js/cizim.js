/* Çizim: arka plan karoları, harita, ana çizim */
/* yumuşak alev parçacıkları için önceden çizilmiş ışık lekeleri */
const FLM=[[255,236,160],[255,160,50],[235,80,20],[150,40,15]].map(([r,g2,b])=>{const c=document.createElement('canvas');c.width=c.height=32;const x=c.getContext('2d'),gr=x.createRadialGradient(16,16,0,16,16,16);
  gr.addColorStop(0,`rgba(${r},${g2},${b},1)`);gr.addColorStop(.45,`rgba(${r},${g2},${b},.55)`);gr.addColorStop(1,`rgba(${r},${g2},${b},0)`);x.fillStyle=gr;x.fillRect(0,0,32,32);return c;});
function drawHouseFire(g,h,tm){
  if(h.fire<=.02&&h.burnt<.5)return;
  const f=h.fire,fl=.75+.25*Math.sin(tm*13+h.y)*Math.sin(tm*7.3+h.x);
  g.save();g.globalCompositeOperation='lighter';
  const r=34+f*26,gr=g.createRadialGradient(h.x,h.y-6,2,h.x,h.y-6,r);
  gr.addColorStop(0,'rgba(255,170,60,'+(.55*f*fl)+')');gr.addColorStop(.5,'rgba(255,90,20,'+(.25*f*fl)+')');gr.addColorStop(1,'rgba(255,60,10,0)');
  g.fillStyle=gr;g.beginPath();g.arc(h.x,h.y-6,r,0,6.28);g.fill();
  if(h.burnt>.5){const e=(h.burnt-.5)*2*(.35+.65*Math.max(f,.3*(.5+.5*Math.sin(tm*2+h.y))));
    g.fillStyle='rgba(255,90,20,'+(.35*e)+')';for(let i=0;i<5;i++){const a=i*2.4+h.y,q=Math.sin(tm*3+i)*.5+.5;circ(g,h.x+Math.cos(a)*14,h.y-12+Math.sin(a)*22,2+q*2.5);}}
  g.restore();
  if(f>.05){/* alev dilleri */
    for(let i=0;i<4;i++){const px=h.x-16+i*11+Math.sin(tm*5+i)*3,py=h.y-6+((i*37)%30)-14,hh=(14+f*22)*(.7+.3*Math.sin(tm*11+i*2));
      const lg=g.createLinearGradient(px,py,px,py-hh);lg.addColorStop(0,'rgba(255,220,120,'+(.9*f)+')');lg.addColorStop(.5,'rgba(255,120,30,'+(.75*f)+')');lg.addColorStop(1,'rgba(200,40,10,0)');
      g.fillStyle=lg;g.beginPath();g.moveTo(px-6,py);g.quadraticCurveTo(px-5+Math.sin(tm*9+i)*3,py-hh*.6,px+Math.sin(tm*6+i)*4,py-hh);g.quadraticCurveTo(px+5,py-hh*.5,px+6,py);g.fill();}
  }
}
function drawHouse0(g,x,y,c){
  g.fillStyle='#00000022';g.fillRect(x-18,y+16,38,5);
  g.fillStyle='#f2e2c4';g.fillRect(x-18,y-6,36,24);
  g.fillStyle=c;g.beginPath();g.moveTo(x-23,y-4);g.lineTo(x,y-24);g.lineTo(x+23,y-4);g.fill();
  g.fillStyle='#6a4022';g.fillRect(x-5,y+6,10,12);
  g.fillStyle='#8fd3ff';g.fillRect(x+7,y,7,7);g.fillRect(x-14,y,7,7);
}
function drawTree(g,x,y,n){if(spr(g,TREES[(n*97|0)%4],x,y,72+(n*53%1)*30))return;g.fillStyle='#00000025';g.beginPath();g.ellipse(x,y+14,16,6,0,0,6.28);g.fill();g.fillStyle='#6b4a2c';g.fillRect(x-3,y,6,14);g.fillStyle='#2f7d32';circ(g,x,y-4,15);g.fillStyle='#43a047';circ(g,x-4,y-8,10);}
/* değişmeyen katmanlar (çimen, süsler, yol) bir kez çizilip saklanır, her karede yeniden çizilmez */
/* değişmeyen katmanlar (çimen, süsler, yol) karolara bölünüp önbelleğe alınır.
   Eksik karolar her karede küçük bir zaman bütçesiyle hazırlanır, böylece kaydırırken takılma olmaz. */
const CPX=256,CLV=[1,1.5,2.25,3.4],CH=new Map();let chKey='',chFrame=0;
function paintBG1(g,L,Tp,R,B){
  const x0=Math.floor(L/T)-1,x1=Math.ceil(R/T)+1,y0=Math.floor(Tp/T)-1,y1=Math.ceil(B/T)+1;
  g.fillStyle=pat(g,'cimen',.5)||'#58a646';g.fillRect(x0*T,y0*T,(x1-x0)*T,(y1-y0)*T);
  for(let y=y0;y<y1;y++)for(let x=x0;x<x1;x++){const n=hash(x,y,11);if(n<.5){g.fillStyle=n<.25?'rgba(30,50,10,.07)':'rgba(255,240,150,.05)';g.beginPath();g.ellipse(x*T+30,y*T+30,50+n*60,35+n*40,n*6,0,6.28);g.fill();}}
  if(x0<0){/* volkan tarafı kaya zemin: çimene yumuşak geçiş, kırık kenar */
    const rp=pat(g,'kaya_zemin',.4)||'#3a2b27',e0=-.45*T,e1=.75*T,N=14;
    g.fillStyle=rp;g.fillRect(x0*T,y0*T,e0-x0*T,(y1-y0)*T);
    for(let i=0;i<N;i++){const t=(i+.5)/N;g.globalAlpha=1-t*t*(3-2*t);g.fillRect(e0+(e1-e0)*i/N,y0*T,(e1-e0)/N+.5,(y1-y0)*T);}
    g.globalAlpha=.85;for(let y=y0*2;y<y1*2;y++){const n=hash(-9,y,13);g.beginPath();g.ellipse(-.1*T+n*.5*T,y*T/2+hash(-8,y,14)*T/2,.25*T+n*.3*T,.18*T+hash(-7,y,15)*.2*T,n*3,0,6.28);g.fill();}
    g.globalAlpha=1;g.fillStyle='rgba(30,22,18,.18)';for(let y=y0*2;y<y1*2;y++){const n=hash(-6,y,16);if(n<.5)circ(g,.1*T+n*T,y*T/2+hash(-5,y,17)*T/2,3+n*7);}
    for(let y=y0;y<y1;y++)for(let x=x0;x<0;x++){const n=hash(x,y,7);if(n<.45&&Math.hypot(x*T+30-VPX,y*T+30-LY)>T*3.4&&!spr(g,'kaya_volkan',x*T+hash(x,y,8)*60,y*T+hash(x,y,9)*60,22+n*50)){g.fillStyle='#2c201d';circ(g,x*T+30,y*T+30,8);}}}
  for(let y=y0;y<y1;y++)for(let x=x0;x<x1;x++){
    const out=x<0||x>=COLS||y<0||y>=ROWS;
    if(x<0||(x>=VC&&x<COLS))continue;
    if(!out&&BLOCK.has(x+','+y))continue;
    const n=hash(x,y),cx=x*T+10+hash(x,y,2)*40,cy=y*T+10+hash(x,y,3)*40;
    if(x>=COLS){if(n<.45)drawHouse(g,x*T+30,y*T+34,['#d94b3d','#e0773a','#c83c52'][hash(x,y,4)*3|0]);else if(n<.75)drawTree(g,cx,cy,hash(x,y,6));continue;}
    if(out){if(n<.3)drawTree(g,cx,cy,hash(x,y,6));else if(n<.42)spr(g,ROCKS[hash(x,y,5)*4|0],cx,cy,26+n*30);continue;}
    if(FOREST.has(x+','+y)){/* ormanlık kare: 2-3 ağaç, bazen bir kaya */
      const k=2+(hash(x,y,12)>.55);for(let i=0;i<k;i++)drawTree(g,x*T+8+hash(x,y,20+i)*44,y*T+6+hash(x,y,30+i)*48,hash(x,y,40+i));
      if(n<.15)spr(g,ROCKS[hash(x,y,5)*4|0],cx,cy,18+n*60);continue;}
    if(n<.09)spr(g,ROCKS[hash(x,y,5)*4|0],cx,cy,14+n*90);
  }
}
function paintBG2(g,L,Tp,R,B){
  const line=(w,c)=>{g.strokeStyle=c;g.lineWidth=w;g.lineJoin='round';g.lineCap='round';g.beginPath();WP.forEach((p,i)=>i?g.lineTo(p[0],p[1]):g.moveTo(p[0],p[1]));g.stroke();};
  line(T*1.02,'rgba(40,28,18,.55)');line(T*.9,'#5e4630');
  const tp=pat(g,'toprak',.3);line(T*.84,tp||'#9b744b');
  line(T*.84,'rgba(120,80,40,.25)');line(T*.46,'rgba(50,32,18,.22)');
  PEB.forEach((q,i)=>{if(q[0]<L-20||q[0]>R+20||q[1]<Tp-20||q[1]>B+20)return;if(!spr(g,i%3?'kaya_gri':'kaya_c',q[0],q[1],q[2]*2.6+3)){g.fillStyle=q[3];circ(g,q[0],q[1],q[2]);}});
}
function chunkLevel(){const s=dpr*sc,b=dpr*sc0;for(let i=0;i<CLV.length;i++)if(b*CLV[i]>=s*.999)return i;return CLV.length-1;}
function buildChunk(lv,cx,cy){
  const sL=dpr*sc0*CLV[lv],cw=CPX/sL,bl=2/sL,x=cx*cw-bl,y=cy*cw-bl,w=cw+bl*2,px=Math.ceil(w*sL);
  const mk=f=>{const c=document.createElement('canvas');c.width=c.height=px;const g=c.getContext('2d');g.setTransform(sL,0,0,sL,-x*sL,-y*sL);f(g,x,y,x+w,y+w);return c;};
  chVer++;const e={lv,x,y,w,c1:mk(paintBG1),c2:mk(paintBG2),used:chFrame};CH.set(lv+':'+cx+':'+cy,e);return e;
}
/* görünen karoları hazırla; eksik olanlar için başka seviyedeki karolar geçici olarak kullanılır */
let chLv=-1,chVer=0;
/* karolar kamera değişince ekran boyutunda iki tuvale birleştirilir; her karede yalnızca bu iki tuval basılır */
const VB={k:'',p:'',a:document.createElement('canvas'),b:document.createElement('canvas')};
function viewBG(g,CHS){
  const m=g.getTransform(),cv=g.canvas,k=[m.a,m.d,m.e,m.f,cv.width,cv.height,chVer,CHS.length].join();
  /* kamera hareket ederken karolar doğrudan basılır; durunca ekran boyu tuvale bir kez birleştirilir */
  if(k===VB.k)return true;
  if(k!==VB.p){VB.p=k;return false;}
  VB.k=k;
  for(const[c,p]of[[VB.a,'c1'],[VB.b,'c2']]){if(c.width!==cv.width||c.height!==cv.height){c.width=cv.width;c.height=cv.height;}
    const x=c.getContext('2d');x.setTransform(1,0,0,1,0,0);x.clearRect(0,0,c.width,c.height);x.setTransform(m);
    for(const e of CHS)x.drawImage(e[p],e.x,e.y,e.w,e.w);}
  return true;
}
function blitV(g,c){g.save();g.setTransform(1,0,0,1,0,0);g.drawImage(c,0,0);g.restore();}
function bgLayer(g,CHS,cached,c,p){if(cached)blitV(g,c);else for(const e of CHS)g.drawImage(e[p],e.x,e.y,e.w,e.w);}
function chunksFor(){
  chFrame++;
  const key=[dpr,sc0,MAP,Object.keys(IMG).filter(n=>!n.startsWith('b_')&&ok(n)).length].join();
  if(key!==chKey){CH.clear();chKey=key;}
  const busy=performance.now()-camBusy<300;
  let lv=chunkLevel();
  /* yakınlaştırma sürerken mevcut seviyede kal; hareket bitince netleştir */
  if(busy&&chLv>=0&&chLv!==lv&&(Math.abs(chLv-lv)===1))lv=chLv;
  chLv=lv;
  const cw=CPX/(dpr*sc0*CLV[lv]);
  const l=-ox/sc,t=-oy/sc,r=(vw-ox)/sc,b=(vh-oy)/sc;
  const cx0=Math.floor(l/cw),cx1=Math.floor(r/cw),cy0=Math.floor(t/cw),cy1=Math.floor(b/cw);
  const vis=[],miss=[];
  for(let cy=cy0;cy<=cy1;cy++)for(let cx=cx0;cx<=cx1;cx++){const e=CH.get(lv+':'+cx+':'+cy);if(e){e.used=chFrame;vis.push(e);}else miss.push([cx,cy]);}
  const any=[...CH.values()].some(e=>e.lv!==lv||e.used===chFrame);
  const t0=performance.now(),budget=any?5:1e9;
  miss.sort((p,q)=>Math.hypot(p[0]-(cx0+cx1)/2,p[1]-(cy0+cy1)/2)-Math.hypot(q[0]-(cx0+cx1)/2,q[1]-(cy0+cy1)/2));
  const back=[];
  for(const[cx,cy]of miss){if(performance.now()-t0<budget){const e=buildChunk(lv,cx,cy);e.used=chFrame;vis.push(e);}else back.push([cx,cy]);}
  /* boş vakit kaldıysa bir halka dışarıdaki karoları da önceden hazırla */
  if(!back.length&&!miss.length&&!busy){let n=0;for(let cy=cy0-1;cy<=cy1+1&&!n;cy++)for(let cx=cx0-1;cx<=cx1+1&&!n;cx++)if(!CH.has(lv+':'+cx+':'+cy)){buildChunk(lv,cx,cy).used=chFrame-1;n++;}}
  let fb=[];
  if(back.length)for(const e of CH.values())if(e.lv!==lv&&e.x<r&&e.x+e.w>l&&e.y<b&&e.y+e.w>t){fb.push(e);e.used=chFrame;}
  fb.sort((p,q)=>p.lv-q.lv);
  /* eski karoları at (bellek sınırı) */
  const cap=Math.max(36,((cx1-cx0+3)*(cy1-cy0+3))*1.3|0);
  /* en kaba seviye (0) karoları tüm haritayı kapsar ve hiç atılmaz: yeni karo hazırlanırken boşluk yerine bulanık hali görünür */
  if(CH.size>cap){const L=[...CH.entries()].filter(q=>q[1].lv!==0).sort((p,q)=>p[1].used-q[1].used);for(let i=0;i<L.length&&CH.size>cap;i++)if(L[i][1].used<chFrame)CH.delete(L[i][0]);}
  if(!busy&&!back.length&&lv!==0){const c0=CPX/(dpr*sc0);let n=0;
    for(let cy=Math.floor(FIT.T/c0);cy<=Math.floor(FIT.B/c0)&&!n;cy++)for(let cx=Math.floor(FIT.L/c0);cx<=Math.floor(FIT.R/c0)&&!n;cx++)if(!CH.has('0:'+cx+':'+cy)){buildChunk(0,cx,cy).used=chFrame-1;n++;}}
  return fb.concat(vis);
}
/* volkan: sol kenarda, krateri VPX'te; lav yarığı yolun başına (x=-0.7T) akar.
   Görsel 9×9.4 karelik alanı kaplar; zemin merkezi görselin (0.5, 5.1/9.4) noktasıdır. */
const VCH=[[.35,1.85],[.9,1.55],[1.45,1.05],[1.95,.5]];
const vchY=x=>(.22*Math.sin(x*1.4+.5)-.08*Math.sin(x*3.1))*.95;
function drawVolcano(g,tm){
  const U=vU(),VX=vX();
  if(ok('b_volkan'))g.drawImage(IMG.b_volkan,VX-4.5*U,LY-5.1*U,9*U,9.4*U);
  else{g.fillStyle='#3a2b27';g.beginPath();g.ellipse(VX,LY,T*3.4,T*3.2,0,0,6.28);g.fill();g.fillStyle='#c2361b';g.beginPath();g.ellipse(VX,LY-T*.6,T*.8,T*.75,0,0,6.28);g.fill();}
  /* krater ve yarıktaki lavın nabız gibi atan parıltısı */
  const pu=.78+.16*Math.sin(tm*1.7)+.08*Math.sin(tm*4.9);
  g.globalCompositeOperation='lighter';
  g.globalAlpha=.5*pu;g.drawImage(GLOWC,VX-1.5*U,LY-.6*U-1.25*U,3*U,2.5*U);
  for(const[x,h]of VCH){g.globalAlpha=.32*pu*(.7+.3*Math.sin(tm*3+x*4));g.drawImage(GLOWC,VX+x*U-.75*U,LY+(vchY(x)-h*.31)*U-.55*U,1.5*U,1.1*U);}
  g.globalCompositeOperation='source-over';g.globalAlpha=1;
}
/* yumuşak duman bulutu görselleri: koyu kül, açık gri, lavın aydınlattığı turuncu */
const SMK=['48,42,38','110,104,98','255,120,40'].map(c=>{const v=document.createElement('canvas');v.width=v.height=64;const g=v.getContext('2d'),r=g.createRadialGradient(32,32,0,32,32,32);
  r.addColorStop(0,'rgba('+c+',.9)');r.addColorStop(.45,'rgba('+c+',.45)');r.addColorStop(1,'rgba('+c+',0)');g.fillStyle=r;g.fillRect(0,0,64,64);return v;});
/* volkanın dumanı ve kıvılcımları (oyun adımında) */
function volcanoFx(dt){
  if(S.parts.length>240)return;
  const cx=vX(),cy=LY-.6*vU();
  if(Math.random()<dt*4)part({t:'smoke',k:Math.random()<.6?0:1,o:.55,x:cx+(Math.random()-.5)*T*.7,y:cy-T*.15,vx:5+Math.random()*9,vy:-12-Math.random()*9,r:12+Math.random()*8,life:3.5+Math.random()*2});
  if(Math.random()<dt*1.5)part({t:'smoke',k:2,o:.35,x:cx+(Math.random()-.5)*T*.5,y:cy,vx:3,vy:-16,r:10,life:1.3});
  if(Math.random()<dt*.9)for(let i=0,n=2+Math.random()*4|0;i<n;i++)part({t:'ember',x:cx+(Math.random()-.5)*T*.5,y:cy,vx:(Math.random()-.5)*70,vy:-70-Math.random()*70,c:Math.random()<.5?'#ffd34d':'#ff8a2a',r:1.2+Math.random(),life:.7+Math.random()*.4});
}
function drawMap(g,tm){
  const CHS=chunksFor();
  const x0=Math.floor(FIT0.L/T)-1,x1=Math.ceil(FIT0.R/T)+1;
  const vc=viewBG(g,CHS);bgLayer(g,CHS,vc,VB.a,'c1');
  g.globalCompositeOperation='multiply';g.drawImage(EC,0,0,W,H);g.globalCompositeOperation='source-over';
  bgLayer(g,CHS,vc,VB.b,'c2');
  drawVolcano(g,tm);
  // kömürleşme ve sıcak iz
  g.lineCap='round';g.lineWidth=T*.84;
  const band=(arr,col)=>{for(let b=1;b<=5;b++){g.strokeStyle=col(b);g.beginPath();let any=false;
    for(let i=0;i<NS-2;i+=2){if(Math.ceil(arr[i]*5)!==b)continue;any=true;g.moveTo(PP[i][0],PP[i][1]);g.lineTo(PP[i+2][0],PP[i+2][1]);}
    if(any)g.stroke();}};
  band(ER,b=>'rgba(28,18,12,'+(b*.1)+')');
  g.globalCompositeOperation='lighter';band(WET,b=>'rgba(255,'+(40+b*12)+',10,'+(b*.025)+')');g.globalCompositeOperation='source-over';
  // köy
  const lvl=Math.max(0,(S.maxL-Math.max(0,S.lives))/S.maxL);
  g.fillStyle='rgba(255,245,190,.07)';g.fillRect(VC*T,0,T,H);
  if(lvl>0){/* köye taşan lav gölü */
    const R=T*(.6+lvl*2.6),gr=g.createRadialGradient(15.2*T,EY,4,15.2*T,EY,R);
    gr.addColorStop(0,'rgba(255,190,70,.95)');gr.addColorStop(.35,'rgba(240,90,20,.85)');gr.addColorStop(.8,'rgba(120,30,10,.6)');gr.addColorStop(1,'rgba(40,15,8,0)');
    g.fillStyle=gr;g.beginPath();g.ellipse(15.2*T,EY,R*.75,R,0,0,6.28);g.fill();}
  for(const h of S.houses)drawHouse(g,h.x,h.y,h.c,h);
  for(const h of S.houses)drawHouseFire(g,h,tm);
}
function star(g,R,r,n,c,rot){g.fillStyle=c;g.beginPath();for(let i=0;i<n*2;i++){const q=(rot||0)+i*Math.PI/n,d=i%2?r:R;g.lineTo(Math.cos(q)*d,Math.sin(q)*d);}g.closePath();g.fill();}
function cone(g,c){g.fillStyle=c;g.beginPath();g.moveTo(-17,10);g.lineTo(-9,-13);g.lineTo(9,-13);g.lineTo(17,10);g.fill();}
function dropS(g,c,s){g.fillStyle=c;g.beginPath();g.moveTo(0,-12*s);g.quadraticCurveTo(8*s,-2*s,7*s,3*s);g.arc(0,3*s,7*s,0,Math.PI);g.quadraticCurveTo(-8*s,-2*s,0,-12*s);g.fill();}
function drawTower(g,x,y,k,lv,a,spin,fl){
  g.fillStyle='#00000033';g.beginPath();g.ellipse(x,y+18,22,8,0,0,6.28);g.fill();
  g.fillStyle='#4d525c';circ(g,x,y+3,22);
  g.fillStyle=pat(g,'kaya_zemin',.18)||'#9aa1ad';circ(g,x,y,21);
  {const rg=g.createRadialGradient(x-8,y-9,2,x,y,22);rg.addColorStop(0,'rgba(255,255,255,.55)');rg.addColorStop(.6,'rgba(200,205,215,.25)');rg.addColorStop(1,'rgba(20,20,25,.35)');g.fillStyle=rg;circ(g,x,y,21);}
  const ev=TD[k].ev;
  g.fillStyle=ev?'#ffd34d':'#c9ced6';for(let i=0;i<8;i++){const q=i*.785;circ(g,x+Math.cos(q)*17,y+Math.sin(q)*17,2.6);}
  if(ev){g.strokeStyle='#ffd34d';g.lineWidth=2.5;g.beginPath();g.arc(x,y,22.5,0,6.28);g.stroke();g.strokeStyle='#7a4fd6';g.lineWidth=1.2;g.beginPath();g.arc(x,y,20.5,0,6.28);g.stroke();}
  g.save();g.translate(x,y);
  if(k==='buz'){
    g.rotate(a);g.fillStyle='#5fc7ef';g.fillRect(0,-5,24,10);g.fillStyle='#dff8ff';g.fillRect(18,-6,7,12);g.rotate(-a);
    g.fillStyle='#bdefff';g.beginPath();for(let i=0;i<6;i++){const q=i*1.047+.52;g.lineTo(Math.cos(q)*13,Math.sin(q)*13);}g.fill();
    g.strokeStyle='#ffffff';g.lineWidth=2;g.beginPath();for(let i=0;i<3;i++){const q=i*1.047;g.moveTo(Math.cos(q)*9,Math.sin(q)*9);g.lineTo(-Math.cos(q)*9,-Math.sin(q)*9);}g.stroke();
  }else if(k==='su'){
    g.rotate(a);g.fillStyle='#2f5f86';g.fillRect(0,-6,25,12);g.fillStyle='#8fd0ff';g.fillRect(20,-7,6,14);g.rotate(-a);
    g.fillStyle='#1f4f78';circ(g,0,0,13);
    g.fillStyle='#4aa3e6';g.beginPath();g.moveTo(0,-12);g.quadraticCurveTo(8,-2,7,3);g.arc(0,3,7,0,Math.PI);g.quadraticCurveTo(-8,-2,0,-12);g.fill();
    g.fillStyle='#e6fbff';g.beginPath();g.ellipse(-2.5,1,1.8,3.2,.3,0,6.28);g.fill();
  }else if(k==='ruzgar'){
    g.fillStyle='#eaf7f0';circ(g,0,0,14);
    g.rotate(spin);g.fillStyle='#7fcfa8';
    for(let i=0;i<3;i++){g.rotate(2.094);g.beginPath();g.ellipse(0,-9,5,10,.4,0,6.28);g.fill();}
    g.fillStyle='#3d7f63';circ(g,0,0,4);
  }else if(k==='kutup'){
    g.rotate(a);g.fillStyle='#3f9fd0';g.fillRect(2,-10,25,7);g.fillRect(2,3,25,7);g.fillStyle='#eafcff';g.fillRect(23,-11,7,9);g.fillRect(23,2,7,9);g.rotate(-a);
    star(g,16,6,8,'#d9f6ff',spin*.2);star(g,9,4,6,'#7fd8ff');g.fillStyle='#ffffff';circ(g,0,0,3);
  }else if(k==='tazyik'){
    g.rotate(a);g.fillStyle='#1d4466';g.fillRect(0,-8,31,16);g.fillStyle='#bfe8ff';g.fillRect(27,-10,6,20);g.fillStyle='#2f6c9c';g.fillRect(6,-10,4,20);g.fillRect(15,-10,4,20);g.rotate(-a);
    g.fillStyle='#163c5e';circ(g,0,0,14);dropS(g,'#58b4f0',1.25);g.fillStyle='#e6fbff';g.beginPath();g.ellipse(-3,1,2.2,4,.3,0,6.28);g.fill();
  }else if(k==='kasirga'){
    g.fillStyle='#e6f7ef';circ(g,0,0,16);
    g.rotate(spin);g.fillStyle='#4fb487';for(let i=0;i<5;i++){g.rotate(1.2566);g.beginPath();g.ellipse(0,-10,5,12,.5,0,6.28);g.fill();}
    g.strokeStyle='#ffffffaa';g.lineWidth=1.5;g.beginPath();g.arc(0,0,8,0,4);g.stroke();
    g.fillStyle='#2f6a52';circ(g,0,0,4.5);
  }else if(k==='havan'){
    g.fillStyle='#2f4a62';circ(g,0,0,16);
    for(let i=0;i<3;i++){const q=i*2.094-1.57;g.fillStyle='#1b2c3b';circ(g,Math.cos(q)*8,Math.sin(q)*8,6.5);g.fillStyle='#bfefff';circ(g,Math.cos(q)*8,Math.sin(q)*8,3.8);}
  }else if(k==='sis'){
    g.rotate(a);g.fillStyle='#cdeefc';g.fillRect(0,-7,26,14);g.fillStyle='#ffffff';g.fillRect(21,-9,6,18);g.rotate(-a);
    g.fillStyle='#2a6e9c';circ(g,0,0,13);dropS(g,'#6cc4f5',1);
    g.strokeStyle='#ffffff';g.lineWidth=1.6;g.beginPath();for(let i=0;i<3;i++){const q=i*1.047;g.moveTo(Math.cos(q)*5,1+Math.sin(q)*5);g.lineTo(-Math.cos(q)*5,1-Math.sin(q)*5);}g.stroke();
  }else if(k==='tipi'){
    g.fillStyle='#eef9ff';circ(g,0,0,16);g.rotate(spin);
    g.strokeStyle='#5fc7ef';g.lineWidth=3;g.lineCap='round';g.beginPath();
    for(let i=0;i<6;i++){const q=i*1.047,c=Math.cos(q),s=Math.sin(q);g.moveTo(0,0);g.lineTo(c*13,s*13);g.moveTo(c*8,s*8);g.lineTo(c*8+Math.cos(q+.8)*5,s*8+Math.sin(q+.8)*5);g.moveTo(c*8,s*8);g.lineTo(c*8+Math.cos(q-.8)*5,s*8+Math.sin(q-.8)*5);}
    g.stroke();g.lineCap='butt';g.fillStyle='#2f8fc0';circ(g,0,0,4);
  }else if(k==='cig'){
    cone(g,'#cfe6f2');g.fillStyle='#ffffff';g.beginPath();g.moveTo(-10,-11);for(let i=0;i<=6;i++)g.lineTo(-10+i*3.33,i%2?-21:-12);g.lineTo(10,-11);g.fill();
    g.fillStyle='#7fd4ff';g.beginPath();g.ellipse(0,-12,7,3,0,0,6.28);g.fill();
  }else if(k==='firtina'){
    g.fillStyle='#d8ecff';circ(g,0,0,16);
    g.rotate(spin);g.fillStyle='#2f6fae';for(let i=0;i<4;i++){g.rotate(1.5708);g.beginPath();g.ellipse(0,-10,5,11,.45,0,6.28);g.fill();}
    g.rotate(-spin);dropS(g,'#8fd0ff',.8);
  }else if(k==='balon'){
    cone(g,'#2a5578');g.fillStyle='#1d3e5a';g.beginPath();g.ellipse(0,-13,9,4,0,0,6.28);g.fill();
    g.fillStyle='#3c9cf0';circ(g,0,-14,9);g.fillStyle='#bfe6ff';circ(g,-3,-17,3);
  }else if(k==='hortum'){
    cone(g,'#3d5a73');g.fillStyle='#e9fff4';g.beginPath();g.ellipse(0,-13,9,4,0,0,6.28);g.fill();
    g.save();g.translate(0,-13);g.scale(1,.45);g.rotate(spin);g.strokeStyle='#4fb487';g.lineWidth=3;g.beginPath();g.arc(0,0,6,0,4.4);g.stroke();g.beginPath();g.arc(0,0,11,2,5.6);g.stroke();g.restore();
  }else{
    cone(g,'#3d5a73');
    g.fillStyle='#bfefff';g.beginPath();g.ellipse(0,-13,9,4,0,0,6.28);g.fill();
    g.strokeStyle='#ffffff';g.lineWidth=2;g.beginPath();for(let i=0;i<3;i++){const q=i*1.047;g.moveTo(Math.cos(q)*6,Math.sin(q)*6);g.lineTo(-Math.cos(q)*6,-Math.sin(q)*6);}g.stroke();
  }
  if(fl){g.fillStyle='rgba(255,255,255,'+fl*3+')';circ(g,0,0,20);}
  g.restore();
  if(ev){g.save();g.translate(x,y+27);star(g,5.5,2.4,5,'#ffd34d',-1.5708);g.restore();}
  else{g.fillStyle='#ffd34d';for(let i=0;i<lv;i++)circ(g,x-8+i*8,y+26,3);}
}
