/* ---------- screens ---------- */
const bar = (title, sub, back) =>
  `<header class="bar"><button class="round press" data-back aria-label="${back}">${ic("back")}</button><div class="id"><strong>${esc(title)}</strong><span>${esc(sub)}</span></div></header>`;
const thumb = (p) =>
  p.pdf
    ? `<span class="pdf9"><b>PDF</b><i></i><i></i><i></i><i></i></span>`
    : p.src
      ? `<img src="${esc(p.src)}" alt="">`
      : p.cat
        ? `<img class="paper" src="${PIC[PAPER[p.cat]] || PIC.altele}" alt="">`
        : `<span class="sheetlet"><i></i><i></i><i></i><i></i></span>`;
// One card per car: the document that runs out first gets the large tile, the others stay as short lines.
const card = (c, i) => {
  const j = nearest(c),
    d = c.docs[j].left,
    l = level(d);
  const main =
    d == null
      ? `<span class="due"><em>${tr("Acte")}</em><span class="n">${tr("Adaugă datele")}</span></span>`
      : `<span class="due ${l}"><em>${tr(DOCS[j])}</em>${d > 0 ? `<span class="n"><b>${nr(d)}</b> ${zile(d)}</span>` : `<span class="n">${d < 0 ? tr("A expirat") : tr("Expiră azi")}</span>`}<i>${Array.from({ length: 12 }, (_, q) => `<u class="${d > q * 30.4 ? "lit" : ""}" style="--q:${q}"></u>`).join("")}</i></span>`;
  const rest = c.docs
    .map((x, q) => ({ x, q }))
    .filter((o) => o.q !== j)
    .sort((m, n) => (m.x.left ?? 1e6) - (n.x.left ?? 1e6));
  return `<button class="car" data-car="${i}" style="--i:${i}"><span class="head"><span class="who"><strong>${esc(c.name)}</strong><small>${esc(c.plate)}</small></span><span class="go"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 16L16 8M9.500 8H16V14.500"/></svg></span></span><span class="split">${main}<span class="later">${rest.map((o) => `<span class="${level(o.x.left)}"><small>${tr(DOCS[o.q])}</small><b>${o.x.left == null ? "–" : short(at(o.x.left))}</b></span>`).join("")}</span></span></button>`;
};
// The deleted car is still in the list when the view comes back; then its card leaves and the ones below move up.
function cardLeaves(c, i) {
  const list = $(".garage"),
    after = [...list.children].slice(i);
  list.style.position = "relative";
  after[0].insertAdjacentHTML("beforebegin", card(c, i));
  const old = list.children[i],
    top = old.offsetTop,
    step = after[0].offsetTop - top;
  old.inert = true;
  Object.assign(old.style, {
    position: "absolute",
    top: top + "px",
    left: old.offsetLeft + "px",
    width: old.offsetWidth + "px",
    animation: "none",
  });
  const o = { delay: 1150, fill: "both" };
  old.animate([{}, { opacity: 0, transform: "scale(.92)" }], { ...o, duration: 300, easing: "ease-in" }).onfinish = () => old.remove();
  for (const e of after)
    e.animate([{ transform: `translateY(${step}px)` }, { transform: "none" }], {
      ...o,
      delay: 1330,
      duration: 460,
      fill: "backwards",
      easing: "cubic-bezier(.3, 0, .15, 1)",
    });
}
// Light or dark: it follows the phone until the person picks one in the settings.
const night = () => document.documentElement.classList.contains("night");
const skinTo = (on) => {
  document.documentElement.classList.toggle("night", on);
  window.Telefon.bars(on);
};
// Null until the first page is left; after that it holds when the last copy was made.
let me = null;
const clock9 = (d) =>
  tr("{0}, la {1}", full(d) === full(new Date()) ? tr("azi") : full(d), `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`);
setTimeout(() => document.documentElement.classList.add("lit5"), 2400); // the lamp is switched on once
const LOGO = `<svg class="logo9" viewBox="0 0 100 100" aria-hidden="true"><g transform="translate(-1 3) rotate(38 50 50) translate(50 46) scale(1.180) translate(-50 -46)"><g class="pump"><path d="M44.500 50H55.500L57.500 66H42.500z" fill="#232a35"/><circle cx="50" cy="72" r="7.800" fill="none" stroke="#232a35" stroke-width="6.200"/><rect x="28" y="19" width="44" height="35" rx="6.500" fill="#232a35"/><rect x="27" y="25.700" width="46" height="2.800" fill="#f1f4f8"/><rect x="27" y="32" width="46" height="2.800" fill="#f1f4f8"/><circle cx="50" cy="44" r="4.400" fill="#f1f4f8"/></g></g></svg>`;
const hello = () =>
  `<section class="hello9"><h2>${LOGO}Pistonel</h2><p>${tr("Actele, reviziile și facturile mașinii tale, la un loc.")}</p><button class="with9 press" data-start>${tr("Începe")}</button><button class="alone9 press" data-import>${tr("Adu o copie")}</button><p class="note">${tr("Datele stau doar pe telefonul tău. Poți salva oricând o copie, și în Google Drive.")}</p></section>`;
