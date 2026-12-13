/* Çekirdek: tuval, ölçüler, kamera değişkenleri ve haritalar */
const $=id=>document.getElementById(id);
const C=$('c'),X=C.getContext('2d');
const COLS=16,ROWS=10,T=60,W=COLS*T,H=ROWS*T,MAXW=20,AIMR=T*1.15;
let vw=0,vh=0,dpr=1,sc=1,ox=0,oy=0,sc0=1,Z=1,CX=W/2,CY=H/2,VT=0,vcx=0,vcy=0,camAnim=null,camBusy=0,FIT={L:0,T:0,R:W,B:H},FIT0=FIT;
const MX=T*4,MY=T*3;

/* ---------- harita ---------- */
const MAPS=[
 {ad:'Yılan Vadisi',zor:'Orta',gold:200,cp:[[-.7,2.5],[1,2.5],[2.6,3.9],[2.6,6.4],[4.1,8],[5.9,7.6],[6.6,5.2],[6.1,2.6],[7.6,1.1],[9.5,1.4],[10.2,3.8],[9.7,6.4],[11,8.2],[12.9,7.9],[13.6,5.6],[15.3,4.5]]},
 {ad:'Üç Kat Yamaç',zor:'Kolay',gold:200,cp:[[-.7,1.5],[2,1.3],[5,1.7],[8,1.3],[11,1.6],[12.9,2.6],[13,4.4],[11.8,5.6],[9,5.4],[6,5.8],[3.4,5.5],[1.8,6.6],[2.3,8.3],[5,8.6],[8.5,8.3],[12,8.6],[14,8],[15.3,7]]},
 {ad:'Dağ Geçidi',zor:'Orta',gold:200,cp:[[-.7,5],[1.4,5],[2.4,3.2],[2.5,1.5],[3.8,.9],[5,1.6],[5.2,4],[5.3,7],[6.5,8.5],[7.9,8],[8.2,5.5],[8.3,2.5],[9.4,1],[10.8,1.6],[11.2,4.5],[11.4,7.2],[12.6,8.5],[13.9,7.6],[14.2,5.5],[15.3,4.8]]},
 {ad:'Büyük Kıvrım',zor:'Orta',gold:200,cp:[[-.7,8],[2,8.3],[4.4,7.6],[5.4,5.5],[4.5,3.3],[2.6,2.6],[2.3,1.2],[4.2,.8],[7,1],[9.5,1.6],[10.4,3.6],[9.8,5.8],[10.4,7.8],[12.4,8.5],[13.8,7.1],[13.6,4.6],[14.3,2.8],[15.3,2.2]]},
 {ad:'Kısa Geçit',zor:'Zor',gold:280,cp:[[-.7,4.5],[2,3.4],[4.5,5.6],[7,3.4],[9.5,5.6],[12,3.6],[15.3,4.8]]}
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
let WP,SEG,CUM,LEN,NS,PP,WW,WT,WF,WC,ER,WET,CF,CK,CORN,BLOCK,PEB,LY,EY,HOUSES,MAP=0;
function posAt(d){
  d=Math.max(0,Math.min(LEN,d));
  let lo=0,hi=SEG.length-1;
  while(lo<hi){const m=(lo+hi)>>1;if(CUM[m+1]<d)lo=m+1;else hi=m;}
  const a=WP[lo],b=WP[lo+1],f=(d-CUM[lo])/SEG[lo];
  return[a[0]+(b[0]-a[0])*f,a[1]+(b[1]-a[1])*f];
}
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
  const turn=d=>{const u=tan(d-40),v=tan(d+40);return Math.acos(Math.max(-1,Math.min(1,u[0]*v[0]+u[1]*v[1])));};
  const K=[];for(let i=0;i<NS;i++)K.push(i*WS<60||i*WS>LEN-40?0:turn(i*WS));
  for(let i=1;i<NS-1;i++){
    if(K[i]<.9||K[i]<K[i-1]||K[i]<K[i+1])continue;
    const d=i*WS;if(CORN.length&&d-CORN[CORN.length-1].d<80)continue;
    const inn=tan(d-40),out=tan(d+40),p=posAt(d);let o=[inn[0]-out[0],inn[1]-out[1]];const ol=Math.hypot(o[0],o[1])||1;o=[o[0]/ol,o[1]/ol];
    CORN.push({d,x:p[0],y:p[1],inn,out,o,i});
  }
  for(let i=0;i<NS;i++){let best=1e9,bk=-1;CORN.forEach((c,k)=>{const q=Math.abs(i*WS-c.d);if(q<best){best=q;bk=k;}});
    CF[i]=1+5*Math.max(0,1-best/50);if(best<50)CK[i]=bk;}
  /* yola değen kareler kurulamaz */
  BLOCK=new Set();
  for(let y=0;y<ROWS;y++)for(let x=0;x<COLS;x++){
    const cx=x*T+T/2,cy=y*T+T/2;let mn=1e9;
    for(let i=0;i<NS;i+=2){const q=Math.hypot(PP[i][0]-cx,PP[i][1]-cy);if(q<mn)mn=q;}
    if(mn<50)BLOCK.add(x+','+y);
  }
  for(let r=0;r<ROWS;r++)BLOCK.add('15,'+r);
  const lr=Math.floor(LY/T);for(let r=lr-1;r<=lr+1;r++)BLOCK.add('0,'+r);
  /* yol kenarındaki çakıl taşları */
  PEB=[];
  for(let i=2;i<NS;i+=3){for(const sd of[-1,1]){const h=Math.sin(i*12.9898+sd*78.233)*43758.5453,r=h-Math.floor(h);if(r<.45)continue;
    const p=PP[i],off=T*.47+r*5;PEB.push([p[0]+p[2]*off*sd,p[1]+p[3]*off*sd,1.6+r*2.6,r<.7?'#6b5a4a':'#8d7b66']);}}
  const cols=['#d94b3d','#e0773a','#c83c52'];
  HOUSES=[.9,2.5,4.2,6,7.8,9.2].filter(y=>Math.abs(y*T-EY)>T*1.1).map((y,i)=>[15.5,y,cols[i%3]]);
}
buildMap(0);
const hash=(x,y,s)=>((Math.imul(x+999,73856093)^Math.imul(y+999,19349663)^Math.imul(s||1,83492791))>>>0)%1000/1000;

/* aşınma katmanı */
const EC=document.createElement('canvas');EC.width=W*2;EC.height=H*2;const E=EC.getContext('2d');E.scale(2,2);

