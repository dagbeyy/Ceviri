/* Arayüz */
/* ---------- arayüz ---------- */
const chips=$('chips');
chips.innerHTML=KEYS.map((k,i)=>`<button class="chip" data-k="${k}" title="${TD[k].ad}, ${TD[k].cost} altın (${i+1})" aria-label="${TD[k].ad}"><kbd>${i+1}</kbd><canvas width="76" height="76"></canvas><small>${TD[k].cost}</small></button>`).join('');
for(const b of chips.children){const g=b.querySelector('canvas').getContext('2d');g.scale(1.45,1.45);b.icon=()=>{g.clearRect(0,0,60,60);drawTower(g,26,24,b.dataset.k,1,-.6,performance.now()/400,0);};b.icon();}
const uchips=$('uchips');
uchips.innerHTML=UKEYS.map((k,i)=>`<button class="chip" data-u="${k}" title="${UD[k].ad}, ${UD[k].cost} altın (${UKB[i]})" aria-label="${UD[k].ad} çağır"><kbd>${UKB[i]}</kbd><canvas width="88" height="88"></canvas><small>${UD[k].cost}</small></button>`).join('');
for(const b of uchips.children){const k=b.dataset.u,g=b.querySelector('canvas').getContext('2d');
  b.icon=()=>{if(!ok('b_'+k))return false;g.clearRect(0,0,88,88);g.drawImage(IMG['b_'+k],0,0,96,96,-4,0,96,96);return true;};
  if(!b.icon())IMG['b_'+k].addEventListener('load',b.icon);}
uchips.addEventListener('click',e=>{const b=e.target.closest('.chip');if(b)buyUnit(b.dataset.u);});
/* kahraman ve set kutuları */
const xchips=$('xchips');
xchips.innerHTML=`<button class="chip" id="chH" title="Kahraman, 150 altın (8)" aria-label="Kahraman"><kbd>8</kbd><canvas width="88" height="88"></canvas><small id="chHs">150</small></button><button class="chip" id="chW" title="Set çek, ${WD[1].cost} altın (9)" aria-label="Set çek"><kbd>9</kbd><canvas width="88" height="88"></canvas><small>${WD[1].cost}</small></button><button class="chip" id="chC" title="Lav kanalı kaz, ${CD[1].cost} altın (O)" aria-label="Lav kanalı"><kbd>O</kbd><canvas width="88" height="88"></canvas><small>${CD[1].cost}</small></button><button class="chip" id="chV" title="Köy binaları ve pazar (V)" aria-label="Köy binaları"><kbd>V</kbd><canvas width="88" height="88"></canvas><small>Köy</small></button>`;
{const hc=$('chH').querySelector('canvas').getContext('2d'),wc=$('chW').querySelector('canvas').getContext('2d');
 window.heroChip=()=>{const k=HK(),sh=SHEET[k];$('chH').title=UD[k].ad+', '+UD[k].cost+' altın (8)';$('chH').setAttribute('aria-label',UD[k].ad);
   if(!sh)return setTimeout(heroChip,300);hc.clearRect(0,0,88,88);if(k==='kahraman')hc.drawImage(sh,0,128*4*1,128,128,-14,-12,116,116);else hc.drawImage(sh,0,96*4,96,96,-8,-4,104,104);};heroChip();
 const wi=()=>{if(!ok('b_set'))return setTimeout(wi,300);wc.clearRect(0,0,88,88);wc.drawImage(IMG.b_set,256,40,128,170,8,2,72,96);};wi();}