const gear = () => `<button class="skin press${fresh ? " has9" : ""}" data-setup aria-label="${tr("Setări")}">${ic("gear")}</button>`;
const KOFI = "https://ko-fi.com/barracudagdu";
// The sign for a gift, in the top right corner of every main page. Two waves leave it when a page is opened.
const give = (cls) =>
  `<button class="${cls} give press" data-give aria-label="${tr("Susține Pistonel")}"><i></i><i></i>${ic("give")}</button>`;
let shone = "",
  shineAt = 0,
  dimAt = 0;
function shine(wait = 0) {
  clearTimeout(shineAt);
  shineAt = setTimeout(() => {
    const [b, leaving] = $$("#app .give");
    if (!b || calm.matches) return;
    if (leaving || document.documentElement.classList.contains("moving")) return shine(140); // the way in is not over yet
    clearTimeout(dimAt);
    b.classList.remove("shine");
    void b.offsetWidth;
    b.classList.add("shine");
    dimAt = setTimeout(() => b.classList.remove("shine"), 2900);
  }, wait);
}
// Once for each page that is opened, after it has arrived; not when the same page is only drawn again.
function shineNew() {
  const place = `${k}|${view}|${an}`;
  if (place === shone || guide.on) return;
  shine(shone ? 750 : 1500);
  shone = place;
}
const garage = () =>
  `<div class="garage">${cars.length ? cars.map(card).join("") : `<div class="first9"><b>${tr("Nicio mașină încă")}</b><p>${tr("Fotografiezi talonul, iar aplicația citește datele de pe el.")}</p></div>`}<button class="another press" data-newcar>${ic("plus")}${tr("Adaugă o mașină")}</button>${example ? `<p class="note">${tr("Date de exemplu, doar pentru ghid")}</p>` : ""}</div>`;
// After the choice only the lower part changes: the bench stays, the welcome leaves and the cars come in.
function comeIn() {
  const lane = $(".lane"),
    old = $(".hello9", lane),
    go = () => {
      lane.innerHTML = `<h1>${tr("Mașini")}</h1>${garage()}`;
      $(".home").insertAdjacentHTML("beforeend", give("skin") + gear());
      if (!calm.matches) $$(".home > .skin").forEach((e) => e.animate([{ opacity: 0 }, {}], { duration: 320, easing: "ease-out" }));
      persist();
      guide.first();
    };
  if (calm.matches) return go();
  old.inert = true;
  old.animate([{}, { opacity: 0, transform: "translateY(26px)" }], { duration: 260, easing: "ease-in", fill: "forwards" }).onfinish = go;
}
/* The settings lie over the first page, so the bench under them stays as it was. */
let setup = false;
// A copy is one file with everything in it. The phone's own file picker decides where it goes: Drive, the phone, a card.
const FINDDRIVE = "Pentru Google Drive, deschide meniul din stânga sus și alege Drive.";
const copyBox = () => {
  const docs = cars.reduce((a, c) => a + c.photos.length, driver.length);
  return `<h2>${tr("Copie de siguranță")}</h2><p class="hint">${tr("Un singur fișier cu tot ce ai aici, inclusiv pozele și PDF-urile. {0}", tr(FINDDRIVE))}</p><div class="fact"><span>${tr("Ultima copie")}</span><b data-last>${me.last ? clock9(me.last) : tr("încă nu")}</b></div>${me.last ? `<div class="fact"><span>${tr("De atunci")}</span><b>${tr(dirty ? "ai schimbat date" : "nimic nou")}</b></div>` : ""}<div class="fact"><span>${tr("Cuprinde")}</span><b>${count2(cars.length, "mașină", "mașini")}, ${count2(docs, "document", "documente")}</b></div><div class="keep9"><button class="btn press" data-export>${tr("Salvează o copie")}</button><button class="btn ghost press" data-import>${tr("Adu o copie")}</button></div>`;
};
// "tel" follows the phone, for as long as nothing else is picked.
const themeNow = () => {
  try {
    return localStorage.getItem("tema") || "tel";
  } catch {
    return night() ? "noapte" : "zi";
  }
};
const THEMES = [
  ["tel", "Ca telefonul"],
  ["zi", "Zi"],
  ["noapte", "Noapte"],
];
const setupHtml = () =>
  `<div class="sub setup">${bar(tr("Setări"), "Pistonel", tr("Înapoi la mașini"))}<div class="page in quiet">
  <section class="box"><h2>${tr("Limba")}</h2>${seg("limba", Object.entries(LANGS), lang)}</section>
  <section class="box"><h2>${tr("Tema")}</h2>${seg(
    "tema",
    THEMES.map(([v, n]) => [v, tr(n)]),
    themeNow(),
  )}</section>
  <section class="box copy9">${copyBox()}</section>
  <section class="box ver9">${versionBox()}</section>
  <div class="duo9"><button class="did plain press" data-guide>${tr("Arată-mi cum funcționează")}</button></div><p class="brand9">${LOGO}Pistonel</p></div></div>`;
