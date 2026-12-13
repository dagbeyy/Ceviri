/* Arayüz */
/* ---------- arayüz ---------- */
const chips=$('chips');
chips.innerHTML=KEYS.map((k,i)=>`<button class="chip" data-k="${k}" title="${TD[k].ad}, ${TD[k].cost} altın (${i+1})" aria-label="${TD[k].ad}"><kbd>${i+1}</kbd><canvas width="76" height="76"></canvas><small>${TD[k].cost}</small></button>`).join('');
for(const b of chips.children){const g=b.querySelector('canvas').getContext('2d');g.scale(1.45,1.45);b.icon=()=>{g.clearRect(0,0,60,60);drawTower(g,26,24,b.dataset.k,1,-.6,performance.now()/400,0);};b.icon();}
const uchips=$('uchips');
uchips.innerHTML=UKEYS.map((k,i)=>`<button class="chip" data-u="${k}" title="${UD[k].ad}, ${UD[k].cost} altın (${i+5})" aria-label="${UD[k].ad} çağır"><kbd>${i+5}</kbd><canvas width="88" height="88"></canvas><small>${UD[k].cost}</small></button>`).join('');
for(const b of uchips.children){const k=b.dataset.u,g=b.querySelector('canvas').getContext('2d');
  b.icon=()=>{if(!ok('b_'+k))return false;g.clearRect(0,0,88,88);g.drawImage(IMG['b_'+k],0,0,96,96,-4,0,96,96);return true;};
  if(!b.icon())IMG['b_'+k].addEventListener('load',b.icon);}