$('chH').onclick=heroBtn;$('chW').onclick=wallMode;$('chC').onclick=chanMode;$('chV').onclick=villMode;
{const g=$('chV').querySelector('canvas').getContext('2d');g.translate(44,50);g.fillStyle='#f2e2c4';g.fillRect(-22,-8,44,30);g.fillStyle='#c8321e';g.beginPath();g.moveTo(-28,-6);g.lineTo(0,-30);g.lineTo(28,-6);g.fill();g.fillStyle='#6a4022';g.fillRect(-6,8,12,14);g.fillStyle='#8fd3ff';g.fillRect(-18,0,8,8);g.fillRect(10,0,8,8);}
/* telefonda ordu tepsisi: asker, kahraman, set, kanal ve köy kutuları tek düğmede */
{const g=$('armyB').querySelector('canvas').getContext('2d');const f=()=>{if(!SHEET.sovalye||!SHEET.okcu)return setTimeout(f,300);g.drawImage(SHEET.okcu,0,0,96,96,6,-6,80,80);g.drawImage(SHEET.sovalye,0,0,96,96,-16,0,90,90);};f();}
$('armyB').onclick=()=>{const a=$('app');a.style.setProperty('--bh',$('bar').offsetHeight+'px');a.classList.toggle('tray');};
function uchipCost(){for(const b of uchips.children)b.querySelector('small').textContent=ucost(b.dataset.u);}
{const g=$('chC').querySelector('canvas').getContext('2d');g.translate(44,48);g.lineCap='round';g.strokeStyle='#3b2a1e';g.lineWidth=14;g.beginPath();g.moveTo(-34,-22);g.lineTo(8,6);g.stroke();g.strokeStyle='#ff7a1a';g.lineWidth=6;g.stroke();
 g.fillStyle='#5d5048';g.beginPath();g.ellipse(14,12,24,17,0,0,6.28);g.fill();g.fillStyle='#ff8a2a';g.beginPath();g.ellipse(14,12,17,11,0,0,6.28);g.fill();g.fillStyle='#ffd34d';g.beginPath();g.ellipse(10,9,7,4,0,0,6.28);g.fill();}
