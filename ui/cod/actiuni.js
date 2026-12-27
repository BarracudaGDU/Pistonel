// Everything on the settings page and on the first page under it is written again; the old words fade into the new ones.
function otherLang(v) {
  if (v === lang) return;
  buzz(8);
  const change = () => {
    pickLang(v);
    const y = $(".page").scrollTop;
    $(".setup").outerHTML = setupHtml();
    $(".page").scrollTop = y;
    $(".lane").innerHTML = laneHtml();
    $("[data-setup]").setAttribute("aria-label", tr("Setări"));
    $(".home > .give")?.setAttribute("aria-label", tr("Susține Pistonel"));
    showNews();
    persist(); // the notifications carry the names of the documents
    $("[name=limba]:checked").focus({ preventScroll: true });
  };
  if (!document.startViewTransition || calm.matches) return change();
  document.startViewTransition(change);
}
// The new theme spreads in a circle from the finger.
function pickTheme(v, from) {
  const on = v === "tel" ? !!window.Telefon.night() : v === "noapte",
    root = document.documentElement,
    r = from.getBoundingClientRect(),
    x = r.x + r.width / 2,
    y = r.y + r.height / 2;
  buzz(8);
  try {
    if (v === "tel") localStorage.removeItem("tema");
    else localStorage.setItem("tema", v);
  } catch {
    /* kept for this visit only */
  }
  if (on === night()) return;
  if (!document.startViewTransition || calm.matches) return skinTo(on);
  root.classList.add("skinning");
  const t = document.startViewTransition(() => skinTo(on)),
    far = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
  t.ready
    .then(() =>
      root.animate(
        { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${far}px at ${x}px ${y}px)`] },
        { duration: 620, easing: "cubic-bezier(.4, 0, .2, 1)", pseudoElement: "::view-transition-new(root)" },
      ),
    )
    .catch(() => {});
  t.finished.finally(() => root.classList.remove("skinning"));
}
const acts = {
  start() {
    me = { last: null };
    buzz(8);
    comeIn();
  },
  // Limba, tema and the copy, each in its card.
  setup(_, b) {
    buzz(8);
    morph(
      () => {
        setup = true;
        $("#app").insertAdjacentHTML("beforeend", setupHtml());
        $(".home").inert = true;
        $(".lane").classList.add("laid"); // the cards are in: under the settings and after them they do not come in again
      },
      () => b,
      () => $(".setup"),
      "panel",
    );
  },
  give() {
    buzz(8);
    sheet(
      tr("Susține Pistonel"),
      `<p class="hint">${tr("Pistonel e gratuit și fără reclame. Dacă ți-e de folos, poți dona cât vrei. Nu e obligatoriu și toate funcțiile rămân la fel.")}</p><a class="btn press" href="${KOFI}" target="_blank" rel="noopener">${ic("give")}${tr("Donează pe Ko-fi")}</a><p class="note">${tr("Se deschide ko-fi.com în browser. Plata se face acolo, nu în aplicație.")}</p>`,
    );
  },
  update() {
    buzz(8);
    freshSheet();
  },
  fetch() {
    if (!fresh.ready) freshStep("load");
    tel.fetch();
  },
  hush(_, b) {
    hushed = true;
    const e = b.parentNode;
    if (calm.matches) return e.remove();
    e.inert = true;
    e.animate([{}, { opacity: 0, transform: "translateY(24px)" }], { duration: 240, easing: "ease-in", fill: "forwards" }).onfinish = () => e.remove();
  },
  look() {
    asked9 = "busy";
    showVersion();
    tel.search();
  },
  guide() {
    setup = false;
    guide.open();
  },
  export() {
    persist();
    tel.exportCopy(`Pistonel ${isoOf(new Date())}.zip`);
  },
  import() {
    sheet(
      tr("Adu o copie"),
      `<p class="hint">${tr("Alegi fișierul făcut cu „Salvează o copie”. {0}", tr(FINDDRIVE))}${cars.length ? tr(" Datele de acum de pe telefon se înlocuiesc cu cele din copie.") : ""}</p><button class="btn press" data-pickcopy>${tr("Alege fișierul")}</button>`,
    );
  },
  pickcopy() {
    tel.importCopy();
  },
  // the page shown in the notebook is the car's page itself, so nothing changes when the view arrives
  async car(v, b) {
    if (b.classList.contains("on")) return;
    b.classList.add("on");
    buzz(10);
    const face = sheetOf(cars[+v]);
    poise(face);
    await film.dive(face);
    k = +v;
    view = "";
    if (calm.matches) return draw();
    $("#app").replaceChildren(face);
    roll(face);
    shineNew();
  },
  go(v, b) {
    an = 0;
    door = b.matches(".panel") ? ".panel" : "";
    leaveCar();
    morph(
      () => {
        view = v;
        draw();
      },
      () => b,
      () => $(".sub"),
      "panel",
    );
  },
  whatfor() {
    sheet(tr("Pe ce s-au dus"), `<div class="wherelist">${spendRows(byWhat(cars[k]))}</div>`);
  },
  an(v, b) {
    buzz(8);
    morph(
      () => {
        an = +v;
        draw();
      },
      () => b,
      () => $(".sub"),
      "panel",
    );
  },
  hop(v) {
    an += +v;
    buzz(6);
    draw();
    const p = $(".page");
    if (!calm.matches)
      p.animate([{ transform: `translateX(${v * 46}px)`, opacity: 0 }, {}], { duration: 420, easing: "cubic-bezier(.2,.8,.2,1)" });
    $$(".page > *").forEach((x) => (x.style.animation = "none"));
  },
  back() {
    if (site.c) return siteEnd();
    if (setup)
      return morph(
        () => {
          setup = false;
          $(".setup").remove();
          $(".home").inert = false;
        },
        () => $(".setup"),
        () => $("[data-setup]"),
        "panel",
        true,
      );
    if (an) {
      const y = an;
      morph(
        () => {
          an = 0;
          draw(true);
          $(".sub").classList.add("laid");
        },
        () => $(".sub"),
        () => $(`[data-an="${y}"]`),
        "panel",
        true,
      );
      return;
    }
    if (view) {
      const v = view;
      morph(
        () => {
          view = "";
          draw(true);
        },
        () => $(".sub"),
        () => $(`${door}[data-go="${v}"]`),
        "panel",
        true,
      );
      return;
    }
    const i = k,
      face = sheetOf(cars[k]);
    k = -1;
    draw(true, face);
    $(`[data-car="${i}"]`).scrollIntoView({ block: "nearest" });
  },
  open(_, b) {
    const w = b.parentNode,
      on = !w.classList.contains("open");
    $$(".work.open").forEach((x) => {
      x.classList.remove("open");
      $(".row", x).setAttribute("aria-expanded", false);
    });
    w.classList.toggle("open", on);
    b.setAttribute("aria-expanded", on);
  },
  log() {
    openLog("rev");
  },
  actlog() {
    openLog("acte");
  },
  sel(v) {
    pickPaper(+v);
  },
  fixlog() {
    openLog("fix");
  },
  yopen(_, b) {
    const log = b.closest(".log");
    openYears(log);
  },
  ypick(v) {
    shutYears(+v);
  },
  drop9(v) {
    bag.splice(+v, 1);
    buzz(6);
    showBag();
  },
  relog(v) {
    const [kind, y] = v.split(" ");
    openLog(kind, +y);
  },
  del(v, b) {
    const w = b.closest(".work"),
      log = b.closest(".log"),
      end = () => {
        const gone = cars[k].work.splice(+v, 1)[0];
        cars[k].photos.forEach((p) => {
          if (p.w === gone) delete p.w;
        });
        plan(cars[k]);
        /* its invoices stay in Date */ refresh();
        if (log) drawLog(log, +log.dataset.y, true);
      };
    if (calm.matches) return end();
    w.style.height = w.offsetHeight + "px";
    w.animate([{}, { height: 0, marginBottom: 0, opacity: 0, transform: "scale(.9)" }], {
      duration: 320,
      easing: "cubic-bezier(.4,0,.2,1)",
      fill: "forwards",
    }).onfinish = end;
  },
  add(v) {
    const c = cars[k],
      now = isoOf(today),
      last = c.work.find(isRev);
    if (v === "rev") return ask3(c, now, last);
    repairForm(c, now);
  },
  bell(v) {
    bellSheet(v);
  },
  ring,
  allow() {
    tel.allowNotify();
  },
  mend(v, b) {
    mendForm(+v, +b.closest(".log").dataset.y);
  },
  check() {
    siteStart(cars[k], ROUND);
  },
  checkone(v) {
    siteStart(cars[k], [+v]);
  },
  sites() {
    const c = cars.at(-1);
    shut();
    siteStart(c, ROUND);
  },
  prev() {
    turn(+$("form", sh).dataset.at - 1);
  },
  later() {
    shut();
  },
  siteok: siteOk,
  siteout() {
    siteTab();
  },
  sitefill(v) {
    siteFill(v);
  },
  sitego(v) {
    siteGo(v);
  },
  doc(v) {
    acts.renew(v);
  },
  renew(v) {
    docForm(+v, false);
  },
  amend(v) {
    docForm(+v, true);
  },
  undoc(v) {
    const d = cars[k].docs[v],
      h = d.hist.shift();
    d.from = bellFrom();
    Object.assign(
      d,
      h ? { left: -h[0], len: h[3], cost: h[1], firm: h[2] || "", seen: "" } : { left: null, len: 365, cost: 0, firm: "", seen: "" },
    );
    shut();
    front = -1;
    refresh();
  },
  shoot() {
    sheet(
      tr("Ce document fotografiezi?"),
      `<div class="cats">${CATS.map((t) => `<label class="press"><input ${PICK} data-cat="${t}" aria-label="${tr(t)}"><img class="paper" src="${PIC[PAPER[t]]}" alt=""><span>${tr(t)}</span>${pic("cam")}</label>`).join("")}</div>`,
    );
  },
  cats(i) {
    const t = CATS[i],
      l = papersOf(cars[k]).map((p, q) => ({ ...p, q })).filter((p) => p.cat === t);
    if (l.length === 1) return acts.photo(l[0].q);
    // invoices are told apart by the service they belong to
    if (t === INVOICES)
      return sheet(
        tr(t),
        `<div class="got">${l
          .sort((a, b) => (a.w?.ago ?? 1e6) - (b.w?.ago ?? 1e6))
          .map(
            (p) =>
              `<button class="item9 press" data-photo="${p.q}">${thumb(p)}<span><b>${p.w ? esc(tr(p.w.kind)) : tr("Factură")}</b><small>${p.w ? full(at(-p.w.ago)) : esc(p.name || tr("fără lucrare"))}${p.pdf ? ", PDF" : ""}</small></span>${ic("next")}</button>`,
          )
          .join("")}</div>${again(t)}`,
      );
    sheet(
      tr(t),
      `<div class="rack${OWN.includes(t) ? " own" : ""}">${l.map((p) => `<button class="shot press" data-photo="${p.q}" aria-label="${tr(t)}">${thumb(p)}</button>`).join("")}</div>${again(t)}`,
    );
  },
  photo(v, b) {
    const p = papersOf(cars[k])[v],
      log = b?.closest(".log"),
      from = log ? `${log.dataset.kind} ${log.dataset.y}` : "";
    sheet(
      p.w ? tr("Factură") : tr(p.cat),
      `${p.w ? `<p class="for9">${esc(when9(p.w))}</p>` : ""}<div class="big">${thumb(p)}</div>${p.pdf ? `<p class="note"><b>${esc(p.name || "PDF")}</b>${p.size ? `<br>${kb(p.size)}` : ""}</p>` : ""}${p.src ? `<button class="btn press" data-show="${v}">${tr("Deschide")}</button>` : ""}${from ? `<button class="btn ghost press" data-relog="${from}">${tr("Înapoi la istoric")}</button>` : again(p.cat)}<button class="btn ghost bad press" data-sure="${tr("Apasă încă o dată ca să ștergi")}" data-unphoto="${v}" data-from="${from}">${tr("Șterge")}</button>`,
    );
  },
  unphoto(v, b) {
    const from = b.dataset.from;
    const p = papersOf(cars[k])[v],
      l = driver.includes(p) ? driver : cars[k].photos;
    l.splice(l.indexOf(p), 1);
    refresh();
    if (from) return acts.relog(from);
    shut();
  },
  show(v) {
    const p = papersOf(cars[k])[v];
    tel.openFile(nameOf(p.src), p.name || tr(p.cat));
  },
  editcar() {
    const c = cars[k];
    sheet(
      tr("Datele mașinii"),
      `<form data-form="edit">${field("name", tr("Nume"), `required maxlength="40" value="${esc(c.name)}"`)}${field("plate", tr("Număr"), `maxlength="12" autocapitalize="characters" value="${esc(c.plate)}"`)}${FACTS.map((n, i) => field("x" + i, tr(n), `maxlength="40" value="${esc(factOf(c, n))}"`)).join("")}${save(tr("Salvează"))}</form><button class="btn ghost bad press" data-wipe>${tr("Șterge mașina")}</button>`,
    );
  },
  // what goes away is named before anything is deleted
  wipe() {
    const c = cars[k],
      last = cars.length === 1, // without a car there is no page left for the driver's papers
      docs = DOCS.filter((_, i) => c.docs[i].left != null || c.docs[i].hist.length),
      rows = [
        docs.length && [tr("Acte"), docs.map((n) => tr(n)).join(", ")],
        c.work.length && [tr("Service"), count2(c.work.length, "lucrare", "lucrări")],
        c.photos.length && [tr("Poze și PDF-uri"), count2(c.photos.length, "document", "documente")],
        last && driver.length && [tr("Permis și buletin"), count2(driver.length, "document", "documente")],
        c.facts.length && [tr("Date din talon"), tr("toate")],
        docs.length || c.work.length ? [tr("Notificări"), tr("toate")] : 0,
      ].filter(Boolean);
    sheet(
      tr("Ștergi {0}?", esc(c.name)),
      `<p class="hint">${rows.length ? tr("Odată cu mașina se șterg de pe telefon:") : tr("Mașina nu are încă nimic scris.")}</p>${rows.length ? `<div class="box">${rows.map(([n, v]) => `<div class="fact"><span>${n}</span><b>${v}</b></div>`).join("")}</div><p class="hint">${tr("Nu le mai poți aduce înapoi decât dintr-o copie salvată înainte.")}</p>` : ""}
      <div class="wipe9"><button class="btn ghost press" data-later>${tr("Renunță")}</button><button class="btn red9 press" data-uncar>${tr("Șterge")}</button></div>${rows.length ? `<button class="btn ghost press" data-export>${tr("Salvează întâi o copie")}</button>` : ""}`,
    );
  },
  uncar() {
    const i = k,
      c = cars[i],
      face = sheetOf(c),
      own = driver;
    cars.splice(i, 1);
    if (!cars.length) driver = [];
    // nothing was written, so nothing is deleted
    if (!persist()) {
      driver = own;
      return cars.splice(i, 0, c);
    }
    sweep();
    tel.forget?.();
    buzz(14);
    shut();
    k = -1;
    view = "";
    an = 0;
    draw(true, face);
    if (!calm.matches) cardLeaves(c, i);
  },
  newcar: scanStart,
  manual() {
    talonForm(null, undefined);
  },
};
document.addEventListener("click", (e) => {
  if (e.target === shade) return shut();
  if (e.target.classList.contains("dim4")) return shutYears();
  const b = e.target.closest("button");
  if (!b) return;
  if (b.dataset.sure && !b.dataset.asked) {
    b.dataset.asked = 1;
    const old = b.textContent;
    b.textContent = b.dataset.sure;
    buzz(12);
    setTimeout(() => {
      if (b.isConnected) {
        b.textContent = old;
        delete b.dataset.asked;
      }
    }, 3500);
    return;
  }
  for (const n in acts) if (n in b.dataset) return acts[n](b.dataset[n], b);
});
document.addEventListener("change", async (e) => {
  const t = e.target;
  if (t.name === "limba") return otherLang(t.value);
  if (t.name === "tema") return pickTheme(t.value, t.parentNode);
  if (t.name === "len") {
    const e = $("[name=end]", sh);
    if (e) e.value = isoOf(at(+t.form.dataset.from + +t.value));
  }
  if (t.dataset.cat) return addPhoto(t);
  if ("bag" in t.dataset) return toBag(t);
  if (t.dataset.addto) {
    const c = cars[k],
      w = c.work[+t.dataset.addto],
      log = t.closest(".log"),
      { ok, bad } = await readFiles([...t.files]);
    ok.forEach((x) => c.photos.push({ ...x, cat: INVOICES, w }));
    if (ok.length) refresh();
    if (log.isConnected) {
      drawLog(log, +log.dataset.y, true);
      const row = $(`[data-addto="${c.work.indexOf(w)}"]`, log).closest(".work");
      acts.open(0, $(".row", row));
      if (bad.length)
        $(".clips", row).insertAdjacentHTML(
          "afterend",
          `<p class="wrong9">${tr("Nu am putut deschide {0}. Merg poze și PDF-uri.", esc(bad.join(", ")))}</p>`,
        );
    }
    buzz(10);
    return;
  }
  if ("talon" in t.dataset && t.files[0]) {
    let src = "";
    try {
      src = await shrink(t.files[0]);
    } catch {
      /* shown as an example instead */
    }
    return readTalon(src);
  }
  if (t.name === "when") {
    glide(() => ($(".past", sh).hidden = t.value === "now"));
    const q = $("[name=km]", sh),
      now = String(cars[k].km || "");
    if (t.value === "past" && q.value === now) q.value = "";
    else if (t.value === "now" && !q.value) q.value = now;
  }
  if (t.name === "day") {
    glide(() => ($(".past", sh).hidden = t.value !== "x"));
    if (t.value !== "x") $("[name=date]", sh).value = isoOf(at(-t.value));
  }
  if (t.name === "step") promise();
});
document.addEventListener("submit", (e) => {
  e.preventDefault();
  FORMS[e.target.dataset.form](Object.fromEntries(new FormData(e.target)));
});
document.addEventListener("keydown", (e) => {
  if (pool && e.key === "Tab") {
    const l = $$("button", pool.el),
      i = l.indexOf(document.activeElement);
    e.preventDefault();
    l[(i + (e.shiftKey ? -1 : 1) + l.length) % l.length].focus();
  }
  if (e.key === "Escape") pool ? shutYears() : sh.inert ? (k >= 0 || setup) && acts.back() : shut();
});
