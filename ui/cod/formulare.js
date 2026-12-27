/* ---------- photos ---------- */
// Keeps a photo at a size that is still easy to read.
const shrink = (file) =>
  new Promise((ok, no) => {
    const url = URL.createObjectURL(file),
      im = new Image();
    im.onerror = () => {
      URL.revokeObjectURL(url);
      no();
    };
    im.onload = () => {
      const q = Math.min(1, 2000 / Math.max(im.width, im.height)),
        cv = document.createElement("canvas");
      cv.width = im.width * q;
      cv.height = im.height * q;
      cv.getContext("2d").drawImage(im, 0, 0, cv.width, cv.height);
      URL.revokeObjectURL(url);
      ok(cv.toDataURL("image/jpeg", 0.82));
    };
    im.src = url;
  });
async function addPhoto(input) {
  const list = [...input.files],
    cat = input.dataset.cat;
  if (!list.length) return;
  input.value = "";
  const { ok, bad } = await readFiles(list);
  if (!ok.length) return sheet(tr("Nu am putut deschide fișierul"), `<p class="hint">${tr("Merg poze și PDF-uri. Încearcă alt fișier.")}</p>`);
  const got = ok.map((p) => ({ ...p, cat, fresh: true }));
  shut();
  (OWN.includes(cat) ? driver : cars[k].photos).push(...got);
  refresh();
  got.forEach((p) => (p.fresh = false));
  buzz(14);
  $(`[data-cats="${CATS.indexOf(cat)}"]`)?.scrollIntoView({ block: "center", behavior: "smooth" });
  if (bad.length)
    setTimeout(
      () => sheet(tr("Nu am putut deschide fișierul"), `<p class="hint">${tr("Nu am putut deschide {0}. Merg poze și PDF-uri.", esc(bad.join(", ")))}</p>`),
      350,
    );
}

/* ---------- new car, read from the registration certificate ---------- */
// The code on the certificate, the name of the field, and what an empty one shows.
const TALON = [
  ["A", "Număr", "B 123 ABC"],
  ["D.1", "Marcă", "Dacia"],
  ["D.3", "Model", "Logan"],
  ["E", "Serie șasiu", "17 semne"],
  ["X", "Serie CIV", "K123456"],
  ["B", "Prima înmatriculare", "2015"],
  ["P.1", "Motor", "1.461 cm³"],
  ["P.3", "Combustibil", "Motorină"],
  ["P.2", "Putere", "66 kW"],
  ["R", "Culoare", "Gri"],
  ["Nr.", "Certificat", "B00123456C"],
];
const FACTS = ["Serie șasiu", "Serie CIV", CERT, "Prima înmatriculare", "Motor", "Putere", "Culoare"];
const again = (t) =>
  `<label class="btn ghost press file"><input ${PICK} data-cat="${t}" aria-label="${tr("Fotografiază: {0}", tr(t))}">${ic("cam")}${tr("Mai fotografiază una")}</label>`;
const scanStart = () =>
  sheet(
    tr("Mașină nouă"),
    `<div class="finder"><span class="sheetlet big">${TALON.slice(0, 6)
      .map((t) => `<em>${t[0]}</em><i></i>`)
      .join(
        "",
      )}</span></div><p class="hint">${tr("Pune talonul drept, pe o masă, la lumină bună. Aplicația citește datele, iar tu le verifici.")}</p>
  <label class="btn press file"><input type="file" accept="image/*" data-talon aria-label="${tr("Fotografiază talonul")}">${ic("cam")}${tr("Fotografiază talonul")}</label><button class="btn ghost press" data-manual>${tr("Completez eu")}</button><p class="note">${tr("Poza se citește pe telefon și nu pleacă nicăieri.")}</p>`,
  );
