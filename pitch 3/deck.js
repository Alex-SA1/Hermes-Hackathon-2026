/* ClemenTime pitch: reveal.js for slides, GSAP for every scene's motion. */
const PRINT = /print-pdf/i.test(location.search);

function count(el, to, { from = 0, dec = 0, dur = 1.6, ease = 'power2.out' } = {}) {
  const o = { v: from };
  el.textContent = from.toFixed(dec);
  return gsap.to(o, { v: to, duration: dur, ease, onUpdate: () => { el.textContent = o.v.toFixed(dec); } });
}

function splitChars(el) {
  if (el.dataset.split) return;
  el.dataset.split = '1';
  const walk = (node) => {
    [...node.childNodes].forEach((n) => {
      if (n.nodeType === 3) {
        const frag = document.createDocumentFragment();
        [...n.textContent].forEach((c) => {
          const s = document.createElement('span');
          s.className = 'ch'; s.style.display = 'inline-block'; s.textContent = c;
          frag.appendChild(s);
        });
        n.replaceWith(frag);
      } else walk(n);
    });
  };
  walk(el);
}

const $ = (s, root) => root.querySelector(s);
const $$ = (s, root) => [...root.querySelectorAll(s)];

/* Each scene builds its entrance on arrival and returns a finite timeline. Loops go outside it. */
const scenes = {
  cover(s) {
    splitChars($('.cover-name', s));
    gsap.to($$('.blob', s), { x: '+=40', y: '+=50', yoyo: true, repeat: -1, duration: 4, ease: 'sine.inOut' });
    return gsap.timeline()
      .from($('.cover-logo', s), { scale: 0, rotate: -120, duration: 1.2, ease: 'back.out(1.5)', transformOrigin: '50% 50%' })
      .from($('.cover-logo .hm', s), { rotation: -360, svgOrigin: '100 100', duration: 1.6, ease: 'power3.out' }, 0.4)
      .from($('.cover-logo .hh', s), { rotation: -120, svgOrigin: '100 100', duration: 1.6, ease: 'power3.out' }, 0.4)
      .from($$('.ch', s), { y: 180, opacity: 0, rotate: 8, stagger: 0.05, duration: 0.7, ease: 'back.out(2.2)' }, '-=0.7')
      .from($('.cover-line', s), { y: 50, opacity: 0, duration: 0.7, ease: 'power3.out' }, '-=0.2');
  },
  hook(s) {
    gsap.set($('.apps', s), { autoAlpha: 0 });
    return gsap.timeline().from($('.hook-a', s), { y: 80, opacity: 0, duration: 0.8, ease: 'power3.out' });
  },
  pct(s) {
    const dots = $('.dots', s);
    if (!dots.children.length) {
      for (let i = 0; i < 100; i++) {
        const d = document.createElement('div');
        d.className = 'dot' + ([34, 57, 81].includes(i) ? ' keep' : '');
        dots.appendChild(d);
      }
    }
    const num = $('.num', s);
    return gsap.timeline()
      .from($$('.dot', s), { scale: 0, duration: 0.4, stagger: { amount: 0.6, from: 'random' }, ease: 'back.out(2)' })
      .add(count(num, 3, { from: 100, dur: 2.4, ease: 'power3.inOut' }), 0.3)
      .to($('.pct', s), { color: '#FF3B3B', duration: 0.6 }, 2.2)
      .fromTo($$('.dot:not(.keep)', s), { opacity: 1 }, { opacity: 0.08, duration: 0.5, stagger: { amount: 2, from: 'random' }, immediateRender: false }, 0.8)
      .fromTo($$('.dot.keep', s), { scale: 1 }, { scale: 1.35, duration: 0.5, ease: 'back.out(3)', immediateRender: false }, 2.8)
      .from($('.pct-sub', s), { y: 40, opacity: 0, duration: 0.6 }, 2.6);
  },
  andrew(s) {
    const tl = gsap.timeline()
      .from($('.bubble', s), { scale: 0.7, opacity: 0, transformOrigin: '0% 100%', duration: 0.8, ease: 'back.out(1.7)' })
      .from($('.who', s), { opacity: 0, x: -30, duration: 0.5 }, '-=0.3');
    $$('.ring', s).forEach((r) => {
      const arc = $('.arc', r); const C = 2 * Math.PI * 42;
      gsap.set(arc, { strokeDasharray: C, strokeDashoffset: C });
      $('.num', r).textContent = '0';
    });
    return tl;
  },
  how(s) {
    const tl = gsap.timeline();
    const nodes = $$('.node', s); const paths = $$('.draw', s);
    paths.forEach((p) => { const L = p.getTotalLength(); gsap.set(p, { strokeDasharray: L, strokeDashoffset: L }); });
    nodes.forEach((n, i) => {
      tl.from(n, { scale: 0, duration: 0.7, ease: 'back.out(2)' }, i * 0.7)
        .from($('.node-l', n), { y: 40, opacity: 0, duration: 0.4 }, i * 0.7 + 0.3);
      if (paths[i]) tl.to(paths[i], { strokeDashoffset: 0, duration: 0.5, ease: 'power1.inOut' }, i * 0.7 + 0.45);
    });
    return tl.from($('.how-foot', s), { y: 30, opacity: 0, duration: 0.6 }, '+=0.2');
  },
  demo(s, ev) {
    const tl = gsap.timeline().from($('.live', s), { y: 40, opacity: 0, duration: 0.6, ease: 'power3.out' });
    if (!(ev && ev.previousSlide && ev.previousSlide.hasAttribute('data-auto-animate'))) {
      tl.from($('.fan', s), { y: 700, duration: 1.1, ease: 'power4.out' }, 0.2);
    }
    return tl;
  },
  ladder(s, ev) {
    const tl = gsap.timeline();
    const morphed = ev && ev.previousSlide && ev.previousSlide.hasAttribute('data-auto-animate');
    if (!morphed) tl.from($$('.phone', s), { y: 300, opacity: 0, stagger: 0.12, duration: 0.8, ease: 'power3.out' });
    tl.fromTo($('.up-arrow', s), { opacity: 0, x: -160, y: 160 }, { opacity: 0.9, x: 0, y: 0, duration: 1, ease: 'power3.out' }, 0.1);
    return tl.from($$('.step-tag', s), { scale: 0, duration: 0.5, stagger: 0.18, ease: 'back.out(2.5)' }, morphed ? 0.9 : 0.6);
  },
  pattern(s) {
    const tl = gsap.timeline()
      .from($('.title', s), { opacity: 0, y: -30, duration: 0.5 })
      .from($$('.pstat', s), { y: 60, opacity: 0, stagger: 0.25, duration: 0.6, ease: 'power3.out' }, 0.2)
      .from($('.flip', s), { x: 500, opacity: 0, rotate: 10, duration: 1, ease: 'power3.out' }, 0.5);
    tl.add(count($('.pstats .num', s), 74, { dur: 1.6 }), 0.4);
    return tl;
  },
  alts(s) {
    return gsap.timeline()
      .from($('.title', s), { opacity: 0, y: -30, duration: 0.5 })
      .from($$('.fc', s), { y: 160, opacity: 0, stagger: 0.12, duration: 0.7, ease: 'back.out(1.6)' }, 0.2);
  },
  money(s) {
    const tl = gsap.timeline()
      .from($('.title', s), { opacity: 0, y: -30, duration: 0.5 })
      .from($('.costs .cl', s), { opacity: 0, x: -40, duration: 0.5 }, 0.2)
      .from($$('.costs .sg', s), { scaleX: 0, opacity: 0, stagger: 0.15, duration: 0.6, ease: 'power3.out' }, 0.3)
      .from($('.costs .team', s), { opacity: 0, duration: 0.5 }, 1.0)
      .from($$('.eq > *', s), { y: 60, opacity: 0, stagger: 0.12, duration: 0.5, ease: 'back.out(1.8)' }, 1.1);
    $$('.costs .num', s).forEach((n) => tl.add(count(n, +n.dataset.to, { dur: 1.2 }), 0.3));
    return tl;
  },
  gtm(s) {
    const bubs = $$('.bub', s);
    const tl = gsap.timeline()
      .from($('.title', s), { opacity: 0, y: -30, duration: 0.5 })
      .from($('.gtm-phone', s), { y: 500, rotate: -8, duration: 1, ease: 'power4.out' }, 0.1)
      ;
    bubs.forEach((b, i) => gsap.to(b, { y: i % 2 ? 18 : -18, yoyo: true, repeat: -1, duration: 2.2 + i * 0.3, ease: 'sine.inOut', delay: 2 }));
    tl.from($$('.story .shook, .story .stime, .story .ssub', s), { y: 30, opacity: 0, stagger: 0.15, duration: 0.5, ease: 'power3.out' }, 0.7)
      .from($('.story .scta', s), { y: 60, opacity: 0, duration: 0.5, ease: 'back.out(2)' }, 1.1);
    gsap.fromTo($('.sbars b', s), { scaleX: 0 }, { scaleX: 1, duration: 6, ease: 'none', repeat: -1, delay: 0.6 });
    gsap.to($('.scta .up', s), { y: -8, yoyo: true, repeat: -1, duration: 0.6, ease: 'sine.inOut', delay: 1.6 });
    return tl;
  },
  privacy(s) {
    const orbit = $('.orbit', s);
    if (!orbit.children.length) {
      for (let i = 0; i < 18; i++) {
        const d = document.createElement('i'); const a = (i / 18) * Math.PI * 2;
        d.style.left = 300 + Math.cos(a) * 270 - 13 + 'px'; d.style.top = 300 + Math.sin(a) * 270 - 13 + 'px';
        orbit.appendChild(d);
      }
    }
    gsap.to(orbit, { rotate: 360, duration: 24, repeat: -1, ease: 'none' });
    gsap.to($$('.orbit i', s), { scale: 1.5, yoyo: true, repeat: -1, duration: 0.9, stagger: 0.1 });
    return gsap.timeline()
      .from($('.lockphone', s), { scale: 0, duration: 0.8, ease: 'back.out(2)' })
      .from($$('.orbit i', s), { opacity: 0, x: 0, duration: 0.4, stagger: 0.04 }, 0.3)
      .from($('.relay', s), { opacity: 0, x: 80, duration: 0.6 }, 0.8)
      .from($('.priv-a', s), { y: 60, opacity: 0, duration: 0.7, ease: 'power3.out' }, 0.9)
      .from($('.gdpr', s), { y: -40, opacity: 0, duration: 0.5 }, 1.2);
  },
  next(s) {
    return gsap.timeline()
      .from($('.title', s), { opacity: 0, y: -30, duration: 0.5 })
      .from($('.road', s), { scaleX: 0, duration: 1.6, ease: 'power2.inOut' }, 0.2)
      .from($$('.ms', s), { y: 80, opacity: 0, stagger: 0.35, duration: 0.6, ease: 'back.out(2)' }, 0.4);
  },
  team(s) {
    return gsap.timeline()
      .from($('.title', s), { opacity: 0, y: -30, duration: 0.5 })
      .from($$('.mate', s), { scale: 0, rotate: -25, stagger: 0.15, duration: 1, ease: 'elastic.out(1, 0.55)' }, 0.2);
  },
  close(s) {
    return gsap.timeline()
      .from($('.close-logo', s), { scale: 0, duration: 1, ease: 'back.out(1.6)', transformOrigin: '50% 50%' })
      .from($('.close-logo .hm', s), { rotation: -360, svgOrigin: '100 100', duration: 1.6, ease: 'power3.out' }, 0.2)
      .from($('.close-a', s), { y: 60, opacity: 0, duration: 0.7, ease: 'power3.out' }, 0.6);
  },
};

