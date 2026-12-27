const PAGES = {
  // Two separate parts: the periodic service that comes back, and the repairs done when something needed them.
  Service: (c) => {
    const rev = c.work.filter(isRev),
      fix = c.work.filter((w) => !isRev(w)),
      last = rev[0],
      left = last && due(c).left,
      hot = last && left <= 30;
    return `<section class="slab rev" style="--i:0"><header><b>${tr("Revizie periodică")}</b></header>${last ? `<div class="due ${hot ? "soon" : ""}" style="--i:0"><span class="n"><b>${num(Math.abs(left))}</b> ${zile(Math.abs(left))}</span><em>${tr(left < 0 ? "de când trebuia făcută, la {0} km" : "până la următoarea, sau la {0} km", nr(c.next))}</em><i>${Array.from({ length: 10 }, (_, q) => `<u class="${(left / 365) * 10 > q ? "lit" : ""}" style="--q:${q}"></u>`).join("")}</i></div>${bellRow(c, "rev")}` : `<p class="empty">${tr("Spune-mi când ai făcut ultima revizie și îți arăt când vine următoarea.")}</p>`}
        <button class="did press" data-add="rev">${ic("check")}${tr("Am făcut revizia")}</button>${rev.length ? `<button class="did plain press" data-log>${tr("Istoric")}</button>` : ""}</section>
      <section class="slab fix" style="--i:1"><header><b>${tr("Serviceul mașinii")}</b></header>${spentNow(fix)}<button class="did soft press" data-add="fix">${ic("plus")}${tr("Adaugă o reparație")}</button>${fix.length ? `<button class="did plain press" data-fixlog>${tr("Istoric")}</button>` : ""}</section>`;
  },
  Acte: (c) => papersHtml(c),
  Costuri: (c) => {
    const sum = total(paid(c)),
      g = byWhat(c);
    return sum
      ? `<div class="grand" style="--i:0"><p><b>${num(sum)}</b> ${tr("lei")}</p><small>${tr("de când ții evidența")}</small></div>${years(c)}<button class="whatfor press" data-whatfor style="--i:3"><span class="trio">${g
          .filter((x) => x.group !== "Acte")
          .slice(0, 3)
          .map(photo3)
          .join("")}</span><b>${tr("Pe ce s-au dus")}</b>${ic("next")}</button>`
      : `<p class="none">${tr("Aici apare tot ce ai plătit pentru mașină.")}</p>`;
  },
  // One card for each kind of document that has a photo; the kinds still missing are short rows under them.
  Date: (c) => {
    const all = papersOf(c),
      of = (t) => all.filter((p) => p.cat === t),
      have = CATS.filter((t) => of(t).length),
      gaps = CATS.filter((t) => !of(t).length);
    return `${
      have.length
        ? `<div class="shelf">${have
            .map((t, i) => {
              const l = of(t);
              return `<button class="cat press ${l.some((p) => p.fresh) ? "new" : ""}" data-cats="${CATS.indexOf(t)}" style="--i:${i}"><span><b>${tr(t)}</b>${l.length > 1 ? `<small>${l.length}</small>` : ""}</span><span class="papers n${Math.min(3, l.length)}${OWN.includes(t) && l.slice(-3).some((p) => !p.pdf) ? " own" : ""}">${l.slice(-3).map(thumb).join("")}</span></button>`;
            })
            .join("")}</div>`
        : ""
    }
    ${gaps.length ? `<div class="gaps" style="--i:3">${gaps.map((t) => `<label class="press"><input ${PICK} data-cat="${t}" aria-label="${tr("Fotografiază: {0}", tr(t))}"><span>${tr(t)}</span>${ic("cam")}</label>`).join("")}</div>` : ""}
    ${c.facts.length ? `<div class="box"><h2>${tr("Date din talon")}</h2>${c.facts.map((f) => `<div class="fact"><span>${tr(f[0])}</span><b>${esc(trFact(f[1]))}</b></div>`).join("")}</div>` : ""}<button class="did plain press" data-editcar>${c.facts.length ? tr("Modifică datele mașinii") : tr("Scrie datele mașinii")}</button><div class="foot"><button class="btn press" data-shoot>${ic("cam")}${tr("Fotografiază un document")}</button></div>`;
  },
};
const dayWord = (s) => {
  const n = daysTo(s);
  return n === 0 ? tr("azi") : n === -1 ? tr("ieri") : tr("pe {0}", full(dayOf(s)));
};
const seen = (d, i) => (d.left == null ? "" : d.seen ? tr("verificat la {0} {1}", SITE[i], dayWord(d.seen)) : tr("neverificat pe site"));
const steps = (c) => {
  const y = span(c);
  return `<div class="hop"><button class="round press" data-hop="-1" aria-label="${tr("Anul dinainte")}" ${an <= y[0] ? "disabled" : ""}>${ic("back")}</button><button class="round press" data-hop="1" aria-label="${tr("Anul următor")}" ${an >= y[y.length - 1] ? "disabled" : ""}>${ic("next")}</button></div>`;
};
const pageHtml = (c) =>
  an && view === "Costuri"
    ? `<div class="sub" data-name="An">${bar(String(an), tr("Costuri, {0}", c.name), tr("Înapoi la costuri")).replace("</header>", steps(c) + "</header>")}<div class="page in">${yearHtml(c)}</div></div>`
    : `<div class="sub" data-name="${view}">${bar(tr(view), c.name, tr("Înapoi la mașină")).replace("</header>", () => give("round") + "</header>")}<div class="page in">${PAGES[view](c)}</div></div>`;
