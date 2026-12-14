/* Çekirdek: tuval, ölçüler, kamera değişkenleri ve haritalar */
const $=id=>document.getElementById(id);
const C=$('c'),X=C.getContext('2d');
const COLS=26,ROWS=16,VC=COLS-1,T=60,W=COLS*T,H=ROWS*T,AIMR=T*1.15;
let MAXW=20;
let vw=0,vh=0,dpr=1,sc=1,ox=0,oy=0,sc0=1,Z=1,CX=W/2,CY=H/2,VT=0,vcx=0,vcy=0,camAnim=null,camBusy=0,FIT={L:0,T:0,R:W,B:H},FIT0=FIT;
const MX=T*4,MY=T*3;
/* volkan: ölçeği ve kraterin x konumu (lav yarığının ucu yolun başına, x=-0.1T'ye gelir) */
const VS=.85,VPX=-.1*T-2.25*VS*T;
/* çizim ölçeği: geniş ekranlarda (telefonda yatay) volkan büyütülür; lav yarığının ucu sabit kalır */
let VK=1;const vU=()=>VS*T*VK,vX=()=>VPX+2.25*VS*T*(1-VK);

/* ---------- harita ---------- */
const MAPS=[
 {ad:'Yılan Vadisi',zor:'Orta',gold:200,cp:[[-0.7,4],[1.65,4],[4.3,6.24],[4.3,10.24],[6.78,12.8],[9.76,12.16],[10.91,8.32],[10.09,4.16],[12.57,1.76],[15.71,2.24],[16.87,6.08],[16.04,10.24],[18.19,13.12],[21.33,12.64],[22.49,8.96],[25.3,7.2]]},
 {ad:'Üç Kat Yamaç',zor:'Kolay',gold:200,cp:[[-0.7,2.4],[3.31,2.08],[8.27,2.72],[13.23,2.08],[18.19,2.56],[21.33,4.16],[21.5,7.04],[19.51,8.96],[14.88,8.64],[9.92,9.28],[5.62,8.8],[2.98,10.56],[3.8,13.28],[8.27,13.76],[14.06,13.28],[19.84,13.76],[23.15,12.8],[25.3,11.2]]},
 {ad:'Dağ Geçidi',zor:'Orta',gold:200,cp:[[-0.7,8],[2.32,8],[3.97,5.12],[4.13,2.4],[6.28,1.44],[8.27,2.56],[8.6,6.4],[8.76,11.2],[10.75,13.6],[13.06,12.8],[13.56,8.8],[13.72,4],[15.54,1.6],[17.86,2.56],[18.52,7.2],[18.85,11.52],[20.84,13.6],[22.98,12.16],[23.48,8.8],[25.3,7.68]]},
 {ad:'Büyük Kıvrım',zor:'Orta',gold:200,cp:[[-0.7,12.8],[3.31,13.28],[7.28,12.16],[8.93,8.8],[7.44,5.28],[4.3,4.16],[3.8,1.92],[6.95,1.28],[11.58,1.6],[15.71,2.56],[17.2,5.76],[16.21,9.28],[17.2,12.48],[20.5,13.6],[22.82,11.36],[22.49,7.36],[23.65,4.48],[25.3,3.52]]},
 {ad:'Kısa Geçit',zor:'Zor',gold:280,cp:[[-0.7,7.2],[3.31,5.44],[7.44,8.96],[11.58,5.44],[15.71,8.96],[19.84,5.76],[25.3,7.68]]}
];
/* kontrol noktalarından geçen yumuşak eğri (Catmull-Rom) */
function spline(cp){
  const CP=cp.map(([x,y])=>[x*T,y*T]),P=[];
  for(let i=0;i<CP.length-1;i++){
    const p0=CP[Math.max(0,i-1)],p1=CP[i],p2=CP[i+1],p3=CP[Math.min(CP.length-1,i+2)];
    for(let k=0;k<24;k++){const t=k/24,t2=t*t,t3=t2*t,f=j=>.5*(2*p1[j]+(-p0[j]+p2[j])*t+(2*p0[j]-5*p1[j]+4*p2[j]-p3[j])*t2+(-p0[j]+3*p1[j]-3*p2[j]+p3[j])*t3);P.push([f(0),f(1)]);}
  }
  P.push(CP[CP.length-1]);return P;
}
const WS=4;
let WP,SEG,CUM,LEN,NS,PP,WW,WT,WF,WC,ER,WET,CF,CK,CORN,BLOCK,FOREST,PEB,LY,EY,HOUSES,MAP=0;
function posAt(d){
  d=Math.max(0,Math.min(LEN,d));
  let lo=0,hi=SEG.length-1;
  while(lo<hi){const m=(lo+hi)>>1;if(CUM[m+1]<d)lo=m+1;else hi=m;}
  const a=WP[lo],b=WP[lo+1],f=(d-CUM[lo])/SEG[lo];
  return[a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f];
}
/* düşük frekanslı değer gürültüsü (4 karelik ızgara, yumuşak geçiş) */
function woods(x,y,s){const h=(a,b)=>{const v=Math.sin(a*127.1+b*311.7+s*74.7)*43758.5453;return v-Math.floor(v);};
  const gx=x/4,gy=y/4,ix=Math.floor(gx),iy=Math.floor(gy),fx=gx-ix,fy=gy-iy,u=fx*fx*(3-2*fx),v=fy*fy*(3-2*fy);
  const a=h(ix,iy),b=h(ix+1,iy),c=h(ix,iy+1),d=h(ix+1,iy+1);return a+(b-a)*u+(c-a)*v+(a-b-c+d)*u*v;}
