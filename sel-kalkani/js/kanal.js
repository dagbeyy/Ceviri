/* Lav kanalları: yolun yanına kazılan bir kanal, oradan geçen magmanın bir kısmını
   yandaki lav çukuruna saptırır. Çukur dolunca saptırma durur; çukurdaki lav soğudukça boşalır ve taş verir. */
const CD=[null,{ad:'Kanal',cost:80,cap:260,frac:.4,cool:9},{ad:'Derin Kanal',cost:90,cap:480,frac:.55,cool:14},{ad:'Lav Gölü',cost:130,cap:800,frac:.7,cool:20}];
const MAXC=3;
function chanMode(){
  if(!S.started||S.over)return;
  S.chanMode=!S.chanMode;if(S.chanMode){S.build=null;S.sel=null;S.selW=null;S.wallMode=false;S.spell=null;deselectUnits();toast('Lav yolunun yanındaki boş bir kareye dokun');}
  ui(true);
}
const chanAt=(x,y)=>S.chans.find(c=>c.cx===x&&c.cy===y);
/* kanal kurulabilir mi: boş çimen kare, yola 1-2,5 kare uzaklıkta */
function chanOk(x,y){if(!canBuild(x,y)||x>=VC-1)return null;const cx=x*T+T/2,cy=y*T+T/2,[q,d,i]=nearPath(cx,cy);
  if(q<T*.75||q>T*2.4||d<T*2||d>LEN-T*2)return null;return{q,d,i};}
function chanTap(w){
  const x=Math.floor(w[0]/T),y=Math.floor(w[1]/T),c=chanAt(x,y);
  if(c){S.selC=c;S.chanMode=false;ui(true);return;}
  const o=chanOk(x,y);if(!o){toast('Kanal, lav yolunun 1-2 kare yanındaki boş çimene kazılır');return;}
  if(S.chans.length>=MAXC){toast('En fazla '+MAXC+' kanal kazılabilir');return;}
  if(S.gold<CD[1].cost){toast('Yeterli altın yok');return;}
  S.gold-=CD[1].cost;const p=PP[o.i];
  const ch={cx:x,cy:y,x:x*T+T/2,y:y*T+T/2,d:o.d,jx:p[0],jy:p[1],lv:1,fill:0,flow:0,stone:0,spent:CD[1].cost};
  S.chans.push(ch);S.chanMode=false;S.selC=ch;
  for(let i=0;i<14;i++)part({x:ch.x+(Math.random()-.5)*30,y:ch.y+(Math.random()-.5)*20,vx:(Math.random()-.5)*90,vy:-40-Math.random()*50,c:i%2?'#6b4a2c':'#8a6a48',r:1.5+Math.random()*2,life:.6});
  snd('kur',.5,.8,ch.x);snd('tas',.4,1.2,ch.x);toast('Kanal kazıldı: geçen magmanın %'+Math.round(CD[1].frac*100)+'\'ı çukura akar');ui(true);
}
function chanSel(w){const c=chanAt(Math.floor(w[0]/T),Math.floor(w[1]/T));if(!c)return false;S.selC=c;S.sel=null;S.selW=null;snd('tik',.35);ui(true);return true;}
function chanUp(){const c=S.selC;if(!c||!CD[c.lv+1])return;const n=CD[c.lv+1];if(S.gold<n.cost){toast('Yeterli altın yok');return;}
  S.gold-=n.cost;c.lv++;c.spent+=n.cost;part({t:'ring',x:c.x,y:c.y,r:26,life:.4,c:'#ffd34d'});snd('evrim',.4,1,c.x);ui(true);}
