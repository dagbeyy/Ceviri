/* Sefer: zorluk seviyeleri, kampanya yıldızları, yıldız dükkânı, günlük meydan okuma, kahraman seçimi ve oyun sonu istatistikleri. */
const LS={get(k,d){try{const v=localStorage.getItem(k);return v==null?d:JSON.parse(v);}catch(e){return d;}},set(k,v){try{localStorage.setItem(k,JSON.stringify(v));}catch(e){}}};
/* ---------- zorluk ---------- */
const DIFFS=[{ad:'Kolay',hp:.75,gold:60,lives:25,sc:.7},{ad:'Normal',hp:1,gold:0,lives:20,sc:1},{ad:'Zor',hp:1.35,gold:-40,lives:15,sc:1.5}];
/* bu oyunun ayarları: menüde seçilir, oyun başlarken S'ye geçer */
const RUN={diff:Math.max(0,Math.min(2,LS.get('magmaZorluk',1))),hero:HEROES.includes(LS.get('magmaKahraman','kahraman'))?LS.get('magmaKahraman','kahraman'):'kahraman',daily:null};
const DIFF=()=>DIFFS[S&&S.diff!=null?S.diff:RUN.diff];
/* rekorlar zorluğa göre ayrı tutulur (Normal eski anahtarları kullanır) */
const dsuf=d=>d===1?'':'_z'+d;
/* ---------- yıldız dükkânı: kalıcı yükseltmeler ---------- */
const SHOPD=[['altin','Hazine','Başlangıç altını +25',[1,2,3]],['can','Sağlam Evler','Köy canı +2',[2,3]],['kule','Usta Mühendis','Taretler %5 ucuz',[2,3]],
  ['asker','Talim','Askerlerin canı %10 fazla',[2,3]],['buyu','Büyü Kitabı','Büyüler %15 çabuk dolar',[3]]];
const SHOP=Object.assign({altin:0,can:0,kule:0,asker:0,buyu:0},LS.get('magmaDukkan',{}));
const starMap=()=>LS.get('magmaYildiz',{});
const starsOf=(m,d)=>starMap()[m+'_'+d]||0;
const starsTotal=()=>Object.values(starMap()).reduce((a,b)=>a+b,0);
const starsSpent=()=>SHOPD.reduce((a,[k,,,c])=>a+c.slice(0,SHOP[k]).reduce((x,y)=>x+y,0),0);
const starsFree=()=>starsTotal()-starsSpent();
function buyShop(k){const d=SHOPD.find(s=>s[0]===k),c=d[3][SHOP[k]];if(c==null)return;if(starsFree()<c){toast('Yeterli yıldız yok');return;}
  SHOP[k]++;LS.set('magmaDukkan',SHOP);snd('evrim',.5,1.2);toast(d[1]+' alındı');shopList();}
/* fiyatlar ve can: dükkân, zorluk ve günlük kurala göre */
const tcost=k=>Math.round(TD[k].cost*(1-.05*SHOP.kule)*(S&&S.daily&&S.daily.m==='cam'?.7:1));
const uhp=k=>UD[k].hp*(UD[k].hero?1:1+.1*SHOP.asker);
const lavaK=()=>S.daily&&S.daily.m==='hizli'?1.4:1;
/* ---------- kampanya: haritalar sırayla açılır ---------- */
const mapOpen=i=>i===0||[0,1,2].some(d=>starsOf(i-1,d)>0)||[0,1,2].some(d=>starsOf(i,d)>0)||getBest(i)>0;
function earnStars(){
  const r=S.lives/S.maxL,n=r>=.9?3:r>=.5?2:1,k=MAP+'_'+S.diff,o=starMap(),old=o[k]||0;
  if(n>old){o[k]=n;LS.set('magmaYildiz',o);}
  return[n,old];
}
/* ---------- günlük meydan okuma ---------- */
const MODS=[['su','Sadece su taretleri','Sadece Su Tareti kurulabilir (su + su evrimi serbest).'],
  ['hizli','Hızlı magma','Magma 1,4 kat hızlı akar.'],
  ['fakir','Fakir köy','Başlangıç altını yarı, dalga ödülü 2 kat.'],
  ['askersiz','Askersiz','Asker çağrılamaz; sadece taretler, kahraman ve büyüler.'],
  ['gece','Sonsuz gece','Hiç gün doğmaz.'],
  ['cam','Cam köy','Köyün 5 canı var ama taretler %30 ucuz.'],
  ['titan','Titanlar','Her 3 dalgada bir Lav Titanı gelir.']];
