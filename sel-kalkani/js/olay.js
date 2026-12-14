/* Sonraki dalga önizlemesi, otomatik dalga, düşman ansiklopedisi ve harita olayları. */
/* ---------- simgeler ---------- */
const LAVA_K=['damla','akinti','dev','dalga','tsunami'];
function iconOf(g,k,s){
  g.clearRect(0,0,s,s);
  if(LAVA_K.includes(k)){const r=s*(.18+EV[k][0]/34*.26),x=s/2,y=s/2+s*.05,gr=g.createRadialGradient(x-r*.3,y-r*.3,1,x,y,r);
    gr.addColorStop(0,'#fff3b0');gr.addColorStop(.35,'#ffb03a');gr.addColorStop(.75,'#e0461a');gr.addColorStop(1,'#5a1a0a');
    g.fillStyle=gr;g.beginPath();g.ellipse(x,y,r*(k==='akinti'?1.35:1),r*(k==='akinti'?.7:1),0,0,6.28);g.fill();
    if(k==='tsunami'||k==='dalga'){g.strokeStyle='#fff6d0';g.lineWidth=s*.06;g.beginPath();g.arc(x,y-r*.1,r*.75,3.6,5.8);g.stroke();}
    if(k==='dev'){g.fillStyle='#3a1a10';for(const[a,b]of[[-.35,-.1],[.3,.2],[0,.4]]){g.beginPath();g.arc(x+a*r,y+b*r,r*.12,0,6.28);g.fill();}}
    return true;}
  if(k==='solucan'){g.fillStyle='#4d2f20';for(let i=0;i<5;i++){g.beginPath();g.arc(s*(.25+i*.12),s*(.7-i*.1),s*(.12-i*.01),0,6.28);g.fill();}g.fillStyle='#ff7a1a';g.beginPath();g.arc(s*.75,s*.28,s*.08,0,6.28);g.fill();return true;}
  const d=MD[k];if(!d)return false;const sh=SHEET[d.sheet||k];if(!sh)return false;
  const z=k==='titan'?1.15:k==='golem'?1:k==='yarasa'||k==='balcik'?1.1:1.25;
  g.drawImage(sh,0,0,96,96,s/2-s*z/2,s*.62-s*z*.62,s*z,s*z);
  if(k==='titan'){g.strokeStyle='#ff3a1a';g.lineWidth=2;g.strokeRect(1,1,s-2,s-2);}
  return true;
}
/* ---------- ansiklopedi ---------- */
const ENC={damla:['Magma Damlası','En yaygın lav. Yavaş ve zayıf: buz ve su kolayca söndürür.'],
  akinti:['Hızlı Akıntı','Çok hızlı ama zayıf. Buz yavaşlatır, rüzgar geri üfler.'],
  dev:['Dev Damla','Dayanıklıdır, sönünce 3 küçük damlaya bölünür. Bomba gibi alan hasarı işe yarar.'],
  dalga:['Lav Dalgası','Geniş ve güçlü, geçerken çevresine lav sıçratır. Önce yavaşlat, sonra suyla vur.'],
  tsunami:['Dev Lav Seli','Her 5. dalgada gelir. Yavaşlamaya dirençli, köye 8 can vurur; sönünce 4 dalgaya bölünür.'],
  cin:['Lav Cini','Hızlı ve zayıf, kalabalık gelir. Okçular ve barbarlar kolayca temizler.'],
  golem:['Lav Golemi','Çok dayanıklı, yumruğu serttir. Şövalyelerle oyala, arkadan okçu ve topla vur.'],
  buyucu:['Ateş Büyücüsü','Uzaktan ateş topu atar, taretleri de yakar. Önce onu hedef al.'],
  yarasa:['Ateş Yarasası','Uçar: setlerin ve ormanın üstünden geçer. Top arabası vuramaz, okçu kullan.'],
  solucan:['Lav Solucanı','Toprağın altından gelir, yaklaşınca yüzeye çıkar. Köyün önünde nöbetçi bırak.'],
  balcik:['Magma Balçığı','Ölünce iki küçük balçığa bölünür. Alan hasarı verenler etkilidir.'],
  titan:['Lav Titanı','Boss. Canı azaldıkça cin çağırır, sonra öfkelenir. Neredeyse donmaz; taret, asker ve kahramanla birlikte vur.']};
