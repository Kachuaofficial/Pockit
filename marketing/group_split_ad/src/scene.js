// Pockit group-split ad. Every frame is renderAt(seconds); deterministic (no wall clock, no Math.random).
'use strict';
const $ = id => document.getElementById(id);
const clamp = (x, a = 0, b = 1) => Math.min(b, Math.max(a, x));
const lerp = (a, b, p) => a + (b - a) * p;
const prog = (t, a, b) => clamp((t - a) / (b - a));
const eout = p => 1 - Math.pow(1 - p, 3);
const ein = p => p * p * p;
const eio = p => p < .5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2;
// damped spring 0 -> 1 (overshoots), starts at t0
function spr(t, t0, f = 2, z = .4) {
  const x = t - t0; if (x <= 0) return 0;
  const w = 2 * Math.PI * f;
  return 1 - Math.exp(-z * w * x) * Math.cos(w * Math.sqrt(1 - z * z) * x);
}
const hop = (t, t0, d, h) => (t > t0 && t < t0 + d) ? h * 4 * ((t - t0) / d) * (1 - (t - t0) / d) : 0;
const squash = (t, tl) => t < tl ? 0 : .16 * Math.exp(-(t - tl) * 9) * Math.cos((t - tl) * 30);
const win = (t, a, b, f = .35) => Math.min(eout(prog(t, a, a + f)), 1 - ein(prog(t, b - f, b)));
const inr = (t, a, b) => t >= a && t < b;
function hash(n) { const x = Math.sin(n * 127.1 + 311.7) * 43758.5453; return x - Math.floor(x); }
function shake(t, amp) { return [amp * (Math.sin(t * 47) + Math.sin(t * 83) * .5), amp * (Math.cos(t * 59) + Math.sin(t * 97) * .5)]; }
const inr$ = n => '₹' + Math.round(n).toLocaleString('en-IN');
function vis(el, on) { el.style.display = on ? '' : 'none'; }
function tf(el, s) { el.style.transform = s; }
function op(el, o) { el.style.opacity = o; }

/* ------------------------------------------------------------------ characters */
const SIL = 'M158 149 C145 154 127 156 123 144 C115 119 151 80 190 62 C249 34 322 41 366 76 C413 113 428 173 416 231 C434 212 452 204 465 216 C483 232 464 270 425 295 C417 340 391 378 355 397 C313 420 260 426 208 415 C156 405 120 378 108 341 C102 324 100 305 102 285 C77 272 53 248 58 228 C64 206 91 211 115 231 C122 197 137 166 158 149 Z';
const SHADE = 'M407 160 C418 198 411 228 401 253 C417 234 446 215 458 222 C469 230 456 258 420 281 C412 329 387 366 351 388 C313 410 260 416 211 405 C167 396 137 376 122 347 C167 376 219 384 276 369 C351 349 389 276 407 160 Z';
const INK = '#512C23';
function beanSVG(p, pal, extra) {
  const st = `stroke="${INK}" stroke-linecap="round" stroke-linejoin="round" fill="none"`;
  return `<svg viewBox="0 0 512 512"><defs>
<linearGradient id="${p}b" x1="145" y1="70" x2="392" y2="417" gradientUnits="userSpaceOnUse"><stop offset="0" stop-color="${pal[0]}"/><stop offset=".57" stop-color="${pal[1]}"/><stop offset="1" stop-color="${pal[2]}"/></linearGradient>
<linearGradient id="${p}f" x1="0" y1="0" x2="0" y2="1"><stop stop-color="${pal[2]}"/><stop offset="1" stop-color="${pal[1]}"/></linearGradient></defs>
<ellipse cx="262" cy="456" rx="140" ry="16" fill="#000" opacity=".13"/>
<g fill="url(#${p}f)" stroke="${INK}" stroke-width="9" stroke-linejoin="round"><path d="M162 375 C148 395 145 428 157 442 C172 461 199 447 213 419 L227 388 Z"/><path d="M320 387 C315 410 321 445 341 449 C363 453 378 426 376 389 Z"/></g>
<path d="${SIL}" fill="url(#${p}b)" stroke="${INK}" stroke-width="9" stroke-linejoin="round"/>
<path d="${SHADE}" fill="${pal[3]}" opacity=".24"/>
<g fill="none" stroke="${INK}" stroke-width="8" stroke-linecap="round"><path d="M115 231 C123 237 130 244 136 251"/><path d="M416 231 C408 240 402 248 398 256"/></g>
<g fill="#FFFDF2" opacity=".8"><path d="M273 65 C300 61 334 70 352 87 C363 97 356 108 345 105 C325 99 306 86 280 82 C265 80 262 68 273 65 Z"/><ellipse cx="369" cy="115" rx="10" ry="13" transform="rotate(-34 369 115)"/></g>
<g fill="none" stroke="#F48F76" stroke-width="8.5" stroke-linecap="round"><path d="M171 247 l-4 9 M184 246 l-4 9"/><path d="M342 230 l-4 9 M355 228 l-4 9"/></g>
<g data-e="n"><ellipse cx="208" cy="224" rx="9.8" ry="11" fill="${INK}" transform="rotate(-8 208 224)"/><ellipse cx="319" cy="210" rx="9.8" ry="11" fill="${INK}" transform="rotate(-8 319 210)"/><circle cx="205" cy="220" r="2.5" fill="#FFF3C5"/><circle cx="316" cy="206" r="2.5" fill="#FFF3C5"/></g>
<g data-e="c" ${st} stroke-width="7"><path d="M197 226 q11 5 22 0"/><path d="M308 212 q11 5 22 0"/></g>
<g data-e="h" ${st} stroke-width="8"><path d="M196 231 q12 -17 24 0"/><path d="M307 217 q12 -17 24 0"/></g>
<g data-e="s"><circle cx="208" cy="222" r="20" fill="#fff" stroke="${INK}" stroke-width="6"/><circle cx="319" cy="208" r="20" fill="#fff" stroke="${INK}" stroke-width="6"/><circle cx="210" cy="224" r="7" fill="${INK}"/><circle cx="321" cy="210" r="7" fill="${INK}"/></g>
<g data-e="x" ${st} stroke-width="7"><path d="M198 212 l20 22 M218 212 l-20 22"/><path d="M309 198 l20 22 M329 198 l-20 22"/></g>
<g data-e="w"><ellipse cx="208" cy="226" rx="9" ry="10" fill="${INK}"/><ellipse cx="319" cy="212" rx="9" ry="10" fill="${INK}"/><path d="M188 200 L224 188 M302 178 L338 189" ${st} stroke-width="7"/></g>
<g data-m="o"><path d="M246 241 C258 242 278 239 287 232 C291 250 289 266 278 273 C264 282 251 269 246 241 Z" fill="${INK}" stroke="${INK}" stroke-width="5" stroke-linejoin="round"/><path d="M258 259 C266 250 279 250 285 255 C283 264 278 270 272 270 C266 270 261 266 258 259 Z" fill="#FF967F"/></g>
<g data-m="s"><path d="M244 246 q22 18 44 -8" ${st} stroke-width="7"/></g>
<g data-m="O"><ellipse cx="267" cy="258" rx="15" ry="19" fill="${INK}"/><ellipse cx="267" cy="268" rx="9" ry="6" fill="#FF967F"/></g>
<g data-m="w"><path d="M240 256 q7 -8 14 0 t14 0 t14 0 t14 0" ${st} stroke-width="6"/></g>
<g data-m="f"><path d="M250 256 L286 250" ${st} stroke-width="7"/></g>
<g data-m="b"><path d="M236 238 C258 244 290 236 302 226 C306 256 298 282 276 288 C254 294 238 270 236 238 Z" fill="${INK}" stroke="${INK}" stroke-width="5" stroke-linejoin="round"/><path d="M256 276 C266 264 284 264 294 270 C290 282 282 288 274 288 C266 288 259 284 256 276Z" fill="#FF967F"/></g>
<g data-a="sh" transform="rotate(-8 264 217)"><rect x="170" y="198" width="80" height="50" rx="20" fill="#23231D"/><rect x="280" y="198" width="80" height="50" rx="20" fill="#23231D"/><path d="M248 214 L282 214" stroke="#23231D" stroke-width="8"/><path d="M184 210 l22 0 M294 210 l22 0" stroke="#fff" stroke-width="5" opacity=".5" stroke-linecap="round"/></g>
<g data-a="sw"><path d="M396 140 C382 164 380 182 396 186 C412 182 410 164 396 140Z" fill="#8FD3F4" stroke="${INK}" stroke-width="4"/></g>
${extra || ''}</svg>`;
}
const CAP = `<g><path d="M140 128 C160 40 330 18 382 92 C330 80 220 92 140 128Z" fill="#3D5A99" stroke="${INK}" stroke-width="8" stroke-linejoin="round"/><path d="M364 86 C402 72 442 82 454 100 C422 106 392 102 368 100Z" fill="#2E4577" stroke="${INK}" stroke-width="7" stroke-linejoin="round"/><circle cx="262" cy="44" r="9" fill="#F2CF57" stroke="${INK}" stroke-width="4"/></g>`;
const FLOWER = `<g transform="translate(168 96)">${[0, 72, 144, 216, 288].map(a => `<ellipse rx="15" ry="22" cy="-20" fill="#F48FB1" stroke="${INK}" stroke-width="4" transform="rotate(${a})"/>`).join('')}<circle r="11" fill="#F2CF57" stroke="${INK}" stroke-width="4"/></g>`;

const CH = {};
function mkBean(key, pal, extra, seed) {
  const el = $('c_' + key);
  el.innerHTML = beanSVG(key, pal, extra);
  const q = s => [...el.querySelectorAll(s)];
  CH[key] = { el, kind: 'bean', seed, eyes: q('[data-e]'), mouths: q('[data-m]'), acc: q('[data-a]') };
}
function mkSuzu() {
  const el = $('c_suzu');
  const moods = { happy: 0, sleepy: 1, sad: 3, yay: 4, wow: 5, open: 6, read: 7, shy: 8, think: 9, angry: 10 };
  const imgs = {};
  for (const [k, i] of Object.entries(moods)) { const im = document.createElement('img'); im.src = `assets/suzu/s${i}.svg`; el.appendChild(im); imgs[k] = im; }
  CH.suzu = { el, kind: 'img', seed: 2.3, imgs };
}

