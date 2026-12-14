/* Köy binaları: odun ve taşla kurulur, köyü güçlendirir. Pazarda odun, taş ve altın takas edilir. */
const BD={
  pazar:{ad:'Pazar',cost:60,wood:20,ic:'⚖',desc:'Odun ve taşı altına, altını odun ve taşa çevirirsin.'},
  kisla:{ad:'Kışla',cost:120,wood:30,stone:20,ic:'⚔',desc:'Askerler %20 daha ucuz çağrılır.'},
  demirci:{ad:'Demirci',cost:150,wood:20,stone:40,ic:'⚒',desc:'Askerlerin silahları bilenir: %15 daha fazla hasar.'},
  kuyu:{ad:'Kuyu',cost:80,stone:30,ic:'💧',desc:'Köylüler yangına su taşır: ev yangınları 4 kat hızlı söner, sıçramaz.'},
  sovalye:{ad:'Şövalye Kalesi',wood:60,stone:60,ic:'🛡',desc:'Her dalga başında kaleden 1 onbaşı şövalye bedava çıkar.'}
};
/* kale geliştirmesi: dalga başına 2 şövalye */
const KALE2={ad:'Büyük Kale',wood:100,stone:100,desc:'Her dalga başında 2 onbaşı şövalye çıkar.'};
const BKEYS=Object.keys(BD);
/* takas: [verilen, miktar, alınan, miktar] */
const TRADE=[['wood',10,'gold',12],['stone',10,'gold',15],['gold',20,'wood',10],['gold',30,'stone',10]];
const RN={gold:'altın',wood:'odun',stone:'taş'};
const ucost=k=>Math.round(UD[k].cost*(S.bld&&S.bld.kisla?.8:1));
/* bina yerleri: köyün önünde, yoldan uzak dört boş kare */
function makePlots(){const P={},used=[];
  for(const k of BKEYS)for(const x0 of[VC-3,VC-6]){if(P[k])break;let best=null,bs=-1e9;
    for(let x=x0;x<=VC-1;x++)for(let y=1;y<ROWS-1;y++){
      if(!canBuild(x,y)||used.some(u=>Math.abs(u[0]-x)+Math.abs(u[1]-y)<3))continue;
      const[q]=nearPath(x*T+T/2,y*T+T/2);if(q<T*1.2)continue;
      const s=x*2-Math.abs(y-ROWS/2)*.15+hash(x,y,7)-(q<T*2?2:0);if(s>bs){bs=s;best=[x,y];}}
    if(best){used.push(best);P[k]={cx:best[0],cy:best[1],x:best[0]*T+T/2,y:best[1]*T+T/2};}}
  return P;}
const isPlot=(x,y)=>S.plots&&BKEYS.some(k=>S.plots[k]&&S.plots[k].cx===x&&S.plots[k].cy===y);
function villMode(){if(!S.started||S.over)return;const on=!S.villP;clearSel();S.villP=on;ui(true);}
function build(k){const d=BD[k];if(S.bld[k])return;if(!S.plots[k]){toast('Bu bina için köyde yer yok');return;}
  if(!canPay(d)){toast(lack(d));return;}pay(d);S.bld[k]=1;const p=S.plots[k];
  for(let i=0;i<3;i++)part({t:'ring',x:p.x,y:p.y,r:20+i*12,life:.45+i*.12,c:'#ffd34d'});
  for(let i=0;i<10;i++)part({t:'steam',x:p.x+(Math.random()-.5)*30,y:p.y+(Math.random()-.5)*20,vx:(Math.random()-.5)*20,vy:-18,c:'rgba(150,130,100,.45)',r:6,life:.9});
  snd('kur',.6,.8,p.x);snd('evrim',.4,1.2,p.x);toast(d.ad+' kuruldu: '+d.desc);goTo(p.x,p.y);uchipCost();ui(true);}
function upKale(){if(S.bld.sovalye!==1)return;if(!canPay(KALE2)){toast(lack(KALE2));return;}pay(KALE2);S.bld.sovalye=2;const p=S.plots.sovalye;
  for(let i=0;i<3;i++)part({t:'ring',x:p.x,y:p.y,r:20+i*12,life:.45+i*.12,c:'#ffd34d'});snd('evrim',.5,1,p.x);toast(KALE2.ad+': '+KALE2.desc);ui(true);}
