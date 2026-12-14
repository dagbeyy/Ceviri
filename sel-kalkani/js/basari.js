/* Başarımlar: oyun boyunca kontrol edilir, açılınca kalıcı olarak kaydedilir. */
const ACH=[
  ['ilk','İlk Kan','İlk canavarını öldür',()=>S.kills>=1],
  ['avci','Canavar Avcısı','Bir oyunda 100 canavar öldür',()=>S.kills>=100],
  ['kurt','Kurt Sürüsü','Kahramanınla 50 canavar öldür',()=>S.units.some(u=>u.hero&&(u.kills||0)>=50)],
  ['rutbe','Komutan','Bir askerini Komutan rütbesine çıkar',()=>S.units.some(u=>!u.dead&&u.rank>=4)],
  ['saglam','Dokunulmaz Köy','10 dalgayı hiç can kaybetmeden geç',()=>S.wave>=10&&!S.active&&S.lives>=S.maxL],
  ['kurtarici','Köyün Kurtarıcısı','20 dalgayı bitir',()=>S.won],
  ['sonsuz','Sonsuzluğa','Sonsuz modda 30. dalgaya ulaş',()=>S.endless&&S.wave>=30],
  ['kale','Kale Gibi','Bir seti kale duvarına geliştir',()=>S.walls.some(w=>w.hp>0&&w.lv>=3)],
  ['kanal','Lav Mühendisi','Kanallarla 1000 lav saptır',()=>(S.diverted||0)>=1000],
  ['evrim','Evrim','İki taretini birleştirip evrimleştir',()=>S.towers.some(t=>TD[t.k].ev)],
  ['buyu','Büyü Ustası','Üç büyüyü de kullan',()=>S.cast&&SPK.every(k=>S.cast[k])],
  ['zincir','Zincirleme','Tek yıldırımla 5 düşman vur',()=>S.zap5],
  ['tuccar','Tüccar','Pazarda 10 takas yap',()=>(S.trades||0)>=10],
  ['mimar','Mimar','Dört köy binasının hepsini kur',()=>BKEYS.every(k=>S.bld[k])],
  ['zengin','Zengin Köy','Aynı anda 200 odun ve 200 taş biriktir',()=>S.wood>=200&&S.stone>=200],
  ['dost','Köylü Dostu','8 dalga boyunca hiç köylü kaybetme',()=>S.wave>=8&&!S.active&&!S.villLost],
  ['gece','Gece Bekçisi','Gece 20 canavar öldür',()=>(S.nightKills||0)>=20],
  ['yagmur','Yağmur Duası','Yağmurda bir dalgayı bitir',()=>S.rainWin],
  ['titan','Titan Avcısı','Bir Lav Titanı yen',()=>(S.bossKills||0)>=1],
  ['zor','Demir İrade','Zor seviyede bir haritayı kazan',()=>S.won&&S.diff===2&&!S.daily],
  ['gunluk','Günün Kahramanı','Bir günlük meydan okumayı kazan',()=>S.won&&!!S.daily],
  ['yildiz','Yıldız Toplayıcı','Toplam 15 yıldız kazan',()=>starsTotal()>=15]
];
let ACHD={};try{ACHD=JSON.parse(localStorage.getItem('magmaBasari')||'{}')}catch(e){}
const achN=()=>ACH.filter(a=>ACHD[a[0]]).length;
const achEl=document.createElement('div');achEl.className='ach-pop';achEl.hidden=true;$('app').appendChild(achEl);
let achQ=[];
function achShow(){if(!achEl.hidden||!achQ.length)return;const a=achQ.shift();achEl.innerHTML=`<span>🏆</span><div><small>Başarım açıldı</small><b>${a[1]}</b><em>${a[2]}</em></div>`;
  achEl.hidden=false;achEl.classList.remove('pop');void achEl.offsetWidth;achEl.classList.add('pop');snd('zafer',.35,1.4);setTimeout(()=>{achEl.hidden=true;achShow();},3200);}
setInterval(()=>{if(!S||!S.started)return;for(const a of ACH)if(!ACHD[a[0]]){let ok=false;try{ok=a[3]();}catch(e){}if(ok){ACHD[a[0]]=Date.now();achQ.push(a);}}
  if(achQ.length){try{localStorage.setItem('magmaBasari',JSON.stringify(ACHD))}catch(e){}achShow();achList();}},800);
function achList(){const el=$('achL');if(!el)return;$('achS').textContent='🏆 Başarımlar '+achN()+'/'+ACH.length;
  el.innerHTML=ACH.map(a=>`<div class="ach${ACHD[a[0]]?' ok':''}"><b>${ACHD[a[0]]?'🏆':'🔒'} ${a[1]}</b><small>${a[2]}</small></div>`).join('');}
