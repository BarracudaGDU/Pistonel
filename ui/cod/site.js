/* ---------- the official sites, in a panel over the page ---------- */
// They ask for a code against robots, which only the person can read. The app fills in the rest, then proposes the date it sees.
const VIN = "Serie șasiu",
  CIV = "Serie CIV",
  CERT = "Nr. certificat";
const factOf = (c, n) => c.facts.find((f) => f[0] === n)?.[1] || "";
const setFact = (c, n, v) => (c.facts = FACTS.map((x) => [x, x === n ? v : factOf(c, x)]).filter((x) => x[1]));
const LINK = {
  0: "https://prog.rarom.ro/rarpol/rarpol.asp",
  1: "https://www.aida.info.ro/", // its form refuses to be opened directly and sends here
  2: "https://portal.etoll.ro/web/guest/verificare-rovinieta",
};
const RCA = "https://www.aida.info.ro/polite-rca";
const ROUND = [1, 0, 2];
const site = { c: null, list: ROUND, i: 0, first: null, found: "", cert: "", went: false, asks: 0, tick: 0, slow: 0 };
const bare = (s) => s.replace(/[^A-Z0-9]/gi, "").toUpperCase();
// What each form may ask for, the likeliest first.
const siteData = (c, i) => {
  const plate = ["plate", bare(c.plate)],
    vin = ["vin", bare(factOf(c, VIN))],
    civ = ["civ", bare(factOf(c, CIV)).replace(/^([A-Z]+)(\d+)$/, "$1-$2")],
    cert = ["cert", bare(factOf(c, CERT))];
  return [vin[1].length > 16 ? [vin, civ] : [civ, vin], [plate, vin], [plate, vin, cert]][i].filter((x) => x[1]);
};
const NAMED = { plate: "Număr", vin: "Șasiu", civ: "CIV", cert: "Certificat" };