/* ------------------------------------------------------------------ voice timings */
const VO = window.VO || [];
const COL = { momo: '#F2CF57', suzu: '#F6A5B8', rahul: '#8FD8BD', priya: '#C9B4F5', nar: '#FFFFFF' };
const NAME = { momo: 'MOMO', suzu: 'SUZU', rahul: 'RAHUL', priya: 'PRIYA', nar: '' };
function amp(who, t) {
  for (const l of VO) if (l.who === who && t >= l.s && t < l.e) { const e = l.env; return e[Math.min(e.length - 1, Math.floor((t - l.s) * 30))] || 0; }
  return 0;
}

function rig(key, o, t) {
  const c = CH[key];
  if (!o) { c.el.style.display = 'none'; return; }
  c.el.style.display = '';
  const a = amp(key, t);
  const still = o.still;
  const bob = still ? 0 : Math.sin(t * 2.6 + c.seed * 3) * .018;
  const sy = (o.sy || 1) * (1 + bob + a * .05), sx = (o.sx || 1) * (1 - bob * .6 - a * .02);
  const f = o.flip ? -1 : 1;
  const tilt = (o.r || 0) + (still ? 0 : a * Math.sin(t * 9) * 2.5);
  c.el.style.transform = `translate(${o.x - 256}px,${o.y - 470}px) rotate(${tilt}deg) scale(${o.s * sx * f},${o.s * sy})`;
  c.el.style.opacity = o.op == null ? 1 : o.op;
  c.el.style.zIndex = o.z == null ? 2 : o.z;
  if (c.kind === 'bean') {
    let e = o.eyes || 'n';
    const bt = (t + c.seed * 1.37) % (3.1 + c.seed * .3);
    if ((e === 'n' || e === 'w') && bt < .12 && !still) e = 'c';
    let m = o.mouth || 's';
    if (a > .12 && !still) m = (m === 'b') ? (a > .5 ? 'b' : 'o') : (a > .5 ? 'O' : 'o');
    for (const g of c.eyes) g.style.display = g.dataset.e === e ? '' : 'none';
    for (const g of c.mouths) g.style.display = g.dataset.m === m ? '' : 'none';
    const acc = o.acc || {};
    for (const g of c.acc) g.style.display = acc[g.dataset.a] ? '' : 'none';
  } else {
    const mood = o.mood || 'happy';
    for (const [k, im] of Object.entries(c.imgs)) im.style.display = k === mood ? 'block' : 'none';
  }
}