const laneHtml = () => (me ? `<h1>${tr("Mașini")}</h1>${garage()}` : hello());
const home = () =>
  `<div class="home">${me ? give("skin") + gear() : ""}<i class="film"></i><div class="lane">${laneHtml()}</div>${me ? news() : ""}</div>`;
// 21 de mașini, 21 cars, and in Hungarian the word stays the same after any number: 21 autó
const count2 = (n, one, few) => `${n} ${lang === "hu" ? tr(one) : n === 1 ? tr(one) : (lang === "ro" && n >= 20 ? "de " : "") + tr(few)}`;
/* The two short films on the car's page: the wrench that tightens, the camera that comes into focus.
   Their first frame is on the page from the moment the page is seen, and the film goes on from exactly there, so it never jumps. */
const FILMS = IMAGES.films,
  REELS = {};
const still = (n) =>
  `<span class="cine c-${n}" data-film="${n}" aria-hidden="true"><img src="${FILMS[n].at(-1)}" alt="" decoding="sync"><canvas width="480" height="387" hidden></canvas><u></u></span>`;
// The frames are made ready while the list of cars is on the screen, the first ones before all the others.
function warm() {
  if (REELS.cheie || calm.matches) return;
  const names = Object.keys(FILMS),
    frame = (u) => {
      const i = new Image();
      i.src = u;
      return i.decode().then(() => createImageBitmap(i));
    };
  for (const n of names) REELS[n] = { frames: [], all: null };
  const first = Promise.all(names.map(async (n) => (REELS[n].frames[0] = await frame(FILMS[n][0]))));
  for (const n of names)
    REELS[n].all = first.then(async () => {
      for (let i = 1; i < FILMS[n].length; i++) REELS[n].frames[i] = await frame(FILMS[n][i]);
    });
  for (const n of names) REELS[n].all.catch(() => {});
}
const ZOOM = "scale(1.14)";
// Before the page is seen: each film stands on its first frame. Without that frame the picture simply stays still.
function poise(face) {
  if (calm.matches || guide.on) return;
  for (const el of $$(".cine", face)) {
    const first = REELS[el.dataset.film]?.frames[0],
      cv = $("canvas", el);
    if (!first) continue;
    cv.getContext("2d").drawImage(first, 0, 0, cv.width, cv.height);
    cv.hidden = false;
    el.style.transform = ZOOM;
  }
}
// After the page has arrived.
function roll(face) {
  for (const el of $$(".cine", face)) if (!$("canvas", el).hidden) rollOne(el, el.dataset.film === "cheie" ? 2100 : 1900);
}
async function rollOne(el, ms) {
  const n = el.dataset.film,
    cv = $("canvas", el),
    g = cv.getContext("2d"),
    f = REELS[n].frames,
    rest = () => {
      // the picture is the last frame, so taking the film away changes nothing
      cv.hidden = true;
      el.style.transform = "";
    };
  try {
    await REELS[n].all;
  } catch {
    return rest();
  }
  // The frames are evenly spaced; the clock eases and two neighbours are blended, so the movement has no steps.
  const paint = (x) => {
    const p = x * (f.length - 1),
      i = Math.min(f.length - 2, Math.floor(p));
    g.globalAlpha = 1;
    g.drawImage(f[i], 0, 0, cv.width, cv.height);
    g.globalAlpha = p - i;
    g.drawImage(f[i + 1], 0, 0, cv.width, cv.height);
  };
  if (!el.isConnected) return rest();
  const zoom = el.animate([{ transform: ZOOM }, { transform: "none" }], {
    duration: ms + 500,
    easing: "cubic-bezier(.45, 0, .25, 1)",
    fill: "forwards",
  });
  zoom.finished.then(
    () => {
      el.style.transform = "";
      zoom.cancel();
    },
    () => {},
  );
  let t0;
  const step = (t) => {
    t0 ??= t;
    const x = Math.min(1, (t - t0) / ms);
    if (!el.isConnected) {
      zoom.cancel(); // another page is open: when this one comes back it is already at rest
      return rest();
    }
    paint(x < 0.5 ? 4 * x * x * x : 1 - Math.pow(2 - 2 * x, 3) / 2);
    if (x < 1) return requestAnimationFrame(step);
    cv.hidden = true;
    $("u", el).animate(
      n === "aparat"
        ? [{ opacity: 0 }, { opacity: 0.42, offset: 0.3 }, { opacity: 0 }]
        : [
            { transform: "translateX(-140%)", opacity: 1 },
            { transform: "translateX(260%)", opacity: 1 },
          ],
      { duration: n === "aparat" ? 900 : 1300, easing: "ease-out" },
    );
  };
  requestAnimationFrame(step);
}
const overview = (c) => {
  const all = paid(c);
  return `<div class="over">${bar(c.name, c.plate, tr("Înapoi la mașini")).replace("</header>", () => `<button class="round press" data-wipe aria-label="${tr("Șterge mașina")}">${ic("bin")}</button>${give("round")}</header>`)}${dial(c)}<div class="tiles">
  <button class="panel shot0" data-go="Service">${still("cheie")}<span class="ph"><b>${tr("Service")}</b>${ic("next")}</span></button>
  <button class="panel" data-go="Acte"><span class="ph"><b>${tr("Acte")}</b>${ic("next")}</span><span class="spans">${c.docs
    .map((x, j) => ({ d: x.left, j }))
    .sort((p, q) => (p.d ?? 1e6) - (q.d ?? 1e6))
    .map(
      ({ d, j }, q) =>
        `<span class="${level(d)}" style="--w:${d == null ? 0 : Math.max(0, Math.min(1, d / 365))};--q:${q}"><em>${tr(DOCS[j])}</em><b>${d == null ? tr("adaugă") : d < 0 ? tr("expirat") : d === 0 ? tr("azi") : d <= 30 ? `${d} ${zile(d)}` : short(at(d))}</b></span>`,
    )
    .join("")}</span></button>
  <button class="panel" data-go="Costuri"><span class="ph"><b>${tr("Costuri")}</b>${ic("next")}</span>${months12(last12(all))}<small>${tr("<b>{0} lei</b> în total", nr(total(all)))}</small></button>
  <button class="panel shot0" data-go="Date">${still("aparat")}<span class="ph"><b>${tr("Date")}</b>${ic("next")}</span></button></div></div>`;
};

