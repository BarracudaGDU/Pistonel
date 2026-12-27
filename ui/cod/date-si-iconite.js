/* ---------- data ---------- */
// The day the page counts from. It changes only in newDay(), together with everything that is counted from it.
let today = new Date();
today.setHours(12, 0, 0, 0);
const at = (n) => {
  const d = new Date(today);
  d.setDate(d.getDate() + n);
  return d;
};
// 18 mai 2027, and in Hungarian 2027. máj. 18. The long ones have the whole name of the month.
const short = (d, m = M[d.getMonth()]) => (lang === "hu" ? `${m} ${d.getDate()}.` : `${d.getDate()} ${m}`),
  dated = (d, day) => (lang === "hu" ? `${d.getFullYear()}. ${day}` : `${day} ${d.getFullYear()}`),
  full = (d) => dated(d, short(d)),
  shortL = (d) => short(d, MON(d.getMonth())),
  fullL = (d) => dated(d, shortL(d));
const GROUP = { ro: ".", hu: "\u00a0", en: "," };
const nr = (n) => String(Math.round(n)).replace(/\B(?=(\d{3})+$)/g, GROUP[lang]);
// 4,2 MB, and in English 4.2 MB
const mb = (n) => (n / 1048576).toFixed(1).replace(".", lang === "en" ? "." : ",");
const esc = (s) => String(s).replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const zile = (n) => tr(n === 1 ? "zi" : n >= 20 && (n % 100 === 0 || n % 100 >= 20) ? "de zile" : "zile");
const DOCS = ["ITP", "RCA", "Rovinietă"];
const P = {
  copy: "M7.200 18.500a4.300 4.300 0 0 1-.5-8.570 5.600 5.600 0 0 1 10.800-1.100 4.850 4.850 0 0 1-.4 9.670M12 20.500v-8M9 15.300l3-3 3 3",
  clip: "M19.5 11.2l-7.6 7.6a4.6 4.6 0 0 1-6.5-6.5l7.9-7.9a3.1 3.1 0 0 1 4.4 4.4l-7.9 7.9a1.5 1.5 0 0 1-2.2-2.2l7.2-7.2",
  doc: "M7 3.5h6.5L18 8v10.5a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2zM13.2 3.6V8.3H18M8.5 13h6M8.5 16.5h4",
  close: "M7 7l10 10M17 7L7 17",
  gear:
    "M10.16 5.35L10.48 3.13L13.52 3.13L13.84 5.35L15.40 6.00L17.20 4.65L19.35 6.80L18.00 8.60L18.65 10.16L20.87 10.48L20.87 13.52L18.65 13.84L18.00 15.40L19.35 17.20L17.20 19.35L15.40 18.00L13.84 18.65L13.52 20.87L10.48 20.87L10.16 18.65L8.60 18.00L6.80 19.35L4.65 17.20L6.00 15.40L5.35 13.84L3.13 13.52L3.13 10.48L5.35 10.16L6.00 8.60L4.65 6.80L6.80 4.65L8.60 6.00zM12 9.100a2.900 2.900 0 1 0 0 5.800 2.900 2.900 0 0 0 0-5.800z",
  moon: "M20 14.2A8.2 8.2 0 0 1 9.8 4a8.2 8.2 0 1 0 10.2 10.2z",
  sun: "M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM12 2.8v2M12 19.2v2M2.8 12h2M19.2 12h2M5.5 5.5l1.4 1.4M17.1 17.1l1.4 1.4M18.5 5.5l-1.4 1.4M6.9 17.1l-1.4 1.4",
  bin: "M4.500 7h15M9.500 7V4.500h5V7M6.500 7l.9 12.500h9.200L17.500 7M10.300 10.800v5M13.700 10.800v5",
  give:
    "M14 10.800C11 9 9.900 7.400 9.900 5.700A2.250 2.250 0 0 1 14 4.500a2.250 2.250 0 0 1 4.100 1.200C18.100 7.400 17 9 14 10.800zM3 14.200h2.600l2.300-.8c.8-.3 1.700-.2 2.400.2l1.600.9h2.300a1.400 1.400 0 0 1 0 2.800h-3.400M14.900 16.700l4.200-1.900a1.400 1.400 0 0 1 1.300 2.500l-5.200 3c-.9.500-2 .6-3 .3l-4-1.200H3",
  back: "M14.500 6l-6 6 6 6",
  next: "M9.500 6l6 6-6 6",
  plus: "M12 5v14M5 12h14",
  check: "M5 12.500l4.500 4.500L19 7.500",
  Revizie:
    "M12 3.500c3.500 4.300 5.500 7.200 5.500 10a5.500 5.500 0 0 1-11 0c0-2.800 2-5.700 5.500-10zM9.500 14a2.500 2.500 0 0 0 2.500 2.500",
  Frâne:
    "M12 4a8 8 0 1 0 8 8M12 9.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0-5zM15.500 3.800a8.800 8.800 0 0 1 4.700 4.700l-3.700 1.500a4.800 4.800 0 0 0-2.500-2.500z",
  Baterie: "M4 8h16v11H4zM7 8V5.500h3V8M14 8V5.500h3V8M7 13.500h3M14 13.500h3M15.500 12v3",
  Anvelope:
    "M12 3.500a8.500 8.500 0 1 0 0 17 8.500 8.500 0 0 0 0-17zM12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM12 3.500V8M12 16v4.500M3.500 12H8M16 12h4.500",
  Distribuție:
    "M8 5a3.500 3.500 0 1 0 0 7 3.500 3.500 0 0 0 0-7zM16.500 13.500a2.500 2.500 0 1 0 0 5 2.500 2.500 0 0 0 0-5zM10.800 6.300l8 8M5.800 11.300l8.800 6.400",
  Altceva: "M14.500 6.500a4 4 0 0 0-5.300 5.200L4 17l3 3 5.300-5.200a4 4 0 0 0 5.200-5.300L15 12l-3-3z",
  Acte: "M7 3.500h7l4 4v13H7zM14 3.500v4h4M10 12.500h5M10 16h5",
  cam: "M4 8h3.500L9 5.500h6L16.500 8H20v11H4zM12 10a3.500 3.500 0 1 0 0 7 3.500 3.500 0 0 0 0-7z",
  sync: "M19.500 9.500A8 8 0 0 0 5 8M4.500 4.500V8.500h4M4.500 14.500A8 8 0 0 0 19 16M19.500 19.500V15.500h-4",
  down: "M6 9.500l6 6 6-6",
  bell: "M6.500 16.500V11a5.500 5.500 0 0 1 11 0v5.500l1.500 2H5zM10 21h4",
  Date: "M4 7h16M4 12h16M4 17h10",
};
const PARTS = ["Ulei", "Filtru ulei", "Filtru aer", "Filtru habitaclu", "Filtru combustibil", "Lichid de frână"];
const KINDS = ["Revizie", "Frâne", "Baterie", "Anvelope", "Distribuție", "Altceva"];
const ic = (n) => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true"><path d="${P[n] || P.Altceva}"/></svg>`;
// Pictures of the real parts, and of the kinds of paper, in place of drawn signs.
const PIC = IMAGES.parts,
  PARTPIC = {
    Revizie: "revizie",
    Frâne: "frane",
    Baterie: "baterie",
    Anvelope: "anvelope",
    Distribuție: "distributie",
    Altceva: "altceva",
  },
  PAPER = {
    Talon: "act",
    Permis: "permis",
    Buletin: "buletin",
    "Cartea mașinii": "carte",
    RCA: "polita",
    ITP: "itp",
    "Facturi service": "factura",
    Altele: "altele",
  };
