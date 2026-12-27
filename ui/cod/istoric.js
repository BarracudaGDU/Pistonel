/* The history of the periodic services and of the repairs: a chart of every year that has data, then a button that picks the year of the list.
   The chart never follows the picked year. There is no limit of years: the first one is whatever the person has entered. */
const TALK = {
  rev: { title: "Istoric revizii", one: "revizie", few: "revizii" },
  fix: { title: "Istoric service", one: "reparație", few: "reparații" },
  acte: { title: "Istoric acte", one: "act plătit", few: "acte plătite" },
};
const ofKind = (c, kind) => (kind === "acte" ? paidDocs(c) : c.work.filter((w) => isRev(w) === (kind === "rev")));
const yearSums = (l) =>
  Object.entries(by(l, yearOf))
    .map(([y, q]) => ({ y: +y, v: total(q), n: q.length }))
    .sort((a, b) => a.y - b.y);
// The dearest and the cheapest year; a year with no price written down is neither, and one year alone has nothing to be compared with.
const ends = (s) => {
  const p = s.filter((x) => x.v),
    hi = p.reduce((a, x) => (!a || x.v > a.v ? x : a), null),
    lo = p.reduce((a, x) => (!a || x.v < a.v ? x : a), null);
  return hi && lo.v < hi.v ? { hi, lo } : { hi, lo: null };
};
const lei = (v) => `${nr(v)} ${tr("lei")}`;
// Which years get a number under them, when there are too many for all.
function named(s, { hi, lo }, room) {
  const step = Math.ceil(s.length / room),
    out = new Set(s.map((x, i) => i).filter((i) => (s.length - 1 - i) % step === 0));
  if (step > 1)
    [hi, lo].forEach((x) => {
      const i = s.indexOf(x);
      if (i >= 0) {
        out.delete(i - 1);
        out.delete(i + 1);
      }
    });
  if (step === 1 || Math.abs(s.indexOf(hi) - s.indexOf(lo)) > 1) out.add(s.indexOf(lo));
  out.add(s.indexOf(hi));
  return out;
}
const tag = (x, e, one) => `<b>${lei(x.v)}</b><small>${tr(e.lo ? (one === "hi" ? "cel mai mare, {0}" : "cel mai mic, {0}") : "în {0}", x.y)}</small>`;
const mark = (x, e) => (x === e.hi ? "hi" : x === e.lo ? "lo" : "");
// Columns for all the years, with the two ends named above them.
const chart = (s, e) => {
  const on = named(s, e, 13),
    top = e.hi?.v || 1;
  return `<div class="ends">${e.hi ? `<p class="hi"><i></i><span>${tag(e.hi, e, "hi")}</span></p>` : ""}${e.lo ? `<p class="lo"><i></i><span>${tag(e.lo, e, "lo")}</span></p>` : ""}</div><div class="cols4">${s.map((x, i) => `<span class="${mark(x, e)}" style="--q:${i / s.length}"><u><em style="height:${x.v ? Math.max(5, (x.v / top) * 100) : 0}%"></em></u><i>${on.has(i) ? String(x.y).slice(2) : ""}</i></span>`).join("")}</div>`;
};
const yearRow = (s, y, kind) => {
  const x = s.find((q) => q.y === y),
    T = TALK[kind];
  return `<div class="ybar"><button class="yb press" data-yopen aria-expanded="false" aria-label="${tr("Alege anul, acum {0}", y)}"><b>${y}</b>${ic("down")}</button><p class="ysum"><b>${nr(x.v)} <i>${tr("lei")}</i></b><small>${count2(x.n, T.one, T.few)}</small></p></div>`;
};
const yearList = (c, kind, y) => {
  const rev = kind === "rev";
  return `<div class="ylist">${ofKind(c, kind)
    .filter((w) => yearOf(w) === y)
    .map((w, i) => {
      const d = at(-w.ago),
        day = shortL(d),
        km = w.km ? `${nr(w.km)} km` : "",
        bits =
          rev && w.note
            ? `<span class="bits">${w.note
                .split(", ")
                .map((n) => `<i>${esc(tr(n))}</i>`)
                .join("")}</span>`
            : w.note
              ? `<small class="memo">${esc(w.note)}</small>`
              : "",
        files = kind === "acte" ? [] : filesOf(c, w),
        cost = `<em>${w.cost ? lei(w.cost) : ""}${files.length ? `<span class="clip9" aria-label="${count2(files.length, "fișier", "fișiere")}">${ic("clip")}${files.length}</span>` : ""}</em>`;
      const title = rev ? day : tr(w.kind),
        under = rev ? km : [short(d), km].filter(Boolean).join(" · ");
      return `<div class="work" style="--i:${i}"><button class="row" data-open aria-expanded="false"><span class="photo">${kind === "acte" ? paperPic(w.i) : pic(w.kind)}</span><span class="txt"><b>${esc(title)}</b>${under ? `<small>${under}</small>` : ""}${bits}</span>${cost}</button><div class="more"><div>${w.shop ? `<dl><div><dt>${tr("Făcut la")}</dt><dd>${esc(w.shop)}</dd></div></dl>` : ""}${kind === "acte" ? "" : `<div class="clips">${files.map((p) => `<button class="shot press" data-photo="${p.q}" aria-label="${tr("Deschide {0}", esc(p.name || tr("factura")))}">${thumb(p)}</button>`).join("")}<label class="shot add9 press"><input ${PICK} data-addto="${c.work.indexOf(w)}" aria-label="${tr("Adaugă o poză sau un PDF")}">${ic("plus")}<small>${tr("Poză, PDF")}</small></label></div><div class="mend9"><button data-mend="${c.work.indexOf(w)}">${tr("Modifică")}</button><button data-sure="${tr("Apasă încă o dată")}" data-del="${c.work.indexOf(w)}">${tr("Șterge")}</button></div>`}</div></div></div>`;
    })
    .join("")}</div>`;
};
function openLog(kind, y) {
  sheet(tr(TALK[kind].title), `<div class="log hist ${kind}" data-kind="${kind}"></div>`);
  drawLog($(".hist", sh), y, guide.on);
}
function drawLog(log, y, quiet) {
  const c = cars[k],
    kind = log.dataset.kind,
    s = yearSums(ofKind(c, kind));
  if (!s.length) return shut();
  if (!s.some((x) => x.y === y)) y = y ? s.reduce((a, x) => (Math.abs(x.y - y) < Math.abs(a.y - y) ? x : a)).y : s[s.length - 1].y; // the newest year, or the closest one left
  log.dataset.y = y;
  log.className = `log hist ${kind}${quiet ? " quiet" : ""}`;
  const e = ends(s);
  log.innerHTML = `<div class="chart4" role="img"></div>${yearRow(s, y, kind)}${yearList(c, kind, y)}`;
  const box = $(".chart4", log);
  box.setAttribute(
    "aria-label",
    tr("Costul pe ani, din {0} până în {1}. {2}", s[0].y, s[s.length - 1].y, e.lo ? tr("Cel mai mare {0} în {1}, cel mai mic {2} în {3}.", lei(e.hi.v), e.hi.y, lei(e.lo.v), e.lo.y) : ""),
  );
  box.innerHTML = chart(s, e);
}
/* A plain white panel with nothing but the years. It opens as one soft circle from the button, and closes back into it. */
let pool = null; // the open panel of years
const seat = (card, btn) => {
  const c = card.getBoundingClientRect(),
    b = btn.getBoundingClientRect(),
    x = b.left + b.width / 2 - c.left,
    y = b.top + b.height / 2 - c.top;
  return { at: `${x}px ${y}px`, far: Math.hypot(Math.max(x, c.width - x), Math.max(y, c.height - y)) + 4 };
};
function openYears(log) {
  if (pool) return;
  const kind = log.dataset.kind,
    y = +log.dataset.y,
    s = yearSums(ofKind(cars[k], kind)).reverse(),
    btn = $(".yb", log),
    el = document.createElement("div");
  el.className = `years4 ${kind}`;
  el.innerHTML = `<div class="dim4"></div><div class="lift4"><div class="card4 n${Math.min(3, s.length)}" role="dialog" aria-modal="true" aria-label="${tr("Alege anul")}">${s.map((x) => `<button data-ypick="${x.y}" aria-pressed="${x.y === y}"><span>${x.y}</span></button>`).join("")}</div></div>`;
  document.body.append(el);
  sh.inert = true;
  btn.setAttribute("aria-expanded", true);
  pool = { el, log, busy: false };
  buzz(6);
  const card = $(".card4", el),
    on = $("[aria-pressed=true]", el);
  card.scrollTop = on.offsetTop - card.clientHeight / 2 + 32;
  on.focus({ preventScroll: true });
  if (calm.matches) return;
  if (guide.on) return void el.animate([{ opacity: 0 }, { opacity: 1 }], 240);
  const { at, far } = seat(card, btn),
    box = card.getBoundingClientRect(),
    ease = "cubic-bezier(.22, .8, .2, 1)";
  let n = 0;
  $(".dim4", el).animate([{ opacity: 0 }, {}], { duration: 450, easing: "ease-out" });
  $(".lift4", el).animate([{ opacity: 0 }, { opacity: 1 }], { duration: 160 });
  card.animate([{ clipPath: `circle(24px at ${at})` }, { clipPath: `circle(${far}px at ${at})` }], {
    duration: 620,
    easing: "cubic-bezier(.5, 0, .15, 1)",
  });
  $$("button", card).forEach((d) => {
    const q = d.getBoundingClientRect();
    if (q.bottom < box.top || q.top > box.bottom) return;
    $("span", d).animate([{ opacity: 0, transform: "translateY(10px)" }, {}], {
      duration: 520,
      delay: 210 + 45 * Math.floor(n++ / 3),
      fill: "backwards",
      easing: ease,
    });
  });
}
function shutYears(y) {
  if (!pool || pool.busy) return;
  const { el, log } = pool;
  pool.busy = true;
  const end = () => {
    el.remove();
    pool = null;
    sh.inert = false;
    $(".yb", log).setAttribute("aria-expanded", false);
    $(".yb", log).focus({ preventScroll: true });
  };
  if (y) {
    buzz(6);
    $$("[data-ypick]", el).forEach((d) => d.setAttribute("aria-pressed", +d.dataset.ypick === y));
    pickYear(log, y); // under the panel, so the list is already the right one when it is seen again
  }
  if (calm.matches || guide.on) return end();
  const card = $(".card4", el),
    { at, far } = seat(card, $(".yb", log)),
    o = { duration: 380, delay: y ? 160 : 0, fill: "forwards", easing: "cubic-bezier(.5, 0, .2, 1)" };
  $(".dim4", el).animate([{}, { opacity: 0 }], o);
  $(".lift4", el).animate([{ opacity: 1 }, { opacity: 1, offset: 0.6 }, { opacity: 0 }], o);
  card.animate([{ clipPath: `circle(${far}px at ${at})` }, { clipPath: `circle(24px at ${at})` }], o).onfinish = end;
}
// Only the button and the list change with the year; the chart stays as it is.
function pickYear(log, y) {
  const c = cars[k],
    kind = log.dataset.kind,
    s = yearSums(ofKind(c, kind));
  if (y === +log.dataset.y) return;
  log.dataset.y = y;
  $(".ybar", log).outerHTML = yearRow(s, y, kind);
  log.classList.remove("quiet");
  $(".ylist", log).outerHTML = yearList(c, kind, y);
}
