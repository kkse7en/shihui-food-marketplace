import { Resvg } from '@resvg/resvg-js'
import { mkdirSync, writeFileSync } from 'node:fs'
const ink = '#293b20'
const kinds = ['toast','baguette','croissant','bagel']
const p = (d, fill='none', extra='') => `<path d="${d}" fill="${fill}" ${extra}/>`
const circle=(x,y,r,fill,extra='')=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${fill}" ${extra}/>`
const ellipse=(x,y,rx,ry,fill,extra='')=>`<ellipse cx="${x}" cy="${y}" rx="${rx}" ry="${ry}" fill="${fill}" ${extra}/>`
function art(kind) {
 if(kind==='toast')return p('M42 85C20 69 28 37 49 27c18-9 34-6 49 3 18-12 40-10 54 4 14 14 17 34-1 50l1 105q0 20-23 20H64q-24 0-24-22Z','#dba660')+p('M54 83C37 69 41 46 57 40c14-6 28-2 41 6 15-10 33-11 44 0 10 10 10 23-2 36l1 102q0 12-14 12H69q-15 0-15-12Z','#ffedbf','stroke-width="2"')+p('M45 170v17q0 16 21 17h61q18 0 19-15','none','stroke="#bd8548" stroke-width="4"')+p('M55 61q4-13 18-13','none','stroke="#fff9e8" stroke-width="5"')+`<g fill="#d0b078" stroke="none">${ellipse(68,76,2.5,3,'#d0b078')}${circle(125,61,2.5,'#d0b078')}${circle(67,164,2,'#d0b078')}${ellipse(127,170,3,2,'#d0b078')}${circle(90,61,1.6,'#d0b078')}</g>`
 if(kind==='baguette')return '<g transform="translate(-28 0) scale(1.28 1)">'+p('M89 12c15-5 29 8 31 28l13 141c2 24-6 36-23 36-18 0-27-12-28-34L70 49c-2-19 5-32 19-37Z','#eac080')
  +p('M117 63l10 119q2 23-16 27','none','stroke="#d5a363" stroke-width="4"')
  +p('M78 50q13-16 32-17-7 15-31 23Z','#fff0ca','stroke="#b58b52" stroke-width="1.4"')
  +p('M81 79q13-16 32-17-7 15-31 23Z','#fff0ca','stroke="#b58b52" stroke-width="1.4"')
  +p('M84 108q13-16 32-17-7 15-31 23Z','#fff0ca','stroke="#b58b52" stroke-width="1.4"')
  +p('M80 31q4-9 11-11','none','stroke="#fff1d5" stroke-width="3"')+'</g>'
 if(kind==='croissant') {
  // Five overlapping rolls, with a broad middle wrap and tapered ends.
  const roll = (d, fill) => p(d, fill, 'stroke-width="10"')
  return '<g transform="translate(100 111) rotate(-55) scale(.27) translate(-377 -380)">'
   +roll('M539 168C610.30 157.86 709.22 215.20 765.06 275.57C777.80 289.25 779.02 301.97 760.21 310.62C713.94 331.71 658.87 349.92 615 348L556 343C577 294 579 228 539 168Z','#e4ad67')
   +roll('M91 411C61 434 45 484 49 538 51 574 78 600 112 614 137 623 155 619 175 604 198 584 218 553 231 519 175 498 125 455 91 411Z','#e5b16d')
   +roll('M397 149C441 140 501 139 539 167 570 202 590 262 582 312 577 338 565 361 552 377 526 389 496 391 461 385 465 315 442 215 397 149Z','#edbd78')
   +roll('M154 286C123 312 96 349 86 394 91 434 137 486 184 507 210 521 237 526 263 527 282 502 296 477 304 453 233 419 179 351 154 286Z','#ebba75')
   +p('M108 395C119 431 157 470 197 487 218 497 239 502 258 502L246 520C204 516 156 490 126 456 108 435 99 414 97 404Z','#dba05b','stroke="none"')
   +p('M421 162C450 157 492 158 523 177 549 212 569 263 563 305 561 330 550 350 542 361L514 367C526 303 494 210 464 163Z','#dfaa63','stroke="none"')
   +roll('M154 280C201 202 287 155 386 145 396 143 401 151 406 160 444 221 467 310 463 392 427 433 367 459 308 465 254 448 180 364 154 280Z','#efc486')
   +p('M181 278C226 217 296 178 365 168 395 224 425 314 432 376 399 411 350 435 310 439 261 416 208 348 181 278Z','#e7b16c','stroke="none"')
   +p('M202 239Q218 282 245 316M136 371Q132 391 143 415M600 192Q630 197 649 211','none','stroke="#fff0ce" stroke-width="10"')
   +'<g fill="#c68e4c" stroke="none">'
   +ellipse(306,201,3.6,7,'#c68e4c','transform="rotate(-20 306 201)"')
   +ellipse(367,380,3.2,6,'#c68e4c','transform="rotate(-20 367 380)"')
   +ellipse(511,207,3.2,6,'#c68e4c','transform="rotate(-20 511 207)"')
   +'</g></g>'
 }
 const outer='M99 30C55 29 25 64 24 110c-2 49 28 89 72 91 46 2 77-33 78-82 1-50-29-87-75-89Z'
 const hole='M101 50c-12-1-20 7-20 18-1 12 7 19 18 20 12 0 21-8 21-20 0-10-8-18-19-18Z'
 let s=p(outer+' '+hole,'#e8c48e','fill-rule="evenodd"')
 s+=p('M34 132q8 54 62 60 54 0 65-48','none','stroke="#d5aa70" stroke-width="5"')
 s+=p('M49 72q8-15 21-21','none','stroke="#ffebc6" stroke-width="3"')
 for(const [x,y,r] of [[51,86,-25],[76,43,30],[139,71,25],[154,116,-10],[136,170,25],[71,177,-20]])s+=ellipse(x,y,1.4,3.2,'#fff0d1',`stroke="none" transform="rotate(${r} ${x} ${y})"`)
 return s
}
function face(kind,x,y,reaction) {
 const privateFace=reaction==='bashful'
 const angry=kind==='baguette'&&reaction==='dizzy'
 const unimpressed=kind==='croissant'&&reaction==='sleepy'
 const shift=kind==='croissant'?5:kind==='baguette'?22:kind==='bagel'?5:0
 const oy=kind==='baguette'?24:kind==='bagel'?4:kind==='croissant'?-7:0
 const lookX=privateFace?(kind==='baguette'||kind==='bagel'?4.2:-4.2):x*.4
 const lookY=privateFace?-5:y*.35
 const sx=kind==='croissant'?.78:kind==='baguette'?.79:kind==='bagel'?.94:1
 let s=`<g transform="translate(${shift+x*.45} ${oy+y*.4}) scale(${sx} 1)">`
 s+=`<g stroke="none" opacity="${privateFace?'.45':'.65'}">${ellipse(kind==='croissant'?73:kind==='baguette'?68:63,129,kind==='croissant'||kind==='baguette'?6:8,4,'#e2a08e')}${ellipse(kind==='croissant'?123:kind==='baguette'?132:137,129,kind==='croissant'||kind==='baguette'?6:8,4,'#e2a08e')}</g>`
 s+=p(privateFace?'M68 88q6-6 14-3m31 1q8-7 15-1':angry?'M67 88l20 9m25 0 19-9':unimpressed?'M66 92q9-5 22-2m23-2q11-1 20 4':'M68 89q7-4 14-1m31 0q7-4 14 0','none','stroke-width="1.9"')
 const eyes=[78,121]
 const closed=['sleepy','delighted'].includes(reaction)&&!unimpressed
 if(closed){eyes.forEach(cx=>s+=p(`M${cx-9} 112q9 ${reaction==='delighted'?-11:9} 18 0`,'none','stroke-width="2.7"'))}
 else if(reaction==='dizzy'&&!angry){eyes.forEach(cx=>s+=p(`m${cx-7} 105 14 14m0-14-14 14`,'none','stroke-width="2.6"'))}
 else {
  eyes.forEach((cx,i)=>{
   if(reaction==='wink'&&i===1){s+=p(`M${cx-9} 112q9 9 18 0`);return}
   s+=ellipse(cx,111,11.5,15.5,'#fffdf4','stroke-width="2"')
   if(reaction==='heart'){s+=p(`M${cx} 119c-18-9-6-19 0-11 7-8 17 2 0 11Z`,'#c96151','stroke="none"')}
   else if(reaction==='sparkle'){s+=p(`m${cx} 102 3 6 5 3-5 3-3 6-3-6-5-3 5-3Z`,'#735e28','stroke="none"')}
   else {s+=ellipse(cx+lookX,privateFace?106:113+lookY,5.3,privateFace?6.8:8,ink,'stroke="none"')+circle(cx-1.8+lookX,(privateFace?106:113+lookY)-3,1.6,'#fffdf4','stroke="none"')}
  })
 }
 if(angry)s+=p('M66 99l23 4m22 0 23-4','none','stroke-width="3"')
 if(unimpressed)s+=p('M66 102q12-4 24 0l-1 8H67Zm44 0q12-4 24 0l-1 8h-22Z','#efc27e','stroke-width="1.8"')
 if(angry)s+=p('M91 142q9-9 18 0','none','stroke-width="2.7"')
 else if(unimpressed)s+=p('M91 140q10-3 18 0','none','stroke-width="2.7"')
 else if(reaction==='surprised')s+=ellipse(100,140,5,7,ink)
 else if(reaction==='delighted')s+=p('M89 135q11 4 22 0-1 16-11 16-9 0-11-16Z','#9b5848')
 else if(privateFace)s+=p(kind==='bagel'?'M94 139h11m2-1 3 2':'M94 139q6-1 12 0','none','stroke-width="2.6"')
 else s+=p('M91 137q9 9 18-1','none','stroke-width="2.5"')
 s+='</g>'
 if(angry)s+=p('M135 84v7m6-11v7m-12-1h7m1-9h7','none','stroke="#b75b3a" stroke-width="2"')
 if(reaction==='heart')s+=p('M151 39c-17-10-4-21 2-12 8-8 18 4-2 12Z','#de8c88','stroke-width="1.6"')
 if(reaction==='sparkle'||reaction==='delighted')s+=p('m36 30 3 8 8 3-8 3-3 8-3-8-8-3 8-3Zm159 20v12m-6-6h12','none','stroke="#a88d45" stroke-width="2"')
 return s
}