async function readTalon(src) {
  $(".hint", sh).textContent = tr("Citesc talonul. Durează câteva secunde.");
  const f = $(".finder", sh);
  f.classList.add("scan");
  if (src) f.innerHTML = `<img src="${src}" alt="">`;
  $$(".btn, .note", sh).forEach((x) => x.remove());
  let v = null;
  try {
    v = src ? await readFields(src) : null;
  } catch (e) {
    console.error("talon", e);
  }
  if (sh.inert || !f.isConnected) return;
  talonForm(v && v.some(Boolean) ? v : TALON.map(() => ""), src);
}
const talonForm = (v, src) => {
  const got = v ? v.filter(Boolean).length : 0;
  sheet(
    v ? tr("Verifică datele") : tr("Mașină nouă"),
    `${v ? `<p class="hint">${got ? tr("Am citit {0} din {1}. Compară cu talonul și completează ce lipsește.", got, TALON.length) : tr("Nu am putut citi poza. Scrie tu datele sau încearcă o poză mai clară.")}</p>` : ""}<form data-form="car"><div class="read ${v ? "" : "plain"}">${TALON.map((t, i) => `<label style="--i:${i}"><em>${t[0]}</em><span>${tr(t[1])}</span><input name="t${i}" value="${v ? esc(v[i]) : ""}" placeholder="${v ? tr("lipsește") : tr(t[2])}" ${i === 2 ? "required" : ""} autocomplete="off" ${i === 0 || i === 3 || i === 4 || i === 10 ? 'autocapitalize="characters"' : ""}></label>`).join("")}</div>${save(tr("Adaugă mașina"))}</form>`,
  );
  sh.photo = src || null;
};

// Photos and PDF files put next to a service. They live with the other documents, under the service invoices, and point to their service.
let bag = [];
const PICK = 'type="file" multiple accept="image/*,application/pdf"';
const attach = () => {
  bag = [];
  return `<div class="att"><p>${tr("Factura, dacă o ai")}</p><div class="two"><label class="press"><input type="file" accept="image/*" capture="environment" data-bag aria-label="${tr("Fă o poză la factură")}">${ic("cam")}${tr("Fă o poză")}</label><label class="press"><input ${PICK} data-bag aria-label="${tr("Alege o poză sau un PDF")}">${ic("doc")}${tr("Poză sau PDF")}</label></div><div class="got" aria-live="polite"></div></div>`;
};
const kb = (n) => (n < 1048576 ? `${Math.max(1, Math.round(n / 1024))} KB` : `${(n / 1048576).toFixed(1).replace(".", ",")} MB`);
// Pictures are made smaller, a PDF is kept as it is; what is neither comes back by name.
async function readFiles(list) {
  const ok = [],
    bad = [];
  for (const f of list) {
    if (f.type === "application/pdf" || /\.pdf$/i.test(f.name)) {
      try {
        ok.push({ pdf: true, name: f.name, size: f.size, src: keepFile(await toUrl(f), "pdf") });
      } catch {
        bad.push(f.name);
      }
      continue;
    }
    try {
      ok.push({ name: f.name, src: keepFile(await shrink(f), "jpg") });
    } catch {
      bad.push(f.name);
    }
  }
  return { ok, bad };
}
const showBag = (bad) => {
  const g = $(".got", sh);
  if (g)
    g.innerHTML =
      bag
        .map(
          (p, i) =>
            `<div class="item9">${thumb(p)}<span><b>${esc(p.name || tr("Poză"))}</b><small>${p.pdf ? `PDF, ${kb(p.size)}` : tr("poză")}</small></span><button type="button" class="round press" data-drop9="${i}" aria-label="${tr("Scoate {0}", esc(p.name || tr("Poză")))}">${ic("close")}</button></div>`,
        )
        .join("") + (bad?.length ? `<p class="wrong9">${tr("Nu am putut deschide {0}. Merg poze și PDF-uri.", esc(bad.join(", ")))}</p>` : "");
};
async function toBag(input) {
  const list = [...input.files],
    form = input.closest("form"),
    b = $(".btn", form);
  input.value = "";
  if (!list.length) return;
  b.disabled = true;
  const { ok, bad } = await readFiles(list);
  b.disabled = false;
  if (!form.isConnected) return;
  bag.push(...ok);
  buzz(8);
  showBag(bad);
  $(".got", form).lastElementChild?.scrollIntoView({ block: "nearest", behavior: "smooth" });
}
const filesOf = (c, w) => c.photos.map((p, q) => ({ ...p, q })).filter((p) => p.w === w);
const when9 = (w) => `${tr(w.kind)}, ${full(at(-w.ago))}`;

