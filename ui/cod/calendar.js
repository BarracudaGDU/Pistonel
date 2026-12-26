/* The document that runs out first: a calendar open on the day it expires. */
const DAYS = ["duminică", "luni", "marți", "miercuri", "joi", "vineri", "sâmbătă"];
const VAL = `<b class="val">0</b>`,
  UNIT = `<span class="unit"></span>`,
  WHAT = `<small class="what"></small>`;
const dial = (c) => {
  const n = c.docs[nearest(c)].left,
    day = (q) => {
      const d = at(q);
      return `<em>${FULLM[d.getMonth()].toLowerCase()}</em><b>${d.getDate()}</b><small>${DAYS[d.getDay()]}</small>`;
    };
  return `<button class="dial ${n == null ? "none9" : ""}" data-go="Acte"><div class="almanac"><div class="block"><div class="sheet0">${day(n ?? 0)}</div><i class="rings"></i></div><div class="side">${WHAT}<p class="num">${VAL} ${UNIT}</p><div class="span0"><i></i></div></div></div></button>`;
};
function point(el, { f, n, unit, what, hot }) {
  // moves the bar and counts to the new value
  if (!el) return;
  el.style.setProperty("--v", f);
  el.classList.toggle("zero", !f);
  el.classList.toggle("alert", !!hot);
  $(".what", el).textContent = what;
  $(".unit", el).textContent = unit;
  const v = $(".val", el);
  if (n == null) {
    v.textContent = "–";
    return;
  }
  v.dataset.from = v.textContent.replace(/\D/g, "") || 0;
  v.dataset.n = n;
  count(v);
}