function frame(kind,dx,dy,reaction=''){
 // Keep each silhouette intact; the face aims inside it and CSS turns the whole pastry.
 return `<g transform="translate(26 13) scale(1.5)" stroke="${ink}" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round">${art(kind)}${face(kind,dx,dy,reaction)}</g>`
}

const selectedKinds = process.argv.slice(2)
if (selectedKinds.some(kind => !kinds.includes(kind))) throw new Error('Unknown food mascot')
for(const kind of selectedKinds.length ? selectedKinds : kinds){
 const dest=`characters/${kind}`;mkdirSync(dest,{recursive:true})
 for(const sheet of ['directions','reactions']){
  let body=''
  const reactions=['blink','heart','sparkle','surprised','wink','bashful','sleepy','dizzy','delighted']
  for(let i=0;i<9;i++){const x=(i%3)*360,y=Math.floor(i/3)*360;const dx=(i%3-1)*8,dy=(Math.floor(i/3)-1)*6;body+=`<g transform="translate(${x} ${y})">${frame(kind,sheet==='directions'?dx:0,sheet==='directions'?dy:0,sheet==='reactions'?reactions[i]:'')}</g>`}
  const svg=`<svg xmlns="http://www.w3.org/2000/svg" width="1080" height="1080" viewBox="0 0 1080 1080">${body}</svg>`
  writeFileSync(`${dest}/${sheet}.svg`,svg);writeFileSync(`${dest}/${sheet}.png`,new Resvg(svg).render().asPng())
 }
 console.log('Drawn',kind)
}