/* ------------------------------------------------------------------ static builds */
function build() {
  mkBean('momo', ['#FFF4BC', '#FFE58D', '#FFC95B', '#F7AE3C'], '', 0.0);
  mkBean('rahul', ['#E4F6EE', '#B4E6D2', '#7CCBB0', '#2F9C78'], CAP, 1.1);
  mkBean('priya', ['#F5EEFF', '#DCCBFA', '#B9A2F0', '#8C6BD6'], FLOWER, 1.7);
  mkSuzu();

  // S1 awning + bulbs
  let a = '';
  for (let i = 0; i < 12; i++) a += `<rect x="${i * 90}" y="250" width="90" height="170" fill="${i % 2 ? '#FFF4D6' : '#B4483B'}"/><circle cx="${i * 90 + 45}" cy="420" r="45" fill="${i % 2 ? '#FFF4D6' : '#B4483B'}"/>`;
  $('awn1').innerHTML = a + '<rect x="0" y="236" width="1080" height="24" fill="#3E2416"/>';
  let b = '';
  for (let i = 0; i < 11; i++) { const x = 70 + i * 94, y = 440 + Math.sin(Math.PI * i / 10) * 100; b += `<circle class="bulb" cx="${x}" cy="${y + 14}" r="12" fill="#FFE9A8"/>`; }
  $('bulbs1').innerHTML = b;
  // steam puffs
  let s = '';
  for (let i = 0; i < 8; i++) s += `<circle id="pf${i}" r="10"/>`;
  $('steam1').innerHTML = s;
  // rays (S1 title + S9)
  const rays = (n, R, c) => { let r = ''; for (let i = 0; i < n; i++) { const a0 = i * 2 * Math.PI / n, a1 = a0 + Math.PI / n; r += `<path d="M0 0 L${Math.cos(a0) * R} ${Math.sin(a0) * R} L${Math.cos(a1) * R} ${Math.sin(a1) * R} Z" fill="${c}"/>`; } return r; };
  $('gsRays').innerHTML = rays(18, 700, '#F2CF57') ;
  $('rays9g').innerHTML = rays(20, 1100, '#F2CF57');

  // S2 palms, waves, birds
  const palm = () => `<g class="sway"><path d="M0 0 C10 -150 -20 -320 30 -470" stroke="#7A4A2E" stroke-width="34" fill="none" stroke-linecap="round"/>
    <g transform="translate(30 -470)" fill="#3B7A55" stroke="#2A5A3E" stroke-width="5">
    <path d="M0 0 C60 -60 160 -50 230 20 C150 -10 80 -10 0 0Z"/><path d="M0 0 C-60 -70 -170 -60 -230 10 C-150 -20 -80 -15 0 0Z"/>
    <path d="M0 0 C40 -90 120 -140 200 -120 C120 -100 60 -60 0 0Z"/><path d="M0 0 C-30 -100 -110 -150 -190 -130 C-110 -100 -50 -60 0 0Z"/>
    <path d="M0 0 C70 10 150 60 190 140 C130 80 70 40 0 0Z" fill="#4F9A6A"/><path d="M0 0 C-70 10 -150 60 -180 140 C-120 80 -60 40 0 0Z" fill="#4F9A6A"/></g>
    <g fill="#7A4A2E"><circle cx="20" cy="-455" r="16"/><circle cx="44" cy="-450" r="15"/></g></g>`;
  $('palmL').innerHTML = palm(); $('palmR').innerHTML = palm();
  let w = '';
  for (let i = 0; i < 6; i++) { let d = `M0 ${1080 + i * 52}`; for (let k = 0; k < 14; k++) d += ` q 40 -12 80 0 t 80 0`; w += `<path class="wv" d="${d}" opacity="${.35 + i * .1}"/>`; }
  $('waves2').innerHTML = w;
  $('birds2').innerHTML = [0, 1, 2].map(i => `<path class="bd" d="M-18 0 q9 -10 18 0 q9 -10 18 0"/>`).join('');

  // S2 receipts: 3 named + 12 rain
  const R = [['BEACH SHACK', '₹2,068', 'Paid by Momo'], ['PETROL PUMP', '₹1,200', 'Paid by Priya'], ['HOTEL SEA BREEZE', '₹6,000', 'Paid by Suzu']];
  let rc = R.map((r, i) => `<div class="rcpt" id="rc${i}"><div class="t">${r[0]}</div><div class="a">${r[1]}</div><div class="p">${r[2]}</div><div class="stamp" id="st${i}">PAID</div></div>`).join('');
  const amts = ['₹340', '₹120', '₹800', '₹55', '₹1,500', '₹260', '₹90', '₹410', '₹75', '₹600', '₹180', '₹999'];
  rc += amts.map((v, i) => `<div class="rcpt rr" id="rr${i}"><div class="t">BILL #${(i * 37 + 11) % 97}</div><div class="a">${v}</div><div class="p">Paid by ???</div></div>`).join('');
  $('rcpts').innerHTML = rc;
  $('cups2').innerHTML = [0, 1, 2, 3].map(i => `<svg class="A cup2" width="90" height="100" style="left:0;top:0"><path d="M8 8 L82 8 L70 92 L20 92 Z" fill="#C0643B" stroke="#7A3A1E" stroke-width="5"/><ellipse cx="45" cy="9" rx="37" ry="8" fill="#E9B98A"/></svg>`).join('');

  // S3 rain, chat, calendar, calculator, notes
  $('rain3').innerHTML = Array.from({ length: 22 }, (_, i) => `<line class="rn" x1="0" y1="0" x2="-14" y2="44"/>`).join('');
  const MSG = [
    [25.8, 'priya', 'Petrol kisne bhara? ⛽'], [26.5, 'suzu', 'Hotel ka split kaun karega?'], [27.1, 'rahul', 'Main toh so raha tha 😴'],
    [27.7, 'momo', 'Shack ka bill maine diya!'], [28.4, 'priya', 'Mera ₹800 baaki hai!!'], [29.2, 'suzu', 'Kisne kitna diya??'],
    [29.8, 'priya', 'Hello???'], [30.8, 'momo', 'Maine UPI kiya tha! ✅'], [31.6, 'suzu', 'Screenshot bhejo'], [32.2, 'momo', 'Kaunsa wala? 😵'],
    [33.0, 'rahul', 'Kal de dunga, pakka! 👍'], [33.7, 'priya', '🙄🙄🙄']];
  window.MSG = MSG;
  let y = 196, ch = '';
  MSG.forEach(([tt, who, txt], i) => {
    const me = who === 'momo';
    const h = me ? 76 : 106;
    ch += `<div class="bub" id="mb${i}" style="top:${y}px;${me ? 'right:26px;background:#F9EDC3;transform-origin:100% 100%' : 'left:26px;background:#fff;transform-origin:0 100%'}">${me ? '' : `<span class="n" style="color:${{ priya: '#7A55C9', suzu: '#C24F72', rahul: '#2F8A6A' }[who]}">${who[0].toUpperCase() + who.slice(1)}</span>`}${txt}</div>`;
    MSG[i].push(y, h); y += h + 14;
  });
  $('chatScroll').innerHTML = ch;
  const PAGES = [['KAL', 'Rahul: "kal de dunga 👍"'], ['1 HAFTA BAAD', '"kal pakka 👍"'], ['1 MAHINA BAAD', '"bas kal 👍"'], ['3 MAHINE BAAD', '"...kal? 👍"']];
  $('calP').innerHTML = PAGES.map((p, i) => `<div class="A calpg" style="left:0;top:0;width:540px;height:620px;z-index:${10 - i};border-radius:26px;background:#FFFDF7;box-shadow:0 20px 40px rgba(0,0,0,.45);overflow:hidden;transform-origin:30px 30px">
     <div class="A" style="left:0;top:0;width:540px;height:130px;background:#B4483B;color:#fff;font-size:44px;font-weight:800;display:flex;align-items:center;justify-content:center">₹800 · Rahul</div>
     <div class="A" style="left:0;top:200px;width:540px;text-align:center;font-size:${i ? 74 : 150}px;font-weight:900;color:#23231D;letter-spacing:-2px">${p[0]}</div>
     <div class="A" style="left:0;top:${i ? 330 : 400}px;width:540px;text-align:center;font-size:38px;color:#6B6A60;font-weight:600">${p[1]}</div></div>`).join('');
  $('calcK').innerHTML = ['7', '8', '9', '÷', '4', '5', '6', '×', '1', '2', '3', '−', 'C', '0', '=', '+'].map((k, i) => `<div class="A ck" style="left:${(i % 4) * 72}px;top:${Math.floor(i / 4) * 86}px;width:62px;height:74px;border-radius:16px;background:${i % 4 === 3 ? '#F2CF57' : '#5A5A62'};color:${i % 4 === 3 ? '#23231D' : '#fff'};font-size:34px;font-weight:700;display:flex;align-items:center;justify-content:center">${k}</div>`).join('');
  const NOTES = [['Rahul 800??', '#FFE98A'], ['Petrol ÷4 ?', '#FFC3D3'], ['UPI kiya?', '#BDE3FF'], ['Hotel 6000/4', '#FFE98A'], ['Chai x12', '#C9F2D5'], ['Shack ?!', '#FFC3D3'], ['Kisne diya?', '#FFE98A'], ['₹₹₹ ???', '#BDE3FF'], ['kal?', '#FFC3D3'], ['HELP 😵', '#FFE98A']];
  $('notes').innerHTML = NOTES.map((n, i) => `<div class="note" id="nt${i}" style="background:${n[1]}">${n[0]}</div>`).join('');
  $('stars3g').innerHTML = [0, 1, 2].map(() => `<path class="st3" d="M0 -22 L6 -7 L22 -7 L9 3 L14 19 L0 9 L-14 19 L-9 3 L-22 -7 L-6 -7 Z"/>`).join('');

  // app: ring, keypad, home grid, store
  $('ring').innerHTML = ['#F2CF57', '#F6B8C6', '#D3C2F5', '#A9E0CB'].map((c, i) => `<circle class="arc" cx="80" cy="80" r="62" stroke="${c}" stroke-dasharray="0 400" stroke-dashoffset="${-i * 97.4}"/>`).join('');
  $('keys').innerHTML = ['1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '0', '⌫'].map((k, i) => `<div class="key" id="k${k === '.' ? 'dot' : k === '⌫' ? 'bk' : k}" style="left:${(i % 3) * 110}px;top:${Math.floor(i / 3) * 48}px">${k}</div>`).join('');
  $('fav').innerHTML = [['M', '#F2CF57'], ['S', '#F6B8C6'], ['P', '#D3C2F5'], ['R', '#A9E0CB']].map((m, i) => `<div class="ap fv" style="left:${i * 76}px;top:0;width:66px;text-align:center"><div class="av" style="position:relative;margin:0 auto;width:30px;height:30px;background:${m[1]}">${m[0]}</div><div style="font-size:11px;font-weight:600;margin-top:3px">₹1,500</div></div>`).join('');
  const HC = ['#F7D6E0', '#CDE7F7', '#FBE3B8', '#D5F0DD', '#E5DAF7', '#F9D3C2', '#CFE9E6', '#F3E2A9'];
  let hg = '';
  for (let i = 0; i < 16; i++) {
    const x = 26 + (i % 4) * 78, yy = 70 + Math.floor(i / 4) * 92;
    if (i === 13) hg += `<div class="ap" id="storeIc" style="left:${x}px;top:${yy}px;width:56px;height:56px;border-radius:16px;background:#fff;display:flex;align-items:center;justify-content:center;font-size:30px;box-shadow:0 4px 10px rgba(0,0,0,.15)">🛍️</div><div class="ap" style="left:${x - 6}px;top:${yy + 60}px;width:68px;text-align:center;font-size:10px;color:#fff;font-weight:600">Store</div>`;
    else hg += `<div class="ap" style="left:${x}px;top:${yy}px;width:56px;height:56px;border-radius:16px;background:${HC[i % 8]};opacity:.9"><div class="ap" style="left:16px;top:16px;width:24px;height:24px;border-radius:${i % 3 ? 6 : 12}px;background:rgba(255,255,255,.7)"></div></div><div class="ap" style="left:${x + 10}px;top:${yy + 64}px;width:36px;height:6px;border-radius:3px;background:rgba(255,255,255,.6)"></div>`;
  }
  $('hgrid').innerHTML = hg;
  const PC = [['#8FC7C2', '#4E8F8A'], ['#F2B08A', '#C66B3C'], ['#B9A7E8', '#6A55B5'], ['#9CC1F0', '#3E6FB8'], ['#A8D9A0', '#4F8F45'], ['#F0A3B5', '#B8506B'], ['#E9C98A', '#A57B26']];
  let sl = '';
  for (let i = 0; i < 10; i++) {
    const top = i * 88;
    if (i === 7) {
      sl += `<div class="sres" id="pcard" style="top:${top}px;height:78px;box-shadow:0 0 0 0 rgba(242,207,87,0)">
        <img src="assets/app_icon.png" class="ic" style="position:absolute">
        <svg class="ap" style="left:6px;top:5px" width="68" height="68"><circle id="prog" cx="34" cy="34" r="31" fill="none" stroke="#3B7A55" stroke-width="4" stroke-dasharray="0 200" transform="rotate(-90 34 34)" stroke-linecap="round"/></svg>
        <div class="ap" style="left:80px;top:13px;font-size:16px;font-weight:700">Pockit</div>
        <div class="ap mut" style="left:80px;top:34px;font-size:10.5px">Expense tracker &amp; group split</div>
        <div class="ap" id="pinst" style="left:80px;top:52px;font-size:10px;color:#6B6A60">4.8 ★ · Finance</div>
        <div class="pill" id="pbtn" style="left:246px;top:24px;width:66px;height:30px;background:#23231D;color:#fff;font-size:12px">Install</div></div>`;
    } else {
      const c = PC[i % 7];
      sl += `<div class="sres" style="top:${top}px"><div class="ic" style="background:${c[0]}"><div class="ap" style="left:14px;top:14px;width:28px;height:28px;border-radius:${i % 2 ? 8 : 14}px;background:${c[1]};opacity:.8"></div></div>
        <div class="bar" style="left:80px;top:18px;width:${120 + (i * 23) % 60}px;background:#C8CCD6"></div><div class="bar" style="left:80px;top:36px;width:${150 + (i * 17) % 40}px"></div><div class="bar" style="left:80px;top:54px;width:60px"></div>
        <div class="pill" style="left:246px;top:24px;width:66px;height:30px;border:1.5px solid #C8CCD6;color:#9AA0AC;font-size:12px">Install</div></div>`;
    }
  }
  $('slist').innerHTML = sl;
  const rows = ['qwertyuiop', 'asdfghjkl', 'zxcvbnm'];
  let kb = '';
  rows.forEach((r, ri) => [...r].forEach((ch, ci) => { const x = 6 + ri * 16 + ci * 34; kb += `<div class="ap kbk" id="kb_${ch}" style="left:${x}px;top:${14 + ri * 50}px;width:30px;height:42px;border-radius:7px;background:#fff;font-size:16px;display:flex;align-items:center;justify-content:center">${ch}</div>`; }));
  kb += `<div class="ap" style="left:70px;top:164px;width:212px;height:42px;border-radius:7px;background:#fff"></div><div class="ap" id="kb_go" style="left:290px;top:164px;width:56px;height:42px;border-radius:7px;background:#4A6CF7;color:#fff;font-size:13px;display:flex;align-items:center;justify-content:center">🔍</div>`;
  $('kb').innerHTML = kb;

  // tumbleweed
  const tw = document.createElement('div');
  tw.id = 'tumble'; tw.className = 'A';
  tw.innerHTML = `<svg width="150" height="150" viewBox="-75 -75 150 150" fill="none" stroke="#9B7A4A" stroke-width="5">${Array.from({ length: 9 }, (_, i) => `<ellipse rx="${60 - i * 3}" ry="${30 + i * 4}" transform="rotate(${i * 40})"/>`).join('')}</svg>`;
  $('appL').appendChild(tw);

  // grain
  const g = $('grain').getContext('2d');
  window.GRAIN = [];
  let sd = 1;
  const rnd = () => (sd = (sd * 16807) % 2147483647) / 2147483647;
  for (let f = 0; f < 10; f++) {
    const im = g.createImageData(540, 960);
    for (let i = 0; i < im.data.length; i += 4) { const v = 128 + (rnd() - .5) * 200; im.data[i] = im.data[i + 1] = im.data[i + 2] = v; im.data[i + 3] = 255; }
    GRAIN.push(im);
  }
}

/* ------------------------------------------------------------------ particles (confetti, coins, sparkles) */
const BURSTS = [
  [14.2, 540, 1250, 'sparkle', 26], [15.9, 430, 1000, 'sparkle', 18], [20.8, 560, 1000, 'sparkle', 18],
  [54.4, 230, 1550, 'sparkle', 24], [63.9, 540, 800, 'conf', 60], [71.0, 650, 1500, 'sparkle', 16],
  [80.6, 540, 900, 'sparkle', 20], [85.6, 540, 700, 'sparkle', 24], [92.0, 880, 1500, 'conf', 50],
  [102.0, 540, 500, 'conf', 140], [104.9, 540, 1080, 'sparkle', 30], [121.3, 540, 800, 'conf', 150],
  [122.45, 540, 1560, 'sparkle', 40], [125.1, 540, 300, 'conf', 120], [129.2, 540, 1150, 'conf', 90], [131.5, 540, 200, 'conf', 70]];
const CONF_C = ['#F2CF57', '#B4483B', '#3B7A55', '#432C40', '#F6A5B8', '#8FD8BD', '#C9B4F5', '#FFFFFF'];
function particles(ctx, t) {
  for (const [t0, x0, y0, kind, n] of BURSTS) {
    const dt = t - t0;
    if (dt < 0 || dt > 3.6) continue;
    for (let i = 0; i < n; i++) {
      const h1 = hash(t0 * 13 + i), h2 = hash(t0 * 7 + i * 3.3), h3 = hash(i * 9.1 + t0);
      if (kind === 'sparkle') {
        if (dt > 1.1) continue;
        const a = h1 * Math.PI * 2, sp = 300 + h2 * 700, k = 3.5;
        const d = sp * (1 - Math.exp(-k * dt)) / k;
        const x = x0 + Math.cos(a) * d, y = y0 + Math.sin(a) * d;
        const r = (8 + h3 * 12) * (1 - dt / 1.1);
        ctx.globalAlpha = 1 - dt / 1.1;
        ctx.fillStyle = h3 > .5 ? '#FFF6C9' : '#F2CF57';
        ctx.beginPath();
        for (let j = 0; j < 8; j++) { const rr = j % 2 ? r * .35 : r, aa = j * Math.PI / 4 + dt * 3; ctx.lineTo(x + Math.cos(aa) * rr, y + Math.sin(aa) * rr); }
        ctx.fill();
      } else {
        const vx = (h1 - .5) * 1800, vy = -(500 + h2 * 1300), k = 1.7, g = 1500;
        const e = (1 - Math.exp(-k * dt)) / k;
        const x = x0 + vx * e + Math.sin(dt * 5 + i) * 30, y = y0 + (vy + g / k) * e - g / k * dt;
        const rot = h3 * 6 + dt * (4 + h1 * 8);
        ctx.globalAlpha = clamp((3.6 - dt) / .6);
        ctx.fillStyle = CONF_C[i % CONF_C.length];
        ctx.save(); ctx.translate(x, y); ctx.rotate(rot); ctx.scale(Math.cos(dt * (6 + h2 * 6)), 1);
        ctx.fillRect(-9, -14, 18, 28); ctx.restore();
      }
    }
  }
  // coin rain (Rahul's ₹800)
  if (t > 106.9 && t < 111) {
    ctx.font = '900 34px Segoe UI';
    ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
    for (let i = 0; i < 40; i++) {
      const st = 106.9 + hash(i * 3.7) * 2.4, dt = t - st;
      if (dt < 0) continue;
      const x = 60 + hash(i * 5.3) * 960 + Math.sin(dt * 3 + i) * 20, y = -60 + dt * (700 + hash(i) * 500);
      if (y > 2000) continue;
      const sx = Math.abs(Math.cos(dt * 6 + i));
      ctx.globalAlpha = 1;
      ctx.save(); ctx.translate(x, y); ctx.scale(Math.max(.15, sx), 1);
      ctx.fillStyle = '#E9B93A'; ctx.beginPath(); ctx.arc(0, 0, 34, 0, 7); ctx.fill();
      ctx.fillStyle = '#F2CF57'; ctx.beginPath(); ctx.arc(0, 0, 27, 0, 7); ctx.fill();
      ctx.fillStyle = '#8a5a12'; ctx.fillText('₹', 0, 2); ctx.restore();
    }
  }
  ctx.globalAlpha = 1;
}

/* ------------------------------------------------------------------ scenes */
const EL = {};
function cache() { for (const e of document.querySelectorAll('[id]')) EL[e.id] = e; }

function camSet(s, x, y, r, extra) { tf(EL.cam, `translate(${x}px,${y}px) rotate(${r}deg) scale(${s})`); EL.cam.style.filter = extra || 'none'; }

function scene1(t, P) {
  const zoom = 1.12 - .12 * eio(prog(t, 0, 4.5)) + .07 * Math.exp(-Math.max(0, t - 5.2) * 5) * (t > 5.2);
  let [sx, sy] = t > 5.2 && t < 5.8 ? shake(t, 9 * (1 - prog(t, 5.2, 5.8))) : [0, 0];
  const p = prog(t, 9.1, 9.8);
  camSet(zoom * (1 + eio(p) * .5), sx, sy, eio(p) * 22, p > 0 ? `blur(${p * 10}px) saturate(${1 + p})` : '');
  // sun + bulbs + steam
  EL.sun1c.setAttribute('r', 300 + Math.sin(t * 1.3) * 12);
  document.querySelectorAll('.bulb').forEach((b, i) => b.setAttribute('opacity', .6 + .4 * Math.sin(t * 4 + i * 1.7)));
  for (let i = 0; i < 8; i++) {
    const cup = i < 4 ? 480 : 620, k = i % 4, ph = (t * .55 + k / 4) % 1;
    const c = EL['pf' + i];
    c.setAttribute('cx', cup + Math.sin(ph * 7 + k) * 16); c.setAttribute('cy', 1290 - ph * 230);
    c.setAttribute('r', 10 + ph * 24); c.setAttribute('opacity', Math.sin(Math.PI * ph) * .45);
  }
  // title
  const ts = t < 5.15 ? 0 : (t < 6.9 ? .25 + .75 * spr(t, 5.15, 2.2, .3) : 1 - eout(prog(t, 6.9, 7.3)));
  vis(EL.gsT, t > 5.15 && t < 7.3);
  tf(EL.gsT, `scale(${ts})`); EL.gsT.style.transformOrigin = '540px 260px';
  tf(EL.gsRays, `translate(540px,260px) rotate(${t * 25}deg)`);
  // characters
  const m = { x: 330, y: 1440, s: 1.15, r: 5 * eout(prog(t, .6, 1.2)) * (t < 5) };
  const r = { x: 770, y: 1440, s: 1.1, flip: true };
  if (t > 4.9 && t < 5.15) { m.sy = .9; m.sx = 1.08; }
  if (t >= 5.15) { m.y -= hop(t, 5.15, .6, 170); const q = squash(t, 5.75); m.sy = 1 - q; m.sx = 1 + q * .8; m.eyes = 'h'; m.mouth = 'b'; }
  if (t > 3.8) r.r = -7 * spr(t, 3.8, 1.6, .35) * (t < 5.25);
  if (t > 5.25 && t < 7.0) { r.eyes = 's'; r.mouth = 'O'; r.x += 30 * spr(t, 5.25, 2, .4); r.r = 8; }
  if (t > 7.0) { m.eyes = 'h'; m.mouth = 's'; r.eyes = 'n'; r.mouth = 'o'; m.r = Math.sin(t * 2) * 3; r.r = -Math.sin(t * 2) * 3; }
  P.momo = m; P.rahul = r;
}

function rcptPos(i, t, born, stamp, fly, at, stack) {
  const el = EL['rc' + i];
  if (t < born) { el.style.display = 'none'; return; }
  el.style.display = '';
  const s = spr(t, born, 2, .45);
  const f = eio(prog(t, fly, fly + .45));
  const x = lerp(at[0], stack[0], f), y = lerp(at[1], stack[1], f) - (1 - s) * 80;
  const sc = lerp(1, .42, f) * (.3 + .7 * s), rot = lerp(-4, stack[2], f);
  tf(el, `translate(${x - 150}px,${y - 100}px) rotate(${rot}deg) scale(${sc})`);
  const st = EL['st' + i];
  st.style.opacity = t > stamp ? 1 : 0;
  tf(st, `rotate(-14deg) scale(${t > stamp ? 1 + 1.5 * (1 - spr(t, stamp, 3, .5)) : 1})`);
}

function scene2(t, P) {
  const frz = Math.min(t, 24.0);
  // camera: gentle drift, freeze punch on "hisaab"
  const fz = prog(t, 24.0, 24.25);
  camSet(1.03 + .02 * Math.sin(t * .4) + eout(fz) * .12, 0, -eout(fz) * 120, 0, t > 24 ? `grayscale(${.75 * fz}) contrast(1.1)` : '');
  tf(EL.sunG2, `translate(0px,${lerp(760, 1030, prog(t, 10, 25))}px)`);
  document.querySelectorAll('.wv').forEach((w, i) => w.setAttribute('transform', `translate(${-((frz * (30 + i * 8) + i * 60) % 160)} ${Math.sin(frz * 1.5 + i) * 4})`));
  EL.foam2.setAttribute('transform', `translate(0 ${Math.sin(frz * 1.4) * 10})`);
  document.querySelectorAll('.sway').forEach((s, i) => s.setAttribute('transform', `rotate(${Math.sin(frz * 1.1 + i * 2) * 2.4})`));
  document.querySelectorAll('.bd').forEach((b, i) => b.setAttribute('transform', `translate(${((frz - 10) * (40 + i * 12) + i * 160) % 1300 - 100} ${330 + i * 60 + Math.sin(frz * 2 + i) * 14}) scale(${1 + Math.sin(frz * 9 + i) * .25} 1)`));
  EL.clouds2.setAttribute('transform', `translate(${(frz - 10) * 8} 0)`);
  // flashback label
  vis(EL.flbk, t > 9.9 && t < 12.3);
  tf(EL.flbk, `scale(${spr(t, 9.95, 2, .45) * (1 - eout(prog(t, 12.0, 12.3)))}) rotate(-3deg)`);
  // selfie flashes
  const fl = Math.max(t > 12.4 ? Math.exp(-(t - 12.4) * 7) : 0, t > 13.5 ? Math.exp(-(t - 13.5) * 7) : 0);
  vis(EL.flashF, (t > 12.4 && t < 12.85) || (t > 13.5 && t < 13.95));
  // props
  const shk = t > 14.6 && t < 17.4 ? spr(t, 14.7, 1.8, .45) * (1 - eout(prog(t, 17.0, 17.4))) : 0;
  vis(EL.shack, shk > .01); tf(EL.shack, `scaleY(${shk})`);
  const htl = t > 19.4 && t < 22 ? spr(t, 19.5, 1.8, .45) * (1 - eout(prog(t, 21.5, 21.9))) : 0;
  vis(EL.hotel, htl > .01); tf(EL.hotel, `scaleY(${htl})`);
  // scooter
  let SX = null;
  if (t > 17.1 && t < 19.7) {
    SX = t < 17.9 ? lerp(1400, 470, eout(prog(t, 17.1, 17.9))) : t < 18.9 ? 470 : lerp(470, -500, ein(prog(t, 18.9, 19.6)));
    const bob = Math.sin(t * 22) * 3;
    tf(EL.scooter, `translate(${SX - 280}px,${1380 + bob}px)`);
    const wr = (t * 900) % 360;
    EL.wh1.setAttribute('transform', `rotate(${-wr} 140 290)`); EL.wh2.setAttribute('transform', `rotate(${-wr} 440 290)`);
  }
  vis(EL.scooter, SX !== null);
  // credit card swipe
  vis(EL.card2, t > 19.8 && t < 20.9);
  if (t > 19.8) { const p = eio(prog(t, 19.9, 20.4)); tf(EL.card2, `translate(${lerp(420, 640, p)}px,${lerp(1150, 1080, p) - Math.sin(p * Math.PI) * 80}px) rotate(${lerp(-20, 12, p)}deg) scale(${spr(t, 19.8, 2.5, .5)})`); }
  // chai cups
  document.querySelectorAll('.cup2').forEach((c, i) => {
    const on = t > 13.8 && t < 14.7;
    c.style.display = on ? '' : 'none';
    const xs = [250, 470, 690, 900][i];
    const s = spr(t, 13.85 + i * .06, 2.2, .4);
    const clink = t > 14.15 ? Math.sin((t - 14.15) * 30) * 6 * Math.exp(-(t - 14.15) * 6) : 0;
    tf(c, `translate(${xs - 45 + (i < 2 ? 1 : -1) * clink}px,${1180 - s * 120}px) rotate(${(i - 1.5) * 8}deg) scale(${s})`);
  });
  // receipts
  const stack = [[120, 170, -12], [150, 200, 8], [130, 235, -3]];
  rcptPos(0, t, 15.1, 15.9, 16.8, [430, 1000], stack[0]);
  rcptPos(1, t, 17.7, 18.4, 18.9, [620, 900], stack[1]);
  rcptPos(2, t, 20.2, 20.8, 21.3, [640, 960], stack[2]);
  if (t > 23.3) for (let i = 0; i < 3; i++) { // stacked receipts drop too
    const el = EL['rc' + i], d = Math.max(0, frz - 23.3 - i * .1);
    tf(el, `translate(${stack[i][0] - 150 + d * 120}px,${stack[i][1] - 100 + d * d * 900}px) rotate(${stack[i][2] + d * 90}deg) scale(.6)`);
  }
  for (let i = 0; i < 12; i++) {
    const el = EL['rr' + i], st = 23.3 + hash(i) * .5, d = frz - st;
    el.style.display = d > 0 && t < 25.3 ? '' : 'none';
    if (d > 0) tf(el, `translate(${hash(i * 7) * 900 - 120 + Math.sin(d * 4 + i) * 40}px,${-300 + d * d * 1400 + d * 300}px) rotate(${(hash(i * 3) - .5) * 80 + d * 120 * (i % 2 ? 1 : -1)}deg) scale(${.55 + hash(i * 5) * .3})`);
  }
  vis(EL.hisaab, t > 24.0 && t < 25.3);
  tf(EL.hisaab, `scale(${.3 + .7 * spr(t, 24.0, 2.6, .35)}) rotate(-4deg)`);

  // characters
  const shades = { sh: t < 23.5 };
  const tt = frz;
  const base = [['momo', 250], ['suzu', 470], ['priya', 690], ['rahul', 900]];
  const drops = { momo: 10.4, suzu: 10.65, priya: 10.9, rahul: 11.15 };
  const o = {};
  for (const [k, x] of base) {
    const s = spr(t, drops[k], 1.5, .42);
    o[k] = t < drops[k] ? null : { x, y: 1770 - (1 - s) * 1500, s: .95, flip: k === 'rahul' || k === 'priya', still: t > 24, r: Math.sin(tt * 3 + x) * 2 };
  }
  if (o.momo) { o.momo.acc = shades; o.momo.mouth = 'b'; }
  if (o.suzu) o.suzu.mood = 'yay';
  if (o.priya) o.priya.mouth = 'o';
  if (o.rahul) o.rahul.mouth = 's';
  // selfie poses
  if (inr(t, 12.4, 13.5)) { o.momo.eyes = 'h'; o.suzu.mood = 'open'; o.priya.eyes = 'h'; o.priya.mouth = 'b'; o.rahul.eyes = 'c'; o.rahul.mouth = 'b'; }
  if (inr(t, 13.5, 14.6)) { o.momo.mouth = 'b'; o.suzu.mood = 'shy'; o.priya.eyes = 'c'; o.rahul.eyes = 'h'; o.rahul.mouth = 'b'; }
  // b) shack
  if (inr(t, 14.6, 17.2)) {
    const p = eout(prog(t, 14.6, 15.0));
    o.momo = { x: lerp(250, 400, p), y: 1780, s: lerp(.95, 1.1, p), acc: shades, eyes: 'h', mouth: 'b', sx: 1 + .06 * spr(t, 15.0, 2, .4) };
    o.suzu = { x: lerp(470, 150, p), y: 1680, s: .8, mood: 'open' };
    o.rahul = { x: lerp(900, 270, p), y: 1640, s: .72, flip: true, eyes: 'h', mouth: 's', z: 1 };
    o.priya = null;
  }
  // c) scooter
  if (inr(t, 17.2, 19.5) && SX !== null) {
    o.momo = o.suzu = null;
    o.priya = { x: SX + 60, y: 1660, s: .78, flip: true, eyes: 'h', mouth: 'b', r: -4 };
    o.rahul = { x: SX - 90, y: 1650, s: .72, flip: true, eyes: 'c', mouth: 'o', r: 3 };
  } else if (inr(t, 17.2, 19.5)) { o.momo = o.suzu = o.priya = o.rahul = null; }
  // d) hotel
  if (inr(t, 19.5, 21.8)) {
    const p = eout(prog(t, 19.5, 19.9));
    o.suzu = { x: 400, y: 1780 - (1 - p) * 300, s: 1.05, mood: t < 20.5 ? 'open' : 'yay' };
    o.momo = { x: 150, y: 1720, s: .82, acc: shades, mouth: 'b' };
    o.priya = o.rahul = null;
  }
  // e) sunset row
  if (t >= 21.8) {
    const p = eout(prog(t, 21.8, 22.3));
    const xs = { momo: 220, suzu: 430, priya: 650, rahul: 870 };
    for (const k in xs) o[k] = { x: xs[k], y: lerp(2100, 1800, p), s: .92, flip: k === 'rahul' || k === 'priya', r: t < 23.3 ? Math.sin(tt * 2.2 + xs[k]) * 4 : 0, still: t > 24 };
    o.momo.acc = shades; o.momo.eyes = t > 23.5 ? 's' : 'h'; o.momo.mouth = t > 23.5 ? 'O' : 's';
    o.suzu.mood = t > 23.5 ? 'wow' : 'happy';
    o.priya.eyes = t > 23.5 ? 's' : 'h'; o.priya.mouth = t > 23.5 ? 'O' : 's';
    o.rahul.eyes = t > 23.5 ? 'w' : 'c'; o.rahul.mouth = t > 23.5 ? 'w' : 's';
  }
  Object.assign(P, o);
  return fl;
}

function scene3(t, P) {
  let amp3 = t < 33.5 ? clamp((t - 25) / 8) * 10 : t > 39 ? clamp((t - 39) / 4) * 12 : 2;
  if (t > 42.6) amp3 = 16;
  const [sx, sy] = shake(t, amp3 * .5);
  camSet(1 + .03 * Math.sin(t * .7), sx, sy, 0, '');
  document.querySelectorAll('.rn').forEach((l, i) => { const y = ((t * 900 + i * 97) % 520) - 60; l.setAttribute('transform', `translate(${(i * 53) % 300 + 20} ${y})`); });
  const bolt = Math.max(t > 25.0 ? Math.exp(-(t - 25.0) * 8) : 0, t > 31.4 ? Math.exp(-(t - 31.4) * 10) * .8 : 0, t > 40.2 ? Math.exp(-(t - 40.2) * 10) * .8 : 0);
  EL.bolt3.setAttribute('opacity', bolt);
  // chat phone
  const chatOn = t < 35.8;
  vis(EL.chatL, chatOn);
  if (chatOn) {
    const out = ein(prog(t, 35.0, 35.7));
    const [px, py] = shake(t * 1.3, amp3 * .6);
    tf(EL.cphone, `translate(${px - out * 1100}px,${py + (1 - spr(t, 24.95, 1.5, .5)) * 300}px) rotate(${Math.sin(t * 31) * amp3 * .08 - out * 20}deg)`);
    let H = 0;
    MSG.forEach(([tt, who, txt, y, h], i) => {
      const el = EL['mb' + i];
      const s = spr(t, tt, 2.4, .45);
      el.style.display = t > tt ? '' : 'none';
      tf(el, `scale(${s})`);
      if (t > tt) H = y + h;
    });
    const scroll = Math.max(0, H - 1040);
    tf(EL.chatScroll, `translateY(${-scroll}px)`);
    const n = Math.floor(clamp((t - 25.5) / 7) * 99);
    EL.unread.textContent = n >= 99 ? '99+' : n;
    tf(EL.unread, `scale(${1 + .2 * Math.abs(Math.sin(t * 9))})`);
  }
  // calendar
  const calOn = t > 35.2 && t < 39.2;
  vis(EL.calP, calOn);
  if (calOn) {
    const inn = spr(t, 35.3, 1.6, .45), out = ein(prog(t, 38.7, 39.2));
    tf(EL.calP, `translate(${-out * 900}px,${(1 - inn) * 1300}px) rotate(${(1 - inn) * 10 - out * 20}deg)`);
    document.querySelectorAll('.calpg').forEach((pg, i) => {
      const tear = [36.05, 36.75, 37.45][i];
      if (tear == null || t < tear) { tf(pg, 'none'); pg.style.opacity = 1; return; }
      const d = t - tear;
      tf(pg, `translate(${d * 300}px,${d * d * 2600}px) rotate(${d * 160}deg)`); pg.style.opacity = clamp(1 - d * 1.5);
    });
  }
  // calculator + notes
  const dOn = t > 38.4;
  vis(EL.calc, dOn); vis(EL.notes, dOn); vis(EL.stars3, t > 40 && t < 45.5);
  if (dOn) {
    tf(EL.calc, `translateY(${(1 - spr(t, 38.6, 1.6, .45)) * 700}px) rotate(${Math.sin(t * 25) * (t > 41 ? 3 : 0)}deg)`);
    const seq = [[38.6, '0'], [39.0, '800'], [39.4, '800+1200'], [39.9, '2000÷4'], [40.3, '500−69'], [40.7, '431×3??'], [41.1, '???'], [41.5, 'ERROR']];
    let txt = '0'; for (const [a, s] of seq) if (t > a) txt = s;
    if (t > 41.5) txt = Math.floor(t * 4) % 2 ? 'ERROR' : 'ERR0R';
    EL.calcD.textContent = txt;
    EL.calcD.style.background = t > 41.5 && Math.floor(t * 6) % 2 ? '#E9A99E' : '#B9C9A4';
    document.querySelectorAll('.ck').forEach((k, i) => { const on = t > 38.9 && t < 41.6 && Math.floor(t * 9) % 16 === Math.floor(hash(Math.floor(t * 9)) * 16) % 16 && i === Math.floor(hash(Math.floor(t * 9)) * 16); k.style.filter = on ? 'brightness(1.6)' : ''; });
    const tgt = [[380, 1250, -12], [820, 1260, 10], [450, 1640, 4], [790, 1560, -8], [330, 1460, 15], [930, 1380, 12], [610, 1700, -5], [470, 1180, 8], [740, 1750, -14], [700, 1150, 6]];
    for (let i = 0; i < 10; i++) {
      const el = EL['nt' + i], st = 39.0 + i * .42;
      el.style.display = t > st ? '' : 'none';
      if (t <= st) continue;
      const s = spr(t, st, 2.2, .45);
      const fromX = i % 2 ? 1300 : -300, fromY = 200 + hash(i) * 600;
      const [x, y, r] = tgt[i];
      const wob = t > 42.6 ? Math.sin(t * 30 + i) * 4 : 0;
      tf(el, `translate(${lerp(fromX, x - 95, s)}px,${lerp(fromY, y - 85, s)}px) rotate(${r * s + (1 - s) * 90 + wob}deg)`);
    }
    document.querySelectorAll('.st3').forEach((s, i) => { const a = t * 5 + i * 2.1; s.setAttribute('transform', `translate(${150 + Math.cos(a) * 110} ${80 + Math.sin(a) * 30}) scale(${.8 + Math.sin(a) * .2})`); });
    tf(EL.stars3, `translate(${600 - 150}px,${1180 - 80}px)`);
  }
  // characters
  if (t < 35.2) {
    P.momo = t > 26.2 ? { x: 170, y: 1960 - spr(t, 26.2, 1.6, .45) * 100, s: .72, eyes: 'w', mouth: t > 30.8 && t < 32.6 ? 'o' : 'w', acc: { sw: true } } : null;
    P.priya = t > 27.4 ? { x: 920, y: 1960 - spr(t, 27.4, 1.6, .45) * 100, s: .72, flip: true, eyes: 'n', mouth: 'f', r: Math.sin(t * 8) * (t > 28.4 && t < 30.4 ? 5 : 0) } : null;
    P.rahul = t > 32.6 ? { x: 540, y: 1960 - spr(t, 32.6, 1.8, .4) * 170, s: .8, eyes: 'c', mouth: 's', acc: {} } : null;
  } else if (t < 38.8) {
    P.rahul = { x: 880, y: 1880, s: .85, flip: true, eyes: 'c', mouth: 'O', r: Math.sin(t * 3) * 6 };
  } else {
    const p = spr(t, 38.7, 1.6, .45);
    const dz = t > 40 ? Math.sin(t * 6) * 6 : 0;
    P.momo = { x: 600, y: 1900 - p * 180, s: 1.0, r: dz, eyes: t > 40 ? 'x' : 'w', mouth: t > 40 ? 'w' : 'f', acc: { sw: true } };
    if (t > 42.1) {
      const q = spr(t, 42.1, 1.7, .45);
      P.suzu = { x: lerp(1350, 880, q), y: 1880, s: .95, mood: t < 42.9 ? 'angry' : 'sad', r: t > 42.9 ? Math.sin(t * 14) * 3 : 0 };
    }
  }
}

/* ---- APP helpers */
function pageX(t, a, b) { // returns translateX in screen units; null if hidden
  if (t < a || t > b + .45) return null;
  const i = a > 0 ? (1 - eout(prog(t, a, a + .4))) * 352 : 0;
  const o = -eout(prog(t, b, b + .4)) * 352;
  return i + o;
}
const FOCI = [[48.6, 53.4, 1.32, 540, 368], [85.3, 88.8, 1.3, 540, 700], [103.3, 106.8, 1.3, 540, 1080], [117.3, 121.9, 1.32, 540, 808]];
function ripple(t, at) { // at: [[time,x,y],...]
  for (const [t0, x, y] of at) if (t > t0 && t < t0 + .45) { const p = (t - t0) / .45; EL.rip.style.display = ''; EL.rip.style.left = x + 'px'; EL.rip.style.top = y + 'px'; tf(EL.rip, `scale(${.4 + p * 1.6})`); op(EL.rip, 1 - p); return; }
  EL.rip.style.display = 'none';
}
const RIP = [[59.7, 314, 66], [60.9, 93, 256], [63.3, 176, 475], [74.5, 176, 398], [75.5, 310, 588], [76.3, 58, 520], [76.6, 168, 560], [76.9, 168, 560], [77.2, 168, 560], [79.9, 176, 593],
  [99.3, 254, 323], [101.8, 268, 185], [110.55, 54, 268], [112.7, 318, 585], [118.8, 279, 92 + 616 - 385 + 39]];
function typed(t, a, b, s) { return s.slice(0, Math.round(clamp((t - a) / (b - a)) * s.length)); }
function toast(t) {
  const T = [[65.9, 66.6, '🎉  Suzu joined Goa Trip'], [66.6, 67.8, '🎉  Priya joined Goa Trip'], [71.0, 73.6, '😅  Rahul joined… finally']];
  for (const [a, b, s] of T) if (t > a && t < b) { EL.toast.style.display = 'flex'; EL.toast.textContent = s; tf(EL.toast, `translateY(${(1 - spr(t, a, 2.2, .5)) * -90 - ein(prog(t, b - .2, b)) * 90}px)`); return; }
  EL.toast.style.display = 'none';
}

function sceneApp(t, P) {
  // camera / phone
  camSet(1, 0, 0, 0, '');
  let fs = 1, fx = 540, fy = 700;
  for (const [a, b, s, x, y] of FOCI) if (t > a - .1 && t < b + .1) { fs = 1 + (s - 1) * Math.min(eio(prog(t, a, a + .7)), 1 - eio(prog(t, b - .6, b))); fx = x; fy = y; }
  const ent = spr(t, 45.0, 1.25, .45);
  EL.phone.style.transformOrigin = `${fx - 170}px ${fy - 66}px`;
  const phOut = ein(prog(t, 124.3, 125.0));
  tf(EL.phone, `translateY(${(1 - ent) * 1500 - phOut * 300}px) rotate(${(1 - ent) * -14}deg) scale(${fs * (1 - phOut * .2)})`);
  // bg
  tf(EL.blobA1, `translate(${-200 + Math.sin(t * .3) * 120}px,${-150 + Math.cos(t * .25) * 100}px)`);
  tf(EL.blobA2, `translate(${500 + Math.cos(t * .27) * 120}px,${1100 + Math.sin(t * .31) * 120}px)`);
  op(EL.storeTint, eout(prog(t, 110, 110.8)));
  // pages
  const pages = { p0: [0, 47.0], p1: [47.0, 60.0], p2: [60.0, 74.8], p3: [74.8, 94.6], p4: [94.6, 110.0], p5: [110.0, 110.75], p6: [110.75, 200] };
  for (const [id, [a, b]] of Object.entries(pages)) { const x = pageX(t, a, b); vis(EL[id], x !== null); if (x !== null) tf(EL[id], `translateX(${x}px)`); }
  ripple(t, RIP); toast(t);
  // P0 splash
  tf(EL.p0i, `scale(${spr(t, 45.5, 2, .4)}) rotate(${(1 - spr(t, 45.5, 2, .4)) * -30}deg)`);
  op(EL.p0t, eout(prog(t, 46.0, 46.4)));
  // P1
  document.querySelectorAll('.p1s').forEach((c, i) => { const s = spr(t, 47.1 + i * .12, 1.8, .5); tf(c, `translateY(${(1 - s) * 70}px)`); op(c, clamp(s * 1.5)); });
  const cu = eout(prog(t, 48.8, 50.8));
  EL.p1get.textContent = inr$(874 * cu); EL.p1owe.textContent = inr$(170 * cu);
  tf(EL.p1c, `translateY(${-90 * eio(prog(t, 56, 57.6))}px)`);
  // P2
  EL.p2cnt.textContent = t > 63.8 ? '1 group' : '0 groups';
  const sh = t < 61.0 ? 0 : t < 63.4 ? spr(t, 61.0, 2, .55) : 1 - eio(prog(t, 63.4, 63.8));
  vis(EL.sheet, sh > .01); tf(EL.sheet, `translateY(${(1 - sh) * 420}px)`);
  EL.typed.textContent = typed(t, 61.7, 62.9, 'Goa Trip');
  op(EL.caret, Math.floor(t * 3) % 2);
  vis(EL.p2card, t > 63.8); tf(EL.p2card, `scale(${spr(t, 63.8, 2, .45)})`);
  const mem = 1 + (t > 65.9) + (t > 66.6) + (t > 71.0);
  EL.p2mem.textContent = `${mem} member${mem > 1 ? 's' : ''} · ₹0 spent`;
  [[1, 63.8], [2, 65.9], [3, 66.6], [4, 71.0]].forEach(([i, a]) => { vis(EL['av' + i], t > a); tf(EL['av' + i], `scale(${spr(t, a, 2.4, .4)})`); });
  vis(EL.p2wait, t > 67.2 && t < 71.0); EL.p2wait.textContent = 'Waiting for Rahul' + '.'.repeat(1 + Math.floor(t * 2.5) % 3);
  vis(EL.p2link, t > 64.6 && t < 65.8);
  if (t > 64.6) { const f = eio(prog(t, 65.15, 65.75)); tf(EL.p2link, `translate(${f * 300}px,${-f * 260}px) rotate(${f * -25}deg) scale(${spr(t, 64.6, 2.2, .45) * (1 - f * .7)})`); }
  // tumbleweed
  vis(EL.tumble, t > 68.3 && t < 70.8);
  if (t > 68.3) { const p = prog(t, 68.3, 70.8); tf(EL.tumble, `translate(${-160 + p * 1400}px,${1770 - Math.abs(Math.sin(p * 18)) * 60}px) rotate(${p * 900}deg)`); }
  // P3 detail + form
  const fm = t < 75.7 ? 0 : t < 80.1 ? spr(t, 75.7, 1.8, .6) : 1 - eio(prog(t, 80.1, 80.5));
  vis(EL.form, fm > .01); tf(EL.form, `translateY(${(1 - fm) * 640}px)`);
  vis(EL.fab, t < 80.3);
  const am = [[77.2, '₹6,000'], [76.9, '₹600'], [76.6, '₹60'], [76.3, '₹6']].find(([a]) => t > a);
  EL.famt.textContent = am ? am[1] : '₹0';
  tf(EL.famt, `scale(${1 + .12 * Math.exp(-Math.max(0, t - (am ? am[0] : 0)) * 10) * (am ? 1 : 0)})`);
  EL.ffor.textContent = typed(t, 77.4, 77.9, 'Hotel 🏨');
  op(EL.keys, 1 - eout(prog(t, 77.5, 77.8))); vis(EL.keys, t < 77.8);
  [['k6', 76.3], ['k0', 76.6], ['k0', 76.9], ['k0', 77.2]].forEach(([k]) => EL[k].style.background = '#fff');
  for (const [k, a] of [['k6', 76.3], ['k0', 76.6], ['k0', 76.9], ['k0', 77.2]]) if (t > a && t < a + .16) EL[k].style.background = '#F2CF57';
  document.querySelectorAll('.arc').forEach((c, i) => { const p = eout(prog(t, 78.0 + i * .3, 78.35 + i * .3)); c.setAttribute('stroke-dasharray', `${91.4 * p} 400`); });
  op(EL.ringSvg, eout(prog(t, 77.7, 78.0)));
  op(EL.ringT, eout(prog(t, 79.0, 79.3))); op(EL.ringS, eout(prog(t, 79.0, 79.3)));
  tf(EL.ringT, `scale(${spr(t, 79.0, 2.4, .4)})`); EL.ringT.style.transformOrigin = '80px 72px';
  document.querySelectorAll('.fv').forEach((f, i) => { const s = spr(t, 78.6 + i * .15, 2.4, .45); tf(f, `scale(${s})`); vis(f, t > 78.6 + i * .15); });
  [['e1', 80.6], ['e2', 81.3], ['e3', 81.9]].forEach(([id, a]) => { vis(EL[id], t > a); tf(EL[id], `translateX(${(1 - spr(t, a, 1.8, .55)) * 360}px)`); });
  EL.p3tot.textContent = inr$(7440 * eout(prog(t, 80.6, 82.5)));
  const bl = eout(prog(t, 85.5, 86.3));
  EL.p3balv.textContent = inr$(69 * bl); EL.p3balt.textContent = t > 85.5 ? 'You owe overall' : 'All settled';
  tf(EL.p3bal, `scale(${1 + .06 * Math.sin(Math.PI * prog(t, 85.5, 86.4))})`);
  tf(EL.p3c, `translateY(${-28 * eio(prog(t, 82.0, 82.6))}px)`);
  document.querySelectorAll('.exp .pb').forEach((b, i) => { const a = [89.6, 90.4, 91.2][i]; const on = t > a && t < 94.5; b.style.background = on ? '#F2CF57' : 'transparent'; b.style.color = on ? '#23231D' : '#6B6A60'; tf(b.parentElement, `translateX(${(1 - spr(t, a, 1.6, .5)) * 360 * 0}px) scale(${1 + .05 * Math.sin(Math.PI * prog(t, a, a + .4))})`); });
  // P4 settle
  const r1 = t > 102.0 ? 2 : t > 99.4 ? 1 : 0;
  EL.r1chip.textContent = ['Mark paid', 'Pending approval', 'Settled ✓'][r1];
  EL.r1chip.style.background = ['#23231D', '#F8EBC8', '#DDEFE5'][r1]; EL.r1chip.style.color = ['#fff', '#A56A10', '#3B7A55'][r1];
  tf(EL.r1chip, `scale(${1 + .15 * Math.exp(-Math.max(0, t - (r1 === 2 ? 102 : 99.4)) * 8) * (r1 > 0)})`);
  EL.row1.style.boxShadow = t > 96.2 && t < 99.4 ? `0 0 0 ${2 + Math.sin(t * 8)}px #F2CF57` : 'none';
  EL.row1.style.background = t > 96.2 && t < 99.4 ? '#FFFBEA' : 'transparent';
  const bn = spr(t, 99.5, 2, .55);
  vis(EL.banner, t > 99.5); tf(EL.banner, `translateY(${(1 - bn) * -40}px)`); op(EL.banner, clamp(bn));
  const done = t > 102.0;
  EL.banner.style.background = done ? '#DDEFE5' : '#F8EBC8';
  EL.hg.textContent = done ? '✅' : '⏳';
  tf(EL.hg, done ? 'none' : `rotate(${Math.floor(t - 99.5) * 180 + eio((t - 99.5) % 1) * 180}deg)`);
  EL.banT.textContent = done ? 'Payment confirmed' : 'Payment Waiting for Approval';
  EL.banS.textContent = done ? 'Rahul → Priya ₹81 settled. Balances updated.' : 'Rahul marked ₹81 paid to Priya. Balance settles once they confirm.';
  vis(EL.banBtn, t > 100.5 && !done); tf(EL.banBtn, `scale(${spr(t, 100.5, 2.4, .45)})`);
  EL.smart.style.boxShadow = t > 103.3 && t < 107 ? `0 0 0 ${3 + 2 * Math.sin(t * 6)}px #F2CF57` : 'none';
  tf(EL.smartI, `rotate(${t * 90}deg) scale(${1 + .2 * Math.sin(t * 6)})`);
  const mg = eio(prog(t, 104.2, 104.9));
  tf(EL.sm1, `translateX(${mg * 70}px)`); tf(EL.sm2, `translateX(${-mg * 60}px)`); op(EL.sm1, 1 - mg); op(EL.sm2, 1 - mg);
  vis(EL.sm3, t > 104.9); tf(EL.sm3, `scale(${spr(t, 104.9, 2.4, .4)})`);
  // notification
  const nt = t > 106.9 && t < 110.2;
  EL.notif.style.display = nt ? 'flex' : 'none';
  if (nt) tf(EL.notif, `translateY(${(1 - spr(t, 106.9, 1.8, .5)) * -260 - ein(prog(t, 109.7, 110.2)) * 260}px)`);
  // P5 home
  tf(EL.storeIc, `scale(${t > 110.55 && t < 110.75 ? .88 : 1})`);
  // P6 store
  const kbOn = t < 113.1;
  vis(EL.kb, kbOn); tf(EL.kb, `translateY(${(1 - eout(prog(t, 110.9, 111.2))) * 240 + eio(prog(t, 112.8, 113.1)) * 240}px)`);
  const q = typed(t, 111.4, 112.4, 'Pockit');
  EL.stype.textContent = q; op(EL.scaret, t < 112.7 ? Math.floor(t * 3) % 2 : 0);
  document.querySelectorAll('.kbk').forEach(k => k.style.background = '#fff');
  if (t > 111.4 && t < 112.5) { const ch = 'pockit'[Math.min(5, Math.floor((t - 111.4) / (1 / 6)))]; if ((t - 111.4) % (1 / 6) < .1) EL['kb_' + ch].style.background = '#BFC6D6'; }
  EL.kb_go.style.filter = t > 112.7 && t < 112.85 ? 'brightness(1.4)' : '';
  vis(EL.sres, t > 113.1); op(EL.sres, eout(prog(t, 113.1, 113.4)));
  const scr = (tt) => tt < 113.8 ? 0 : tt < 115.0 ? 300 * eio(prog(tt, 113.8, 115.0)) : tt < 115.6 ? lerp(300, 210, eio(prog(tt, 115.0, 115.6))) : tt < 116.0 ? 210 : 210 + 175 * eout(prog(tt, 116.0, 117.3));
  const sv = scr(t), v = (scr(t + .033) - sv) / .033;
  tf(EL.slist, `translateY(${-sv}px)`);
  EL.slist.style.filter = Math.abs(v) > 60 ? `blur(${Math.min(2.2, Math.abs(v) / 260)}px)` : '';
  EL.pcard.style.boxShadow = t > 117.3 ? `0 0 0 ${3 + 2 * Math.sin(t * 7)}px #F2CF57, 0 10px 30px rgba(242,207,87,.6)` : 'none';
  tf(EL.pcard, `scale(${1 + .05 * Math.sin(Math.PI * prog(t, 117.3, 117.8))})`);
  const ip = eio(prog(t, 119.0, 121.2));
  EL.prog.setAttribute('stroke-dasharray', `${ip * 194.8} 200`);
  EL.prog.style.opacity = t > 119 && t < 121.5 ? 1 : 0;
  EL.pbtn.textContent = t > 121.3 ? 'Open' : t > 119.0 ? Math.round(ip * 100) + '%' : 'Install';
  EL.pbtn.style.background = t > 121.3 ? '#F2CF57' : t > 119 ? '#ECE7DC' : '#23231D';
  EL.pbtn.style.color = t > 119 ? '#23231D' : '#fff';
  EL.pinst.textContent = t > 121.3 ? 'Installed ✓' : '4.8 ★ · Finance';
  EL.pinst.style.color = t > 121.3 ? '#3B7A55' : '#6B6A60'; EL.pinst.style.fontWeight = t > 121.3 ? 700 : 400;
  tf(EL.pinst, `scale(${t > 121.3 ? spr(t, 121.3, 2.4, .4) : 1})`); EL.pinst.style.transformOrigin = '0 50%';

  // characters
  const Y = 1935, S = .82;
  const m = { x: 175, y: Y, s: S }, z = { x: 905, y: Y, s: S, flip: false, mood: 'happy' };
  if (t < 47) { m.eyes = 'w'; m.mouth = 's'; z.mood = 'open'; z.x = lerp(880, 905, eout(prog(t, 45, 46))); }
  if (inr(t, 47, 54.4)) { m.eyes = 'n'; m.mouth = 's'; z.mood = 'happy'; }
  if (inr(t, 54.4, 60)) { m.y -= hop(t, 54.4, .5, 120); m.eyes = 'h'; m.mouth = 'b'; z.mood = 'yay'; }
  if (inr(t, 60, 68.2)) { m.eyes = 'n'; m.mouth = 's'; z.mood = 'happy'; }
  if (inr(t, 68.2, 71.0)) { m.eyes = 'w'; m.mouth = 'f'; m.y -= Math.abs(Math.sin(t * 9)) * 14; z.mood = 'think'; }
  if (inr(t, 71.0, 75)) { m.eyes = t > 72.2 ? 'h' : 'n'; m.mouth = 'b'; m.r = t > 72.2 ? Math.sin(t * 20) * 3 : 0; z.mood = t < 72.4 ? 'angry' : 'happy'; }
  if (inr(t, 75, 85.4)) { m.eyes = 'n'; m.mouth = 's'; z.mood = t > 80.6 ? 'yay' : 'read'; }
  if (inr(t, 85.4, 89)) { m.eyes = 'h'; m.mouth = 'b'; m.y -= hop(t, 85.6, .5, 90); z.mood = 'happy'; }
  if (inr(t, 89, 95)) { m.eyes = 'h'; m.mouth = 's'; z.mood = t > 92 ? 'yay' : 'open'; z.y -= hop(t, 92.0, .5, 90); }
  if (inr(t, 95, 106.9)) { m.eyes = t > 102 ? 'h' : 'n'; m.mouth = t > 102 ? 'b' : 's'; z.mood = t > 103.4 ? 'open' : t > 102 ? 'yay' : 'happy'; }
  if (inr(t, 106.9, 110.4)) { m.eyes = 's'; m.mouth = 'O'; m.y -= hop(t, 106.95, .45, 140); z.mood = 'wow'; }
  if (t >= 110.4) {
    m.eyes = 'n'; m.mouth = 's'; z.mood = 'happy';
    if (inr(t, 113.6, 117.4)) { m.eyes = 'w'; m.mouth = 'f'; m.y -= Math.abs(Math.sin(t * 10)) * 16; m.r = Math.sin(t * 5) * 4; z.mood = 'think'; }
    if (inr(t, 117.4, 121.3)) { m.eyes = 'h'; m.mouth = 'b'; m.y -= hop(t, 117.45, .5, 120); z.mood = 'wow'; }
    if (t >= 121.3) {
      const p = eio(prog(t, 121.6, 122.2));
      m.x = lerp(175, 410, p); z.x = lerp(905, 670, p); m.eyes = 'h'; m.mouth = 'b'; z.mood = 'yay';
      m.y -= hop(t, 122.2, .5, 170); z.y -= hop(t, 122.2, .5, 170);
      m.r = 12 * Math.sin(Math.PI * prog(t, 122.2, 122.7)); z.r = -12 * Math.sin(Math.PI * prog(t, 122.2, 122.7));
    }
  }
  const lead = spr(t, 44.9, 1.6, .45);
  m.y += (1 - lead) * 500; z.y += (1 - lead) * 500;
  P.momo = m; P.suzu = z;
  // Priya + Rahul in the crowd from S5
  if (t > 66.6 && t < 110.4) {
    const pr = spr(t, 66.6, 2, .45), out = ein(prog(t, 110.0, 110.4));
    P.priya = { x: 405, y: 1960 - pr * 20 + out * 400, s: .7 * (.4 + .6 * pr), eyes: t > 106.9 ? 's' : 'h', mouth: t > 106.9 ? 'O' : 'b', z: 1 };
    if (inr(t, 89, 95)) P.priya.mouth = 's';
  }
  if (t > 71.0 && t < 110.4) {
    const rp = eout(prog(t, 71.0, 71.9)), out = ein(prog(t, 110.0, 110.4));
    P.rahul = { x: lerp(1350, 660, rp), y: 1955 + out * 400, s: .7, flip: true, eyes: t < 74 ? 'c' : 'n', mouth: 's', acc: { sw: t < 75 }, z: 1 };
    if (t > 98.8 && t < 101.5) { P.rahul.eyes = 'h'; P.rahul.mouth = 'b'; }
    if (t > 106.9) { P.rahul.eyes = 'h'; P.rahul.mouth = 'b'; P.rahul.sx = 1.08; }
  }
}

function scene9(t, P) {
  camSet(1, 0, 0, 0, '');
  tf(EL.rays9g, `translate(800px,800px) rotate(${t * 8}deg)`); EL.rays9g.setAttribute('transform', `translate(800 800) rotate(${t * 8})`);
  const d = spr(t, 125.0, 1.3, .5);
  const mv = eio(prog(t, 128.8, 129.8));
  const k = (1 + .25 * (1 - d)) * lerp(1, .62, mv);
  const rot = -3 + 9 * (1 - d);
  const cx = 540, cy = lerp(700, 545, mv);
  const T = `translate(${cx - 540}px,${cy - 700}px) rotate(${rot}deg) scale(${k})`;
  tf(EL.pola, T); tf(EL.polaB, T);
  const R = rot * Math.PI / 180;
  const place = (lx, ly) => { const dx = (lx - 430) * k, dy = (ly - 500) * k; return [cx + dx * Math.cos(R) - dy * Math.sin(R), cy + dx * Math.sin(R) + dy * Math.cos(R)]; };
  const cs = .78 * k;
  const pos = { momo: [150, 835], suzu: [340, 845], priya: [535, 838], rahul: [725, 835] };
  const o = {};
  for (const [key, [lx, ly]] of Object.entries(pos)) {
    const [x, y] = place(lx, ly - hop(t, 125.15 + lx / 3000, .45, 40));
    o[key] = { x, y, s: cs, r: rot + Math.sin(t * 3 + lx) * 2, flip: key === 'rahul' || key === 'priya' };
  }
  o.momo.eyes = 'h'; o.momo.mouth = 'b'; o.suzu.mood = 'yay'; o.rahul.eyes = 'h'; o.rahul.mouth = 'o'; o.priya.eyes = 'h'; o.priya.mouth = 'b';
  Object.assign(P, o);
  // CTA
  vis(EL.cta, t > 128.9);
  tf(EL.ctaIcon, `scale(${spr(t, 129.0, 2, .45)})`);
  const h = spr(t, 129.4, 1.8, .5); tf(EL.ctaH, `translateY(${(1 - h) * 80}px)`); op(EL.ctaH, clamp(h));
  const s = spr(t, 130.0, 1.8, .5); tf(EL.ctaS, `translateY(${(1 - s) * 60}px)`); op(EL.ctaS, clamp(s));
  tf(EL.badge, `scale(${spr(t, 130.4, 2, .4) * (1 + .03 * Math.sin(t * 5) * (t > 131.5))})`);
}

/* ------------------------------------------------------------------ main */
const SC = [['s1', 0, 9.8], ['s2', 9.75, 25.05], ['s3', 25.0, 45.25], ['app', 44.7, 125.05], ['s9', 125.0, 136]];
const LAYERS = { s1: ['bg1', 'fg1'], s2: ['bg2', 'fg2'], s3: ['bg3', 'fg3', 'chatL'], app: ['bgA', 'appL'], s9: ['bg9', 'fg9'] };
function capY(t) { return t < 9.8 ? 1730 : t < 25 ? 1835 : t < 38.6 ? 1300 : t < 45 ? 270 : t < 125 ? 1440 : 1835; }

function renderAt(t) {
  const P = { momo: null, suzu: null, rahul: null, priya: null };
  let flash = 0;
  vis(EL.notif, false);
  for (const [k, a, b] of SC) {
    const on = t >= a && t < b;
    for (const id of LAYERS[k]) vis(EL[id], on);
  }
  // pick the dominant scene for characters/camera (last active wins)
  let cur = 's1';
  for (const [k, a, b] of SC) if (t >= a && t < b) cur = k;
  if (cur === 's1') scene1(t, P);
  if (cur === 's2') flash = scene2(t, P) || 0;
  if (cur === 's3') scene3(t, P);
  if (cur === 'app') sceneApp(t, P);
  if (cur === 's9') scene9(t, P);
  // app wipe from S3 (circle from Suzu)
  if (t > 44.7 && t < 45.6) {
    vis(EL.wipe, true);
    const p = eio(prog(t, 44.7, 45.25));
    EL.wipe.style.clipPath = `circle(${p * 2300}px at 880px 1500px)`;
    op(EL.wipe, 1 - eout(prog(t, 45.25, 45.6)));
  } else vis(EL.wipe, false);
  for (const k of ['momo', 'suzu', 'rahul', 'priya']) rig(k, P[k], t);
  // flashes: S1->S2 whiteout, lightning S2->S3, selfies, S9 shutter
  const peaks = [[9.72, 6, 1], [25.0, 9, 1], [125.0, 5, 1], [124.95, 30, 0]];
  for (const [p, k, a] of peaks) if (t > p - .12 && a) flash = Math.max(flash, t < p ? (t - p + .12) / .12 : Math.exp(-(t - p) * k));
  vis(EL.flash, flash > .01); op(EL.flash, clamp(flash));
  // particles
  const ctx = EL.cv.getContext('2d'); ctx.clearRect(0, 0, 1080, 1920); particles(ctx, t);
  // captions
  let line = null;
  for (const l of VO) if (t >= l.s - .05 && t < l.e + .35) line = l;
  if (t > 129) line = null;
  if (line) {
    EL.cap.style.display = 'flex';
    EL.capIn.innerHTML = (NAME[line.who] ? `<span class="who" style="color:${COL[line.who]}">${NAME[line.who]}</span>` : '') + line.cap;
    const a = spr(t, line.s - .05, 2.6, .55);
    EL.cap.style.top = capY(t) + 'px';
    tf(EL.cap, `translateY(-50%) scale(${.85 + .15 * a})`); op(EL.cap, clamp(a * 1.4) * (1 - prog(t, line.e + .15, line.e + .35)));
  } else EL.cap.style.display = 'none';
  // grading
  const tint = t < 9.8 ? 'rgba(255,170,90,.35)' : t < 25 ? 'rgba(255,140,70,.38)' : t < 45 ? 'rgba(70,50,170,.4)' : t < 125 ? 'rgba(255,215,160,.22)' : 'rgba(255,190,120,.3)';
  EL.tint.style.background = tint;
  const leakOn = t < 25 || t > 125;
  vis(EL.leak, leakOn);
  if (leakOn) { tf(EL.leak, `translate(${-300 + Math.sin(t * .35) * 500}px,${-500 + Math.cos(t * .27) * 300}px)`); op(EL.leak, .5 + .3 * Math.sin(t * .9)); }
  const fr = Math.floor(t * 30);
  EL.grain.getContext('2d').putImageData(GRAIN[fr % GRAIN.length], 0, 0);
  const wx = Math.sin(fr * 1.7) * .6, wy = Math.cos(fr * 2.3) * .6;
  EL.stage.style.transform = `translate(${wx}px,${wy}px)`;
  op(EL.black, Math.max(1 - prog(t, 0, .5), prog(t, 134.4, 135)));
}

build(); cache();
window.renderAt = renderAt;
window.__ready = true;
const qs = new URLSearchParams(location.search);
if (qs.has('t')) renderAt(parseFloat(qs.get('t')));
else if (qs.has('play')) { const t0 = performance.now() - (parseFloat(qs.get('play')) || 0) * 1000; const loop = () => { renderAt((performance.now() - t0) / 1000 % 135); requestAnimationFrame(loop); }; loop(); }
else renderAt(0.8);
