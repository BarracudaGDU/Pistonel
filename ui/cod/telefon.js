/* ---------- what is kept on the phone ---------- */
const tel = window.Telefon; // the phone's side: files, camera, notifications, copies
const dayOf = (s) => {
  const [y, m, d] = s.split("-").map(Number);
  return new Date(y, m - 1, d, 12);
};
const isoOf = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`,
  daysTo = (s) => Math.round((dayOf(s) - today) / 864e5);
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
let example = null,
  dirty = false; // example: the person's own data, set aside while the guide shows a made-up car
// The screens count in days from today; the file keeps real dates, so nothing drifts when a day passes.
const packPhoto = (p) => ({ cat: p.cat, src: p.src, pdf: p.pdf, name: p.name, size: p.size });
const pack = () => ({
  version: 1,
  dirty,
  me: me && { last: me.last ? me.last.toISOString() : null },
  cars: cars.map((c) => ({
    id: c.id,
    name: c.name,
    plate: c.plate,
    km: c.km,
    step: c.step,
    bell: c.bell,
    from: c.from,
    facts: c.facts,
    docs: c.docs.map((d) => ({
      end: d.left == null ? null : isoOf(at(d.left)),
      len: d.len,
      cost: d.cost,
      firm: d.firm,
      seen: d.seen,
      bell: d.bell,
      from: d.from,
      hist: d.hist.map((h) => [isoOf(at(-h[0])), h[1], h[2], h[3]]),
    })),
    work: c.work.map((w) => ({ date: isoOf(at(-w.ago)), kind: w.kind, km: w.km, cost: w.cost, shop: w.shop, note: w.note })),
    photos: c.photos.map((p) => ({ ...packPhoto(p), w: p.w ? c.work.indexOf(p.w) : -1 })),
  })),
  driver: driver.map(packPhoto),
  // read by the phone every morning, for the notifications
  reminders: cars.flatMap((c) => {
    const text = [c.name, c.plate].filter(Boolean).join(", "),
      last = c.work.find(isRev),
      plan9 = (x) => ({ days: bellDays(x), from: x.from });
    return [
      ...c.docs.flatMap((d, i) =>
        d.left == null ? [] : [{ id: `${c.id}-${i}`, name: tr(DOCS[i]), text, date: isoOf(at(d.left)), service: false, ...plan9(d) }],
      ),
      ...(last ? [{ id: `${c.id}-rev`, name: tr("Revizie"), text, date: isoOf(at(365 - last.ago)), service: true, ...plan9(c) }] : []),
    ];
  }),
});
// Until version 1.10 "Asigurare" stood third, beside the RCA; they are the same thing, so what was written there joins the RCA.
function oneInsurance(docs) {
  if (docs.length < 4) return docs;
  const [itp, rca, other, road] = docs,
    all = new Map();
  for (const d of [rca, other])
    for (const h of [...(d.end ? [[d.end, d.cost, d.firm, d.len]] : []), ...d.hist]) {
      const old = all.get(h[0]);
      if (!old || (!old[1] && h[1])) all.set(h[0], h);
    }
  const [last, ...hist] = [...all.values()].sort((a, b) => (a[0] < b[0] ? 1 : -1)),
    from = bellFrom(); // the vignette changes its place in the list, and what was already announced is not announced again
  return [
    itp,
    last
      ? {
          ...(rca.end === last[0] || !other.end ? rca : { ...other, seen: "" }),
          end: last[0],
          cost: last[1],
          firm: last[2],
          len: last[3],
          hist,
        }
      : rca,
    { ...road, from: road.from || from },
  ];
}
function unpack(o) {
  me = o.me ? { last: o.me.last ? new Date(o.me.last) : null } : null;
  dirty = !!o.dirty;
  driver = o.driver || [];
  cars = (o.cars || []).map((c) => {
    const byOld = c.work.map((w) => ({ ...w, ago: -daysTo(w.date) })),
      work = [...byOld].sort((a, b) => a.ago - b.ago);
    const x = {
      ...c,
      next: 0,
      work,
      docs: oneInsurance(c.docs).map((d) => ({
        left: d.end ? daysTo(d.end) : null,
        len: d.len || 365,
        cost: d.cost,
        firm: d.firm || "",
        seen: d.seen || "",
        bell: d.bell,
        from: d.from,
        hist: d.hist.map((h) => [-daysTo(h[0]), h[1], h[2], h[3] || 365]),
      })),
      photos: c.photos.map(({ w, ...p }) => {
        if (p.cat === "Asigurare") p.cat = "RCA";
        if (p.cat === "Carte de identitate") p.cat = "Cartea mașinii"; // its name until version 1.23, too close to the driver's own card
        return w >= 0 && byOld[w] ? { ...p, w: byOld[w] } : p;
      }),
    };
    x.facts = c.facts.map(([n, v]) => [n === "Serie certificat" ? CERT : n, v]); // its name until version 1.13
    plan(x);
    return x;
  });
}
let kept = "";
let broken = false; // the file is there but could not be read: nothing is written over it
function persist() {
  if (example || broken) return;
  const o = pack(),
    now = JSON.stringify({ ...o, dirty: 0 });
  if (now === kept) return;
  const data = (x) => JSON.stringify([x.cars, x.driver]),
    changed = kept && data(JSON.parse(kept)) !== data(JSON.parse(now));
  if (changed) dirty = o.dirty = true;
  if (!tel.save(JSON.stringify(o))) {
    sheet(
      tr("Nu am putut salva"),
      `<p class="hint">${tr("Telefonul nu a scris datele, poate nu mai are loc. Eliberează puțin spațiu și încearcă din nou.")}</p>`,
    );
    return false;
  }
  kept = now;
  return true;
}
const sweep = () => tel.clean(JSON.stringify([...cars.flatMap((c) => c.photos), ...driver].map((p) => nameOf(p.src)).filter(Boolean))); // files nothing uses any more
// The app was left open and it is another day now: the real dates are taken out first, then counted again from the new day.
function newDay() {
  const now = new Date();
  if (isoOf(now) === isoOf(today)) return persist();
  const o = pack();
  now.setHours(12, 0, 0, 0);
  today = now;
  unpack(o);
  refresh();
}
function readBack() {
  const s = tel.load();
  if (s == null) throw new Error("unreadable");
  if (s) {
    unpack(JSON.parse(s));
    const o = pack(),
      now = JSON.stringify(o);
    kept = JSON.stringify({ ...o, dirty: 0 });
    if (now !== s) tel.save(now); // written by an older version: the notifications need the new form at once
  }
}
// A photo or a PDF becomes a file on the phone; the page keeps only its address.
const DIR = "/poze/",
  nameOf = (src) => (src && src.startsWith(DIR) ? src.slice(DIR.length) : "");
const toUrl = (f) =>
  new Promise((ok, no) => {
    const r = new FileReader();
    r.onload = () => ok(r.result);
    r.onerror = no;
    r.readAsDataURL(f);
  });
function keepFile(dataUrl, ext) {
  const n = tel.saveFile(dataUrl.slice(dataUrl.indexOf(",") + 1), ext);
  if (!n) throw new Error("not saved");
  return DIR + n;
}

/* ---------- the registration certificate, read on the phone ---------- */
const COUNTY = "AB|AG|AR|BC|BH|BN|BR|BT|BV|BZ|CJ|CL|CS|CT|CV|DB|DJ|GJ|GL|GR|HD|HR|IF|IL|IS|MH|MM|MS|NT|OT|PH|SB|SJ|SM|SV|TL|TM|TR|VL|VN|VS";
const MAKES = [
  "Alfa Romeo",
  "Audi",
  "BMW",
  "BYD",
  "Chevrolet",
  "Chrysler",
  "Citroen",
  "Cupra",
  "Dacia",
  "Daewoo",
  "Dodge",
  "Fiat",
  "Ford",
  "Honda",
  "Hyundai",
  "Infiniti",
  "Isuzu",
  "Iveco",
  "Jaguar",
  "Jeep",
  "Kia",
  "Lada",
  "Lancia",
  "Land Rover",
  "Lexus",
  "MG",
  "Mazda",
  "Mercedes-Benz",
  "Mini",
  "Mitsubishi",
  "Nissan",
  "Opel",
  "Peugeot",
  "Porsche",
  "Renault",
  "Rover",
  "Saab",
  "Seat",
  "Skoda",
  "Smart",
  "SsangYong",
  "Subaru",
  "Suzuki",
  "Tesla",
  "Toyota",
  "Volkswagen",
  "Volvo",
];
const FUELS = [
    ["MOTORIN", "Motorină"],
    ["DIESEL", "Motorină"],
    ["BENZIN", "Benzină"],
    ["HIBRID", "Hibrid"],
    ["ELECTRIC", "Electric"],
    ["GPL", "GPL"],
  ],
  TINTS = ["Alb", "Negru", "Gri", "Argintiu", "Albastru", "Rosu", "Verde", "Maro", "Bej", "Galben", "Portocaliu", "Auriu", "Visiniu"],
  SAY = { Rosu: "Roșu", Visiniu: "Vișiniu" };
const plain = (s) =>
  s
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toUpperCase();
// Takes from the read text only what has a shape it can recognise; the rest stays empty for the person to fill in.
function parseTalon(text) {
  const T = plain(text).replace(/[|“”"„’‘`]/g, " "),
    lines = T.split(/\n+/)
      .map((s) => s.replace(/\s+/g, " ").trim())
      .filter(Boolean),
    one = lines.join(" \n ");
  const after = (re) => {
    for (let i = 0; i < lines.length; i++) {
      const m = lines[i].match(re);
      if (m)
        return (
          lines[i]
            .slice(m.index + m[0].length)
            .replace(/^[\s.:;)\-–—]+/, "")
            .trim() ||
          lines[i + 1] ||
          ""
        );
    }
    return "";
  };
  const plate = one.match(new RegExp(`\\b(?:(B)[ -]?(\\d{2,3})|(${COUNTY})[ -]?(\\d{2}))[ -]?([A-Z]{3})\\b`));
  const vin =
    (one.match(/\b[A-Z0-9]{17}\b/g) || [])
      .map((v) => v.replace(/[OQ]/g, "0").replace(/I/g, "1"))
      .find((v) => /\d{4}$/.test(v) && /[A-Z]/.test(v)) || "";
  const make =
    MAKES.map((m) => [m, one.search(new RegExp(`\\b${plain(m).replace("-", "[- ]?")}\\b`))])
      .filter((x) => x[1] >= 0)
      .sort((a, b) => a[1] - b[1])[0]?.[0] || "";
  const model = after(/\bD[. ,]{0,2}3\b/)
      .replace(/\s(?:[A-HJ-KPQRSUVXYZ]|[DFPSV][. ,]{0,2}\d(?:[. ]\d)?)[.:]?\s+\S{3,}.*$/, "")
      .replace(/[^A-Z0-9 .+-]/g, " ")
      .replace(/\s+/g, " ")
      .trim()
      .slice(0, 30),
    nice = model
      .toLowerCase()
      .replace(/(^|[ -])([a-z])/g, (_, a, b) => a + b.toUpperCase())
      .replace(/\b[a-z]*\d[a-z\d]*\b/gi, (x) => x.toUpperCase());
  const years = [...one.matchAll(/\b(\d{2})[. /-](\d{2})[. /-]((?:19|20)\d{2})\b/g)]
      .map((m) => +m[3])
      .filter((y) => y <= new Date().getFullYear()),
    first = after(/^\W*B\b(?![ -]?\d{2,3} ?[A-Z])/).match(/((?:19|20)\d{2})/);
  const cc = after(/\bP[. ,]{0,2}[1LI]\b/).match(/\b(\d{3,4})\b/),
    kw = after(/\bP[. ,]{0,2}2\b/).match(/\b(\d{2,3})\b/),
    fuel = FUELS.find((f) => one.includes(f[0])),
    tint = TINTS.find((t) => new RegExp(`\\b${plain(t)}\\b`).test(one));
  const civ = one.replace(vin || "\0", " ").match(/\b([A-Z])[ -]?(\d{6})\b/);
  return [
    plate ? [plate[1] || plate[3], plate[2] || plate[4], plate[5]].join(" ") : "",
    make,
    nice,
    vin,
    civ ? civ[1] + civ[2] : "",
    String(first?.[1] || (years.length ? Math.min(...years) : "")),
    cc ? `${nr(+cc[1])} cm³` : "",
    fuel ? tr(fuel[1]) : "",
    kw ? `${+kw[1]} kW` : "",
    tint ? tr(SAY[tint] || tint) : "",
    certIn(text),
  ];
}
// The certificate's number: a letter, eight digits, a letter. The reader breaks it with spaces and takes some digits for letters;
// only the mistakes that can mean one digit are mended. For the others (S may be 5 or 9, L may be 1 or nothing) it answers with nothing.
const CERTNO = /[A-Z8][\dOQTB]{8}[A-Z]/;
function certIn(text) {
  const lines = plain(text).replace(/_/g, " ").split(/\n+/);
  const mend = (s) => {
    const digits = s.slice(1, 9).replace(/[OQ]/g, "0").replace(/T/g, "7").replace(/B/g, "8");
    return s[0].replace("8", "B") + digits + s[9];
  };
  for (const s of lines) {
    const label = s.match(/NUM\w*\W+CERT\w*/),
      m = label
        ? s
            .slice(label.index + label[0].length)
            .replace(/[^A-Z\d]/g, "")
            .match(CERTNO)
        : s.match(new RegExp(`\\b${CERTNO.source}\\b`));
    if (m && m[0].replace(/\D/g, "").length > 5) return mend(m[0]);
  }
  return "";
}
let reader = null;
const part9 = (u) =>
  fetch(u).then((r) => {
    if (!r.ok) throw new Error(u);
    return r;
  });