const ENCK=Object.keys(ENC);
const encSeen=LS.get('magmaAnsiklopedi',{});
function seeEnc(k){if(k==='balcikK')k='balcik';if(!ENC[k]||encSeen[k])return;encSeen[k]=1;LS.set('magmaAnsiklopedi',encSeen);
  card({k,title:'Yeni düşman: '+ENC[k][0],text:ENC[k][1],time:7});}
function encList(){const n=ENCK.filter(k=>encSeen[k]).length;$('encS').textContent='📖 Ansiklopedi '+n+'/'+ENCK.length;
  $('encL').innerHTML=ENCK.map(k=>`<div class="enc${encSeen[k]?'':' no'}"><canvas width="48" height="48" data-k="${k}"></canvas><div><b>${encSeen[k]?ENC[k][0]:'???'}</b><small>${encSeen[k]?ENC[k][1]:'Henüz karşılaşmadın.'}</small></div></div>`).join('');
  for(const c of $('encL').querySelectorAll('canvas')){const k=c.dataset.k;if(!encSeen[k])continue;const g=c.getContext('2d');const f=()=>{if(!iconOf(g,k,48))setTimeout(f,300);};f();}}
/* ---------- kart (ansiklopedi ve olaylar) ---------- */
const CQ=[];let cardCur=null;
function card(o){CQ.push(o);if(!cardCur)nextCard();}
function nextCard(){
  const el=$('card');cardCur=CQ.shift()||null;if(!cardCur){el.hidden=true;return;}const o=cardCur;
  el.innerHTML=`<button class="x" id="cardX" aria-label="Kapat">×</button>${o.k?'<canvas width="64" height="64"></canvas>':`<span class="ic">${o.ic||'❗'}</span>`}<div><b>${o.title}</b><small>${o.text}</small>${o.btns?`<div class="btns">${o.btns.map((b,i)=>`<button class="b ${i?'':'go'}" data-i="${i}" ${b[2]&&!b[2]()?'disabled':''}>${b[0]}</button>`).join('')}</div>`:''}</div>`;
  el.hidden=false;el.classList.remove('pop');void el.offsetWidth;el.classList.add('pop');
  if(o.k){const g=el.querySelector('canvas').getContext('2d');const f=()=>{if(!iconOf(g,o.k,64)&&cardCur===o)setTimeout(f,300);};f();}
  $('cardX').onclick=()=>{clearTimeout(nextCard.h);nextCard();};
  for(const b of el.querySelectorAll('[data-i]'))b.onclick=()=>{const f=o.btns[+b.dataset.i][1];if(f)f();clearTimeout(nextCard.h);nextCard();};
  clearTimeout(nextCard.h);nextCard.h=setTimeout(nextCard,(o.time||8)*1000);
}
/* ---------- sonraki dalga önizlemesi ve otomatik dalga ---------- */
let autoW=LS.get('magmaOto',false);
const prevCache={};
function waveList(n){if(prevCache[n])return prevCache[n];const c={};
  for(const[k]of makeWave(n))c[k]=(c[k]||0)+1;for(const[k]of makeMons(n))c[k]=(c[k]||0)+1;
  const L=Object.entries(c).sort((a,b)=>(b[0]==='titan')-(a[0]==='titan')||(b[0]==='tsunami')-(a[0]==='tsunami'));return prevCache[n]=L;}
