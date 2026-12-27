// Runs in the site, so it stands alone: fills in what it recognises and answers with the text on the screen.
// `one`: a single one of the data is enough. `go`: the address of the form, when the site opens on another page.
// `put`: writes this in the field the person touched, or in the first empty one.
// Written for the browser engine an Android 8 phone may have been left with (Chrome 58): no ?., ||=, flatMap or catch without a name.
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
      } catch (e) {
        /* another site's frame, such as the one with the code */
      }
    }
  })(document);
  const all = (q) => docs.reduce((a, d) => a.concat([...d.querySelectorAll(q)]), []),
    said = (n) => (n && n.textContent) || "",
    seen = (e) => e.getClientRects().length > 0,
    text = docs.map((d) => (d.body && d.body.innerText) || "").join("\n"),
    keep = (window.pistonel = window.pistonel || { tries: new Map(), docs: [], last: null, shown: false }),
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
    keep.last = keep.last || d.activeElement;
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
        ...(e.getAttribute("aria-labelledby") || "").split(" ").map((i) => i && said(e.ownerDocument.getElementById(i))),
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
    const k = named(about(r) + " | " + plain(said(r.nextSibling)));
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
    form = form || !!fit || kinds[n].length > 0;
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
    const first = fields[kinds.findIndex((k) => k[0] === "code")] || free[0] || fields[0];
    if (first) first.scrollIntoView({ block: "center" });
  }
  return JSON.stringify({ form, filled, fields: fields.length, cert, text: text.slice(0, 30000) });
}