/* dalga başında kaleden bedava şövalye */
function kaleWave(){const lv=S.bld.sovalye;if(!lv||isMod('askersiz'))return;const p=S.plots.sovalye;if(!p)return;let n=0;
  for(let i=0;i<lv;i++){const alive=S.units.filter(u=>!u.dead&&!u.hero).length;if(alive>=MAXU)break;
    const u=newUnit('sovalye',p.x-14,p.y+16);u.kills=RANKS[1][0];u.rank=1;u.max=u.hp=uhp('sovalye')*1.15;u.dmg=UD.sovalye.dmg*1.15;
    u.px=W-T*2.3-(alive%3)*26-Math.random()*10;u.py=H/2+((alive/3|0)%5-2)*30;u.order='move';S.units.push(u);n++;
    part({t:'ring',x:u.x,y:u.y,r:22,life:.4,c:'#ffd34d'});}
  if(n){snd('kilic',.4,1.1,p.x);txt(p.x,p.y-40,'+'+n+' şövalye','#ffe9a8');S.kaleN=(S.kaleN||0)+n;}else toast('Kale: asker sınırı dolu, şövalye çıkmadı');}
function trade(i){const[a,n,b,m]=TRADE[i];if(!S.bld.pazar)return;if(S[a]<n){toast('Yeterli '+RN[a]+' yok');return;}
  S[a]-=n;S[b]+=m;S.trades=(S.trades||0)+1;snd('para',.45,1.1);const p=S.plots.pazar;if(p)txt(p.x,p.y-34,'+'+m+' '+RN[b],'#ffd34d');ui(true);}
function bldAt(w){if(!S.plots)return null;for(const k of BKEYS){const p=S.plots[k];if(p&&S.bld[k]&&Math.abs(w[0]-p.x)<T*.55&&Math.abs(w[1]-p.y)<T*.55)return k;}return null;}
function villPanel(){
  return `<h3>Köy binaları</h3><div class="blds">${BKEYS.map(k=>{const d=BD[k];return `<div class="bld${S.bld[k]?' ok':''}"><b>${d.ic} ${d.ad}</b><small>${d.desc}</small>${S.bld[k]?(k==='sovalye'&&S.bld[k]===1?`<button class="b ice" data-k2="1" ${canPay(KALE2)?'':'disabled'}>${KALE2.ad}: ${costTxt(KALE2)}</button>`:k==='sovalye'&&S.bld[k]===2?'<em>Büyük Kale</em>':'<em>Kuruldu</em>'):`<button class="b ice" data-b="${k}" ${canPay(d)&&S.plots[k]?'':'disabled'}>${costTxt(d)}</button>`}</div>`;}).join('')}</div>
  ${S.bld.pazar?`<p class="pick">Pazar:</p><div class="btns trade">${TRADE.map((t,i)=>`<button class="b" data-t="${i}" ${S[t[0]]<t[1]?'disabled':''}>${t[1]} ${RN[t[0]]} → ${t[3]} ${RN[t[2]]}</button>`).join('')}</div>`:''}`;}