const cache={};
function set(id,v){if(cache[id]!==v){cache[id]=v;$(id).textContent=v;}}
function ui(full){
  set('lives',String(S.lives));set('gold',String(Math.floor(S.gold)));set('wave',S.wave+(S.endless?' / ∞':'/'+MAXW));
  for(const b of chips.children){b.classList.toggle('on',S.build===b.dataset.k);b.classList.toggle('poor',S.gold<tcost(b.dataset.k));}
  const alive=S.units.filter(u=>!u.dead&&!u.hero),su=S.units.filter(u=>!u.dead&&u.sel);
  {const h=heroAlive();$('chH').classList.toggle('poor',!h&&(S.heroLv?true:S.gold<UD[HK()].cost));$('chH').classList.toggle('on',!!(h&&h.sel));
   set('chHs',h?'Sv '+S.heroLv:S.heroLv?Math.ceil(S.heroT)+' sn':String(UD[HK()].cost));$('chW').classList.toggle('on',S.wallMode);$('chW').classList.toggle('poor',!canPay(WD[1]));$('chC').classList.toggle('on',S.chanMode);$('chC').classList.toggle('poor',S.gold<CD[1].cost||S.chans.length>=MAXC);}
  set('wood',String(S.wood|0));set('stone',String(S.stone|0));spellUI();
  for(const b of uchips.children)b.classList.toggle('poor',S.gold<ucost(b.dataset.u)||alive.length>=MAXU);
  $('chV').classList.toggle('on',S.villP);$('pause').classList.toggle('on',S.paused);
  set('ucount',alive.length+'/'+MAXU);
  $('next').disabled=S.over||!S.started||(S.wave>=MAXW&&!S.endless);
  {const cm=$('app').classList.contains('cmp'),nx=S.active&&(S.enemies.length||S.mons.length);set('next',nx?(cm?'Sonraki +15':'Sonraki dalga +15'):(cm?'Dalga ▶':'Dalgayı başlat'));}
  set('pause',S.paused?'Devam':'Duraklat');
  set('spd',S.speed+'x');
  {let c=0;for(const t of S.towers)c+=repCost(t);$('fix').hidden=!c;if(c)set('fix','Hepsini onar · '+c);}
  const key=(S.sel?'s'+S.towers.indexOf(S.sel)+S.sel.k+S.sel.lv+'p'+(S.sel.sp||0)+(S.gold>=specCost(S.sel))+(S.merging?'m':'')+S.towers.length+(S.sel.aim?'a':'')+'h'+Math.ceil(S.sel.hp/5)+(S.gold>=repCost(S.sel)):'')+'|'+S.build+'|'+!!S.aiming+'|'+(S.sel?S.gold>=upCost(S.sel):'')+'|w'+(S.selW?S.selW.lv+':'+Math.ceil(S.selW.hp/S.selW.max*20)+':'+(S.gold>=wallRep(S.selW))+(WD[S.selW.lv+1]?canPay(WD[S.selW.lv+1]):''):'')+'|c'+(S.selC?S.chans.indexOf(S.selC)+':'+S.selC.lv+':'+Math.round(S.selC.fill/20)+(CD[S.selC.lv+1]?S.gold>=CD[S.selC.lv+1].cost:''):'')+S.chanMode+'|s'+S.spell+'|v'+(S.villP?BKEYS.map(k=>S.bld[k]?S.bld[k]+(k==='sovalye'&&canPay(KALE2)?'+':''):canPay(BD[k])?'c':0).join('')+TRADE.map(t=>S[t[0]]>=t[1]?1:0).join(''):'')+S.wallMode+'|h'+S.heroLv+':'+S.heroPick+':'+Math.ceil(S.howlT||0)+':'+(S.heroLv<HMAX&&S.gold>=HUP[S.heroLv])+'|u'+su.map(u=>u.k[0]+(u.hold?'h':'')+(u.wood?'w':'')+(u.kills||0)+Math.ceil(u.hp/u.max*10)).join('');
  if(!full&&cache.info===key)return;cache.info=key;
  const info=$('info');
  if(S.sel){
    const t=S.sel,s=st(t),d=TD[t.k],uc=upCost(t),f=d.b==='spray'||d.b==='aura';
    const evo=d.ev?`<p class="evo">Evrim: <b>${TD[d.from[0]].ad}</b> + <b>${TD[d.from[1]].ad}</b></p>`
      :`<p class="evo">${t.lv<3?'3. seviyede':'Şimdi'} yanındaki başka bir 3. seviye taretle birleşebilir: ${KEYS.map(o=>'+'+SHORT[o]+' = <b>'+TD[recipe(t.k,o)].ad+'</b>').join(', ')}</p>`;
    const spec=!d.ev&&t.lv>=3&&!t.sp?`<p class="evo keep" style="margin-top:6px">Ya <b>uzmanlaş</b> (${specCost(t)} altın) ya da birleştir:</p><div class="btns perks">${SPEC[t.k].map((p,i)=>`<button class="b ice" id="sp${i}" ${S.gold<specCost(t)?'disabled':''}><b>${p[0]}</b><small>${p[1]}</small></button>`).join('')}</div>`:t.sp?`<p class="evo">Uzmanlık: <b>${specName(t)}</b> · ${SPEC[t.k][t.sp-1][1]}</p>`:'';
    info.innerHTML=`<h3>${d.ad} · ${d.ev?'Evrimleşmiş':t.sp?specName(t):'Seviye '+t.lv}</h3><p class="${S.aiming||S.merging?'keep':''}">${S.aiming?'Haritada vurulacak bölgeye dokun. Bölge menzilin dışına taşamaz.':S.merging?'Parlayan komşu tarete dokun. Üstünde çıkacak taret görünüyor.':d.desc}</p>
    <p class="keep mini">Hasar <b>${Math.round(s.dmg)}${f?'/sn':''}</b> · Menzil <b>${(s.range/T).toFixed(1)}</b> · Sağlık <b class="${t.hp<50?'hp':''}">${Math.ceil(t.hp)}</b>${t.aim?' · Bölge':''}</p>
    <div class="rows"><span>Hasar</span><b>${Math.round(s.dmg)}${f?'/sn':''}</b><span>Menzil</span><b>${(s.range/T).toFixed(1)} kare</b><span>Hedef</span><b>${t.aim?'Seçili bölge':'En öndeki magma'}</b><span>${f?'Su':'Atış'}</span><b>${f?'Sürekli':s.rate.toFixed(2)+' sn'}</b><span>Sağlık</span><b class="${t.hp<50?'hp':''}">${Math.ceil(t.hp)}/100${t.hp<=0?' · yandı':t.hp<50?' · yavaş':''}</b></div>
    <div class="btns"><button class="b aim" id="aimB">${S.aiming?'Vazgeç':'Hedef'}</button>${t.aim?'<button class="b" id="clrB">Hedefi kaldır</button>':''}${d.ev?'':`<button class="b ice" id="up" ${!uc||S.gold<uc?'disabled':''}>${uc?'Yükselt · '+uc:'En üst seviye'}</button>`}${d.ev||t.lv<3||t.sp?'':`<button class="b aim" id="mrg">${S.merging?'Vazgeç':'Birleştir'}</button>`}<button class="b" id="sell">Sat · ${sellVal(t)}</button></div>
    ${spec}${t.sp?'':evo}
    ${t.hp<100?`<div class="btns" style="margin-top:5px"><button class="b go" id="rep" ${S.gold<repCost(t)?'disabled':''}>Onar · ${repCost(t)}</button></div>`:''}`;
    if($('sp0')){$('sp0').onclick=()=>specialize(0);$('sp1').onclick=()=>specialize(1);}
    if($('up'))$('up').onclick=upgrade;if($('mrg'))$('mrg').onclick=mergeMode;$('sell').onclick=sell;$('aimB').onclick=aimMode;if($('rep'))$('rep').onclick=repairSel;
    if(t.aim)$('clrB').onclick=()=>{t.aim=null;S.aiming=null;ui(true);};
    addX();info.hidden=false;
  }else if(S.selW){info.innerHTML=wallPanel();wallBind();addX();info.hidden=false;
  }else if(S.villP){info.innerHTML=villPanel();villBind();addX();info.hidden=false;
  }else if(S.selC){info.innerHTML=chanPanel();chanBind();addX();info.hidden=false;
  }else if(S.chanMode){info.innerHTML=`<h3>Lav kanalı · ${CD[1].cost} altın</h3><p class="keep">Lav yolunun 1-2 kare yanındaki turuncu kesikli karelerden birine dokun. Kanal, geçen magmanın bir kısmını yandaki çukura saptırır.</p><p style="margin:0">Çukurdaki lav soğudukça taş verir. En fazla ${MAXC} kanal.</p>`;addX();info.hidden=false;
  }else if(S.spell){const d=SP[S.spell];info.innerHTML=`<h3>${d.ic} ${d.ad}</h3><p class="keep">${d.desc}</p><p style="margin:0">Vazgeçmek için düğmeye tekrar dokun.</p>`;addX();info.hidden=false;
  }else if(S.wallMode){info.innerHTML=`<h3>Set çek · ${costTxt(WD[1])}</h3><p class="keep">Köyün önündeki sarı kesikli yerlerden birine dokun. Canavarlar seti kırmadan o eve geçemez; lav girişindeki set köye ulaşan lavı karşılar.</p><p style="margin:0">Sonra sete dokunup taş duvara ve kale duvarına geliştirebilirsin.</p>`;addX();info.hidden=false;
  }else if(S.build){
    const d=TD[S.build];
    info.innerHTML=`<h3>${d.ad} · ${d.cost} altın</h3><p>${d.desc}</p><p class="keep" style="margin:0">Kurmak için çimenlere dokun. Vazgeçmek için kutuya tekrar dokun ya da <kbd>Esc</kbd>.</p>`;
    addX();info.hidden=false;
  }else if(su.length){
    const by={};for(const u of su)by[u.k]=(by[u.k]||0)+1;
    info.innerHTML=`<h3>${su.length===1&&su[0].hero?UD[su[0].k].ad:su.length+' asker seçili'}</h3><div class="units">${UKEYS.filter(k=>by[k]).map(k=>`<span>${by[k]} ${UD[k].ad}</span>`).join('')}</div>
    ${su.length===1&&!su[0].hero?`<p class="rank keep">${RANKS[su[0].rank||0][1]} · ${su[0].kills||0} canavar${(su[0].rank||0)<RANKS.length-1?' · terfiye '+(RANKS[(su[0].rank||0)+1][0]-(su[0].kills||0)):''}</p>`:su.some(u=>u.rank&&!u.hero)?`<p class="rank keep">${su.filter(u=>u.rank).length} rütbeli asker</p>`:''}
    ${su.some(u=>u.wood)?`<p class="wood">${su.length>1?su.filter(u=>u.wood).length+' asker ':''}Ormanda: %25 az hasar alır, canavarlardan gizlenir, ilk vuruşu pusu (2 kat)${su.some(u=>u.wood&&UD[u.k].ranged)?', okçu menzili +%30':''}.</p>`:''}
    <p>${su.every(u=>u.hold)?'Nöbette: yerinden ayrılmaz, menzile gireni vurur. ':''}Gideceği yere ya da saldıracağı canavara dokun.</p>
    ${su.some(u=>u.hero)?heroPanel():''}
    <div class="btns"><button class="b ${su.every(u=>u.hold)?'go':''}" id="uhold">${su.every(u=>u.hold)?'Serbest bırak':'Sabit dur'}</button><button class="b" id="uall">Hepsini seç</button></div>`;
    $('uhold').onclick=holdSel;$('uall').onclick=()=>selectAll();heroBind();
    addX();info.hidden=false;
  }else info.hidden=true;
}
/* panel kısa açılır; "i" düğmesi açıklamaları ve ayrıntıları gösterir (tercih hatırlanır) */
let infoMore=false;try{infoMore=localStorage.getItem('magmaAyrinti')==='1'}catch(e){}
function addX(){const i=$('info');i.insertAdjacentHTML('afterbegin','<button class="x" id="px" aria-label="Kapat">×</button><button class="x i" id="pi" aria-label="Ayrıntılar" title="Ayrıntılar">i</button>');$('px').onclick=clearSel;
  i.classList.toggle('more',infoMore);$('pi').classList.toggle('on',infoMore);
  $('pi').onclick=()=>{infoMore=!infoMore;try{localStorage.setItem('magmaAyrinti',infoMore?'1':'0')}catch(e){}i.classList.toggle('more',infoMore);$('pi').classList.toggle('on',infoMore);};}