function today(){const d=new Date();return d.getFullYear()+'-'+String(d.getMonth()+1).padStart(2,'0')+'-'+String(d.getDate()).padStart(2,'0');}
function dailyOf(ds){let h=2166136261;for(const c of ds)h=Math.imul(h^c.charCodeAt(0),16777619)>>>0;
  return{date:ds,map:h%MAPS.length,m:MODS[(h>>>5)%MODS.length][0]};}
const modOf=k=>MODS.find(m=>m[0]===k);
const isMod=k=>!!(S.daily&&S.daily.m===k);
/* reset() sonunda: bu oyunun zorluk, kahraman ve günlük ayarlarını uygula */
function applyRun(){
  S.diff=RUN.daily?1:RUN.diff;S.heroK=RUN.hero;S.daily=RUN.daily;
  const D=DIFF();
  S.maxL=S.lives=(isMod('cam')?5:D.lives)+(S.daily?0:SHOP.can*2);
  S.gold=Math.max(60,S.gold+D.gold+(S.daily?0:SHOP.altin*25));if(isMod('fakir'))S.gold=Math.round(S.gold/2);
  MAXW=S.daily?12:20;
  if(isMod('askersiz'))S.units=S.units.filter(u=>u.hero);
  if(isMod('gece'))S.tod=.7;
  S.tdm={};S.lavaK=0;S.mvpT=null;S.mvpU=null;S.bossKills=0;
  if(window.heroChip)heroChip();chipCosts();
}
function chipCosts(){for(const b of chips.children){const k=b.dataset.k;b.querySelector('small').textContent=tcost(k);b.classList.toggle('lock',isMod('su')&&k!=='su');}}
/* ---------- istatistik: hasar kaynağı ---------- */
let DSRC=null;
function noteDmg(src,v){if(!src||!(v>0))return;src.dm=(src.dm||0)+v;if(src.cx!=null){const k=src.k;S.tdm[k]=(S.tdm[k]||0)+v;}}
function noteTower(t){if(t&&(t.dm||0)>((S.mvpT&&S.mvpT.dm)||0))S.mvpT={ad:TD[t.k].ad+(TD[t.k].ev?'':' (Sv '+t.lv+')'),dm:t.dm};}
function noteUnit(u){if(!u||u.vil||u.mon)return;const sc=(u.kills||0)*1000+(u.dm||0);if(sc>((S.mvpU&&S.mvpU.sc)||0))S.mvpU={ad:(u.hero?'':RANKS[u.rank||0][1]+' ')+UD[u.k].ad,kills:u.kills||0,dm:u.dm||0,sc};}
const fmtN=n=>n>=1e4?(n/1e3).toFixed(1).replace('.0','')+'b':String(Math.round(n));
const fmtT=s=>Math.floor(s/60)+':'+String(Math.floor(s%60)).padStart(2,'0');
function endStats(win){
  for(const t of S.towers)noteTower(t);for(const u of S.units)noteUnit(u);
  const saved=S.houses.filter(h=>h.burnt<1).length,tk=Object.entries(S.tdm).sort((a,b)=>b[1]-a[1]).slice(0,5),mx=tk.length?tk[0][1]:1;
  let st='';
  if(win&&!S.daily){const[n,old]=earnStars();st=`<div class="stars">${[1,2,3].map(i=>`<i class="${i<=n?'on':''}">★</i>`).join('')}</div><p class="sm">${n>old?'Yeni yıldız! Toplam '+starsTotal()+' · Yıldız dükkânına bak':'Bu haritadaki en iyin: '+old+' yıldız'}${MAP<MAPS.length-1&&old===0?' · Yeni harita açıldı!':''}</p>`;}
  const h=S.units.find(u=>u.hero);
  return st+`<div class="egrid">
    <div><b>${fmtT(S.t)}</b><span>Süre</span></div><div><b>${S.lavaK||0}</b><span>Söndürülen magma</span></div>
    <div><b>${S.kills||0}</b><span>Canavar</span></div><div><b>${saved}/${S.houses.length}</b><span>Kurtarılan ev</span></div>
    ${S.bossKills?`<div><b>${S.bossKills}</b><span>Yenilen titan</span></div>`:''}</div>
    ${tk.length?`<div class="ebars">${tk.map(([k,v])=>`<div><span>${TD[k].ad}</span><i style="width:${Math.max(4,v/mx*100)}%"></i><b>${fmtN(v)}</b></div>`).join('')}</div>`:''}
    <div class="emvp">${S.mvpT?`<p>🏆 Maçın yıldızı: <b>${S.mvpT.ad}</b> · ${fmtN(S.mvpT.dm)} hasar</p>`:''}${S.mvpU?`<p>⚔ En iyi asker: <b>${S.mvpU.ad}</b> · ${S.mvpU.kills} canavar</p>`:''}${h?`<p>★ ${UD[h.k].ad}: seviye ${S.heroLv}, ${h.kills||0} canavar</p>`:''}</div>`;
}
/* ---------- menü ---------- */
function diffSeg(){const b=$('diffS');b.innerHTML=DIFFS.map((d,i)=>`<button class="b${i===RUN.diff?' on':''}" data-d="${i}">${d.ad}</button>`).join('');}
$('diffS').addEventListener('click',e=>{const b=e.target.closest('[data-d]');if(!b)return;RUN.diff=+b.dataset.d;LS.set('magmaZorluk',RUN.diff);diffSeg();drawMaps();});
function heroSeg(){const b=$('heroS');b.innerHTML=HEROES.map(k=>`<button class="hcard${k===RUN.hero?' on':''}" data-h="${k}"><canvas width="64" height="64"></canvas><b>${UD[k].ad}</b><small>${k==='kahraman'?'Yakın dövüş, Uluma':'Uzaktan buz, Buz Halkası'}</small></button>`).join('');
  [...b.children].forEach(c=>{const k=c.dataset.h,g=c.querySelector('canvas').getContext('2d');const f=()=>{if(!SHEET[k])return setTimeout(f,300);g.clearRect(0,0,64,64);
    if(k==='kahraman')g.drawImage(SHEET[k],0,128*4,128,128,-10,-8,84,84);else g.drawImage(SHEET[k],0,96*4,96,96,-6,-2,76,76);};f();});}
