/* The documents page: a plain list, first to expire first, whose rows open. */
let front = -1; // front: the row of the list that is open, -1 for none
const MON = (i) => (lang === "en" ? FULLM[i] : FULLM[i].toLowerCase()),
  paperPic = (i) => `<img class="pic" src="${PIC[PAPER[DOCS[i]]] || PIC.altele}" alt="">`;
const byDate = (c) => c.docs.map((d, i) => ({ d, i })).sort((p, q) => (p.d.left ?? 1e6) - (q.d.left ?? 1e6));
const daysOf = (d, big) =>
  d.left == null
    ? tr("Adaugă")
    : d.left > 0
      ? `<b>${big ? num(d.left) : d.left}</b> ${zile(d.left)}`
      : `<b class="w">${d.left < 0 ? tr("Expirat") : tr("Azi")}</b>`;
const until = (d) =>
  d.left == null
    ? tr("fără dată")
    : tr(d.left < 0 ? "expirat din {0}" : "până pe {0}", fullL(at(d.left)));
// Every document ever paid, for the history panel.
const paidDocs = (c) =>
  c.docs
    .flatMap((d, i) =>
      [
        ...(d.left == null ? [] : [{ ago: Math.max(0, d.len - d.left), cost: d.cost, shop: d.firm, end: d.left }]),
        ...d.hist.map((h) => ({ ago: Math.max(0, h[0] + h[3]), cost: h[1], shop: h[2] || "", end: -h[0] })),
      ].map((x) => ({ ...x, i, kind: DOCS[i], note: tr("până pe {0}", full(at(x.end))) })),
    )
    .sort((a, b) => a.ago - b.ago);
const checkBtn = (c) =>
  c.plate || factOf(c, VIN) ? `<button class="did press" data-check>${ic("sync")}<span>${tr("Verifică toate online")}</span></button>` : "";
const pastBtn = (c) => (paidDocs(c).length ? `<button class="did plain press" data-actlog>${tr("Istoric")}</button>` : "");
const seenTag = (d, i) => `<small class="seen" data-seen="${i}">${seen(d, i)}</small>`;
const actions = (d, i) =>
  `${d.left == null ? "" : bellRow(d, i)}<div class="do9"><button class="press net9" data-checkone="${i}">${ic("sync")}${tr("Verifică online")}</button>${d.left == null ? "" : `<button class="press soft9" data-amend="${i}">${tr("Modifică")}</button>`}<button class="press" data-renew="${i}">${d.left == null ? tr("Scrie data") : tr("Reînnoiește")}</button></div>`;
const foot9 = (c) => `<div class="duo9" style="--i:2">${checkBtn(c)}${pastBtn(c)}</div>`;
// a plain list: name, date, days and one thin line; a tap opens the row
const papersHtml = (c) =>
  `<div class="lines9" style="--i:0">${byDate(c)
    .map(
      ({ d, i }, q) =>
        `<div class="deed line9 ${level(d.left)} ${i === front ? "open9" : ""}" style="--q:${q};--h:${d.left == null || d.left < 0 ? 0 : Math.max(0.02, Math.min(1, d.left / 365))}"><button data-sel="${i}" aria-expanded="${i === front}"><span class="tx9"><strong>${tr(DOCS[i])}</strong><small>${until(d)}</small></span><span class="d9">${daysOf(d)}</span></button><u><em></em></u><div class="more9"><div><p>${[esc(d.firm), d.cost ? lei(d.cost) : ""].filter(Boolean).join(" · ")}${seenTag(d, i)}</p>${actions(d, i)}</div></div></div>`,
    )
    .join("")}</div>${foot9(c)}`;
// Opens a row of the list, or closes it.
function pickPaper(i) {
  buzz(6);
  front = front === i ? -1 : i;
  $$(".line9").forEach((x) => {
    const b = $("[data-sel]", x),
      on = +b.dataset.sel === front;
    x.classList.toggle("open9", on);
    b.setAttribute("aria-expanded", on);
  });
}