function drawMaps(){
  contBtn();achList();menuExtra();encList();
  const box=$('maps');
  if(!mapOpen(pickMap))pickMap=0;
  box.innerHTML=MAPS.map((m,i)=>{const op=mapOpen(i),n=starsOf(i,RUN.diff);return`<button class="map${i===pickMap?' on':''}${op?'':' lock'}" data-i="${i}"><canvas width="192" height="120"></canvas><b>${op?'':'🔒 '}${m.ad}</b><em class="st">${[1,2,3].map(k=>k<=n?'★':'☆').join('')}</em><small>${op?m.zor+' · Rekor: '+(getBest(i)?'dalga '+getBest(i)+(getScore(i)?' · '+getScore(i)+' puan':''):'yok'):'Önceki haritayı kazan'}</small></button>`;}).join('');
  [...box.children].forEach((b,i)=>{
    const g=b.querySelector('canvas').getContext('2d'),k=192/W,P=spline(MAPS[i].cp),cp=MAPS[i].cp;
    g.fillStyle='#58a646';g.fillRect(0,0,192,120);
    g.fillStyle='#6db35a';g.fillRect(VC*T*k,0,T*k,120);
    g.lineJoin=g.lineCap='round';
    g.strokeStyle='#7a5a3a';g.lineWidth=T*.98*k;g.beginPath();P.forEach((p,j)=>j?g.lineTo(p[0]*k,p[1]*k):g.moveTo(p[0]*k,p[1]*k));g.stroke();
    g.strokeStyle='#ff6a1f';g.lineWidth=T*.35*k;g.stroke();
    g.fillStyle='#c2361b';g.beginPath();g.ellipse(0,cp[0][1]*T*k,T*k,T*1.4*k,0,0,6.28);g.fill();
    g.fillStyle='#d94b3d';for(const y of HROWS)if(Math.abs(y-cp[cp.length-1][1])>1.1)g.fillRect((VC+.3)*T*k,(y-.3)*T*k,4,4);
  });
}
$('maps').addEventListener('click',e=>{const b=e.target.closest('.map');if(!b)return;if(!mapOpen(+b.dataset.i)){toast('Bu harita önceki haritayı kazanınca açılır');return;}pickMap=+b.dataset.i;try{localStorage.setItem('magmaHarita',pickMap)}catch(e){}
  for(const c of $('maps').children)c.classList.toggle('on',c===b);});
