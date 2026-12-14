/* Ana döngü ve başlatma */
let last=performance.now();
function loop(now){
  const dt=Math.min(.05,(now-last)/1000);last=now;
  if(camAnim){const k=1-Math.exp(-dt*12),f=Math.pow(camAnim.z/Z,k);zoomAt(f,camAnim.sx,camAnim.sy);camBusy=now;
    if(camAnim.home){CX+=(HX0-CX)*k;CY+=(H/2-CY)*k;cam();}
    if(Math.abs(Math.log(camAnim.z/Z))<.004&&(!camAnim.home||Math.hypot(CX-HX0,CY-H/2)<1)){zoomAt(camAnim.z/Z,camAnim.sx,camAnim.sy);if(camAnim.home){CX=HX0;CY=H/2;cam();}camAnim=null;}}
  /* ağır çekim: kahraman düşünce kısa bir an zaman yavaşlar */
  const ts=S.slow>0?.3:1;S.slow=Math.max(0,(S.slow||0)-dt);
  if(S.started&&!S.paused&&!S.over)for(let i=0;i<S.speed;i++){step(dt*ts);if(S.over)break;}
  else if(!S.paused){S.t+=dt;stepAnimals(dt);menuTick(dt);}
  miniTick(dt);prevTick(dt);draw();ui();auTick();
  chips.children[2].icon();
  requestAnimationFrame(loop);
}
buildMap(pickMap);reset();resize();drawMaps();
requestAnimationFrame(loop);
