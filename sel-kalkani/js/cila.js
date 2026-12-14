/* Cilalar: ana menüde volkan manzarası, ilk oyunda adım adım öğretici, ağır çekim. */
/* ana menü: kamera volkana yakın, volkan duman ve lav püskürtür */
let menuT=0;
function menuTick(dt){
  if(S.started)return;menuT+=dt;
  volcanoFx(dt);
  if(Math.random()<dt*.5){const cx=vX(),cy=LY-.6*vU();snd('gurleme',.12,.7,0);
    for(let i=0;i<14;i++)part({t:'ember',x:cx+(Math.random()-.5)*T*.4,y:cy,vx:(Math.random()-.5)*160,vy:-120-Math.random()*120,c:i%2?'#ffd34d':'#ff7a1a',r:1.6+Math.random()*1.6,life:1+Math.random()*.6});
    for(let i=0;i<5;i++)part({t:'smoke',k:i%2?0:2,o:.5,x:cx+(Math.random()-.5)*T*.6,y:cy-T*.2,vx:(Math.random()-.5)*20,vy:-25-Math.random()*15,r:16+Math.random()*10,life:3});}
  for(const p of S.parts){p.life-=dt;p.x+=p.vx*dt;p.y+=p.vy*dt;if(p.t==='ember')p.vy+=150*dt;}
  S.parts=S.parts.filter(p=>p.life>0);
  if(!$('ov').hidden&&!camAnim){const tz=Math.min(ZMAX,2.3),tx=vX()+innerWidth/sc*.2+T*Math.sin(menuT*.15)*.6,ty=LY-T*.4+Math.cos(menuT*.11)*T*.5;
    Z+=(tz-Z)*Math.min(1,dt*1.5);CX+=(tx-CX)*Math.min(1,dt*1.2);CY+=(ty-CY)*Math.min(1,dt*1.2);cam();}
}
/* öğretici: ilk oyunda üstte küçük bir ipucu balonu, oyuncu yaptıkça ilerler */
const TUT=[
  ['Üstteki mavi kutulardan bir <b>taret</b> seç, çimenlere dokunup kur.',()=>S.towers.length>0],
  ['<b>Dalgayı başlat</b>: magma volkandan köye doğru akmaya başlar.',()=>S.wave>0],
  ['Askerine dokunup seç, sonra gideceği yere ya da bir canavara dokun.',()=>S.units.some(u=>u.order==='move'&&!u.hero)||S.units.some(u=>u.sel)],
  ['Yeşil kutulardan yeni bir <b>asker</b> çağır: şövalye, okçu, mızrakçı, rahibe, top...',()=>S.units.filter(u=>!u.hero).length>2],
  ['Soldaki <b>büyüler</b> altın istemez. <b>Yıldırım</b>ı seç ve bir lav akıntısına dokun.',()=>SPK.some(k=>S.spT[k]>0)],
  ['Köylüler <b>odun</b> ve <b>taş</b> topluyor. <b>Set</b> kutusuyla bir evin önüne çit çek.',()=>S.walls.length>0],
  ['Harika! <b>Kanal</b> kazıp magmayı saptırabilir, <b>Kurt Binicisi</b>ni çağırabilirsin. Köy sana emanet!',null]];
let tutI=-1,tutEnd=0;
const tutEl=document.createElement('div');tutEl.className='tut';tutEl.hidden=true;$('app').appendChild(tutEl);
function tutDone(){try{localStorage.setItem('magmaOgretici','1')}catch(e){}tutI=-2;tutEl.hidden=true;}
function tutShow(){const[m]=TUT[tutI];tutEl.innerHTML=`<span class="n">${tutI+1}/${TUT.length}</span><p>${m}</p><button class="b" id="tutX">${TUT[tutI][1]?'Atla':'Tamam'}</button>`;$('tutX').onclick=tutDone;
  tutEl.style.top=($('bar').offsetHeight+8)+'px';tutEl.hidden=false;tutEl.classList.remove('pop');void tutEl.offsetWidth;tutEl.classList.add('pop');}
setInterval(()=>{
  tutEl.classList.toggle('away',!$('alert').hidden);
  if(!S||!S.started||S.over){if(!tutEl.hidden&&S&&S.over)tutEl.hidden=true;return;}
  if(tutI<0){let seen=0;try{seen=+localStorage.getItem('magmaOgretici')}catch(e){}if(seen||tutI===-2)return;tutI=0;tutShow();return;}
  const st=TUT[tutI];
  if(st[1]&&st[1]()){tutI++;snd('tik',.4,1.5);tutShow();if(!TUT[tutI][1])tutEnd=performance.now()+7000;}
  else if(!st[1]&&performance.now()>tutEnd)tutDone();
},400);