function upgrade(){const t=S.sel;if(!t)return;const c=upCost(t);if(!c||S.gold<c){toast(c?'Yeterli altın yok':'Zaten en üst seviye');return;}S.gold-=c;t.spent+=c;t.lv++;part({t:'ring',x:t.x,y:t.y,r:30,life:.4,c:'#ffd34d'});snd('tik',.5,1.3);ui(true);}
function specialize(i){const t=S.sel;if(!t||t.sp||t.lv<3||TD[t.k].ev)return;const c=specCost(t);if(S.gold<c){toast('Yeterli altın yok');return;}
  S.gold-=c;t.spent+=c;t.sp=i+1;S.merging=null;
  for(let k=0;k<3;k++)part({t:'ring',x:t.x,y:t.y,r:26+k*14,life:.45+k*.12,c:i?'#ffb03a':'#9be7ff'});
  txt(t.x,t.y-34,specName(t)+'!','#ffd34d');toast('Uzmanlık: '+specName(t));snd('evrim',.6,1.2,t.x);ui(true);}
function sell(){const t=S.sel;if(!t)return;noteTower(t);S.gold+=sellVal(t);S.towers=S.towers.filter(o=>o!==t);S.sel=null;S.aiming=null;S.merging=null;ui(true);}
function canMerge(a,b){return a!==b&&!a.sp&&!b.sp&&!TD[a.k].ev&&!TD[b.k].ev&&a.lv>=3&&b.lv>=3&&a.hp>0&&b.hp>0&&Math.abs(a.cx-b.cx)<=1&&Math.abs(a.cy-b.cy)<=1;}
function mergeMode(){
  const t=S.sel;if(!t)return;
  if(S.merging){S.merging=null;ui(true);return;}
  if(TD[t.k].ev){toast('Bu taret zaten evrimleşmiş');return;}
  if(t.lv<3){toast('Birleştirmek için önce 3. seviyeye yükselt');return;}
  if(t.hp<=0){toast('Önce taretini onar');return;}
  if(!S.towers.some(o=>canMerge(t,o))){toast('Yanında 3. seviye, sağlam bir taret yok');return;}
  S.merging=t;S.aiming=null;toast('Birleştirilecek komşu tarete dokun');ui(true);
}
function merge(a,b){
  const k=recipe(a.k,b.k);
  a.dm=(a.dm||0)+(b.dm||0);a.k=k;a.lv=1;a.spent+=b.spent;a.hp=100;a.cd=0;a.n=0;a.on=false;
  S.towers=S.towers.filter(o=>o!==b);
  S.merging=null;S.sel=a;S.aiming=null;
  for(let i=0;i<3;i++)part({t:'ring',x:a.x,y:a.y,r:34+i*16,life:.45+i*.15,c:i%2?'#b78cff':'#ffd34d'});
  for(let i=0;i<26;i++){const q=Math.random()*6.28,v=60+Math.random()*140;part({x:a.x,y:a.y,vx:Math.cos(q)*v,vy:Math.sin(q)*v,c:i%3?'#ffd34d':'#ffffff',r:2+Math.random()*2.5,life:.7});}
  part({x:b.x,y:b.y,vx:(a.x-b.x)*3,vy:(a.y-b.y)*3,c:'#ffd34d',r:7,life:.3});
  txt(a.x,a.y-34,TD[k].ad+'!','#ffd34d');toast('Evrim: '+TD[k].ad);snd('evrim',.7,1,a.x);
  ui(true);
}
function aimMode(){if(!S.sel)return;S.merging=null;S.aiming=S.aiming?null:S.sel;if(S.aiming)toast('Vurulacak bölgeye dokun');ui(true);}
function pick(k){if(isMod('su')&&k!=='su'&&S.build!==k){toast('Bugünün kuralı: sadece su taretleri');return;}S.villP=false;S.build=S.build===k?null:k;S.sel=null;S.selW=null;S.wallMode=false;S.selC=null;S.chanMode=false;S.spell=null;if(S.build)for(const u of S.units)u.sel=false;S.aiming=null;S.merging=null;ui(true);}
function clearSel(){S.villP=false;for(const u of S.units)u.sel=false;S.selW=null;S.wallMode=false;S.selC=null;S.chanMode=false;S.spell=null;S.build=null;S.sel=null;S.aiming=null;S.merging=null;ui(true);}

/* telefon dik tutulunca oyun 90° döndürülür (ROT): dokunma noktası oyunun kendi koordinatına çevrilir */
let ROT=false;
const cpos=e=>ROT?[e.clientY,innerWidth-e.clientX]:[e.clientX,e.clientY];
function world(ev){const p=cpos(ev);return[(p[0]-ox)/sc,(p[1]-oy)/sc];}
