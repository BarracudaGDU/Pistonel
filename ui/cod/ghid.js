// The first-use guide. It explains every card on the real pages, says what its buttons do, then goes in through those buttons.
const guide = (() => {
  let box,
    at = 0,
    run = 0,
    seen = false,
    busy = false,
    here = [],
    steps = [],
    spot = null;
  const did = () => {
      try {
        return seen || localStorage.getItem("ghid");
      } catch {
        return seen;
      }
    },
    keep = () => {
      seen = true;
      try {
        localStorage.setItem("ghid", "gata");
      } catch {
        /* storage is off */
      }
    };
  // How each place is entered and left: the element that is pressed, or the function that does it.
  const page = (n) => ({ in: `.panel[data-go='${n}']`, out: "[data-back]" }),
    panel = (s) => ({ in: s, leave: shut });
  const DOOR = {
    setari: { in: "[data-setup]", out: "[data-back]" },
    masina: { in: "[data-car='0']", out: "[data-back]" },
    Service: page("Service"),
    Acte: page("Acte"),
    Costuri: page("Costuri"),
    Date: page("Date"),
    revizie: panel("[data-add='rev']"),
    revizii: panel("[data-log]"),
    reparatie: panel("[data-add='fix']"),
    reparatii: panel("[data-fixlog]"),
    ani: { in: ".yb", leave: () => shutYears() },
    act: {
      in: ".line9 [data-sel]",
      leave: () => {
        if (front >= 0) pickPaper(front);
      },
    },
    innoire: panel(".open9 [data-renew]"),
    an: { in: ".yrow", out: "[data-back]" },
    peCe: panel("[data-whatfor]"),
    facturi: panel("[data-cats].cat:has(.n2, .n3)"),
    foto: panel("[data-shoot]"),
  };
  const has = {
    rev: (c) => c.work.some(isRev),
    fix: (c) => c.work.some((w) => !isRev(w)),
    cost: (c) => total(paid(c)) > 0,
    many: (c) => CATS.some((t) => c.photos.filter((p) => p.cat === t).length > 1),
    kept: (c) => c.photos.length,
    gaps: (c) => CATS.some((t) => !c.photos.some((p) => p.cat === t)),
    facts: (c) => c.facts.length,
  };
  const M0 = "masina",
    S = [M0, "Service"],
    A = [M0, "Acte"],
    C = [M0, "Costuri"],
    D = [M0, "Date"];
  // part, where, what is lit, title, text, buttons, label of the next button, only if
  const ALL = [
    {
      part: "Început",
      in: [],
      on: ".car",
      title: "Cardul mașinii",
      text: "Pătratul mare e actul care expiră primul. Lângă el vezi până când sunt bune celelalte.",
      keys: [["Săgeata", "deschide mașina"]],
    },
    {
      part: "Început",
      in: [],
      on: "[data-setup]",
      title: "Butonul de setări",
      text: "Aici alegi limba și tema și îți salvezi datele.",
      next: "Deschide setările",
    },
    {
      part: "Început",
      in: ["setari"],
      on: ".copy9",
      title: "Copia de siguranță",
      text: "Un singur fișier cu mașinile, pozele și facturile tale.",
      keys: [
        ["Salvează o copie", "o pui în Drive sau în telefon"],
        ["Adu o copie", "o deschizi pe orice telefon"],
      ],
    },
    {
      part: "Început",
      in: [],
      on: ".home > .give",
      title: "Susține aplicația",
      text: "Pistonel e gratuit și fără reclame. Dacă ți-e de folos, din colțul acesta poți dona cât vrei, pe Ko-fi. Semnul se aprinde puțin când deschizi o pagină.",
      then: () => shine(150),
      next: "Deschide mașina",
    },
    {
      part: "Început",
      in: [M0],
      on: ".almanac",
      title: "Ce expiră primul",
      text: "Ziua din calendar și câte zile mai ai. Portocaliu înseamnă că e aproape.",
      keys: [["Apeși pe calendar", "ajungi la Acte"]],
    },
    {
      part: "Service",
      in: [M0],
      on: ".panel[data-go='Service']",
      title: "Cardul Service",
      text: "Aici sunt reviziile și reparațiile, fiecare cu partea ei.",
      next: "Deschide Service",
    },
    {
      part: "Service",
      in: S,
      on: ".slab.rev",
      title: "Revizie periodică",
      text: "Câte zile mai sunt până la următoarea și la ce kilometraj vine.",
      keys: [
        ["Am făcut revizia", "o notezi pe cea nouă"],
        ["Istoric", "le vezi pe cele vechi"],
      ],
      next: "Intră",
    },
    {
      part: "Service",
      in: [...S, "revizie"],
      on: "#sheet .ask:not([hidden])",
      title: "Am făcut revizia",
      text: "Sunt trei întrebări scurte: când și la câți kilometri, ce s-a schimbat, cât a costat. La ultima poți pune și factura.",
    },
    {
      part: "Service",
      in: [...S, "revizii"],
      on: "#sheet .work",
      title: "Istoric revizii",
      text: "Fiecare revizie are rândul ei, cu ce s-a schimbat și cât a costat.",
      keys: [["Apeși pe rând", "adaugi factura, o modifici sau o ștergi"]],
      if: has.rev,
    },
    {
      part: "Service",
      in: S,
      on: ".slab.fix",
      title: "Serviceul mașinii",
      text: "Cât ai dat pe reparații anul acesta.",
      keys: [
        ["Adaugă o reparație", "notezi una nouă"],
        ["Istoric", "toate reparațiile, pe ani"],
      ],
      next: "Intră",
    },
    {
      part: "Service",
      in: [...S, "reparatie"],
      on: "#sheet .kinds",
      title: "Adaugă o reparație",
      text: "Alegi ce s-a reparat. Mai jos scrii costul și kilometrii și pui factura, ca poză sau PDF.",
    },
    {
      part: "Service",
      in: [...S, "reparatii"],
      on: "#sheet .chart4",
      title: "Graficul anilor",
      text: "Toți anii cu reparații, cu cel mai scump și cel mai ieftin marcați.",
      if: has.fix,
    },
    {
      part: "Service",
      in: [...S, "reparatii"],
      on: "#sheet .ybar",
      title: "Anul ales",
      text: "Lângă an vezi totalul lui, iar dedesubt lista reparațiilor.",
      keys: [["Butonul cu anul", "alegi alt an"]],
      next: "Alege anul",
      if: has.fix,
    },
    {
      part: "Service",
      in: [...S, "reparatii", "ani"],
      on: ".card4",
      title: "Alege anul",
      text: "Apeși pe un an și lista se schimbă. Graficul rămâne la fel.",
      if: has.fix,
    },
    {
      part: "Acte",
      in: [M0],
      on: ".panel[data-go='Acte']",
      title: "Cardul Acte",
      text: "Actele, de la cel mai apropiat de expirare la cel mai îndepărtat.",
      next: "Deschide Acte",
    },
    {
      part: "Acte",
      in: A,
      on: ".lines9",
      title: "Lista actelor",
      text: "Data, zilele rămase și o linie care se scurtează pe măsură ce trece timpul.",
      keys: [["Apeși pe un act", "se deschide rândul lui"]],
      next: "Deschide un act",
    },
    {
      part: "Acte",
      in: [...A, "act"],
      on: ".open9",
      title: "Un act deschis",
      text: "Firma, prețul și când l-ai verificat pe site.",
      keys: [
        ["Verifică online", "completează site-ul oficial și ia data de acolo"],
        ["Reînnoiește", "treci actul cel nou"],
        ["Clopoțelul", "alegi când te anunț"],
        ["Modifică", "corectezi datele"],
      ],
      next: "Intră",
    },
    {
      part: "Acte",
      in: [...A, "act", "innoire"],
      on: "#sheet form",
      title: "Reînnoiește",
      text: "Alegi pe cât timp l-ai făcut. Data nouă se calculează singură, iar tu o poți schimba.",
    },
    {
      part: "Acte",
      in: A,
      on: ".duo9",
      title: "Butoanele de la Acte",
      keys: [
        ["Verifică toate online", "deschide pe rând site-urile oficiale"],
        ["Istoric", "tot ce ai plătit pe acte, pe ani"],
      ],
    },
    {
      part: "Costuri",
      in: [M0],
      on: ".panel[data-go='Costuri']",
      title: "Cardul Costuri",
      text: "Ultimele 12 luni, cu cea mai scumpă marcată, și totalul de până acum.",
      next: "Deschide Costuri",
    },
    {
      part: "Costuri",
      in: C,
      on: ".grand",
      title: "Totalul",
      text: "Tot ce ai plătit pentru mașină, cu service și acte la un loc.",
      if: has.cost,
    },
    {
      part: "Costuri",
      in: C,
      on: ".years",
      title: "Costul pe ani",
      text: "Linia compară fiecare an cu cel mai scump.",
      keys: [["Apeși pe un an", "vezi plățile lui, pe luni"]],
      next: "Deschide un an",
      if: has.cost,
    },
    {
      part: "Costuri",
      in: [...C, "an"],
      on: ".diary section",
      title: "Un an, pe luni",
      text: "Fiecare plată, în luna ei.",
      keys: [["Săgețile de sus", "anul dinainte sau următorul"]],
      if: has.cost,
    },
    {
      part: "Costuri",
      in: C,
      on: ".whatfor",
      title: "Pe ce s-au dus",
      text: "Butonul adună banii pe feluri de lucrări și acte.",
      next: "Intră",
      if: has.cost,
    },
    {
      part: "Costuri",
      in: [...C, "peCe"],
      on: "#sheet .wherelist",
      title: "De la mare la mic",
      text: "Sus e lucrul pe care ai dat cel mai mult, cu numărul de plăți.",
      if: has.cost,
    },
    {
      part: "Date",
      in: [M0],
      on: ".panel[data-go='Date']",
      title: "Cardul Date",
      text: "Pozele actelor, facturile și datele din talon.",
      next: "Deschide Date",
    },
    {
      part: "Date",
      in: D,
      on: ".shelf",
      title: "Documentele tale",
      text: "Câte un card pentru fiecare fel de document. Cifra arată câte sunt înăuntru.",
      keys: [["Apeși pe card", "vezi documentele"]],
      if: has.kept,
    },
    {
      part: "Date",
      in: [...D, "facturi"],
      on: "#sheet .got, #sheet .rack",
      title: "Facturile",
      text: "Cele puse la o revizie sau reparație ajung singure aici.",
      keys: [
        ["Apeși pe una", "o deschizi"],
        ["Mai fotografiază una", "adaugi alta"],
      ],
      if: has.many,
    },
    {
      part: "Date",
      in: D,
      on: ".gaps",
      title: "Ce lipsește",
      text: "Documentele pe care nu le ai încă.",
      keys: [["Apeși pe unul", "se deschide camera"]],
      if: has.gaps,
    },
    {
      part: "Date",
      in: D,
      on: ".page .box",
      title: "Date din talon",
      text: "Seria de șasiu, motorul și restul, la îndemână când ți le cere cineva.",
      if: has.facts,
    },
    {
      part: "Date",
      in: D,
      on: "[data-shoot]",
      title: "Fotografiază un document",
      text: "Butonul te întreabă întâi ce document e.",
      next: "Intră",
    },
    {
      part: "Date",
      in: [...D, "foto"],
      on: "#sheet .cats",
      title: "Alegi felul",
      text: "Apeși pe document, faci poza și ajunge direct la locul ei.",
    },
    {
      part: "Mașina ta",
      in: [],
      on: "[data-newcar]",
      title: "Acum, mașina ta",
      text: "Fotografiezi talonul, iar aplicația citește datele de pe el.",
      next: "Adaugă mașina",
      skip: "Mai târziu",
      last: true,
    },
  ];
  const val = (x) => (typeof x === "function" ? x() : x),
    slow = (ms) => (calm.matches ? 0 : ms);
  const rest = (ms) => {
    const mine = run;
    return new Promise((ok, no) => setTimeout(() => (mine === run ? ok() : no(0)), slow(ms)));
  };
  // Resolves once the thing is on the page and it sits still. It looks a few times a second: looking at every frame would itself slow the phone down.
  const moving = (e) => {
    for (let x = e; x; x = x.parentElement)
      if (x.getAnimations().some((a) => a.playState === "running" && a.effect.getComputedTiming().iterations < 9)) return true;
    return false;
  };
  async function ready(s) {
    const mine = run,
      end = performance.now() + 9000;
    let last = "";
    while (performance.now() < end) {
      const e = $(s);
      if (e && e.offsetWidth && !document.documentElement.classList.contains("moving") && !$(".film.deep") && !moving(e)) {
        const q = e.getBoundingClientRect(),
          now = [q.x, q.y, q.width, q.height].map(Math.round).join();
        if (now === last) return e;
        last = now;
      } else last = "";
      await new Promise((ok) => setTimeout(ok, 50));
      if (mine !== run) throw 0;
    }
    throw 1;
  }
  // The rectangle around everything the step lights.
  function around(s) {
    const l = $$(s).filter((e) => e.offsetWidth),
      group = s.includes(", "),
      q = (group ? l : l.slice(0, 1)).map((e) => e.getBoundingClientRect()),
      x = Math.min(...q.map((r) => r.left)),
      y = Math.min(...q.map((r) => r.top));
    return {
      x,
      y,
      w: Math.max(...q.map((r) => r.right)) - x,
      h: Math.max(...q.map((r) => r.bottom)) - y,
      r: parseFloat(getComputedStyle(l[0]).borderTopLeftRadius) || 16,
      p: parseFloat(getComputedStyle(l[0]).borderTopLeftRadius) ? 7 : 12,
    };
  }
  const hole = () => parseFloat(getComputedStyle(document.documentElement).getPropertyValue("--st")) || 0; // the camera cutout
  const wrap = (q) => {
    // Round buttons sit close to the edges: their frame gets thinner on all sides at once, so it stays round and centred on them.
    if (q.h < 60 && q.r >= q.h / 2 - 1) {
      const p = Math.min(q.p || 7, q.x - 3, q.y - 3, innerWidth - q.x - q.w - 3);
      if (p >= 2) return { x: q.x - p, y: q.y - p, w: q.w + 2 * p, h: q.h + 2 * p, r: q.h / 2 + p };
    }
    const p = q.p || 7,
      x = Math.max(6, q.x - p),
      y = Math.max(6 + hole(), q.y - p),
      w = Math.min(innerWidth - 6, q.x + q.w + p) - x,
      h = Math.min(innerHeight - 6, q.y + q.h + p) - y;
    return { x, y, w, h, r: Math.min(q.r + p, h / 2, w / 2) };
  };
  // Everything that moves here only fades, slides or grows: the graphics chip does that alone, without the page being laid out or painted again.
  const EASE = "cubic-bezier(.3, .7, .2, 1)",
    play = (e, frames, ms, o = {}) => e.animate(frames, { duration: slow(ms), easing: EASE, fill: "both", ...o }),
    away = (e, ms, frames = [{}, { opacity: 0 }], o = {}) => {
      e.dataset.old = "";
      play(e, frames, ms, o).finished.then(
        () => e.remove(),
        () => {},
      );
    };
  const part = (name, q) => {
      const e = document.createElement("div");
      e.className = name;
      if (q) Object.assign(e.style, { left: q.x + "px", top: q.y + "px", width: q.w + "px", height: q.h + "px", borderRadius: q.r + "px" });
      return e;
    },
    now8 = (s) => $$(s, box).filter((e) => !("old" in e.dataset));
  const onto = (a, b) =>
    `translate(${b.x + b.w / 2 - a.x - a.w / 2}px, ${b.y + b.h / 2 - a.y - a.h / 2}px) scale(${b.w / a.w}, ${b.h / a.h})`;
  // The light goes from one place to the next: the two dark layers cross over, and the frame slides between them.
  function light(q) {
    const dim = part("dim8"),
      ring = part("hole8", q),
      from = spot;
    dim.append(part("cut8", q));
    ring.dataset.ghole = "";
    ring.style.setProperty("--sx", (q.w + 18) / q.w);
    ring.style.setProperty("--sy", (q.h + 18) / q.h);
    now8(".dim8").forEach((e) => away(e, 300, undefined, { delay: slow(130), easing: "linear" }));
    now8(".hole8").forEach((e) => away(e, 420, [{}, { opacity: 0, offset: 0.55 }, { opacity: 0, transform: onto(from, q) }]));
    box.prepend(dim);
    $$(".dim8", box).at(-1).after(ring);
    spot = q;
    play(dim, [{ opacity: 0 }, { opacity: 1 }], 300, { easing: "linear" });
    return play(
      ring,
      from
        ? [
            { opacity: 0, transform: onto(q, from) },
            { opacity: 1, offset: 0.5 },
            { opacity: 1, transform: "none" },
          ]
        : [
            { opacity: 0, transform: "scale(1.05, 1.08)" },
            { opacity: 1, transform: "none" },
          ],
      460,
    ).finished.catch(() => {});
  }
  function free() {
    now8(".dim8, .hole8").forEach((e) => away(e, 190, undefined, { easing: "linear" }));
    spot = null;
  }
  const hush = () =>
    now8(".tip8").forEach((e) => {
      e.inert = true;
      away(e, 170, undefined, { easing: "linear" });
    });
  const roll = (sc, by) => {
    if (sc && Math.abs(by) > 1) sc.scrollTo({ top: sc.scrollTop + by, behavior: calm.matches ? "auto" : "smooth" });
  };
  const scrollerOf = (e) => {
    for (let x = e.parentElement; x; x = x.parentElement)
      if (x.scrollHeight > x.clientHeight + 1 && /auto|scroll/.test(getComputedStyle(x).overflowY)) return x;
    return null;
  };
  const fixed = (e) => {
    for (let x = e; x && x !== document.body; x = x.parentElement) if (getComputedStyle(x).position === "fixed") return x.id !== "sheet";
    return false;
  };
  // The smallest scroll that leaves room for both the lit part and the text above or below it.
  function seatFor(e, q, t) {
    const sc = fixed(e) ? null : scrollerOf(e),
      H = innerHeight,
      foot = $(".page .foot"),
      floor = foot && sc && sc !== sh ? foot.getBoundingClientRect().top + 14 : H - 13,
      gap = 21,
      lo = sc ? -sc.scrollTop : 0,
      hi = sc ? sc.scrollHeight - sc.clientHeight - sc.scrollTop : 0,
      clamp = (v, a, b) => Math.max(a, Math.min(b, v)),
      edge = 13 + hole(),
      top = sc ? Math.max(edge, sc.getBoundingClientRect().top + (sc === sh ? 13 : 0)) : edge;
    const under = clamp(0, q.y + q.h - (H - t - gap - 12), q.y - top),
      over = clamp(0, q.y + q.h - floor, q.y - (t + gap + 12));
    const room = H - t - gap - 24 - top;
    const cut = (room) => {
      const fit = [...e.children].map((x) => x.getBoundingClientRect().bottom).filter((v) => v - q.y <= room),
        end = fit.length ? Math.max(...fit) : q.y + room;
      return seatFor(e, { ...q, h: Math.max(80, Math.min(room, end - q.y)) }, t);
    };
    if (q.h > room) return cut(room);
    const tries = [
      [clamp(under, lo, hi), false],
      [clamp(over, lo, hi), true],
    ];
    const miss = ([by, up]) => {
      const y = q.y - by;
      return up
        ? Math.max(0, t + gap + 12 - y) + Math.max(0, y + q.h - floor)
        : Math.max(0, y + q.h + t + gap + 12 - H) + Math.max(0, top - y);
    };
    tries.sort((a, b) => miss(a) - miss(b) || Math.abs(a[0]) - Math.abs(b[0]));
    const short = H - t - gap - 12 - (q.y - hi);
    if (miss(tries[0]) > 2 && short > 90 && short < q.h) return cut(short);
    const [by, up] = tries[0],
      w = wrap({ ...q, y: q.y - by });
    return { sc, by, to: w, y: Math.max(12 + hole(), Math.min(H - t - 12, up ? w.y - t - 14 : w.y + w.h + 14)) };
  }
  // The light goes to a button, the button gives in, the dark lifts and the way is free.
  async function press(s) {
    const e = await ready(s),
      q = around(s),
      sc = fixed(e) ? null : scrollerOf(e),
      out = q.y < 8 + hole() ? q.y - 80 - hole() : q.y + q.h > innerHeight - 8 ? q.y + q.h - innerHeight + 24 : 0,
      by = sc ? Math.max(-sc.scrollTop, Math.min(sc.scrollHeight - sc.clientHeight - sc.scrollTop, out)) : 0,
      to = wrap({ ...q, y: q.y - by });
    roll(sc, by);
    if (!spot || Math.abs(to.x - spot.x) + Math.abs(to.y - spot.y) + Math.abs(to.w - spot.w) + Math.abs(to.h - spot.h) > 4) {
      light(to);
      await rest(480);
    }
    if (!calm.matches) e.animate([{}, { transform: "scale(.96)" }, {}], { duration: 300, easing: "ease-in-out" });
    buzz(6);
    await rest(230);
    return e;
  }
  async function travel(to) {
    let n = 0;
    while (n < here.length && here[n] === to[n]) n++;
    while (here.length > n) {
      const x = DOOR[here[here.length - 1]];
      if (x.out) {
        const e = await press(x.out);
        free();
        await rest(190);
        e.click();
      } else {
        free();
        await rest(120);
        x.leave();
      }
      here.pop();
      if (x.leave === shut) await rest(260);
    }
    while (here.length < to.length) {
      const id = to[here.length],
        e = await press(DOOR[id].in);
      if (id !== "act") {
        free();
        await rest(190);
      }
      e.click();
      here.push(id);
    }
    $("#app").inert = true;
  }
  function words(i) {
    const s = steps[i],
      part = steps.filter((x) => x.part === s.part),
      j = part.indexOf(s),
      keys = val(s.keys),
      later = steps.find((x, q) => q > i && x.part !== s.part);
    const skip = s.skip ? tr(s.skip) : s.part === steps[0].part ? tr("Sari peste") : later.last ? tr("Sari la final") : tr("Sari la {0}", tr(later.part));
    return `<div class="head8">${LOGO}<div><small>${tr(s.part)}${part.length > 1 ? `, ${tr("{0} din {1}", j + 1, part.length)}` : ""}</small><h2 id="gt">${tr(s.title)}</h2></div><button class="press x8" data-gclose aria-label="${tr("Închide ghidul")}">${ic("close")}</button></div>${s.text ? `<p>${tr(val(s.text))}</p>` : ""}${keys ? `<ul>${keys.map(([a, b]) => `<li><b>${tr(a)}</b><span>${tr(b)}</span></li>`).join("")}</ul>` : ""}<div class="dots8" aria-hidden="true">${part.map((_, q) => `<i class="${q < j ? "ok" : q === j ? "now" : ""}"></i>`).join("")}</div><div class="act8">${i ? `<button class="press back8" data-gback aria-label="${tr("Pasul dinainte")}">${ic("back")}</button>` : ""}<button class="press skip8" data-gskip>${skip}</button><button class="press go8" data-gnext>${tr(s.next || "Mai departe")}${ic("next")}</button></div>`;
  }
  function card(i) {
    const t = part("tip8");
    t.innerHTML = words(i);
    t.style.visibility = "hidden";
    box.append(t);
    return t;
  }
  async function show(i) {
    const mine = ++run;
    busy = true;
    box.setAttribute("aria-busy", true);
    at = i;
    const s = steps[i],
      on = val(s.on),
      stays = here.join() === s.in.join();
    $("#app").inert = true;
    try {
      hush();
      if (!stays) await travel(s.in);
      const e = await ready(on),
        y0 = spot ? spot.y : null,
        tip = card(i),
        seat = seatFor(e, around(on), tip.offsetHeight),
        lit = light(seat.to);
      roll(seat.sc, seat.by);
      tip.style.top = seat.y + "px";
      tip.style.visibility = "";
      const from = y0 == null || Math.abs(y0 - seat.to.y) < 8 ? 16 : Math.sign(y0 - seat.to.y) * 26;
      await play(
        tip,
        [
          { opacity: 0, transform: `translateY(${from}px)` },
          { opacity: 1, transform: "none" },
        ],
        400,
        { delay: slow(110) },
      ).finished;
      await lit;
      if (mine !== run) return;
      if (Math.abs(seat.by) > 1) {
        await ready(on);
        const q = wrap(around(on));
        if (Math.abs(q.y - seat.to.y) > 3 && seat.to.h >= q.h - 2) settle(true);
      }
      busy = false;
      box.removeAttribute("aria-busy");
      s.then?.();
      $("[data-gnext]", tip).focus({ preventScroll: true });
    } catch (x) {
      if (x === 1) console.error("guide stuck at", steps[i]?.title, here.join());
      if (mine === run && x !== 0) close();
      if (x && x !== 1) throw x;
    }
  }
  function next() {
    if (busy) return;
    buzz(8);
    if (steps[at].last) {
      close();
      return $("[data-newcar]").click();
    }
    show(at + 1);
  }
  function skip() {
    if (busy) return;
    buzz(6);
    const s = steps[at],
      n = steps.findIndex((x, i) => i > at && x.part !== s.part);
    if (s.last || s.part === steps[0].part) return close();
    show(n);
  }
  function close() {
    if (!box) return;
    run++;
    busy = false;
    keep();
    const b = box;
    box = null;
    if (pool) {
      pool.el.remove();
      pool = null;
      sh.inert = false;
    }
    shut();
    $("#app").inert = false;
    setup = false;
    if (example) {
      ({ cars, driver, k, view, an, front } = example);
      example = null;
      draw(true);
    }
    removeEventListener("resize", settle);
    removeEventListener("keydown", keys, true);
    b.classList.add("bye");
    setTimeout(() => b.remove(), slow(420));
  }
  // After the phone is turned, or if the page stopped somewhere else than expected.
  const settle = (force) => {
    if ((busy && force !== true) || !box) return;
    const tip = now8(".tip8")[0],
      on = val(steps[at].on),
      e = $(on);
    if (!e || !tip) return;
    const s = seatFor(e, around(on), tip.offsetHeight);
    if (s.by) s.sc.scrollTop += s.by;
    light(s.to);
    tip.style.top = s.y + "px";
  };
  function keys(e) {
    if (e.key === "Escape") {
      e.preventDefault();
      e.stopPropagation();
      close();
    }
    if (e.key === "Tab") {
      const l = $$("button", now8(".tip8")[0] || box),
        j = l.indexOf(document.activeElement);
      e.preventDefault();
      e.stopPropagation();
      l[(j + (e.shiftKey ? -1 : 1) + l.length) % l.length]?.focus();
    }
  }
  function open() {
    if (box) return;
    example = { cars, driver, k, view, an, front };
    cars = [sample()];
    driver = [];
    plan(cars[0]);
    k = -1;
    view = "";
    an = 0;
    box = document.createElement("i");
    draw(true);
    box = null;
    const c = cars[0];
    steps = c ? ALL.filter((s) => !s.if || s.if(c)) : ALL.slice(-1);
    here = [];
    box = document.createElement("div");
    box.id = "guide";
    box.setAttribute("role", "dialog");
    box.setAttribute("aria-modal", "true");
    box.setAttribute("aria-labelledby", "gt");
    spot = null;
    document.body.append(box);
    addEventListener("resize", settle);
    addEventListener("keydown", keys, true);
    box.addEventListener("click", (e) => {
      e.stopPropagation();
      const has = (s) => e.target.closest(s);
      if (has("[data-gclose]")) {
        buzz(6);
        close();
      } else if (has("[data-gskip]")) skip();
      else if (has("[data-gback]")) {
        if (!busy) {
          buzz(6);
          show(at - 1);
        }
      } else if (has("[data-gnext], [data-ghole]")) next();
    });
    show(0);
  }
  return {
    open,
    stop: () => close(),
    get on() {
      return !!box;
    },
    first() {
      if (!did()) open();
    },
  };
})();
