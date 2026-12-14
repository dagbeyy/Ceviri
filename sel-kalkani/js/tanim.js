/* Taret/düşman tanımları, oyun durumu ve yardımcılar */
/* ---------- tanımlar ---------- */
const TD={
  buz:{ad:'Buz Tareti',b:'proj',cost:60,range:2.3,rate:.9,dmg:5,desc:'Magmayı soğutup yavaşlatır. 3. seviyede her üç atışta bir taşa çevirir.'},
  su:{ad:'Su Tareti',b:'spray',cost:80,range:2.2,rate:0,dmg:22,desc:'Su püskürtür, önündeki bütün magmayı soğutur. Yavaşlamış magmaya 2 kat.'},
  ruzgar:{ad:'Rüzgar Tareti',b:'pulse',cost:110,range:1.9,rate:2.6,dmg:3,desc:'Etrafındaki magmayı kanal boyunca geri üfler.'},
  bomba:{ad:'Buz Bombası',b:'lob',cost:160,range:3.3,rate:2.3,dmg:32,desc:'Buz bombası fırlatır, düştüğü yerdeki bütün magmayı vurur ve yavaşlatır.'},
  /* evrimleşmiş taretler: yan yana iki 3. seviye taret birleşince */
  kutup:{ad:'Kutup Tareti',ev:1,b:'proj',range:3.2,rate:.3,dmg:16,slow:.3,frz:2,frzT:1.1,desc:'Çift namludan çok hızlı buz kristali atar, her iki atıştan birinde magmayı taşa çevirir.'},
  tazyik:{ad:'Tazyik Topu',ev:1,b:'spray',range:3.6,dmg:130,cone:.55,cold:2,desc:'Basınçlı su hortumu: uzun menzil, geniş koni. Yavaşlamış magmaya 2 kat.'},
  kasirga:{ad:'Kasırga',ev:1,b:'pulse',range:3,rate:1.7,dmg:25,push:2.6,desc:'Dev bir hortum gibi etrafındaki magmayı kanal boyunca çok geriye savurur.'},
  havan:{ad:'Buzul Havanı',ev:1,b:'lob',range:4.5,rate:2,dmg:90,splash:1.4,n:3,slow:.55,desc:'Aynı anda üç buz bombası yağdırır, düştükleri yerdeki bütün magmayı yavaşlatır.'},
  sis:{ad:'Dondurucu Sis',ev:1,b:'spray',range:3,dmg:80,cone:.65,cold:2,slow:.4,ice:1,desc:'Buzlu sis püskürtür: önündeki bütün magmayı yavaşlatır ve 2 kat soğutur.'},
  tipi:{ad:'Tipi Kulesi',ev:1,b:'aura',range:2.8,dmg:35,slow:.35,desc:'Etrafında hiç durmayan kar fırtınası: menzildeki bütün magma yavaşlar ve soğur.'},
  cig:{ad:'Çığ Topu',ev:1,b:'lob',range:4,rate:2.8,dmg:110,splash:1.7,frz:1,frzT:1.2,desc:'Düştüğü yerde çığ koparır, alandaki bütün magmayı bir süre taşa çevirir.'},
  firtina:{ad:'Fırtına Kulesi',ev:1,b:'pulse',range:2.8,rate:1.5,dmg:90,push:1.2,cold:2,desc:'Sağanak dalgası yayar: magmayı geri iter ve suyla vurur. Yavaşlamışa 2 kat.'},
  balon:{ad:'Su Balonu',ev:1,b:'lob',range:4,rate:1.9,dmg:190,splash:1.5,cold:2,desc:'Dev su balonu fırlatır, patladığı yerdeki magmayı söndürür. Yavaşlamışa 2 kat.'},
  hortum:{ad:'Hortum Topu',ev:1,b:'lob',range:4,rate:2.2,dmg:100,splash:1.5,push:1.5,desc:'Düştüğü yerde hortum kopar, alandaki magmayı kanal boyunca geri savurur.'}
};
const KEYS=['buz','su','ruzgar','bomba'];
const REC={'buz+buz':'kutup','su+su':'tazyik','ruzgar+ruzgar':'kasirga','bomba+bomba':'havan','buz+su':'sis','buz+ruzgar':'tipi','bomba+buz':'cig','ruzgar+su':'firtina','bomba+su':'balon','bomba+ruzgar':'hortum'};
const SHORT={buz:'Buz',su:'Su',ruzgar:'Rüzgar',bomba:'Bomba'};
const recipe=(a,b)=>REC[[a,b].sort().join('+')];
for(const r in REC){const[a,b]=r.split('+'),d=TD[REC[r]];d.from=[a,b];d.cost=TD[a].cost+TD[b].cost;}
const ED={
  damla:{hp:28,sp:1.5,gold:5,hit:1,r:13},
  akinti:{hp:16,sp:2.6,gold:4,hit:1,r:10},
  dev:{hp:75,sp:1.1,gold:8,hit:2,r:18},
  dalga:{hp:125,sp:.9,gold:12,hit:2,r:20},
  tsunami:{hp:950,sp:.55,gold:120,hit:8,r:30}
};
const G=3,GW=W/G,GH=H/G;
const MC=document.createElement('canvas');MC.width=GW;MC.height=GH;const M=MC.getContext('2d');
const MI=M.createImageData(GW,GH),MU=new Uint32Array(MI.data.buffer);
const DN=new Float32Array(GW*GH),DT=new Float32Array(GW*GH),DH=new Float32Array(GW*GH),DK=new Float32Array(GW*GH);
const GC=document.createElement('canvas');GC.width=GW/5|0;GC.height=GH/5|0;const GG=GC.getContext('2d');
/* sıcaklık -> renk: soğuk kabuk siyah, sonra koyu kırmızı, turuncu, sarı, beyaz */
const LUT=new Uint32Array(256);
{const st=[[0,22,12,9],[.22,60,18,8],[.4,150,30,10],[.58,225,70,14],[.74,255,130,25],[.88,255,195,60],[1,255,245,180]];
 for(let i=0;i<256;i++){const t=i/255;let k=0;while(k<st.length-2&&t>st[k+1][0])k++;const A=st[k],B=st[k+1],f=(t-A[0])/(B[0]-A[0]);
  LUT[i]=((Math.round(A[3]+(B[3]-A[3])*f)<<16)|(Math.round(A[2]+(B[2]-A[2])*f)<<8)|Math.round(A[1]+(B[1]-A[1])*f))>>>0;}}