const WHO = { RCA: "RCA", ITP: "ITP", Rovinietă: "Rovinieta" };
const dialTo = (c) => {
  const j = nearest(c),
    d = c.docs[j],
    n = d.left;
  return n == null
    ? { f: 0, n: null, unit: tr("Adaugă primul act"), what: tr("Niciun act încă") }
    : {
        f: Math.max(0, Math.min(1, n / d.len)),
        n: Math.abs(n),
        unit: lang === "hu" ? (n < 0 ? "napja" : n ? "nap múlva" : "nap") : zile(Math.abs(n)),
        what: tr(n < 0 ? "{0} a expirat de" : "{0} expiră în", tr(WHO[DOCS[j]])),
        hot: n <= 30,
      };
};
// The page of a car as it stays: every number, bar and date is in its place before anyone sees it.
function sheetOf(c) {
  const d = document.createElement("div");
  d.innerHTML = overview(c);
  const e = d.firstElementChild,
    to = dialTo(c);
  e.classList.add("laid");
  point($(".dial", e), to);
  if (to.n != null) $(".val", e).textContent = nr(to.n);
  return e;
}
// The car's page is set aside when one of its pages opens. On the way back the same one is put in place, already drawn, so nothing on it starts over.
let aside = null,
  door = ".panel"; // door: what was pressed, the card or the calendar, so the page closes back into it
const leaveCar = () => {
  const e = $("#app > .over");
  aside = e && { e, html: overview(cars[k]) };
};
function backToCar(c) {
  const html = overview(c),
    old = aside;
  aside = null;
  if (!old || old.html !== html) return sheetOf(c);
  const e = old.e;
  e.classList.add("laid");
  point($(".dial", e), dialTo(c));
  return e;
}
function draw(quiet, face) {
  persist();
  if (guide.on) quiet = true;
  const c = cars[k];
  const same = c && !view ? (quiet === true ? backToCar(c) : sheetOf(c)) : null;
  if (!c) aside = null;
  $("#app").innerHTML = !c ? home() + (setup ? setupHtml() : "") : view ? pageHtml(c) : "";
  if (same) $("#app").append(same);
  if (!c) {
    if (setup) $(".home").inert = true;
    film.start($(".film"), face);
    setTimeout(warm, 300);
  }
  if (view !== "Acte") front = -1;
  shineNew();
  $(".page")?.classList.add("quiet"); // a page opens with everything already in its place
}
function refresh() {
  persist();
  const y = $(".page")?.scrollTop || 0;
  draw(true);
  if ($(".page")) $(".page").scrollTop = y;
}