// The reader is on the phone, in the app; the photo is not sent anywhere.
function openReader() {
  if (!reader)
    reader = (async () => {
      if (!window.Tesseract)
        await new Promise((ok, no) => {
          const s = document.createElement("script");
          s.src = "/ocr/tesseract.js";
          s.onload = ok;
          s.onerror = no;
          document.head.append(s);
        });
      const [core, work, lang] = await Promise.all([
        part9("/ocr/core.js").then((r) => r.text()),
        part9("/ocr/worker.js").then((r) => r.text()),
        part9("/ocr/ron.bin").then((r) => r.blob()),
      ]);
      const url = URL.createObjectURL(
        new Blob(
          [
            `{ const f = self.fetch.bind(self); self.fetch = (u, o) => String(u).includes("traineddata") ? f(${JSON.stringify(URL.createObjectURL(lang))}) : f(u, o); }\n`,
            core,
            "\n;self.TesseractCore = self.TesseractCore || TesseractCore;\n",
            work,
          ],
          { type: "text/javascript" },
        ),
      );
      return Tesseract.createWorker("ron", 1, {
        workerPath: url,
        workerBlobURL: false,
        corePath: "/ocr/core.js",
        langPath: "/ocr",
        cacheMethod: "none",
        gzip: true,
      });
    })().catch((e) => {
      reader = null;
      throw e;
    });
  return reader;
}
// One reading at a time, each with its own way of looking at the picture: "11" for scattered words, "6" for whole lines.
let turn9 = Promise.resolve();
function look(src, mode, blocks) {
  const now = turn9.then(async () => {
    const w = await openReader();
    await w.setParameters({ tessedit_pageseg_mode: mode, user_defined_dpi: "300" });
    return (await w.recognize(src, {}, { text: true, blocks: !!blocks })).data;
  });
  turn9 = now.catch(() => {});
  return now;
}
// Two readings, one for scattered words and one for whole lines; each field takes the first that found it.
const readFields = async (src) => {
  const a = await look(src, "11", true),
    b = await look(src, "6"),
    l = [a, b].map((x) => parseTalon(x.text)),
    v = l[1].map((x, i) => x || l[0][i]);
  v[v.length - 1] = await readCert(src, a, b);
  return v;
};
// The number is small and stands on a printed pattern, so two readings have to agree on it; until they do, its row is read enlarged.
async function readCert(src, a, b) {
  a ||= await look(src, "11", true);
  b ||= await look(src, "6");
  const votes = {},
    agreed = (text) => {
      const v = certIn(text);
      if (v) votes[v] = (votes[v] || 0) + 1;
      return votes[v] > 1;
    };
  if (agreed(a.text)) return certIn(a.text);
  if (agreed(b.text)) return certIn(b.text);
  const words = (a.blocks || []).flatMap((x) => x.paragraphs.flatMap((p) => p.lines.flatMap((l) => l.words))),
    label = words.filter((x) => /^(N.{1,3}M.{0,2}RUL|CER.{3,}UL)/.test(plain(x.text))).map((x) => x.bbox);
  if (label.length) {
    const im = new Image();
    im.src = src;
    await im.decode();
    const top = Math.min(...label.map((r) => r.y0)),
      tall = Math.max(...label.map((r) => r.y1)) - top,
      left = Math.min(...label.map((r) => r.x0));
    for (const [zoom, mode, room] of [
      [3, "6", 1],
      [2, "6", 1],
      [3, "6", 0.3],
      [2, "7", 0.6],
      [3, "7", 0.6],
    ]) {
      const cv = document.createElement("canvas"),
        y = Math.max(0, top - tall * (room + 0.4)),
        w = Math.min(im.width - left, tall * 22),
        h = Math.min(im.height - y, tall * (1.4 + 2 * room));
      cv.width = w * zoom;
      cv.height = h * zoom;
      const g = cv.getContext("2d");
      g.imageSmoothingQuality = "high";
      g.drawImage(im, left, y, w, h, 0, 0, cv.width, cv.height);
      const { text } = await look(cv, mode);
      if (agreed(text)) return certIn(text);
    }
  }
  return ""; // better asked for than wrong
}
// A car added before the number was read has it in the photo of its certificate.
const certTried = new Set();
async function certOfPhoto(c) {
  for (const p of c.photos.filter((x) => x.cat === "Talon" && !x.pdf && nameOf(x.src) && !certTried.has(x.src)).reverse()) {
    if (factOf(c, CERT)) return;
    certTried.add(p.src);
    try {
      const v = await readCert(p.src);
      if (v && !factOf(c, CERT)) {
        setFact(c, CERT, v);
        persist();
      }
    } catch (e) {
      certTried.delete(p.src);
      console.error("certificate", e);
    }
  }
}