function ask3(c, now, last) {
  const had = last?.note ? PARTS.filter((p) => last.note.toLowerCase().includes(p.toLowerCase())) : [],
    on = had.length ? had : PARTS.slice(0, 2),
    step = c.step || 10000,
    steps = [...new Set([10000, 15000, 20000, step])].sort((x, y) => x - y).slice(0, 4);
  sheet(
    tr("Revizie"),
    `<form class="rev" data-form="rev" data-at="0"><div class="pace"><button type="button" class="prev" data-prev aria-label="${tr("Înapoi")}">${ic("back")}</button><i></i><i></i><i></i></div><input type="hidden" name="kind" value="Revizie">
    <div class="ask"><h3>${tr("Când ai făcut revizia?")}</h3><div class="picks">${[
      ["0", tr("Azi")],
      ["1", tr("Ieri")],
      ["x", tr("Altă zi")],
    ]
      .map(([v, n], i) => `<label><input type="radio" name="day" value="${v}" ${i ? "" : "checked"}><span>${n}</span></label>`)
      .join("")}</div><div class="past" hidden>${dayField(now)}</div>
      <h3>${tr("La câți kilometri?")}</h3><label class="huge"><input name="km" aria-label="${tr("Kilometri")}" inputmode="numeric" required autocomplete="off" maxlength="9" value="${c.km ? nr(c.km) : ""}" placeholder="0"><span>km</span></label>${last?.km ? `<p class="tip">${tr("Ultima a fost la {0} km", nr(last.km))}</p>` : ""}</div>
    <div class="ask" hidden><h3>${tr("Ce s-a schimbat?")}</h3>${partTicks(PARTS, on)}${had.length ? `<p class="tip">${tr("Am bifat ce s-a schimbat data trecută")}</p>` : ""}</div>
    <div class="ask" hidden><h3>${tr("Cât a costat?")}</h3><label class="huge"><input name="cost" aria-label="${tr("Cost, în lei")}" inputmode="numeric" autocomplete="off" maxlength="7" placeholder="0"><span>${tr("lei")}</span></label>${field("shop", tr("Unde, dacă vrei să ții minte"), `maxlength="50" value="${esc(last?.shop || "")}"`)}${attach()}
      <h3>${tr("Următoarea revizie peste")}</h3><div class="picks">${steps.map((n) => `<label><input type="radio" name="step" value="${n}" ${n === step ? "checked" : ""}><span>${nr(n)}</span></label>`).join("")}</div><p class="tip next"></p></div>${save(tr("Continuă"))}</form>`,
  );
}
// Move to a question of the three; the last one says when the next service will come.
function turn(n) {
  const f = $("form", sh),
    was = +f.dataset.at,
    q = $$(".ask", f);
  f.dataset.at = n;
  glide(() => {
    q.forEach((x, i) => (x.hidden = i !== n));
    $(".btn span", f).textContent = n < 2 ? tr("Continuă") : tr("Salvează revizia");
    if (n === 2) promise();
  });
  if (!calm.matches)
    q[n].animate([{ transform: `translateX(${n > was ? 40 : -40}px)`, opacity: 0 }, {}], {
      duration: 420,
      easing: "cubic-bezier(.2,.8,.2,1)",
    });
  sh.scrollTop = 0;
}
function promise() {
  const v = Object.fromEntries(new FormData($("form", sh))),
    [y, m, d] = v.date.split("-").map(Number),
    l = cars[k].work.find(isRev),
    old = l && new Date(y, m - 1, d) < new Date(at(-l.ago).setHours(0, 0, 0, 0));
  $(".next", sh).textContent = old
    ? tr("E mai veche decât ultima, așa că intră doar în istoric")
    : tr("Vine la {0} km sau pe {1}", nr(digits(v.km) + +v.step), full(new Date(y + 1, m - 1, d)));
}
document.addEventListener("input", (e) => {
  if (!e.target.closest(".huge")) return;
  const n = digits(e.target.value);
  e.target.value = n ? nr(n) : "";
});
document.addEventListener("focusin", (e) => {
  if (e.target.closest(".huge")) setTimeout(() => e.target.select(), 0);
});
const kindPicks = (on) =>
  `<div class="kinds">${KINDS.filter((n) => n !== "Revizie")
    .map((n) => `<label><input type="radio" name="kind" value="${n}" ${n === on ? "checked" : ""}><span>${pic(n)}${tr(n)}</span></label>`)
    .join("")}</div>`;
const partTicks = (list, on) =>
  `<div class="ticks">${list.map((n) => `<label><input type="checkbox" name="part" value="${esc(n)}" ${on.includes(n) ? "checked" : ""}><span>${esc(tr(n))}<i>${ic("check")}</i></span></label>`).join("")}</div>`;