// Runs in the site, so it stands alone: fills in what it recognises and answers with the text on the screen.
// `one`: a single one of the data is enough. `go`: the address of the form, when the site opens on another page.
// `put`: writes this in the field the person touched, or in the first empty one.
function probe({ data, one, go, put }) {
  const plain = (s) =>
      (s || "")
        .normalize("NFD")
        .replace(/[\u0300-\u036f]/g, "")
        .replace(/\s+/g, " ")
        .toLowerCase(),
    KIND = [
      ["code", /captcha|securit|robot|imagin|\bcod(ul)?\b(?!.*(inmatric|\bciv))/],
      ["cert", /certificat|talon/],
      ["civ", /\bciv\b|c\.\s?i\.\s?v|nrciv|serieciv|carte.{0,15}identitate/],
      ["vin", /(^|[^a-z])vin|vin([^a-z]|$)|sasiu|caroserie|chassis|identificare/],
      ["plate", /inmatric|plate|licen|serienumar/],
      ["none", /\bdata\b|\bdate\b|zi ?\/ ?luna|e-?mail|parola|utilizator|telefon|search|cuvant/],
    ],
    docs = [];
  (function open(d) {
    if (!d || docs.includes(d)) return;
    docs.push(d);
    for (const f of d.querySelectorAll("iframe, frame")) {
      try {
        open(f.contentDocument);
      } catch {
        /* another site's frame, such as the one with the code */
      }
    }
  })(document);
  const all = (q) => docs.flatMap((d) => [...d.querySelectorAll(q)]),
    seen = (e) => e.getClientRects().length > 0,
    text = docs.map((d) => d.body?.innerText || "").join("\n"),
    keep = (window.pistonel ||= { tries: new Map(), docs: [], last: null, shown: false }),
    write = (e, v) => {
      const win = e.ownerDocument.defaultView;
      Object.getOwnPropertyDescriptor(win.HTMLInputElement.prototype, "value").set.call(e, v);
      for (const n of ["input", "change", "keyup"]) e.dispatchEvent(new win.Event(n, { bubbles: true }));
    },
    fields = all("input").filter((e) => /^(text|search|tel|)$/.test(e.type) && seen(e) && !e.readOnly && !e.disabled);
  for (const d of docs) {
    if (keep.docs.includes(d)) continue;
    keep.docs.push(d);
    d.addEventListener("focusin", (e) => (keep.last = e.target));
    keep.last ||= d.activeElement;
  }
  if (put) {
    const e = fields.includes(keep.last) ? keep.last : fields.find((x) => !x.value);
    if (e) {
      keep.tries.set(e, 9);
      write(e, put);
    }
    return JSON.stringify({ put: !!e });
  }
  const link = go && all("a[href]").find((a) => a.href.includes(go));
  if (link && !location.href.includes(go)) {
    link.target = "_self";
    link.click();
    return JSON.stringify({ went: true });
  }
  const about = (e) =>
      [
        e.id,
        e.name,
        e.placeholder,
        e.title,
        e.getAttribute("aria-label"),
        e.getAttribute("formcontrolname"),
        ...(e.getAttribute("aria-labelledby") || "").split(" ").map((i) => i && e.ownerDocument.getElementById(i)?.textContent),
        ...[...(e.labels || [])].map((l) => l.textContent),
      ]
        .map(plain)
        .join(" | "),
    // The words written just before a field that has no name of its own.
    before = (e) => {
      const d = e.ownerDocument,
        w = d.createTreeWalker(d.body, 5, (n) =>
          n.nodeType === 3 ? (n.data.trim() ? 1 : 3) : /^(SCRIPT|STYLE|OPTION)$/.test(n.nodeName) ? 2 : 1,
        );
      w.currentNode = e;
      for (let n = w.previousNode(); n; n = w.previousNode()) {
        if (n.nodeName === "INPUT" && /^(text|tel|search|)$/.test(n.type)) return "";
        if (n.nodeType === 3) return plain(n.data).slice(-80);
      }
      return "";
    },
    named = (s) => {
      const k = KIND.filter((x) => x[1].test(s)).map((x) => x[0]);
      return k.length || !/(^|[^a-z])(nr|numar)/.test(s) ? k : ["plate"];
    },
    kinds = fields.map((e) => {
      const k = named(about(e));
      return k.length ? k : named(before(e));
    }),
    free = fields.filter((e, n) => !kinds[n].includes("code") && !kinds[n].includes("none") && !(e.value && !keep.tries.has(e)));
  // The choice between plate and chassis comes before the field.
  for (const r of all("input[type=radio]")) {
    const k = named(about(r) + " | " + plain(r.nextSibling?.textContent));
    if (data[0] && k[0] === data[0][0] && !keep.tries.has(r)) {
      keep.tries.set(r, 1);
      if (!r.checked) r.click();
    }
  }
  if (one) data = [data.find((d) => kinds.some((k) => k.includes(d[0]))) || data[0]].filter(Boolean);
  let form = false,
    cert = "",
    filled = 0;
  fields.forEach((e, n) => {
    if (kinds[n].includes("none")) return;
    if (kinds[n][0] === "code") return void (form = true);
    let fit = data.find((d) => kinds[n].includes(d[0]) && !(kinds[n][0] === "cert" && d[0] !== "cert"));
    if (
      !kinds[n].length &&
      free.length === 1 &&
      free[0] === e &&
      all("button, input[type=submit], input[type=button], input[type=image]").length
    )
      fit = data[0];
    form ||= !!fit || kinds[n].length > 0;
    if (kinds[n][0] === "cert") cert = e.value;
    if (!fit) return;
    const tries = keep.tries.get(e) || 0;
    if (!e.value && tries < 3 && !(tries && e.ownerDocument.activeElement === e)) {
      keep.tries.set(e, tries + 1);
      write(e, fit[1]);
    }
    if (e.value) filled++;
  });
  if (form && !keep.shown) {
    keep.shown = true;
    (fields[kinds.findIndex((k) => k[0] === "code")] || free[0] || fields[0])?.scrollIntoView({ block: "center" });
  }
  return JSON.stringify({ form, filled, fields: fields.length, cert, text: text.slice(0, 30000) });
}