function villBind(){for(const b of $('info').querySelectorAll('[data-b]'))b.onclick=()=>build(b.dataset.b);for(const b of $('info').querySelectorAll('[data-t]'))b.onclick=()=>trade(+b.dataset.t);for(const b of $('info').querySelectorAll('[data-k2]'))b.onclick=upKale;}
/* bina çizimi: köy evinin üstüne her binanın kendi süsü */
function drawBuildings(g,tm){
  if(!S.plots)return;
  for(const k of BKEYS){const p=S.plots[k];if(!p)continue;const{x,y}=p;
    if(!S.bld[k]){if(S.villP){g.strokeStyle='rgba(255,211,77,.6)';g.setLineDash([5,5]);g.lineWidth=2;g.strokeRect(p.cx*T+5,p.cy*T+5,T-10,T-10);g.setLineDash([]);
        g.font='20px sans-serif';g.textAlign='center';g.globalAlpha=.7;g.fillText(BD[k].ic,x,y+7);g.globalAlpha=1;}continue;}
    g.fillStyle='rgba(0,0,0,.22)';g.beginPath();g.ellipse(x+3,y+16,26,8,0,0,6.28);g.fill();
    if(k==='kuyu'){g.fillStyle='#7d7268';g.beginPath();g.ellipse(x,y+6,17,11,0,0,6.28);g.fill();g.fillStyle='#1d3a52';g.beginPath();g.ellipse(x,y+5,12,7,0,0,6.28);g.fill();
      g.fillStyle='#5a8ab0';g.beginPath();g.ellipse(x-3,y+4,5,2.5,0,0,6.28);g.fill();
      g.fillStyle='#5a3d22';g.fillRect(x-16,y-22,4,28);g.fillRect(x+12,y-22,4,28);g.fillStyle='#8a3a28';g.beginPath();g.moveTo(x-22,y-18);g.lineTo(x,y-32);g.lineTo(x+22,y-18);g.fill();
      g.strokeStyle='#3a2a1a';g.lineWidth=1.5;g.beginPath();g.moveTo(x,y-20);g.lineTo(x,y-4);g.stroke();g.fillStyle='#6b4a2c';g.fillRect(x-4,y-6,8,6);}
    else if(k==='pazar'){g.fillStyle='#7a5230';g.fillRect(x-22,y-2,44,16);g.fillStyle='#5a3d22';g.fillRect(x-22,y-22,3,36);g.fillRect(x+19,y-22,3,36);
      for(let i=0;i<6;i++){g.fillStyle=i%2?'#f2e8d8':'#c8321e';g.beginPath();g.moveTo(x-24+i*8,y-24);g.lineTo(x-16+i*8,y-24);g.lineTo(x-16+i*8,y-12);g.quadraticCurveTo(x-20+i*8,y-8,x-24+i*8,y-12);g.fill();}
      g.fillStyle='#e0a030';circ(g,x-10,y,4);g.fillStyle='#7bbf3a';circ(g,x-2,y-1,4);g.fillStyle='#d94b3d';circ(g,x+7,y,4);g.fillStyle='#a8a098';g.fillRect(x+12,y-4,7,6);}
    else if(k==='sovalye')drawKale(g,x,y,S.bld[k],tm);
    else{drawHouse(g,x,y,k==='kisla'?'#d94b3d':'#4a4a52');
      if(k==='kisla'){g.strokeStyle='#3a2a1a';g.lineWidth=2;g.beginPath();g.moveTo(x+20,y+14);g.lineTo(x+20,y-34);g.stroke();
        const wv=Math.sin(tm*5)*2;g.fillStyle='#c8321e';g.beginPath();g.moveTo(x+20,y-34);g.quadraticCurveTo(x+29,y-31+wv,x+38,y-33);g.lineTo(x+37,y-22);g.quadraticCurveTo(x+29,y-21+wv,x+20,y-24);g.fill();
        g.fillStyle='#ffd34d';g.font='bold 9px sans-serif';g.textAlign='center';g.fillText('⚔',x+29,y-25);}
      else{g.fillStyle='#2a2a30';g.beginPath();g.moveTo(x-24,y+10);g.lineTo(x-12,y+10);g.lineTo(x-14,y+4);g.lineTo(x-22,y+4);g.fill();g.fillRect(x-20,y+10,4,6);
        g.globalCompositeOperation='lighter';g.globalAlpha=.5+.3*Math.sin(tm*7);g.drawImage(GLOWC,x-6,y-2,16,14);g.globalCompositeOperation='source-over';g.globalAlpha=1;
        if(S.started&&Math.random()<.08)part({t:'steam',x:x+12,y:y-30,vx:4,vy:-22,c:'rgba(60,56,52,.45)',r:4,life:1.4});}}
    g.fillStyle='#0b2f4acc';g.font='800 10px Nunito, sans-serif';g.textAlign='center';const w=g.measureText(BD[k].ad).width+8;g.fillRect(x-w/2,y+19,w,13);g.fillStyle='#ffe9a8';g.fillText(BD[k].ad,x,y+29);}
}
/* şövalye kalesi: taş kule, mazgallar, kapı ve sancak; büyük kalede iki kule */
function drawKale(g,x,y,lv,tm){
  const tw=(cx,w,h)=>{g.fillStyle='#8f8a84';g.fillRect(cx-w/2,y+14-h,w,h);g.fillStyle='#a8a39c';g.fillRect(cx-w/2,y+14-h,w*.45,h);
    g.fillStyle='#77726c';for(let i=0;i<3;i++)g.fillRect(cx-w/2+i*(w/3)+1,y+8-h,w/3-3,7);
    g.strokeStyle='rgba(60,56,52,.5)';g.lineWidth=1;for(let j=1;j<h/7;j++){g.beginPath();g.moveTo(cx-w/2,y+14-h+j*7);g.lineTo(cx+w/2,y+14-h+j*7);g.stroke();}};
  if(lv>1){tw(x-17,14,38);tw(x+17,14,38);}
  tw(x,lv>1?24:30,lv>1?30:34);
  g.fillStyle='#3a2a1a';g.beginPath();g.moveTo(x-6,y+14);g.lineTo(x-6,y+4);g.arc(x,y+4,6,3.14,0);g.lineTo(x+6,y+14);g.fill();
  g.fillStyle='#2a1c10';g.fillRect(x-3,y-12,6,8);
  const fy=y+14-(lv>1?38:34),fx=lv>1?x+17:x,wv=Math.sin(tm*5)*2;
  g.strokeStyle='#3a2a1a';g.lineWidth=2;g.beginPath();g.moveTo(fx,fy-6);g.lineTo(fx,fy-26);g.stroke();
  g.fillStyle='#2a5aa8';g.beginPath();g.moveTo(fx,fy-26);g.quadraticCurveTo(fx+9,fy-23+wv,fx+18,fy-25);g.lineTo(fx+17,fy-14);g.quadraticCurveTo(fx+9,fy-13+wv,fx,fy-16);g.fill();
  g.fillStyle='#ffd34d';g.font='bold 8px sans-serif';g.textAlign='center';g.fillText('🛡',fx+9,fy-17);
}
