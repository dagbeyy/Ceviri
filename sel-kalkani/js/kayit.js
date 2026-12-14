/* Kaydet ve devam et: her dalga bitince (ve sayfa kapanırken, dalga arasındaysa) oyun tarayıcıya kaydedilir.
   Menüde "Devam et" ile kalınan yerden sürülür. Oyun bitince kayıt silinir. */
const SKEY='magmaKayit';
function saveGame(){
  if(!S.started||S.over||S.active||S.daily)return;
  const o={v:1,map:MAP,diff:S.diff,heroK:S.heroK,maxL:S.maxL,tdm:S.tdm,lavaK:S.lavaK||0,bossKills:S.bossKills||0,t:Math.round(S.t),wave:S.wave,gold:S.gold,wood:S.wood,stone:S.stone,lives:S.lives,kills:S.kills,endless:S.endless,tod:S.tod,
    heroLv:S.heroLv,perks:S.perks,heroPick:S.heroPick,bld:S.bld,spT:S.spT,diverted:S.diverted||0,trades:S.trades||0,villLost:!!S.villLost,nightKills:S.nightKills||0,
    towers:S.towers.map(t=>[t.k,t.cx,t.cy,t.lv,t.spent,Math.round(t.hp),t.aim,t.sp||0,Math.round(t.dm||0)]),
    units:S.units.filter(u=>!u.dead).map(u=>[u.k,Math.round(u.x),Math.round(u.y),Math.round(u.hp),u.rank||0,u.kills||0,u.hold?1:0,Math.round(u.px),Math.round(u.py),u.hero?1:0]),
    walls:S.walls.filter(w=>w.hp>0).map(w=>[w.y,w.gate?1:0,w.lv,Math.round(w.hp),w.spent]),
    chans:S.chans.map(c=>[c.cx,c.cy,c.lv,Math.round(c.fill),c.spent]),
    houses:S.houses.map(h=>[+h.fire.toFixed(2),+h.burnt.toFixed(2)]),
    vill:S.vill.filter(v=>!v.dead).length};
  try{localStorage.setItem(SKEY,JSON.stringify(o));}catch(e){}
}
function getSave(){try{const o=JSON.parse(localStorage.getItem(SKEY)||'null');return o&&o.v===1&&MAPS[o.map]?o:null;}catch(e){return null;}}
function clearSave(){try{localStorage.removeItem(SKEY);}catch(e){}}
function loadGame(){
  const o=getSave();if(!o)return false;
  RUN.diff=o.diff!=null?o.diff:1;RUN.hero=o.heroK||'kahraman';RUN.daily=null;
  buildMap(o.map);reset();
  Object.assign(S,{wave:o.wave,gold:o.gold,wood:o.wood,stone:o.stone,lives:o.lives,kills:o.kills,endless:o.endless,tod:o.tod,heroLv:o.heroLv,perks:o.perks||{},heroPick:o.heroPick||0,
    bld:o.bld||{},spT:Object.assign(S.spT,o.spT),maxL:o.maxL||20,tdm:o.tdm||{},lavaK:o.lavaK||0,bossKills:o.bossKills||0,t:o.t||0,diverted:o.diverted,trades:o.trades,villLost:o.villLost,nightKills:o.nightKills});
  S.towers=o.towers.map(([k,cx,cy,lv,spent,hp,aim,sp,dm])=>({k,cx,cy,x:cx*T+T/2,y:cy*T+T/2,lv,spent,cd:0,a:-1.57,spin:0,fl:0,aim,hp,sp:sp||0,dm:dm||0,near:nearOf(cx*T+T/2,cy*T+T/2)}));
  S.units=o.units.map(([k,x,y,hp,rank,kills,hold,px,py,hero])=>{const u=newUnit(k,x,y,{rank,kills,hold:!!hold,px,py,hero:hero?1:undefined});
    if(hero)heroStats(u);else{const m=1+.15*(rank||0);u.max=uhp(k)*m;u.dmg=UD[k].dmg*m;}u.hp=Math.min(u.max,hp);return u;});
  if(S.heroLv&&!S.units.some(u=>u.hero)){S.heroDead=1;S.heroT=5;}
  S.walls=o.walls.map(([y,gate,lv,hp,spent])=>({wall:1,x:VC*T-6,y,gate:!!gate,lv,hp,max:WD[lv].hp,r:12,spent,hit:0}));
  S.chans=[];for(const[cx,cy,lv,fill,spent]of o.chans){const q=chanOk(cx,cy)||(()=>{const[,d,i]=nearPath(cx*T+T/2,cy*T+T/2);return{d,i};})();const p=PP[q.i];
    S.chans.push({cx,cy,x:cx*T+T/2,y:cy*T+T/2,d:q.d,jx:p[0],jy:p[1],lv,fill,flow:0,stone:0,spent});}
  o.houses.forEach(([f,b],i)=>{if(S.houses[i]){S.houses[i].fire=f;S.houses[i].burnt=b;}});
  S.vill=[];for(let i=0;i<o.vill;i++)addVill();
  pickMap=o.map;best=getBest(MAP);uchipCost();heroChip();chipCosts();
  return true;
}
addEventListener('pagehide',saveGame);
function contBtn(){const o=getSave(),b=$('ovC');if(!b)return;b.hidden=!o||!(S.over||!S.started);if(o)b.textContent='Devam et · '+MAPS[o.map].ad+', dalga '+o.wave+(o.endless?' (sonsuz)':'')+(o.diff!=null&&o.diff!==1?' · '+DIFFS[o.diff].ad:'');}