const MONTHS = ["ian", "feb", "mar", "apr", "mai", "iun", "iul", "aug", "sep", "oct", "noi", "dec"];
// Every date in the text, with the words before it.
function datesIn(text) {
  const t = text
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLowerCase(),
    re =
      /\b(?:(\d{1,2})[./-](\d{1,2})[./-](20\d\d)|(20\d\d)-(\d\d)-(\d\d)|(\d{1,2})\s+(ian|feb|mar|apr|mai|iun|iul|aug|sep|oct|noi|dec)[a-z]*\.?\s+(20\d\d))\b/g,
    out = [];
  let end = 0;
  for (const m of t.matchAll(re)) {
    const [y, mo, d] = m[1] ? [m[3], m[2], m[1]] : m[4] ? [m[4], m[5], m[6]] : [m[9], MONTHS.indexOf(m[8]) + 1, m[7]],
      iso = `${y}-${String(mo).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
    if (isoOf(dayOf(iso)) === iso) out.push({ iso, before: t.slice(Math.max(end, m.index - 110), m.index) });
    end = m.index + m[0].length;
  }
  return out;
}
// The end of validity: what the words name so, otherwise the last day to come. Dates that were there before the search do not count.
// In a table the heading stands before the first day only, so the days that follow it with no words between belong to it too.
function endIn(text, old) {
  let named = false;
  const l = datesIn(text)
      .map((d) => {
        named = /pana (la|pe|in)|expir|sfarsit|scaden|urmatoar|valabil/.test(d.before) || (named && !/[a-z]/.test(d.before));
        return { ...d, named };
      })
      .filter((d) => !old.has(d.iso) && !/(ultim|efectuat|emis|nastere|azi|curent|interogar)[^.]{0,40}$/.test(d.before)),
    ahead = l.filter((d) => daysTo(d.iso) > 0),
    pick = [ahead.filter((d) => d.named), ahead, l.filter((d) => d.named)].find((x) => x.length) || [];
  const iso =
    pick
      .map((d) => d.iso)
      .sort()
      .at(-1) || "";
  return iso && Math.abs(daysTo(iso)) < 1200 ? iso : "";
}

const siteBox = $("#site"),
  pop9 = $(".pop9", siteBox);
// One document, or all of them in turn.
function siteStart(c, list) {
  site.c = c;
  site.list = list;
  $("#app").inert = true;
  if (list.includes(2)) siteCert(c);
  siteGo(list[0]);
}
function siteGo(i) {
  const c = site.c,
    d = c.docs[+i],
    { list } = site,
    n = list.indexOf(+i);
  if (n < 0) return siteEnd();
  tel.siteClose();
  clearTimeout(site.tick);
  clearTimeout(site.slow);
  Object.assign(site, { i: +i, first: null, found: "", cert: "", went: false, asks: 0 });
  const next =
      list.length > 1
        ? `<button class="jump9 press" data-sitego="${list[n + 1] ?? -1}">${n + 1 < list.length ? tr("Sari") : tr("Gata")}</button>`
        : "",
    data = siteKeys(c, +i);
  pop9.innerHTML = `<header><div><strong>${tr("{0} la {1}", tr(DOCS[i]), SITE[i])}</strong><span>${list.length > 1 ? tr("{0} din {1}", n + 1, list.length) : esc(c.name)}</span></div>${next}<button class="shut9 press" data-back aria-label="${tr("Închide site-ul")}">${ic("close")}</button></header><div id="hole9"><p>${tr("Deschid site-ul {0}…", SITE[i])}</p></div>${data ? `<div class="keys9">${data}</div>` : ""}<footer><p aria-live="polite">${tr("Completez eu datele mașinii.")}</p><div><input type="date" aria-label="${tr("Valabil până pe")}" value="${d.left == null ? "" : isoOf(at(d.left))}"><button class="btn press" data-siteok><span>${tr("Confirmă")}</span></button></div></footer>`;
  const fresh = siteBox.hidden;
  siteBox.hidden = false;
  siteReady();
  setTimeout(
    () => {
      if (site.c !== c || site.i !== +i) return;
      if (+i === 1 && localStorage.aida) return siteRefused();
      tel.siteOpen(LINK[i], ...hole());
      site.slow = setTimeout(() => siteEvent("failed"), 25000);
    },
    calm.matches || !fresh ? 60 : 520,
  );
}
const siteKeys = (c, i) =>
  siteData(c, i)
    .map(([k, v]) => `<button class="press" data-sitefill="${esc(v)}"><small>${tr(NAMED[k])}</small>${esc(v)}</button>`)
    .join("");
// The certificate's number, read meanwhile from the saved photo; the form takes it at the next look.
async function siteCert(c) {
  if (factOf(c, CERT)) return;
  site.reading = c;
  await certOfPhoto(c);
  if (site.reading === c) site.reading = null;
  if (site.c === c && site.i === 2 && $(".keys9", siteBox)) $(".keys9", siteBox).innerHTML = siteKeys(c, 2);
}
const hole = () => {
  const r = $("#hole9").getBoundingClientRect();
  return [r.left, r.top, r.width, r.height].map(Math.round);
};
const siteReady = () => ($("[data-siteok]", siteBox).disabled = !$("input", siteBox).value);
const siteRun = (o) => tel.siteRun(`(${probe})(${JSON.stringify(o)})`);
function siteSay(text, found) {
  const p = $("footer p", siteBox);
  if (p.textContent === text) return;
  p.textContent = text;
  p.className = found ? "found9" : "";
}
function siteAsk() {
  clearTimeout(site.tick);
  if (!site.c) return;
  siteRun({ data: siteData(site.c, site.i), one: site.i === 0, go: site.i === 1 && !site.went ? "polite-rca" : "" });
  site.tick = setTimeout(siteAsk, 1200);
}
// The person touches a field the app did not recognise, then one of the data under the site.
function siteFill(v) {
  siteRun({ put: v });
  buzz(8);
}
// A site that did not open, or does not want to be shown inside an app, is read in the browser.
function siteStop(text, again) {
  clearTimeout(site.tick);
  clearTimeout(site.slow);
  tel.siteClose();
  $(".keys9", siteBox)?.remove();
  $("#hole9").innerHTML =
    `<p>${text}</p>${again ? `<button class="press" data-sitego="${site.i}">${tr("Încearcă din nou")}</button>` : ""}<button class="press go9" data-siteout>${tr("Deschide în browser")}</button>`;
  siteSay(tr("După ce vezi data pe site, întoarce-te și alege-o aici."));
}
// In a tab of the browser over the app, where the app cannot write: the first of the data is copied, ready to paste.
const siteTab = () => tel.openSite(site.i === 1 ? RCA : LINK[site.i], siteData(site.c, site.i)[0]?.[1] || "");
// AIDA may refuse to be shown and filled in by an app. Its form opens then in a tab, and from the next time straight there.
function siteRefused() {
  const [what, v] = siteData(site.c, site.i)[0] || [];
  siteStop(
    tr(
      "{0} nu acceptă completarea din aplicații, așa că pagina se deschide peste Pistonel. {1}",
      SITE[site.i],
      v
        ? tr(
            what === "plate"
              ? "Am copiat numărul {0}: ține apăsat pe câmp și alege „Lipește”."
              : "Am copiat seria {0}: ține apăsat pe câmp și alege „Lipește”.",
            esc(v),
          )
        : "",
    ),
  );
  $("#hole9 .go9").textContent = tr("Deschide pagina din nou");
  if (site.i === 1) localStorage.aida = "tab";
  siteTab();
}
// What the phone says about the site: it is on the screen, it did not open, or the answer of probe().
function siteEvent(what, answer) {
  if (!site.c) return;
  if (what === "loaded") {
    clearTimeout(site.slow);
    siteAsk();
  }
  if (what === "failed") siteStop(tr("Site-ul {0} nu s-a deschis. Verifică internetul sau încearcă mai târziu.", SITE[site.i]), true);
  if (what !== "said") return;
  let q;
  try {
    q = JSON.parse(JSON.parse(answer));
  } catch {
    return; // the site was changing its page
  }
  if (q?.went) site.went = true;
  if (typeof q?.text !== "string") return;
  if (!q.form && /acces (nepermis|interzis|respins)|access denied|forbidden/i.test(q.text)) return siteRefused();
  if (q.form && !site.first) site.first = new Set(datesIn(q.text).map((d) => d.iso));
  if (/^[A-Z0-9]{5,14}$/.test(bare(String(q.cert || "")))) site.cert = bare(q.cert);
  if (!site.found && (q.filled || (q.fields && ++site.asks > 2)))
    siteSay(
      !q.filled
        ? tr("Atinge câmpul gol de pe site, apoi una dintre datele de mai sus.")
        : site.i === 2 && !site.cert
          ? site.reading === site.c
            ? tr("Citesc numărul certificatului din poza talonului…")
            : tr("Scrie numărul certificatului, de jos de pe talon, și codul. Numărul îl țin minte.")
          : site.i === 1
            ? tr("Am completat numărul mașinii. Bifează acordul și codul, apoi caută. Data apare ca imagine, deci o alegi tu aici.")
            : site.i === 2
              ? tr("Compară numărul certificatului cu talonul, apoi scrie codul și apasă „Verifică”.")
              : tr("Am completat datele. Rămâne codul, apoi apeși pe căutare."),
    );
  const iso = site.first ? endIn(q.text, site.first) : "";
  if (!iso || iso === site.found) return;
  site.found = iso;
  $("input", siteBox).value = iso;
  siteSay(tr("Pe site scrie {0}. Compară și confirmă.", full(dayOf(iso))), true);
  siteReady();
  buzz(10);
}
function siteOk() {
  const { c, i, cert } = site,
    d = c.docs[i],
    left = daysTo($("input", siteBox).value);
  if (d.left !== left) {
    // Bought anew near its end; anything else is a date that had been written wrong.
    const renewed = d.left != null && d.left <= 30 && left > d.left + (i === 0 ? 150 : 20);
    if (renewed) {
      d.hist.unshift([-d.left, d.cost, d.firm, d.len]);
      Object.assign(d, { cost: 0, firm: "" });
    }
    if (renewed || d.left == null) d.len = [30, 180, 365, 730].find((n) => n >= left - 1) || Math.max(1, left);
    Object.assign(d, { left, len: Math.max(d.len, left), from: bellFrom() });
  }
  d.seen = isoOf(today);
  if (i === 2 && cert && cert !== factOf(c, CERT)) setFact(c, CERT, cert);
  buzz(14);
  persist();
  siteGo(site.list[site.list.indexOf(i) + 1] ?? -1);
}
function siteEnd() {
  const c = site.c;
  clearTimeout(site.tick);
  clearTimeout(site.slow);
  site.c = null;
  tel.siteClose();
  siteBox.hidden = true;
  $("#app").inert = false;
  if (site.list.length > 1) front = -1; // after a single check its row stays open
  refresh();
  if (c.docs.some((d) => d.left != null)) tel.askNotify();
}
addEventListener("resize", () => site.c && tel.sitePlace(...hole()));
siteBox.addEventListener("input", siteReady);