const KER=[];for(let y=-3;y<=3;y++)for(let x=-3;x<=3;x++){const w=Math.exp(-(x*x+y*y)/4.5);if(w>.1)KER.push(x,y,w);}
const PN={damla:60,akinti:42,dev:85,dalga:130,tsunami:300};
const EV={damla:[17,40],akinti:[13,40],dev:[21,48],dalga:[26,60],tsunami:[34,100]};
function st(t){
  const d=TD[t.k];
  if(d.ev)return{dmg:d.dmg,range:d.range*T,rate:d.rate||0,slow:d.slow||0,push:(d.push||0)*T,splash:(d.splash||0)*T,frz:d.frz||0,frzT:d.frzT||0,n:d.n||1,cone:d.cone||.42,cold:d.cold||1,ice:!!d.ice};
  const l=t.lv-1;
  const o={dmg:d.dmg*Math.pow(1.6,l)*(t.k==='su'&&S.rain>0?1.3:1),range:(d.range+.3*l)*T,rate:d.rate*Math.pow(.88,l),slow:t.k==='buz'?[.55,.45,.35][l]:t.k==='bomba'?.6:0,push:t.k==='ruzgar'?(.9+.35*l)*T:0,
    splash:(1.1+.15*l)*T,frz:t.k==='buz'&&t.lv===3?3:0,frzT:.9,n:1,cone:.42,cold:t.k==='su'?2:1,ice:false};
  const sp=t.k+(t.sp||0);
  if(sp==='buz1')o.area=T*.95;else if(sp==='buz2'){o.frz=2;o.frzT=1.2;o.dmg*=1.5;}
  else if(sp==='su1'){o.cone=.62;o.range+=T*.5;}else if(sp==='su2'){o.dmg*=2;o.cone=.26;o.range+=T;}
  else if(sp==='ruzgar1')o.push*=1.6;else if(sp==='ruzgar2'){o.dmg*=4;o.rate*=.8;}
  else if(sp==='bomba1'){o.n=3;o.dmg*=.6;}else if(sp==='bomba2'){o.dmg*=2.2;o.splash*=1.3;o.rate*=1.25;}
  return o;
}
/* uzmanlaşma: 3. seviyedeki temel taret iki yoldan birini seçer (evrimleşme yerine) */
const SPEC={buz:[['Kar Fırtınası','Vurduğu yerin çevresindeki bütün magmayı da yavaşlatır ve soğutur'],['Donduran','Her ikinci atışta taşa çevirir, %50 fazla hasar']],
  su:[['Geniş Hortum','Çok daha geniş su konisi, +0,5 kare menzil'],['Basınçlı Jet','2 kat hasar, dar koni, +1 kare menzil']],
  ruzgar:[['Kasırga Halkası','Magmayı %60 daha geriye savurur'],['Fırtına Bıçağı','4 kat hasar, %20 sık üfler']],
  bomba:[['Saçma Bomba','Aynı anda 3 bomba atar (her biri biraz zayıf)'],['Dev Bomba','2,2 kat hasar, %30 geniş alan, biraz yavaş']]};