const isRev = (w) => w.kind === "Revizie";
// When the next periodic service is due, counted from the last one.
// The app knows dates for sure, but not today's mileage: so it counts the days, a year from the last one, and only names the mileage.
const due = (c) => {
  const l = c.work.find(isRev);
  return l && { left: 365 - l.ago };
};
// The mileage is the highest one written down; the next service comes a fixed distance after the last one.
const plan = (c) => {
  const l = c.work.find(isRev);
  c.km = Math.max(0, ...c.work.map((w) => w.km));
  if (!l) {
    c.step = c.next = 0;
    return;
  }
  c.step = c.step || 10000;
  c.next = (l.km || c.km) + c.step;
};
// What the repairs cost this year, with the parts themselves next to the sum.
const spentNow = (fix) => {
  const y = today.getFullYear(),
    l = fix.filter((w) => yearOf(w) === y),
    kinds = [...new Set(l.map((w) => w.kind))].slice(0, total(l) >= 1e4 ? 1 : 3);
  return `<div class="due year0"><span class="n"><b>${num(total(l))}</b> ${tr("lei")}</span><em>${l.length ? tr("{0} în {1}", count2(l.length, "reparație", "reparații"), y) : tr("nicio reparație în {0}", y)}</em>${kinds.length ? `<span class="heap n${kinds.length}">${kinds.map(pic).join("")}</span>` : ""}</div>`;
};