function prevTick(dt){
  const el=$('prev'),show=S.started&&!S.over&&(S.wave<MAXW||S.endless);
  if(el.hidden!==!show)el.hidden=!show;if(!show)return;
  /* otomatik dalga: dalga bitince 3 sn sonra sıradaki başlar */
  if(autoW&&!S.active&&S.wave>0&&!S.paused){S.autoT=(S.autoT==null?3:S.autoT)-dt;if(S.autoT<=0){S.autoT=null;startWave();}}else S.autoT=null;
  const n=S.wave+1,key=n+'|'+(isMod('titan')?1:0)+'|'+autoW+'|'+(S.autoT!=null?Math.ceil(S.autoT):'');
  if(el.dataset.k===key)return;el.dataset.k=key;
  $('prevT').textContent='Sıradaki: '+n;
  if(el.dataset.n!==String(n)+(isMod('titan')?'t':'')){el.dataset.n=String(n)+(isMod('titan')?'t':'');
    $('prevL').innerHTML=waveList(n).map(([k,c])=>`<span class="pi${k==='titan'||k==='tsunami'?' big':''}" title="${ENC[k]?ENC[k][0]:k}"><canvas width="44" height="44" data-k="${k}"></canvas><i>${c}</i></span>`).join('');
    for(const c of $('prevL').querySelectorAll('canvas')){const g=c.getContext('2d'),k=c.dataset.k;const f=()=>{if(!iconOf(g,k,44)&&c.isConnected)setTimeout(f,300);};f();}}
  $('autoB').classList.toggle('on',autoW);$('autoB').textContent=autoW?(S.autoT!=null?'Oto · '+Math.ceil(S.autoT):'Oto ✓'):'Oto';
}
$('autoB').onclick=()=>{autoW=!autoW;LS.set('magmaOto',autoW);toast(autoW?'Otomatik dalga açık: dalga bitince 3 sn sonra sıradaki başlar':'Otomatik dalga kapalı');$('prev').dataset.k='';};
/* ---------- harita olayları ---------- */
/* dalga başında: dalga sırasında bir an meteor ya da heyelan */
function rollEventStart(){if(S.wave<3||S.daily&&S.wave<2||Math.random()>.33)return;S.ev={k:Math.random()<.55?'meteor':'heyelan',t:S.t+6+Math.random()*14};}
/* dalga bitince: kervan, göçmenler ya da gömü */
function rollEventClear(){if(S.wave<2||Math.random()>.35)return;const r=Math.random();
  if(r<.45)caravan();
  else if(r<.75){const n=2;for(let i=0;i<n;i++)addVill();snd('adim',.5,1.1,W);card({ic:'🧳',title:'Göçmenler geldi',text:'Volkandan kaçan '+n+' köylü köyüne katıldı. Odun ve taş daha çabuk gelecek.',time:6});}
  else{const g=40+S.wave*4;S.gold+=g;snd('para',.6,1);card({ic:'💰',title:'Gömü bulundu',text:'Köylüler eski bir sandık buldu: +'+g+' altın.',time:6});}
  ui(true);}
