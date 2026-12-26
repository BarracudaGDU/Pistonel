/* ---------- sheet: drag it down to close ---------- */
const sh = $("#sheet"),
  shade = $("#shade");
let was = null;
function sheet(title, body) {
  was = document.activeElement;
  sh.innerHTML = `<div class="grab"></div><h2 id="st" tabindex="-1">${title}</h2>${body}`;
  sh.style.removeProperty("--d");
  sh.inert = false;
  $("#app").inert = true;
  sh.classList.add("on");
  shade.classList.add("on");
  $("#st").focus({ preventScroll: true });
}
function shut() {
  if (sh.inert) return;
  sh.classList.remove("on", "drag");
  shade.classList.remove("on");
  shade.style.opacity = "";
  sh.inert = true;
  $("#app").inert = false;
  was?.isConnected && was.focus({ preventScroll: true });
}
// The panel changes its height: it glides to the new one, instead of jumping there.
function glide(change) {
  const was = sh.offsetHeight;
  change();
  const d = sh.offsetHeight - was;
  if (!d || sh.inert || calm.matches || guide.on) return;
  const s = getComputedStyle(sh),
    under = `${s.boxShadow}, 0 ${Math.max(0, -d)}px 0 0 ${s.backgroundColor}`; // a panel that gets lower is drawn on below its edge until it is down
  sh.animate(
    [
      { transform: `translateY(${d}px)`, boxShadow: under },
      { transform: "none", boxShadow: under },
    ],
    { duration: 360, easing: "cubic-bezier(.2, .8, .2, 1)" },
  );
}
let g0 = null;
sh.addEventListener("pointerdown", (e) => {
  if (!e.target.closest(".grab, h2")) return;
  g0 = { y: e.clientY, t: performance.now(), d: 0 };
  sh.setPointerCapture(e.pointerId);
  sh.classList.add("drag");
});
sh.addEventListener("pointermove", (e) => {
  if (!g0) return;
  g0.d = Math.max(0, e.clientY - g0.y);
  sh.style.setProperty("--d", g0.d + "px");
  shade.style.opacity = 1 - g0.d / sh.offsetHeight;
});
const drop = () => {
  if (!g0) return;
  const { d, t } = g0;
  g0 = null;
  sh.classList.remove("drag");
  shade.style.opacity = "";
  if (d > sh.offsetHeight * 0.3 || (d > 30 && d / (performance.now() - t) > 0.6)) shut();
  else sh.style.setProperty("--d", "0px");
};
sh.addEventListener("pointerup", drop);
sh.addEventListener("pointercancel", drop);
const save = (label) => `<button class="btn press"><span>${label}</span>${ic("check")}</button>`;
const field = (n, label, extra = "") => `<label class="f"><span>${label}</span><input id="f-${n}" name="${n}" ${extra}></label>`;
// The button draws a tick, then the panel leaves and the change plays on the page.
function done(then) {
  const b = $(".btn", sh);
  if (b.classList.contains("done")) return;
  b.classList.add("done");
  buzz(14);
  setTimeout(
    () => {
      shut();
      setTimeout(then, calm.matches ? 0 : 180);
    },
    calm.matches ? 0 : 620,
  );
}

const seg = (name, list, on) =>
  `<div class="seg n${list.length}"><i></i>${list.map(([v, t]) => `<label><input type="radio" name="${name}" value="${v}" ${v === on ? "checked" : ""}>${t}</label>`).join("")}</div>`;
const digits = (s) => +String(s || "").replace(/\D/g, "") || 0;
const money = (s) =>
  digits(
    String(s || "")
      .trim()
      .replace(/[.,]\d{1,2}$/, ""),
  ); // "940,50" is 940 lei, "1.240" is 1240
