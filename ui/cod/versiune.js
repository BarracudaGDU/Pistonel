/* ---------- a newer version of the app ---------- */
// The phone asks GitHub at every opening and keeps the answer, so a version found the last time is on the page from its first moment.
const askFresh = () => {
  try {
    const q = JSON.parse(tel.newer?.() || "null");
    return q?.version ? q : null;
  } catch {
    return null;
  }
};
let fresh = askFresh(), // { version, size, notes, ready }
  asked9 = "", // what the settings say after a search: "busy", "same", "bad"
  hushed = false, // put aside with x, until the next opening
  openAt = 0;
const mine = () => tel.version?.() || "";
// The news at the bottom of the first page. Put aside with x it comes back at the next opening; the gear keeps its point.
const news = () =>
  fresh && !example && !guide.on && !hushed
    ? `<aside class="new9"><button class="press" data-update><b>${tr("Pistonel {0} e gata", fresh.version)}</b><span>${tr("Actualizează")}</span></button><button class="x9" data-hush aria-label="${tr("Nu acum")}">${ic("close")}</button></aside>`
    : "";
function showNews() {
  const home = $(".home");
  if (!home || !me) return;
  $(".new9")?.remove();
  $("[data-setup]", home)?.classList.toggle("has9", !!fresh);
  home.insertAdjacentHTML("beforeend", news());
}
function slideNews() {
  showNews();
  const e = $(".new9");
  if (e && !calm.matches)
    e.animate([{ opacity: 0, transform: "translateY(24px)" }, {}], { duration: 520, easing: "cubic-bezier(.2, .8, .2, 1)" });
}
// An opening is a start of the app, or a return to it after more than five minutes; the camera or a file picker is not one.
function opened() {
  if (!me || Date.now() - openAt < 3e5) return;
  openAt = Date.now();
  if (hushed) {
    hushed = false;
    slideNews();
  }
  tel.search?.();
}
// What is new, from the text of the release: the list under the heading in the page's language, else the Romanian one.
function novelties(text) {
  const parts = [];
  for (const line of String(text || "").split(/\r?\n/)) {
    const s = line.trim().replace(/`|\*\*|\[([^\]]*)\]\([^)]*\)/g, "$1");
    if (/^[-*] /.test(s)) parts.at(-1)?.list.push(s.slice(2));
    else if (s) parts.push({ head: s, list: [] });
  }
  const under = (w) => parts.find((p) => p.list.length && p.head.replace(/^#+ /, "").startsWith(w));
  return ((lang === "hu" && under("Új")) || under("Nou"))?.list.slice(0, 5) || [];
}
const mb = (n) => (n / 1048576).toFixed(1).replace(".", ",");
const freshBody = (step) => {
  if (step === "load")
    return `<div class="load9" role="progressbar" aria-label="${tr("Se descarcă")}"><i></i></div><p class="hint" data-got>${tr("Se descarcă")}</p>`;
  if (step === "ready")
    return `<p class="hint">${tr("Confirmă instalarea în fereastra deschisă de Android. Prima dată îți cere și voie ca Pistonel să instaleze aplicații.")}</p><button class="btn press" data-fetch>${tr("Instalează")}</button>`;
  return `${step === "bad" ? `<p class="wrong9">${tr("Descărcarea nu a mers. Verifică internetul și încearcă din nou.")}</p>` : ""}<button class="btn press" data-fetch>${step === "bad" ? tr("Încearcă din nou") : fresh.ready ? tr("Instalează") : tr("Descarcă, {0} MB", mb(fresh.size))}</button>`;
};
function freshSheet() {
  const list = novelties(fresh.notes);
  sheet(
    tr("Pistonel {0}", fresh.version),
    `<p class="hint">${tr("Acum ai {0}. Mașinile și documentele rămân.", mine())}</p>${list.length ? `<ul class="nou9">${list.map((x) => `<li>${esc(x)}</li>`).join("")}</ul>` : ""}<div class="step9">${freshBody("")}</div>`,
  );
}
const freshStep = (step) => $(".step9", sh) && glide(() => ($(".step9", sh).innerHTML = freshBody(step)));
const versionBox = () =>
  `<h2>${tr("Versiunea")}</h2><div class="fact"><span>${tr("Pe telefonul tău")}</span><b>${mine()}</b></div>${fresh ? `<div class="fact"><span>${tr("Cea mai nouă")}</span><b>${fresh.version}</b></div>` : asked9 === "same" ? `<div class="fact"><span>${tr("Cea mai nouă")}</span><b>${tr("o ai deja")}</b></div>` : ""}${asked9 === "bad" ? `<p class="wrong9">${tr("Nu am ajuns la GitHub. Verifică internetul.")}</p>` : ""}<div class="keep9">${fresh ? `<button class="btn press" data-update>${tr("Actualizează")}</button>` : `<button class="btn ghost press" data-look ${asked9 === "busy" ? "disabled" : ""}>${asked9 === "busy" ? tr("Caut…") : tr("Caută o versiune nouă")}</button>`}</div>`;
const showVersion = () => setup && $(".ver9") && ($(".ver9").innerHTML = versionBox());
// From the phone: { act: "found" | "same" | "bad" } after a search, { act: "load", got } and { act: "ready" | "fail" } after "Descarcă".
function freshEvent(q) {
  if (q.act === "found" || q.act === "same" || q.act === "bad") {
    asked9 = asked9 === "busy" ? q.act : "";
    if (q.act !== "bad") {
      const was = fresh?.version;
      fresh = askFresh();
      if (was !== fresh?.version) slideNews();
    }
    return showVersion();
  }
  if (q.act === "load") {
    if (!$(".load9", sh)) return;
    $(".load9 i", sh).style.transform = `scaleX(${Math.min(1, q.got / fresh.size)})`;
    $("[data-got]", sh).textContent = tr("{0} din {1} MB", mb(q.got), mb(fresh.size));
    return;
  }
  if (q.act === "ready") fresh = askFresh() || fresh;
  freshStep(q.act === "ready" ? "ready" : "bad");
}