/* köy evlerinin satırları */
const HROWS=[];for(let y=.9;y<ROWS-.5;y+=1.65)HROWS.push(+y.toFixed(2));
function buildMap(m){
  MAP=m;const cp=MAPS[m].cp;
  WP=spline(cp);LY=cp[0][1]*T;EY=cp[cp.length-1][1]*T;
  SEG=[];CUM=[0];LEN=0;
  for(let i=1;i<WP.length;i++){const l=Math.hypot(WP[i][0]-WP[i-1][0],WP[i][1]-WP[i-1][1])||.001;SEG.push(l);LEN+=l;CUM.push(LEN);}
  NS=Math.ceil(LEN/WS)+1;PP=[];
  for(let i=0;i<NS;i++){const d=i*WS,p=posAt(d),a=posAt(d-14),b=posAt(d+14),tx=b[0]-a[0],ty=b[1]-a[1],l=Math.hypot(tx,ty)||1;PP.push([p[0],p[1],-ty/l,tx/l]);}
  WW=new Float32Array(NS);WT=new Float32Array(NS);WF=new Uint8Array(NS);WC=new Uint8Array(NS);
  ER=new Float32Array(NS);WET=new Float32Array(NS);CF=new Float32Array(NS);CK=new Int8Array(NS).fill(-1);
  /* virajlar: magmanın dış kenara çarptığı yerler (eğriliğin en yüksek olduğu noktalar) */
  CORN=[];
  const tan=d=>{const a=posAt(d-3),b=posAt(d+3),l=Math.hypot(b[0]-a[0],b[1]-a[1])||1;return[(b[0]-a[0])/l,(b[1]-a[1])/l];};
  const turn=d=>{const u=tan(d-62),v=tan(d+62);return Math.acos(Math.max(-1,Math.min(1,u[0]*v[0]+u[1]*v[1])));};
  const K=[];for(let i=0;i<NS;i++)K.push(i*WS<60||i*WS>LEN-40?0:turn(i*WS));
  for(let i=1;i<NS-1;i++){
    if(K[i]<.85||K[i]<K[i-1]||K[i]<K[i+1])continue;
    const d=i*WS;if(CORN.length&&d-CORN[CORN.length-1].d<80)continue;
    const inn=tan(d-40),out=tan(d+40),p=posAt(d);let o=[inn[0]-out[0],inn[1]-out[1]];const ol=Math.hypot(o[0],o[1])||1;o=[o[0]/ol,o[1]/ol];
    CORN.push({d,x:p[0],y:p[1],inn,out,o,i});
  }
  for(let i=0;i<NS;i++){let best=1e9,bk=-1;CORN.forEach((c,k)=>{const q=Math.abs(i*WS-c.d);if(q<best){best=q;bk=k;}});
    CF[i]=1+5*Math.max(0,1-best/50);if(best<50)CK[i]=bk;}
  /* yola değen kareler kurulamaz */
  BLOCK=new Set();FOREST=new Set();
  for(let y=0;y<ROWS;y++)for(let x=0;x<COLS;x++){
    const cx=x*T+T/2,cy=y*T+T/2;let mn=1e9;
    for(let i=0;i<NS;i+=2){const q=Math.hypot(PP[i][0]-cx,PP[i][1]-cy);if(q<mn)mn=q;}
    if(mn<50)BLOCK.add(x+','+y);
    /* orman: yoldan uzak yerlerde, yumuşak gürültüyle kümelenmiş ağaçlık kareler (kule kurulamaz) */
    else if(mn>T*2.1&&x>1&&x<VC-1&&woods(x,y,m)>.5)FOREST.add(x+','+y);
  }
  for(let r=0;r<ROWS;r++)BLOCK.add(VC+','+r);
  const lr=Math.floor(LY/T);for(let r=lr-1;r<=lr+1;r++)BLOCK.add('0,'+r);
  /* volkanın eteği: ilk sütunda dağın üstüne taret kurulmaz */
  for(let r=0;r<ROWS;r++)if(Math.hypot(.5*T-VPX,(r+.5)*T-LY)<T*2.9)BLOCK.add('0,'+r);
  /* yol kenarındaki çakıl taşları */
  PEB=[];
  for(let i=2;i<NS;i+=3){for(const sd of[-1,1]){const h=Math.sin(i*12.9898+sd*78.233)*43758.5453,r=h-Math.floor(h);if(r<.45)continue;
    const p=PP[i],off=T*.47+r*5;PEB.push([p[0]+p[2]*off*sd,p[1]+p[3]*off*sd,1.6+r*2.6,r<.7?'#6b5a4a':'#8d7b66']);}}
  const cols=['#d94b3d','#e0773a','#c83c52'];
  HOUSES=HROWS.filter(y=>Math.abs(y*T-EY)>T*1.1).map((y,i)=>[VC+.5,y,cols[i%3]]);
}
buildMap(0);
const hash=(x,y,s)=>((Math.imul(x+999,73856093)^Math.imul(y+999,19349663)^Math.imul(s||1,83492791))>>>0)%1000/1000;

/* aşınma katmanı */
const EC=document.createElement('canvas');EC.width=W*1.5;EC.height=H*1.5;const E=EC.getContext('2d');E.scale(1.5,1.5);