const partsPicked = () =>
  $$("[name=part]:checked", sh)
    .map((x) => x.value)
    .join(", ");
const dayField = (value) => field("date", tr("Data"), `type="date" required value="${value}" max="${isoOf(today)}"`);
function repairForm(c, now) {
  const when = [
    ["now", tr("Făcută azi")],
    ["past", tr("Mai demult")],
  ];
  sheet(
    tr("Adaugă o reparație"),
    `<form class="fix" data-form="service">${seg("when", when, "now")}<div class="past" hidden>${dayField(now)}</div>${kindPicks("Frâne")}<div class="two">${field("cost", tr("Cost, în lei"), 'inputmode="numeric" required')}${field("km", tr("Kilometri"), `inputmode="numeric" value="${c.km || ""}"`)}</div>${field("shop", tr("Făcut la"), 'maxlength="50"')}${field("note", tr("Piese și detalii"), 'maxlength="120"')}${attach()}${save(tr("Salvează"))}</form>`,
  );
}
// Correcting a service that is already written down: everything on one page, with what is known filled in.
function mendForm(i, y) {
  const w = cars[k].work[i],
    rev = isRev(w),
    had = w.note.split(", ").filter(Boolean),
    cost = field("cost", tr("Cost, în lei"), `inputmode="numeric" maxlength="12" value="${w.cost ? nr(w.cost) : ""}"`),
    km = field("km", tr("Kilometri"), `inputmode="numeric" maxlength="9" value="${w.km ? nr(w.km) : ""}" ${rev ? "required" : ""}`),
    shop = field("shop", tr("Făcut la"), `maxlength="50" value="${esc(w.shop)}"`),
    what = rev
      ? `<p class="lab">${tr("Ce s-a schimbat")}</p>${partTicks([...new Set([...PARTS, ...had])], had)}${shop}`
      : `${shop}${field("note", tr("Piese și detalii"), `maxlength="120" value="${esc(w.note)}"`)}`;
  sheet(
    rev ? tr("Modifică revizia") : tr("Modifică reparația"),
    `<form class="${rev ? "rev" : "fix"}" data-form="mend"><input type="hidden" name="i" value="${i}">${rev ? "" : kindPicks(w.kind)}${dayField(isoOf(at(-w.ago)))}<div class="two">${cost}${km}</div>${what}${save(tr("Salvează"))}</form><button class="btn ghost press" data-relog="${rev ? "rev" : "fix"} ${y}">${tr("Înapoi la istoric")}</button>`,
  );
}
// Adding, renewing or correcting a document. The length only suggests the last day, which can always be changed.
function docForm(v, fix) {
  const d = cars[k].docs[v],
    none = d.left == null,
    from = none ? 0 : Math.max(0, d.left),
    name = tr({ Rovinietă: "rovinieta" }[DOCS[v]] || DOCS[v]),
    len = fix ? d.len : 365;
  const opts =
    v === 0
      ? [
          ["182", tr("6 luni")],
          ["365", tr("Un an")],
          ["730", tr("2 ani")],
        ]
      : [
            ["30", tr("O lună")],
            ["182", tr("6 luni")],
            ["365", tr("Un an")],
          ];
  sheet(
    tr(fix ? "Modifică {0}" : none ? "Adaugă {0}" : "Reînnoiește {0}", name),
    `<form data-form="doc" data-from="${fix ? d.left - d.len : from}"><input type="hidden" name="i" value="${v}">${fix ? `<input type="hidden" name="fix" value="1">` : ""}${seg("len", opts, String(len))}${field("end", tr("Valabil până pe"), `type="date" required value="${isoOf(at(fix ? d.left : from + len))}"`)}<div class="two">${field("cost", tr("Cost, în lei"), `inputmode="numeric" value="${fix && d.cost ? nr(d.cost) : ""}"`)}${field("firm", v === 0 ? tr("Stație") : tr("Firmă"), `maxlength="40" value="${esc(d.firm)}"`)}</div>${save(tr("Salvează"))}</form>${fix ? `<button class="btn ghost bad press" data-sure="${tr("Apasă încă o dată ca să ștergi")}" data-undoc="${v}">${tr("Șterge actul acesta")}</button>` : ""}`,
  );
}
const FORMS = {
  rev(f) {
    const n = +$("form", sh).dataset.at;
    if (n < 2) {
      buzz(6);
      return turn(n + 1);
    }
    FORMS.service(f);
  },
  service(f) {
    const c = cars[k];
    const w = work(Math.max(0, -daysTo(f.date)), f.kind, digits(f.km), money(f.cost), f.shop.trim(), (f.note ?? partsPicked()).trim());
    const files = bag;
    bag = [];
    done(() => {
      files.forEach((x) => c.photos.push({ ...x, cat: INVOICES, w }));
      w.fresh = true;
      c.work.push(w);
      c.work.sort((a, b) => a.ago - b.ago);
      if (isRev(w)) c.from = bellFrom();
      if (f.step && c.work.find(isRev) === w) c.step = digits(f.step) || 10000;
      plan(c);
      refresh();
      w.fresh = false;
      if (yearOf(w) !== today.getFullYear()) openLog(isRev(w) ? "rev" : "fix", yearOf(w));
    });
  },
  // The same entry is changed in place, so its invoices stay with it.
  mend(f) {
    const c = cars[k],
      w = c.work[+f.i],
      now = {
        ago: Math.max(0, -daysTo(f.date)),
        kind: f.kind || w.kind,
        km: digits(f.km),
        cost: money(f.cost),
        shop: f.shop.trim(),
        note: (f.note ?? partsPicked()).trim(),
      };
    done(() => {
      if (isRev(w) && w.ago !== now.ago) c.from = bellFrom();
      Object.assign(w, now);
      c.work.sort((a, b) => a.ago - b.ago);
      plan(c);
      refresh();
      openLog(isRev(w) ? "rev" : "fix", yearOf(w));
      const row = $(`[data-mend="${c.work.indexOf(w)}"]`, sh).closest(".work");
      acts.open(0, $(".row", row));
      row.scrollIntoView({ block: "nearest" });
    });
  },
  doc(f) {
    const d = cars[k].docs[+f.i],
      left = daysTo(f.end),
      len = Math.max(1, +f.len || d.len, left);
    done(() => {
      if (d.left !== left) d.from = bellFrom();
      if (!f.fix && d.left != null) d.hist.unshift([-d.left, d.cost, d.firm, d.len]);
      Object.assign(d, { left, len, cost: money(f.cost), firm: f.firm.trim(), seen: f.fix && d.left === left ? d.seen : "" });
      front = +f.i;
      refresh();
      tel.askNotify();
    });
  },
  edit(f) {
    const c = cars[k];
    done(() => {
      c.name = f.name.trim();
      c.plate = f.plate.trim().toUpperCase();
      c.facts = FACTS.map((n, i) => [n, (f["x" + i] || "").trim()]).filter((x) => x[1]);
      refresh();
    });
  },
  car(f) {
    const v = TALON.map((t, i) => (f["t" + i] || "").trim()),
      src = sh.photo;
    done(() => {
      let pic1 = null;
      if (src)
        try {
          pic1 = keepFile(src, "jpg");
        } catch {
          /* the car is kept without its photo */
        }
      cars.push({
        id: newId(),
        name: `${v[1]} ${v[2]}`.trim(),
        plate: v[0].toUpperCase(),
        km: 0,
        next: 0,
        step: 0,
        docs: DOCS.map(() => doc(null, 0, "")),
        work: [],
        photos: pic1 ? [{ cat: "Talon", src: pic1 }] : [],
        facts: [
          [TALON[3][1], v[3]],
          [TALON[4][1], v[4]],
          [CERT, v[10].toUpperCase()],
          [TALON[5][1], v[5]],
          ["Motor", [v[6], v[6] ? v[7].toLowerCase() : v[7]].filter(Boolean).join(", ")],
          ["Putere", v[8]],
          ["Culoare", v[9]],
        ].filter((x) => x[1]),
      });
      draw(true);
      const h = $(".lane");
      h.scrollTo({ top: h.scrollHeight, behavior: "smooth" });
      setTimeout(
        () =>
          sheet(
            tr("Luăm și datele actelor?"),
            `<p class="hint">${tr("Te duc pe rând la site-urile oficiale pentru RCA, ITP și rovinietă, cu datele din talon deja completate. Tu treci codul de pe site și confirmi data.")}</p><button class="btn press" data-sites><span>${tr("Începe")}</span></button><button class="btn ghost press" data-later>${tr("Mai târziu")}</button>`,
          ),
        calm.matches ? 0 : 700,
      );
    });
  },
};