const pic = (n) => `<img class="pic" src="${PIC[PARTPIC[n] || n] || PIC.altceva}" alt="">`;
const INVOICES = "Facturi service";
// The driver's own papers: kept once and shown on the page of every car.
const OWN = ["Permis", "Buletin"];
const CATS = ["Talon", ...OWN, "Cartea mașinii", "RCA", "ITP", "Altele", "Facturi service"];
// Who keeps the public record of each document.
const SITE = ["RAR", "AIDA", "CNAIR"];
const doc = (left, cost, firm, hist = []) => ({
  left,
  cost,
  firm,
  hist: hist.map((h) => [...h, 365]),
  len: 365,
  seen: left == null ? "" : isoOf(at(-1)),
});
const work = (ago, kind, km, cost, shop = "", note = "") => ({ ago, kind, km, cost, shop, note });
let cars = [],
  driver = []; // the photos of the driver's own papers
const papersOf = (c) => [...c.photos, ...driver];
// A made-up car, shown only while the guide runs.
const sample = () => {
  const c = {
    name: tr("Mașină de exemplu"),
    plate: "B 000 EXE",
    km: 0,
    next: 0,
    step: 10000,
    docs: [
      doc(143, 180, tr("Stația din cartier"), [
        [222, 160, tr("Stația din cartier")],
        [952, 140, ""],
        [1682, 120, ""],
        [2412, 110, ""],
        [3142, 100, ""],
      ]),
      doc(12, 940, tr("Asigurător 1"), [
        [353, 870, tr("Asigurător 1")],
        [718, 1120, tr("Asigurător 2")],
        [1083, 980, tr("Asigurător 2")],
        [1448, 860, tr("Asigurător 1")],
        [1813, 790, tr("Asigurător 1")],
        [2178, 740, tr("Asigurător 1")],
        [2543, 690, ""],
        [2908, 650, ""],
        [3273, 620, ""],
      ]),
      doc(236, 254, "", [
        [129, 254, ""],
        [494, 140, ""],
        [859, 140, ""],
        [1224, 140, ""],
        [1589, 135, ""],
        [1954, 135, ""],
        [2319, 130, ""],
        [2684, 130, ""],
        [3049, 130, ""],
      ]),
    ],
    work: [
      work(158, "Revizie", 207700, 780, tr("Service-ul meu"), "Ulei, Filtru ulei, Filtru aer, Filtru habitaclu"),
      work(246, "Frâne", 203900, 1240, tr("Service-ul meu"), tr("Plăcuțe și discuri față")),
      work(402, "Baterie", 197200, 620, "", "70 Ah"),
      work(523, "Revizie", 192700, 690, tr("Service-ul meu"), "Ulei, Filtru ulei"),
      work(655, "Distribuție", 186400, 2350, tr("Service-ul meu"), tr("Kit cu pompă de apă")),
      work(890, "Revizie", 176800, 1180, "", "Ulei, Filtru ulei, Filtru aer, Filtru combustibil"),
      work(1150, "Anvelope", 166000, 2080, "", tr("Patru anvelope de iarnă")),
      work(1255, "Revizie", 161900, 590, "", "Ulei, Filtru ulei"),
      work(1480, "Frâne", 152900, 980),
      work(1620, "Revizie", 147300, 720, "", "Ulei, Filtru ulei, Filtru aer, Filtru combustibil"),
      work(1800, "Altceva", 141000, 1450, "", tr("Ambreiaj")),
      work(1990, "Revizie", 133100, 540, "", "Ulei, Filtru ulei"),
      work(2350, "Revizie", 121800, 860, "", "Ulei, Filtru ulei, Filtru aer, Filtru combustibil"),
      work(2590, "Anvelope", 112000, 1760),
      work(2720, "Revizie", 107900, 480, "", "Ulei, Filtru ulei"),
      work(2900, "Baterie", 101000, 480),
      work(3085, "Revizie", 93600, 610, "", "Ulei, Filtru ulei"),
      work(3240, "Distribuție", 87500, 1900),
      work(3450, "Revizie", 79400, 440, "", "Ulei, Filtru ulei"),
      work(3810, "Revizie", 71800, 690, "", "Ulei, Filtru ulei, Filtru aer, Filtru combustibil"),
      work(3930, "Frâne", 66100, 760, "", tr("Plăcuțe spate")),
      work(4120, "Anvelope", 58900, 1320),
      work(4170, "Revizie", 57300, 410, "", "Ulei, Filtru ulei"),
      work(4530, "Revizie", 44200, 520, "", "Ulei, Filtru ulei"),
      work(4640, "Altceva", 39800, 390, "", tr("Bujii incandescente")),
      work(4890, "Revizie", 30100, 340, "", "Ulei, Filtru ulei"),
      work(5250, "Revizie", 15200, 360),
    ],
    photos: [
      ["Talon", 0],
      ["Cartea mașinii", 0],
      ["RCA", 0],
      ["ITP", 0],
      ["Facturi service", 0],
      ["Facturi service", 0],
    ].map(([cat]) => ({ cat })),
    facts: [
      ["Serie șasiu", "EXEMPLU0000000001"],
      ["Serie CIV", "X000001"],
      ["Prima înmatriculare", "2011"],
      ["Motor", tr("1.461 cm³, motorină")],
      ["Putere", "66 kW"],
      ["Culoare", tr("Gri")],
    ],
  };
  const l = c.photos.filter((p) => p.cat === INVOICES);
  l[0].w = c.work.find(isRev);
  l[1].w = c.work.find((w) => !isRev(w));
  return c;
};
const $ = (s, e = document) => e.querySelector(s),
  $$ = (s, e = document) => [...e.querySelectorAll(s)];
const calm = matchMedia("(prefers-reduced-motion: reduce)");
const buzz = (n) => {
  try {
    navigator.vibrate && navigator.vibrate(n || 8);
  } catch {
    /* not allowed here */
  }
};
let k = -1,
  view = "",
  an = 0; // chosen car, open page ("" is the overview), open year of Costuri