function caravan(){
  const offers=[
    ['40 altın → 35 odun + 35 taş',()=>{S.gold-=40;S.wood+=35;S.stone+=35;},()=>S.gold>=40],
    ['30 odun + 30 taş → 100 altın',()=>{S.wood-=30;S.stone-=30;S.gold+=100;},()=>S.wood>=30&&S.stone>=30],
    ['70 altın → bütün büyüler hazır',()=>{S.gold-=70;for(const k of SPK)S.spT[k]=0;},()=>S.gold>=70&&SPK.some(k=>S.spT[k]>0)]];
  const o=offers[Math.random()*offers.length|0];
  snd('para',.5,.8);
  card({ic:'🐫',title:'Tüccar kervanı',text:'Köyden bir kervan geçiyor, iyi bir takas öneriyor:',time:20,
    btns:[[o[0],()=>{if(!o[2]()){toast('Yeterli kaynak yok');return;}o[1]();snd('para',.6,1.2);toast('Takas yapıldı');S.trades=(S.trades||0)+1;ui(true);},o[2]],['Geç',null]]});
}
function stepEvents(dt){
  if(S.ev&&S.t>=S.ev.t){const k=S.ev.k;S.ev=null;if(k==='meteor')meteor();else landslide();}
  for(const m of S.meteors){m.t-=dt;if(m.t<=0&&!m.hit){m.hit=1;meteorHit(m);}}
  S.meteors=S.meteors.filter(m=>m.t>-1.2);
}
function meteor(){
  /* çimenli, köyden uzak bir yere düşer */
  let x,y;for(let i=0;i<30;i++){x=T*(3+Math.random()*(VC-6));y=T*(1.5+Math.random()*(ROWS-3));const[q]=nearPath(x,y);if(q>T*.9)break;}
  S.meteors.push({x,y,t:2.2,R:T*1.25});toast('☄ Gökten bir meteor düşüyor!');snd('ruzgar',.6,.5,x);
}
function meteorHit(m){
  const{x,y,R}=m;S.shake=.45;S.flash=Math.max(S.flash||0,.12);snd('bomba',.9,.55,x);snd('gurleme',.6,.7,x);
  for(const u of S.units)if(!u.dead&&Math.hypot(u.x-x,u.y-y)<R)damage(u,60);
  for(const e of S.mons)if(seen(e)&&Math.hypot(e.x-x,e.y-y)<R)hurtUnit(e,120);
  for(const t of S.towers)if(t.hp>0&&Math.hypot(t.x-x,t.y-y)<R)t.hp=Math.max(1,t.hp-35);
  E.fillStyle='rgba(30,20,14,.55)';circ(E,x,y,R*.75);E.fillStyle='rgba(60,40,28,.5)';circ(E,x,y,R*.45);
  for(let i=0;i<30;i++){const a=Math.random()*6.28,v=80+Math.random()*200;part({t:i%3?'dot':'flame',x,y,vx:Math.cos(a)*v,vy:Math.sin(a)*v*.7-40,c:i%2?'#5b4232':'#ffb03a',r:2+Math.random()*3,life:.8});}
  for(let i=0;i<3;i++)part({t:'ring',x,y,r:R*(.5+i*.35),life:.5+i*.15,c:i%2?'#ffd34d':'#ff7a2a'});
  S.stone+=20;txt(x,y-30,'+20 taş','#d8d0c8');card({ic:'☄',title:'Meteor düştü',text:'Çarptığı yerdeki herkes hasar aldı. Köylüler göktaşından 20 taş çıkardı.',time:5});ui(true);
}
function landslide(){
  const L=LEN*(.3+Math.random()*.45),i=Math.round(L/WS),p=PP[Math.min(NS-1,i)];
  S.dams.push({d:i*WS,x:p[0],y:p[1],nx:p[2],ny:p[3],t:10,max:10,up:0});S.shake=.35;snd('tas',.8,.6,p[0]);snd('yumruk',.6,.5,p[0]);
  for(let j=0;j<26;j++)part({x:p[0]+(Math.random()-.5)*60,y:p[1]-40+(Math.random()-.5)*30,vx:(Math.random()-.5)*90,vy:40+Math.random()*80,c:j%2?'#6b4a2c':'#8a7d70',r:2+Math.random()*2.5,life:.8});
  card({ic:'⛰',title:'Heyelan!',text:'Yamaçtan kayan kayalar lav yolunu 10 saniye kesti.',time:5});
}
function drawEvents(g){
  for(const m of S.meteors){
    if(m.t>0){const k=1-m.t/2.2,pu=.5+.5*Math.sin(S.t*14);
      g.strokeStyle='rgba(255,70,30,'+(.4+.4*pu)+')';g.lineWidth=3;g.setLineDash([10,7]);g.beginPath();g.arc(m.x,m.y,m.R,0,6.28);g.stroke();g.setLineDash([]);
      g.fillStyle='rgba(255,60,20,'+(.08+.1*k)+')';circ(g,m.x,m.y,m.R);
      const sx=m.x+420*(1-k),sy=m.y-620*(1-k);
      g.globalCompositeOperation='lighter';g.strokeStyle='rgba(255,150,50,.6)';g.lineWidth=10;g.lineCap='round';g.beginPath();g.moveTo(sx+90,sy-130);g.lineTo(sx,sy);g.stroke();
      g.drawImage(GLOWC,sx-34,sy-34,68,68);g.globalCompositeOperation='source-over';g.lineCap='butt';
      g.fillStyle='#3a2a22';circ(g,sx,sy,11);g.fillStyle='#ffb03a';circ(g,sx-3,sy-3,5);
      if(Math.random()<.6)part({t:'flame',x:sx+(Math.random()-.5)*10,y:sy,vx:40,vy:-60,r:2+Math.random()*2,life:.4});}
    else{g.globalCompositeOperation='lighter';g.globalAlpha=Math.max(0,1+m.t);g.drawImage(GLOWC,m.x-m.R,m.y-m.R*.7,m.R*2,m.R*1.4);g.globalAlpha=1;g.globalCompositeOperation='source-over';}
  }
}
