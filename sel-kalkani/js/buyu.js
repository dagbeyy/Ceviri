/* Büyü kartları: altın istemez, bekleme süresiyle kullanılır.
   Buz yağmuru bir alanı dondurur, toprak seddi lav yolunu bir süre keser, yıldırım canavardan canavara sıçrar. */
const SP={
  buz:{ad:'Buz Yağmuru',cd:35,key:'G',ic:'❄',desc:'Seçtiğin alana 4 sn buz yağar: canavarlar donar, magma soğuyup yavaşlar.'},
  toprak:{ad:'Toprak Seddi',cd:40,key:'J',ic:'⛰',desc:'Lav yolunun üstüne dokun: yerden kaya set yükselir, magmayı 7 sn tutar.'},
  yildirim:{ad:'Yıldırım',cd:22,key:'K',ic:'⚡',desc:'Dokunduğun yere yıldırım düşer, yakındaki 5 düşmana sıçrar.'}
};
const SPK=Object.keys(SP);
function spellBtn(k){
  if(!S.started||S.over)return;
  if(S.spT[k]>0){toast(SP[k].ad+' '+Math.ceil(S.spT[k])+' sn sonra hazır');return;}
  S.spell=S.spell===k?null:k;
  if(S.spell){S.build=null;S.sel=null;S.wallMode=false;S.chanMode=false;deselectUnits();toast(SP[k].desc);}
  ui(true);
}
/* yola en yakın nokta: [mesafe, yol üzerindeki uzaklık] */
function nearPath(x,y){let b=1e9,bi=0;for(let i=0;i<NS;i+=2){const q=Math.hypot(PP[i][0]-x,PP[i][1]-y);if(q<b){b=q;bi=i;}}return[b,bi*WS,bi];}
function castAt(w){
  const k=S.spell,[x,y]=w;
  if(k==='toprak'){const[q,d,i]=nearPath(x,y);if(q>T*1.1){toast('Toprak seddi lav yolunun üstüne kurulur');return;}
    if(d<T*1.5||d>LEN-T*1.5){toast('Yolun başına ya da sonuna kurulamaz');return;}
    const p=PP[i];S.dams.push({d,x:p[0],y:p[1],nx:p[2],ny:p[3],t:7,max:7,up:0});
    for(let j=0;j<16;j++)part({x:p[0]+(Math.random()-.5)*40,y:p[1]+(Math.random()-.5)*20,vx:(Math.random()-.5)*90,vy:-50-Math.random()*60,c:j%2?'#6b4a2c':'#8a7d70',r:1.5+Math.random()*2,life:.7});
    S.shake=Math.max(S.shake,.18);snd('tas',.7,.7,x);snd('yumruk',.5,.5,x);}
  else if(k==='buz'){S.storms.push({x,y,R:T*1.75,t:4,tick:0});snd('buz',.7,.8,x);snd('ruzgar',.4,1.3,x);}
  else if(k==='yildirim'){
    const all=S.enemies.filter(e=>!e.dead).concat(S.mons.filter(seen));let cur={x,y},dm=150,pts=[[x,y-260]],hit=new Set();
    for(let n=0;n<5;n++){let b=null,bd=n?T*1.9:T*1.3;for(const e of all)if(!hit.has(e)){const q=Math.hypot(e.x-cur.x,e.y-cur.y);if(q<bd){bd=q;b=e;}}
      if(!b)break;hit.add(b);pts.push([b.x,b.y-8]);if(b.mon){b.frzT=Math.max(b.frzT,.6);hurtUnit(b,dm);}else hurt(b,dm*1.4);
      txt(b.x,b.y-30,'-'+Math.round(b.mon?dm:dm*1.4),'#fff6a0');cur=b;dm*=.75;}
    if(hit.size>=5)S.zap5=true;
    if(pts.length===1)pts.push([x,y]);
    S.zaps.push({pts,t:.4});S.flash=.18;S.shake=Math.max(S.shake,.22);
    for(let j=0;j<10;j++)part({x:pts[1][0],y:pts[1][1],vx:(Math.random()-.5)*160,vy:(Math.random()-.5)*160,c:'#fff6a0',r:1.4,life:.4});
    snd('gurleme',.8,1.9,x);snd('bomba',.4,2,x);}
  S.cast[k]=1;S.spT[k]=SP[k].cd;S.spell=null;ui(true);
}
/* lav seddin önünde birikir (yol üzerindeki ilerlemesi durur) */
function damHold(e,d0){
  for(const m of S.dams)if(d0<=m.d-6&&e.d>m.d-12){e.d=Math.max(d0,m.d-12);m.press=1;}
}
function stepSpells(dt){
  for(const k of SPK)if(S.spT[k]>0)S.spT[k]=Math.max(0,S.spT[k]-dt*(perk('buyu')?1.4:1)*(SHOP.buyu?1.15:1));
  S.flash=Math.max(0,(S.flash||0)-dt);
  for(const z of S.zaps)z.t-=dt;S.zaps=S.zaps.filter(z=>z.t>0);
  for(const m of S.dams){m.t-=dt;m.up=Math.min(1,m.up+dt*4);
    if(m.press&&Math.random()<dt*5)part({t:'steam',x:m.x+(Math.random()-.5)*30,y:m.y-10,vx:(Math.random()-.5)*10,vy:-30,c:'#d8dde0',r:5,life:.8});m.press=0;
    if(m.t<=0){for(let j=0;j<14;j++)part({x:m.x+(Math.random()-.5)*44,y:m.y+(Math.random()-.5)*16,vx:(Math.random()-.5)*80,vy:-30-Math.random()*40,c:j%2?'#6b4a2c':'#4a3a30',r:2+Math.random()*2,life:.7});snd('tas',.5,.9,m.x);}}
  S.dams=S.dams.filter(m=>m.t>0);
  for(const s of S.storms){s.t-=dt;s.tick-=dt;
    for(let i=0;i<dt*60;i++){const a=Math.random()*6.28,r=Math.sqrt(Math.random())*s.R;part({x:s.x+Math.cos(a)*r+20,y:s.y+Math.sin(a)*r-60,vx:-50,vy:150,c:Math.random()<.5?'#ffffff':'#bfefff',r:1.3+Math.random(),life:.4});}
    if(s.tick<=0){s.tick=.5;
      for(const e of S.enemies)if(!e.dead&&Math.hypot(e.x-s.x,e.y-s.y)<s.R+ED[e.k].r*.5){chill(e,.2,1.2);hurt(e,14);}
      for(const m of S.mons)if(seen(m)&&Math.hypot(m.x-s.x,m.y-s.y)<s.R){m.frzT=Math.max(m.frzT,1.1);hurtUnit(m,9);}}}
  S.storms=S.storms.filter(s=>s.t>0);
}
function drawSpellsGround(g){
  for(const s of S.storms){g.fillStyle='rgba(190,235,255,'+Math.min(.22,s.t*.1)+')';circ(g,s.x,s.y,s.R);g.strokeStyle='rgba(230,250,255,.5)';g.lineWidth=2;g.beginPath();g.arc(s.x,s.y,s.R,0,6.28);g.stroke();}
  for(const m of S.dams){const k=m.up*Math.min(1,m.t*1.5),L=T*.62;
    for(let i=-3;i<=3;i++){const x=m.x+m.nx*i*L/3,y=m.y+m.ny*i*L/3,r=(11-Math.abs(i)*1.3)*k;if(r<=0)continue;
      g.fillStyle='rgba(0,0,0,.25)';g.beginPath();g.ellipse(x+2,y+4,r*1.1,r*.5,0,0,6.28);g.fill();
      g.fillStyle=i%2?'#6e5a48':'#7d6a56';g.beginPath();g.ellipse(x,y-r*.5,r,r*.9,0,0,6.28);g.fill();g.fillStyle='#9a8670';g.beginPath();g.ellipse(x-r*.25,y-r*.85,r*.45,r*.3,0,0,6.28);g.fill();}
    if(m.t<2){g.strokeStyle='#2a1a10';g.lineWidth=1.5;g.beginPath();g.moveTo(m.x-6,m.y-14);g.lineTo(m.x+2,m.y-6);g.lineTo(m.x-3,m.y+2);g.stroke();}}
}
function drawSpellsSky(g){
  for(const z of S.zaps){g.globalAlpha=Math.min(1,z.t*4);for(const[c,w]of[['rgba(170,200,255,.5)',9],['#ffffff',2.5]]){g.strokeStyle=c;g.lineWidth=w;g.beginPath();
    for(let i=0;i<z.pts.length-1;i++){const[a,b]=z.pts[i],[c2,d2]=z.pts[i+1];g.moveTo(a,b);for(let s=1;s<6;s++){const f=s/6;g.lineTo(a+(c2-a)*f+(Math.random()-.5)*16,b+(d2-b)*f+(Math.random()-.5)*16);}g.lineTo(c2,d2);}g.stroke();}}
  g.globalAlpha=1;
  /* hedefleme halkası */
  if(S.spell&&S.hw){const[x,y]=S.hw,k=S.spell;g.setLineDash([6,6]);g.lineWidth=2.5;
    if(k==='toprak'){const[q,,i]=nearPath(x,y),okp=q<=T*1.1;g.strokeStyle=okp?'#ffd34d':'#ff6b6b';const p=okp?PP[i]:[x,y,1,0];g.beginPath();g.moveTo(p[0]-p[2]*T*.7,p[1]-p[3]*T*.7);g.lineTo(p[0]+p[2]*T*.7,p[1]+p[3]*T*.7);g.stroke();}
    else{g.strokeStyle=k==='buz'?'#bfefff':'#fff6a0';g.beginPath();g.arc(x,y,k==='buz'?T*1.75:T*1.3,0,6.28);g.stroke();}
    g.setLineDash([]);}
}
/* ekranın sol kenarındaki büyü düğmeleri */
const spellsEl=document.createElement('div');spellsEl.className='spells';spellsEl.id='spells';
spellsEl.innerHTML=SPK.map(k=>`<button class="spell" data-s="${k}" title="${SP[k].ad} (${SP[k].key}): ${SP[k].desc}" aria-label="${SP[k].ad}"><i>${SP[k].ic}</i><small>${SP[k].ad.split(' ')[0]}</small><kbd>${SP[k].key}</kbd></button>`).join('');
$('app').appendChild(spellsEl);
spellsEl.addEventListener('click',e=>{const b=e.target.closest('.spell');if(b)spellBtn(b.dataset.s);});
function spellUI(){for(const b of spellsEl.children){const k=b.dataset.s,c=S.spT[k]||0;b.classList.toggle('on',S.spell===k);b.classList.toggle('cd',c>0);
  b.style.setProperty('--p',(c/SP[k].cd*100).toFixed(1)+'%');const t=c>0?Math.ceil(c)+'':'';if(b.dataset.t!==t){b.dataset.t=t;b.querySelector('kbd').textContent=t||SP[k].key;}}}