uchips.addEventListener('click',e=>{const b=e.target.closest('.chip');if(b)buyUnit(b.dataset.u);});
const cache={};
function set(id,v){if(cache[id]!==v){cache[id]=v;$(id).textContent=v;}}
function ui(full){
  set('lives',String(S.lives));set('gold',String(Math.floor(S.gold)));set('wave',S.wave+'/'+MAXW);
  for(const b of chips.children){b.classList.toggle('on',S.build===b.dataset.k);b.classList.toggle('poor',S.gold<TD[b.dataset.k].cost);}
  const alive=S.units.filter(u=>!u.dead),su=alive.filter(u=>u.sel);
  for(const b of uchips.children)b.classList.toggle('poor',S.gold<UD[b.dataset.u].cost||alive.length>=MAXU);
  set('ucount',alive.length+'/'+MAXU);
  $('next').disabled=S.over||!S.started||S.wave>=MAXW;
  set('next',S.active&&(S.enemies.length||S.mons.length)?'Sonraki dalga +15':'Dalgayı başlat');
  set('pause',S.paused?'Devam':'Duraklat');
  set('spd',S.speed+'x');
  {let c=0;for(const t of S.towers)c+=repCost(t);$('fix').hidden=!c;if(c)set('fix','Hepsini onar · '+c);}
  const key=(S.sel?'s'+S.towers.indexOf(S.sel)+S.sel.k+S.sel.lv+(S.merging?'m':'')+S.towers.length+(S.sel.aim?'a':'')+'h'+Math.ceil(S.sel.hp/5)+(S.gold>=repCost(S.sel)):'')+'|'+S.build+'|'+!!S.aiming+'|'+(S.sel?S.gold>=upCost(S.sel):'')+'|u'+su.map(u=>u.k[0]+(u.hold?'h':'')+(u.wood?'w':'')+(u.kills||0)+Math.ceil(u.hp/u.max*10)).join('');
  if(!full&&cache.info===key)return;cache.info=key;
  const info=$('info');
  if(S.sel){
    const t=S.sel,s=st(t),d=TD[t.k],uc=upCost(t),f=d.b==='spray'||d.b==='aura';
    const evo=d.ev?`<p class="evo">Evrim: <b>${TD[d.from[0]].ad}</b> + <b>${TD[d.from[1]].ad}</b></p>`
      :`<p class="evo">${t.lv<3?'3. seviyede':'Şimdi'} yanındaki başka bir 3. seviye taretle birleşebilir: ${KEYS.map(o=>'+'+SHORT[o]+' = <b>'+TD[recipe(t.k,o)].ad+'</b>').join(', ')}</p>`;
    info.innerHTML=`<h3>${d.ad} · ${d.ev?'Evrimleşmiş':'Seviye '+t.lv}</h3><p>${S.aiming?'Haritada vurulacak bölgeye dokun. Bölge menzilin dışına taşamaz.':S.merging?'Parlayan komşu tarete dokun. Üstünde çıkacak taret görünüyor.':d.desc}</p>
    <div class="rows"><span>Hasar</span><b>${Math.round(s.dmg)}${f?'/sn':''}</b><span>Menzil</span><b>${(s.range/T).toFixed(1)} kare</b><span>Hedef</span><b>${t.aim?'Seçili bölge':'En öndeki magma'}</b><span>${f?'Su':'Atış'}</span><b>${f?'Sürekli':s.rate.toFixed(2)+' sn'}</b><span>Sağlık</span><b class="${t.hp<50?'hp':''}">${Math.ceil(t.hp)}/100${t.hp<=0?' · yandı':t.hp<50?' · yavaş':''}</b></div>
    <div class="btns"><button class="b aim" id="aimB">${S.aiming?'Vazgeç':'Hedef bölgesi'}</button>${t.aim?'<button class="b" id="clrB">Hedefi kaldır</button>':''}</div>
    <div class="btns" style="margin-top:6px">${d.ev?'':`<button class="b ice" id="up" ${!uc||S.gold<uc?'disabled':''}>${uc?'Yükselt · '+uc:'En üst seviye'}</button>`}${d.ev||t.lv<3?'':`<button class="b aim" id="mrg">${S.merging?'Vazgeç':'Birleştir'}</button>`}<button class="b" id="sell">Sat · ${sellVal(t)}</button></div>
    ${evo}
    ${t.hp<100?`<div class="btns" style="margin-top:6px"><button class="b go" id="rep" ${S.gold<repCost(t)?'disabled':''}>Onar · ${repCost(t)}</button></div>`:''}`;
    if($('up'))$('up').onclick=upgrade;if($('mrg'))$('mrg').onclick=mergeMode;$('sell').onclick=sell;$('aimB').onclick=aimMode;if($('rep'))$('rep').onclick=repairSel;
    if(t.aim)$('clrB').onclick=()=>{t.aim=null;S.aiming=null;ui(true);};
    addX();info.hidden=false;
  }else if(S.build){
    const d=TD[S.build];
    info.innerHTML=`<h3>${d.ad} · ${d.cost} altın</h3><p>${d.desc}</p><p style="margin:0">Kurmak için çimenlere dokun. Vazgeçmek için kutuya tekrar dokun ya da <kbd>Esc</kbd>.</p>`;
    addX();info.hidden=false;
  }else if(su.length){
    const by={};for(const u of su)by[u.k]=(by[u.k]||0)+1;
    info.innerHTML=`<h3>${su.length} asker seçili</h3><div class="units">${UKEYS.filter(k=>by[k]).map(k=>`<span>${by[k]} ${UD[k].ad}</span>`).join('')}</div>
    ${su.length===1?`<p class="rank">${RANKS[su[0].rank||0][1]} · ${su[0].kills||0} canavar${(su[0].rank||0)<RANKS.length-1?' · terfiye '+(RANKS[(su[0].rank||0)+1][0]-(su[0].kills||0)):''}</p>`:su.some(u=>u.rank)?`<p class="rank">${su.filter(u=>u.rank).length} rütbeli asker</p>`:''}
    ${su.some(u=>u.wood)?`<p class="wood">${su.length>1?su.filter(u=>u.wood).length+' asker ':''}Ormanda: %25 az hasar alır, canavarlardan gizlenir, ilk vuruşu pusu (2 kat)${su.some(u=>u.wood&&UD[u.k].ranged)?', okçu menzili +%30':''}.</p>`:''}
    <p>${su.every(u=>u.hold)?'Nöbette: yerinden ayrılmaz, menzile gireni vurur. ':''}Gideceği yere ya da saldıracağı canavara dokun.</p>
    <div class="btns"><button class="b ${su.every(u=>u.hold)?'go':''}" id="uhold">${su.every(u=>u.hold)?'Serbest bırak':'Sabit dur'}</button><button class="b" id="uall">Hepsini seç</button></div>`;
    $('uhold').onclick=holdSel;$('uall').onclick=()=>selectAll();
    addX();info.hidden=false;
  }else info.hidden=true;
}
function addX(){const i=$('info');i.insertAdjacentHTML('afterbegin','<button class="x" id="px" aria-label="Kapat">×</button>');$('px').onclick=clearSel;}
function drawMaps(){
  const box=$('maps');
  box.innerHTML=MAPS.map((m,i)=>`<button class="map${i===pickMap?' on':''}" data-i="${i}"><canvas width="192" height="120"></canvas><b>${m.ad}</b><small>${m.zor} · Rekor: ${getBest(i)?'dalga '+getBest(i):'yok'}</small></button>`).join('');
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
$('maps').addEventListener('click',e=>{const b=e.target.closest('.map');if(!b)return;pickMap=+b.dataset.i;try{localStorage.setItem('magmaHarita',pickMap)}catch(e){}
  for(const c of $('maps').children)c.classList.toggle('on',c===b);});
function upgrade(){const t=S.sel;if(!t)return;const c=upCost(t);if(!c||S.gold<c){toast(c?'Yeterli altın yok':'Zaten en üst seviye');return;}S.gold-=c;t.spent+=c;t.lv++;part({t:'ring',x:t.x,y:t.y,r:30,life:.4,c:'#ffd34d'});snd('tik',.5,1.3);ui(true);}
function sell(){const t=S.sel;if(!t)return;S.gold+=sellVal(t);S.towers=S.towers.filter(o=>o!==t);S.sel=null;S.aiming=null;S.merging=null;ui(true);}
function canMerge(a,b){return a!==b&&!TD[a.k].ev&&!TD[b.k].ev&&a.lv>=3&&b.lv>=3&&a.hp>0&&b.hp>0&&Math.abs(a.cx-b.cx)<=1&&Math.abs(a.cy-b.cy)<=1;}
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
  a.k=k;a.lv=1;a.spent+=b.spent;a.hp=100;a.cd=0;a.n=0;a.on=false;
  S.towers=S.towers.filter(o=>o!==b);
  S.merging=null;S.sel=a;S.aiming=null;
  for(let i=0;i<3;i++)part({t:'ring',x:a.x,y:a.y,r:34+i*16,life:.45+i*.15,c:i%2?'#b78cff':'#ffd34d'});
  for(let i=0;i<26;i++){const q=Math.random()*6.28,v=60+Math.random()*140;part({x:a.x,y:a.y,vx:Math.cos(q)*v,vy:Math.sin(q)*v,c:i%3?'#ffd34d':'#ffffff',r:2+Math.random()*2.5,life:.7});}
  part({x:b.x,y:b.y,vx:(a.x-b.x)*3,vy:(a.y-b.y)*3,c:'#ffd34d',r:7,life:.3});
  txt(a.x,a.y-34,TD[k].ad+'!','#ffd34d');toast('Evrim: '+TD[k].ad);snd('evrim',.7,1,a.x);
  ui(true);
}
function aimMode(){if(!S.sel)return;S.merging=null;S.aiming=S.aiming?null:S.sel;if(S.aiming)toast('Vurulacak bölgeye dokun');ui(true);}
function pick(k){S.build=S.build===k?null:k;S.sel=null;if(S.build)for(const u of S.units)u.sel=false;S.aiming=null;S.merging=null;ui(true);}
function clearSel(){for(const u of S.units)u.sel=false;S.build=null;S.sel=null;S.aiming=null;S.merging=null;ui(true);}

/* telefon dik tutulunca oyun 90° döndürülür (ROT): dokunma noktası oyunun kendi koordinatına çevrilir */
let ROT=false;
const cpos=e=>ROT?[e.clientY,innerWidth-e.clientX]:[e.clientX,e.clientY];
function world(ev){const p=cpos(ev);return[(p[0]-ox)/sc,(p[1]-oy)/sc];}