const specCost=t=>Math.round(TD[t.k].cost*1.5);
const specName=t=>t.sp?SPEC[t.k][t.sp-1][0]:'';
const upCost=t=>TD[t.k].ev||t.lv>=3?0:Math.round(TD[t.k].cost*(t.lv===1?.8:1.3));
const sellVal=t=>Math.round(t.spent*.7);
function makeWave(n){
  const L=[],add=(k,c,g)=>{for(let i=0;i<c;i++)L.push([k,g]);};
  add('damla',5+n,.75);
  if(n>=3)add('akinti',Math.floor(n*1.2),.4);
  if(n>=4)add('dev',Math.floor(n/2),1.1);
  if(n>=6)add('dalga',Math.floor((n-3)/1.4),1.4);
  if(n>=8)add('damla',n,.35);
  if(n%5===0)add('tsunami',n===20?2:1,3);
  return L;
}

/* ---------- durum ---------- */
let S,best=0,pickMap=0;
const getBest=m=>{try{return +localStorage.getItem('magmaRekor'+m+dsuf(RUN.diff))||0}catch(e){return 0}};
const setBest=(m,v)=>{if(S.daily)return;try{localStorage.setItem('magmaRekor'+m+dsuf(S.diff),v)}catch(e){}};
const getScore=m=>{try{return +localStorage.getItem('magmaPuan'+m+dsuf(RUN.diff))||0}catch(e){return 0}};
const setScore=(m,v)=>{if(S.daily)return;try{localStorage.setItem('magmaPuan'+m+dsuf(S.diff),v)}catch(e){}};
try{pickMap=Math.min(MAPS.length-1,+localStorage.getItem('magmaHarita')||0)}catch(e){}
function reset(){
  best=getBest(MAP);
  S={gold:MAPS[MAP].gold+90,units:[],mons:[],bolts:[],box:null,ordLine:null,lives:20,wave:0,towers:[],enemies:[],shots:[],parts:[],drops:[],wets:[],spawns:[],t:0,speed:1,paused:false,
     over:false,started:false,endless:false,kills:0,maxL:20,tdm:{},lavaK:0,meteors:[],ev:null,autoT:null,bld:{},plots:{},villP:false,trades:0,diverted:0,cast:{},zap5:false,villLost:false,nightKills:0,won:false,rain:0,tod:.08,rainWin:false,wood:30,stone:10,vill:[],vT:VREV,chans:[],selC:null,chanMode:false,dams:[],storms:[],zaps:[],spT:{buz:0,toprak:0,yildirim:0},spell:null,flash:0,quarries:[],sel:null,build:null,walls:[],selW:null,wallMode:false,heroLv:0,heroT:0,perks:{},heroPick:0,howlT:0,heroDead:0,aiming:null,merging:null,hover:null,hw:null,shake:0,active:false};
  ER.fill(0);WET.fill(0);WW.fill(0);E.clearRect(0,0,W,H);
  S.houses=HOUSES.map(([x,y,c])=>({x:x*T,y:y*T,c,fire:0,burnt:0,lit:0}));
  S.slots=wallSlots();
  S.quarries=makeQuarries();S.plots=makePlots();for(let i=0;i<4;i++)addVill(S.houses[(i*5+3)%S.houses.length]);
  animalGrid();makeAnimals();
  /* başlangıçta köyü iki şövalye bekler */
  for(let i=0;i<2;i++){const u=newUnit('sovalye',W-T*2.4,H/2+(i?20:-20));u.a=Math.PI;S.units.push(u);}
  applyRun();
  ui(true);
}

/* ---------- yardımcılar ---------- */
function toast(m){const e=$('toast');e.textContent=m;e.classList.add('on');clearTimeout(toast.h);toast.h=setTimeout(()=>e.classList.remove('on'),1800);}
function part(o){S.parts.push(Object.assign({vx:0,vy:0,life:.6,r:3,c:'#fff',t:'dot'},o,{max:o.life||.6}));}
function txt(x,y,s,c){part({t:'text',x,y,vy:-30,life:.9,s,c});}
const towerAt=(x,y)=>S.towers.find(t=>t.cx===x&&t.cy===y);
const canBuild=(x,y)=>x>=0&&y>=0&&x<COLS&&y<ROWS&&!BLOCK.has(x+','+y)&&!FOREST.has(x+','+y)&&!towerAt(x,y)&&!isQuarry(x,y)&&!isPlot(x,y)&&!S.chans.some(c=>c.cx===x&&c.cy===y);
function circ(g,x,y,r){g.beginPath();g.arc(x,y,r,0,6.2832);g.fill();}