/* Fragment steps with custom motion (the reveal fragment is an empty marker). */
const steps = {
  ring(s, r) {
    const arc = $('.arc', r); const C = 2 * Math.PI * 42; const v = +arc.dataset.v;
    return gsap.timeline()
      .from(r, { x: 120, duration: 0.6, ease: 'power3.out' })
      .fromTo(arc, { strokeDashoffset: C }, { strokeDashoffset: C * (1 - v / 100), duration: 1.3, ease: 'power2.out' }, 0.2)
      .add(count($('.num', r), v, { dur: 1.3 }), 0.2);
  },
  swap(s) {
    const tt = $('.app.tt', s); const ig = $('.app.ig', s); const clock = $('.clock', s);
    const o = { m: 0 };
    return gsap.timeline()
      .set($('.apps', s), { autoAlpha: 1 })
      .from(tt, { scale: 0, duration: 0.5, ease: 'back.out(2)' })
      .from(clock, { opacity: 0, duration: 0.3 }, 0)
      .to($('.x', tt), { opacity: 1, scale: 1, duration: 0.3 }, 0.6)
      .to(tt, { y: 80, rotate: -14, opacity: 0.6, duration: 0.6, ease: 'power2.in' }, 0.9)
      .from($('.arrow', s), { x: -60, opacity: 0, duration: 0.4 }, 1.2)
      .from(ig, { scale: 0, rotate: 20, duration: 0.7, ease: 'back.out(2)' }, 1.5)
      .to(o, { m: 240, duration: 1.8, ease: 'power1.inOut', onUpdate: () => {
        const t = (23 * 60 + Math.round(o.m)) % 1440;
        clock.textContent = String(Math.floor(t / 60)).padStart(2, '0') + ':' + String(t % 60).padStart(2, '0');
      } }, 1.2)
      .to(clock, { color: '#FF3B3B', duration: 0.4 }, 2.8);
  },
  flip(s) {
    return gsap.timeline().to($('.flip-in', s), { rotateY: 180, duration: 1.1, ease: 'power3.inOut' });
  },
  bub(s, f) {
    return gsap.timeline().fromTo(f, { scale: 0 }, { scale: 1, duration: 0.6, ease: 'back.out(2.5)', immediateRender: false });
  },
  flipone(s, f) {
    return gsap.timeline().to($$('.fc-in', s)[+f.dataset.i], { rotateY: 180, duration: 0.9, ease: 'back.inOut(1.4)' });
  },
  flipall(s) {
    return gsap.timeline().to($$('.fc-in', s), { rotateY: 180, duration: 0.9, stagger: 0.18, ease: 'back.inOut(1.4)' });
  },
};