$('heroS').addEventListener('click',e=>{const b=e.target.closest('[data-h]');if(!b)return;RUN.hero=b.dataset.h;LS.set('magmaKahraman',RUN.hero);heroSeg();if(!S.started){S.heroK=RUN.hero;heroChip();}});
function shopList(){
  $('shopS').textContent='⭐ Yıldız dükkânı · '+starsFree()+' yıldız';
  $('shopL').innerHTML=SHOPD.map(([k,ad,ds,c])=>{const lv=SHOP[k],n=c[lv];return`<div class="shopi"><b>${ad} ${'●'.repeat(lv)}${'○'.repeat(c.length-lv)}</b><span>${ds}</span>
    <button class="b ${n!=null&&starsFree()>=n?'go':''}" data-s="${k}" ${n==null||starsFree()<n?'disabled':''}>${n==null?'Tamam':n+' ★'}</button></div>`;}).join('')+
    `<p class="sm">Yıldızları haritaları kazanarak toplarsın: köy canının %90'ı kalırsa 3, yarısı kalırsa 2 yıldız. Her zorlukta ayrı yıldız kazanılır.</p>`;
}
$('shopL').addEventListener('click',e=>{const b=e.target.closest('[data-s]');if(b)buyShop(b.dataset.s);});
function dailyInfo(){const d=dailyOf(today()),r=LS.get('magmaGunluk',{});const md=modOf(d.m);
  $('dailyP').innerHTML=`<b>Bugün:</b> ${MAPS[d.map].ad} · ${md[1]}: ${md[2]} 12 dalga.${r.date===d.date?' Rekorun: '+r.score+' puan (dalga '+r.wave+')':''}`;}
function menuExtra(){diffSeg();heroSeg();shopList();dailyInfo();}
/* oyunu başlat: normal (harita seçili) ya da günlük */
function startRun(daily){
  RUN.daily=daily?dailyOf(today()):null;
  const m=daily?RUN.daily.map:pickMap;
  if(!daily&&!mapOpen(m)){toast('Bu harita önceki haritayı kazanınca açılır');return false;}
  buildMap(m);reset();return true;
}
function endDaily(){if(!S.daily)return'';const r=LS.get('magmaGunluk',{}),sc=score(),rec=r.date!==S.daily.date||sc>r.score;
  if(rec)LS.set('magmaGunluk',{date:S.daily.date,score:sc,wave:S.wave});return' Günlük puan: '+sc+(rec?' (bugünün rekoru!)':' (bugünkü rekorun: '+r.score+')');}
