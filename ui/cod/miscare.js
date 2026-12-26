/* ---------- motion ---------- */
function count(el) {
  const to = +el.dataset.n,
    from = +(el.dataset.from || 0),
    t0 = performance.now(),
    ms = 900;
  if (calm.matches) {
    el.textContent = nr(to);
    return;
  }
  const run = (now) => {
    const x = Math.min(1, (now - t0) / ms);
    el.textContent = nr(from + (to - from) * (1 - Math.pow(1 - x, 4)));
    if (x < 1 && el.isConnected) requestAnimationFrame(run);
  };
  run(t0);
}
const num = (n, from = 0) => `<span data-n="${Math.round(n)}" data-from="${from}">${nr(n)}</span>`;
// The tapped object grows into the car's page, and shrinks back.
function morph(change, from, to, name = "thing", shrink = false) {
  if (guide.on && !calm.matches) {
    const deep = !!$(".sub");
    change();
    const e = $(".sub") || $(".over");
    e?.animate(
      [
        { opacity: 0, transform: `translateX(${deep && !$(".sub") ? -26 : 26}px)` },
        { opacity: 1, transform: "none" },
      ],
      { duration: 340, easing: "cubic-bezier(.2, .7, .2, 1)" },
    );
    return;
  }
  if (!document.startViewTransition || calm.matches) return change();
  const set = (el, v) => {
    if (el) el.style.viewTransitionName = v;
  };
  // The frame that grows or shrinks wears the card's own shadow and corners, so they do not appear only at the end.
  const dress = (el) => {
    const s = el && getComputedStyle(el),
      root = document.documentElement.style;
    root.setProperty("--vs", s ? s.boxShadow : "none");
    root.setProperty("--vr", s ? s.borderTopLeftRadius : "26px");
    const face = el?.matches(".panel"); // the calendar and a row have no face of their own, and the calendar's shadow reaches past its frame
    root.setProperty("--vb", face ? "initial" : "transparent");
    root.setProperty("--vo", face || !shrink ? "clip" : "visible");
  };
  const a = from();
  dress(a);
  set(a, name);
  document.documentElement.classList.add("moving");
  document.documentElement.classList.toggle("shrink", shrink);
  let z;
  const t = document.startViewTransition(() => {
    change();
    set(a, "");
    z = to();
    if (shrink) dress(z);
    // The card lies above its neighbours while it lands, so it stays above them: otherwise its shadow would slip under theirs at the end.
    if (z?.matches(".panel")) $$(".panel").forEach((e) => (e.style.zIndex = e === z ? 1 : ""));
    set(z, name);
  });
  // The page has the screen's square corners and the card its round ones: they change along the way, not at the end.
  t.ready
    .then(() => {
      const r = [document.documentElement.style.getPropertyValue("--vr"), "0px"];
      document.documentElement.animate(
        { borderRadius: shrink ? r.reverse() : r },
        { duration: 600, easing: "cubic-bezier(.22, .9, .24, 1)", fill: "both", pseudoElement: "::view-transition-group(panel)" },
      );
    })
    .catch(() => {});
  t.finished
    .catch(() => {})
    .finally(() => {
      set(z, "");
      document.documentElement.classList.remove("moving");
    });
}