const SPOT = 'clementime-deck-spot';
function saveSpot() {
  if (PRINT) return;
  const i = Reveal.getIndices();
  const v = JSON.stringify({ h: i.h, v: i.v || 0, f: i.f === undefined ? -1 : i.f });
  try { localStorage.setItem(SPOT, v); } catch (e) {}
  try { sessionStorage.setItem(SPOT, v); } catch (e) {}
}
function loadSpot() {
  let v = null;
  try { v = localStorage.getItem(SPOT); } catch (e) {}
  if (!v) try { v = sessionStorage.getItem(SPOT); } catch (e) {}
  try { return v ? JSON.parse(v) : null; } catch (e) { return null; }
}
const ctxs = new Map();
function enter(section, ev) {
  const name = section.dataset.scene;
  if (!name || !scenes[name]) return;
  if (ctxs.has(section)) ctxs.get(section).revert();
  const ctx = gsap.context(() => {});
  ctxs.set(section, ctx);
  ctx.add(() => {
    const tl = scenes[name](section, ev);
    $$('.fragment.visible[data-anim]', section).forEach((f) => { const t = steps[f.dataset.anim](section, f); if (t) t.progress(1); });
    if (PRINT && tl) tl.progress(1);
  });
}
function leave(section) {
  if (section && ctxs.has(section)) { ctxs.get(section).revert(); ctxs.delete(section); }
}