function spawn(k,n,d,mul){
  const p=posAt(d),hp=ED[k].hp*Math.pow(1.11,n-1)*(mul||1)*DIFF().hp;
  let ci=CORN.findIndex(c=>c.d>d);if(ci<0)ci=CORN.length;
  const hl=EV[k][1],N=PN[k],ps=new Float32Array(N*5);
  for(let j=0;j<N;){
    const v=Math.random()+Math.random()-1,u=(Math.random()*2-1)*hl,rel=.35+.85*(1-v*v)+Math.random()*.15;
    const crust=Math.random()<.08+.4*v*v,m=crust?Math.min(N-j,4+(Math.random()*4|0)):1;
    for(let q=0;q<m;q++,j++){const o=j*5;ps[o]=u+(crust?(Math.random()-.5)*14:0);ps[o+1]=Math.max(-1,Math.min(1,v+(crust?(Math.random()-.5)*.25:0)));
      ps[o+2]=Math.random()*6.28;ps[o+3]=rel;ps[o+4]=crust?1:0;}
  }
  seeEnc(k);
  S.enemies.push({k,n,d,x:p[0],y:p[1],hp,max:hp,slowT:0,slow:1,frzT:0,ci,dead:false,ps});
  if(k==='tsunami'&&!d)snd('gurleme',.9,.8,0);
}
function hurt(e,a){
  if(e.mon){if(DSRC&&!e.dead)noteDmg(DSRC,Math.min(a,e.hp));hurtUnit(e,a);return;}
  if(e.dead)return;
  if(DSRC)noteDmg(DSRC,Math.min(a,e.hp));
  e.hp-=a;
  if(e.hp<=0){
    e.dead=true;S.lavaK=(S.lavaK||0)+1;const d=ED[e.k];S.gold+=d.gold;txt(e.x,e.y-10,'+'+d.gold,'#ffd34d');
    for(let i=0;i<8;i++)part({x:e.x,y:e.y,vx:(Math.random()-.5)*170,vy:(Math.random()-.5)*170,c:i%2?'#5b524e':'#3a3330',r:2+Math.random()*3,life:.7});
    for(let i=0;i<4;i++)part({t:'steam',x:e.x+(Math.random()-.5)*16,y:e.y,vx:(Math.random()-.5)*20,vy:-40,c:'#d8dde0',r:6,life:.9});
    if(e.k==='dev')for(let i=0;i<3;i++)spawn('damla',e.n,Math.max(0,e.d-i*14),.6);
    if(e.k==='tsunami')for(let i=0;i<4;i++)spawn('dalga',e.n,Math.max(0,e.d-i*20),.5);
    snd('tiss',e.k==='tsunami'?.7:e.k==='dalga'||e.k==='dev'?.4:.22,e.k==='tsunami'?.6:e.k==='akinti'?1.3:1,e.x);
  }
}
function drop(x,y,vx,vy,vz){if(S.drops.length<500)S.drops.push({x,y,z:4,vx,vy,vz,r:1.6+Math.random()*1.8});}
function splashAt(c,w,n){
  for(let i=0;i<n;i++){
    const v=25+Math.random()*60,sp=(Math.random()-.5)*70;
    drop(c.x+c.o[0]*18+(Math.random()-.5)*14,c.y+c.o[1]*18+(Math.random()-.5)*14,
      c.inn[0]*v+c.o[0]*25-c.inn[1]*sp,c.inn[1]*v+c.o[1]*25+c.inn[0]*sp,60+Math.random()*60+w*2);
  }
  part({t:'ring',x:c.x+c.o[0]*22,y:c.y+c.o[1]*22,r:w*.9,life:.35,c:'#e6f6ff'});
}
/* suyun toprağı aşındırması */
function erode(i){
  const p=PP[i],e=ER[i],k=CK[i];let x,y,r=5+e*9;
  if(k>=0&&Math.random()<.75){
    const c=CORN[k],ang=Math.atan2(c.o[1],c.o[0])+(Math.random()-.5)*1.1,off=28+e*22+Math.random()*6;
    x=c.x+Math.cos(ang)*off;y=c.y+Math.sin(ang)*off;r+=3;
  }else{
    const s=Math.random()<.5?1:-1,off=28+e*16+Math.random()*4;
    x=p[0]+p[2]*off*s+(Math.random()-.5)*8;y=p[1]+p[3]*off*s+(Math.random()-.5)*8;
  }
  const c=e<.35?['#a08f4a','#86753a']:e<.7?['#4d3829','#3a2a20']:['#2a211d','#1a1412'];
  E.fillStyle=c[1];circ(E,x,y,r+2);E.fillStyle=c[0];circ(E,x,y-1,r);
  if(e>.6&&Math.random()<.5){E.fillStyle='#8d8680';circ(E,x+(Math.random()-.5)*r,y+(Math.random()-.5)*r,1+Math.random()*1.5);}
  part({t:'fire',x,y,vx:0,vy:-25,r:3+e*3,life:.6});
}

