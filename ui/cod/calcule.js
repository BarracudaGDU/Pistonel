/* ---------- sums ---------- */
const level = (n) => (n == null ? "" : n < 0 ? "bad" : n <= 30 ? "soon" : "");
const total = (l) => l.reduce((a, x) => a + (x.cost || 0), 0);
// Everything paid so far: services, current documents and the earlier ones.
const paid = (c) => [
  ...c.work.map((w) => ({ ago: w.ago, cost: w.cost, what: w.kind, group: "Service" })),
  ...c.docs.flatMap((d, i) =>
    [
      ...(d.left == null ? [] : [{ ago: Math.max(0, d.len - d.left), cost: d.cost }]),
      ...d.hist.map((h) => ({ ago: Math.max(0, h[0] + h[3]), cost: h[1] })),
    ].map((x) => ({ ...x, what: DOCS[i], group: "Acte" })),
  ),
];
const monthsAgo = (ago) => {
  const d = at(-ago),
    n = today;
  return (n.getFullYear() - d.getFullYear()) * 12 + n.getMonth() - d.getMonth();
};
const last12 = (l) => {
  const m = Array(12).fill(0);
  l.forEach((x) => {
    const a = monthsAgo(x.ago);
    if (a >= 0 && a < 12) m[11 - a] += x.cost || 0;
  });
  return m;
};
const FULLM = [
  "Ianuarie",
  "Februarie",
  "Martie",
  "Aprilie",
  "Mai",
  "Iunie",
  "Iulie",
  "August",
  "Septembrie",
  "Octombrie",
  "Noiembrie",
  "Decembrie",
];
const monthName = (i) => {
  const d = new Date(today);
  d.setDate(1);
  d.setMonth(d.getMonth() - 11 + i);
  return `${FULLM[d.getMonth()]} ${d.getFullYear()}`;
};
const by = (l, f) =>
  l.reduce((g, x) => {
    const n = f(x);
    (g[n] = g[n] || []).push(x);
    return g;
  }, {});

/* ---------- costs by year ---------- */
const yearOf = (x) => at(-x.ago).getFullYear();
// Every year from the first one with something in it.
const span = (c) => {
  const y = today.getFullYear(),
    from = Math.min(y, ...paid(c).map(yearOf));
  return Array.from({ length: y - from + 1 }, (_, i) => from + i);
};
const photo3 = (x) => (x.group === "Acte" ? `<img class="paper" src="${PIC[PAPER[x.what]] || PIC.altele}" alt="">` : pic(x.what));
// One plain row per year, newest first; the thin line compares it with the dearest year.
const perYear = (c) => {
  const all = paid(c);
  return span(c).map((y) => [y, total(all.filter((x) => yearOf(x) === y))]);
};
const years = (c) => {
  const l = perYear(c),
    top = Math.max(1, ...l.map((x) => x[1])),
    first = l.findIndex((x) => x[1]);
  return `<div class="years" style="--i:1">${l
    .slice(Math.max(0, first))
    .reverse()
    .map(
      ([y, v], q) =>
        `<button class="yrow" data-an="${y}" aria-label="${y}, ${nr(v)} lei" style="--q:${q}"><span>${y}</span><i><u style="width:${(v / top) * 100}%"></u></i><b>${v ? nr(v) : "–"}</b>${ic("next")}</button>`,
    )
    .join("")}</div>`;
};
const spendRows = (l) =>
  l
    .map((x) => `<div class="fact">${photo3(x)}<span>${esc(x.what)}<small>${x.when}</small></span><b>${nr(x.sum ?? x.cost)} lei</b></div>`)
    .join("");
const byWhat = (c) =>
  Object.values(by(paid(c), (x) => x.what))
    .map((l) => ({ ...l[0], sum: total(l), when: l.length === 1 ? "o dată" : `de ${l.length} ori` }))
    .filter((x) => x.sum)
    .sort((a, b) => b.sum - a.sum);
// A year, read like a diary: the month on the left, what was paid on the right.
function yearHtml(c) {
  const all = paid(c).filter((x) => x.cost),
    l = all.filter((x) => yearOf(x) === an).sort((a, b) => a.ago - b.ago),
    prev = total(all.filter((x) => yearOf(x) === an - 1)),
    d = total(l) - prev,
    mon = (x) => at(-x.ago).getMonth(),
    ms = [...new Set(l.map(mon))];
  const say =
    an === today.getFullYear()
      ? "până azi"
      : prev && d
        ? `cu ${nr(Math.abs(d))} lei mai ${d > 0 ? "mult" : "puțin"} decât în ${an - 1}`
        : "";
  return `<div class="grand" style="--i:0"><p><b>${num(total(l))}</b> lei</p>${say ? `<small>${say}</small>` : ""}</div>${
    l.length
      ? `<div class="diary" style="--i:1">${ms
          .map((m) => {
            const x = l.filter((q) => mon(q) === m);
            return `<section><h2>${FULLM[m]}${x.length > 1 ? `<span>${nr(total(x))} lei</span>` : ""}</h2>${spendRows(x.map((q) => ({ ...q, when: `${at(-q.ago).getDate()} ${M[m]}` })))}</section>`;
          })
          .join("")}</div>`
      : `<p class="none">Nimic plătit în ${an}</p>`
  }`;
}
const nearest = (c) => {
  let b = 0;
  c.docs.forEach((d, i) => {
    if (d.left != null && (c.docs[b].left == null || d.left < c.docs[b].left)) b = i;
  });
  return b;
};
// The last twelve months as columns; the dearest one is marked and named.
const months12 = (m) => {
  const top = Math.max(...m),
    hi = top ? m.indexOf(top) : -1;
  return `<span class="mini" aria-hidden="true">${m.map((v, i) => `<span class="${i === hi ? "hi" : ""}" style="--q:${i}"><u><em style="height:${top && v ? Math.max(9, (v / top) * 100) : 5}%"></em></u><i>${i === hi ? monthName(i).slice(0, 3).toLowerCase() : ""}</i></span>`).join("")}</span>`;
};