Reveal.initialize({
  width: 1920, height: 1080, margin: 0, minScale: 0.05, maxScale: 4,
  center: false, hash: true, controls: false, progress: true, slideNumber: false,
  transition: 'slide', backgroundTransition: 'fade', transitionSpeed: 'default',
  autoAnimateDuration: 0.9, viewDistance: 2, autoAnimateEasing: 'cubic-bezier(.7,0,.2,1)',
  pdfSeparateFragments: false, pdfMaxPagesPerSlide: 1,
  plugins: [RevealNotes],
}).then(() => {
  if (PRINT) {
    $$('section[data-scene]', document).forEach((s) => {
      $$('.fragment', s).forEach((f) => f.classList.add('visible'));
      enter(s);
      $$('.fragment[data-anim]', s).forEach((f) => ctxs.get(s).add(() => steps[f.dataset.anim](s, f).progress(1)));
    });
    gsap.globalTimeline.getChildren(true, true, false).forEach((t) => { if (t.repeat() === -1) t.pause(0); });
    return;
  }
  const spot = loadSpot();
  if (spot && !location.hash.replace(/^#\/?/, '')) Reveal.slide(spot.h, spot.v, spot.f);
  enter(Reveal.getCurrentSlide(), {});
});

Reveal.on('slidechanged', (ev) => { saveSpot(); leave(ev.previousSlide); enter(ev.currentSlide, ev); });
Reveal.on('fragmentshown', (ev) => { saveSpot();
  const f = ev.fragment; const s = Reveal.getCurrentSlide();
  if (f.dataset.anim && steps[f.dataset.anim] && ctxs.has(s)) ctxs.get(s).add(() => steps[f.dataset.anim](s, f));
});
Reveal.on('fragmenthidden', (ev) => { saveSpot();
  const s = Reveal.getCurrentSlide();
  if (ev.fragment.dataset.anim) { leave(s); enter(s, {}); }
});

// No clicker: a mouse click anywhere goes to the next step.
if (!PRINT) document.addEventListener('click', (e) => { if (!e.target.closest('a,button,input')) Reveal.next(); });