function chanSell(){const c=S.selC;if(!c)return;S.gold+=Math.floor(c.spent*.5);S.chans=S.chans.filter(o=>o!==c);S.selC=null;snd('para',.4,1,c.x);ui(true);}
/* yoldan geçen magma kanalın ağzına gelince bir kısmı çukura akar */
function chanDivert(e,d0){
  for(const c of S.chans){const D=CD[c.lv];if(d0<c.d&&e.d>=c.d&&c.fill<D.cap){
    const a=Math.min(e.hp*D.frac,D.cap-c.fill);if(a<=0)continue;c.fill+=a;S.diverted=(S.diverted||0)+a;c.flow=1.4;hurt(e,a);
    for(let i=0;i<4;i++)part({t:'flame',x:c.jx+(Math.random()-.5)*14,y:c.jy+(Math.random()-.5)*14,vx:(c.x-c.jx)*.6,vy:(c.y-c.jy)*.6-10,r:1.4+Math.random(),life:.5});
    if(c.fill>=D.cap){txt(c.x,c.y-30,'Çukur doldu','#ffb03a');}}}
}
function stepChans(dt){
  for(const c of S.chans){const D=CD[c.lv];c.flow=Math.max(0,c.flow-dt);
    if(c.fill>0){const k=Math.min(c.fill,D.cool*dt);c.fill-=k;c.stone+=k/22;
      if(c.stone>=1){const n=Math.floor(c.stone);c.stone-=n;S.stone+=n;if(Math.random()<.25)txt(c.x,c.y-22,'+'+n+' taş','#d8d0c4');}
      if(Math.random()<dt*c.fill/D.cap*4)part({t:'steam',x:c.x+(Math.random()-.5)*26,y:c.y-6,vx:(Math.random()-.5)*8,vy:-26,c:'rgba(200,200,200,.6)',r:5,life:1});}}
}
function drawChans(g){
  const tm=S.t;
  for(const c of S.chans){const D=CD[c.lv],f=c.fill/D.cap,R=T*(.32+c.lv*.06);
    /* kanal yatağı */
    g.lineCap='round';g.strokeStyle='#3b2a1e';g.lineWidth=13+c.lv*2;g.beginPath();g.moveTo(c.jx,c.jy);g.lineTo(c.x,c.y);g.stroke();
    g.strokeStyle='#241812';g.lineWidth=8+c.lv*2;g.stroke();
    if(c.flow>0){g.strokeStyle='rgba(255,'+(120+40*Math.sin(tm*8))+',30,'+Math.min(1,c.flow)+')';g.lineWidth=5+c.lv;g.setLineDash([10,6]);g.lineDashOffset=-tm*60;g.stroke();g.setLineDash([]);}
    g.lineCap='butt';
    /* çukur: taş kenar, içinde magma (soğudukça kararır) */
    g.fillStyle='#5d5048';g.beginPath();g.ellipse(c.x,c.y,R+5,(R+5)*.72,0,0,6.28);g.fill();
    g.fillStyle='#2a1d17';g.beginPath();g.ellipse(c.x,c.y,R,R*.72,0,0,6.28);g.fill();
    if(f>0){const r=R*Math.sqrt(Math.max(.15,f));g.fillStyle='rgb('+(150+100*f|0)+','+(50+60*f|0)+',20)';g.beginPath();g.ellipse(c.x,c.y,r,r*.72,0,0,6.28);g.fill();
      g.globalCompositeOperation='lighter';g.globalAlpha=.35+.35*f;g.drawImage(GLOWC,c.x-r*1.6,c.y-r*1.1,r*3.2,r*2.2);g.globalCompositeOperation='source-over';g.globalAlpha=1;
      g.fillStyle='rgba(40,30,26,'+(.55-f*.4)+')';for(let i=0;i<5;i++){const a=i*1.3+c.cx,q=r*.55;g.beginPath();g.ellipse(c.x+Math.cos(a)*q,c.y+Math.sin(a)*q*.7,r*.25,r*.16,a,0,6.28);g.fill();}}
    for(let i=0;i<9;i++){const a=i/9*6.28;g.fillStyle=i%2?'#7a6c60':'#8d7f72';circ(g,c.x+Math.cos(a)*(R+4),c.y+Math.sin(a)*(R+4)*.72,3.2);}
    /* doluluk çubuğu */
    g.fillStyle='#1a0d08cc';g.fillRect(c.x-18,c.y+R*.72+6,36,4);g.fillStyle=f>=1?'#ff4a3a':'#ff9a3a';g.fillRect(c.x-18,c.y+R*.72+6,36*f,4);
    if(S.selC===c){g.strokeStyle='#ffd34d';g.lineWidth=2;g.setLineDash([5,4]);g.strokeRect(c.cx*T+3,c.cy*T+3,T-6,T-6);g.setLineDash([]);}}
  if(S.chanMode){for(let y=0;y<ROWS;y++)for(let x=0;x<VC-1;x++)if(chanOk(x,y)){g.strokeStyle='rgba(255,170,60,.45)';g.lineWidth=1.5;g.setLineDash([4,4]);g.strokeRect(x*T+5,y*T+5,T-10,T-10);g.setLineDash([]);}}
}
function chanPanel(){const c=S.selC,D=CD[c.lv],n=CD[c.lv+1];
  return `<h3>${D.ad} · Seviye ${c.lv}</h3><p>Yoldan geçen magmanın <b>%${Math.round(D.frac*100)}</b>'ını çukura saptırır. Çukur dolunca saptırma durur; lav soğudukça boşalır ve <b>taş</b> verir.</p>
  <div class="rows keep"><span>Çukur</span><b>${Math.round(c.fill)}/${D.cap}</b><span>Soğuma</span><b>${D.cool}/sn</b></div>
  <div class="btns"><button class="b ice" id="cup" ${!n||S.gold<n.cost?'disabled':''}>${n?n.ad+' · '+n.cost:'En üst seviye'}</button><button class="b" id="csell">Sat · ${Math.floor(c.spent*.5)}</button></div>`;}
function chanBind(){$('cup').onclick=chanUp;$('csell').onclick=chanSell;}
