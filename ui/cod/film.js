/* The workshop bench above the list: every tool is a picture of its own, so they slide in and line up when the app opens, then rest.
   The service notebook on it opens when a car is chosen, and the view goes into its page. */
const film = (() => {
  const { layers: src, spots: loc, notebook: nb } = IMAGES.bench,
    EASE = "cubic-bezier(.16, 1, .3, 1)";
  const make = (tag, name) => {
    const e = document.createElement(tag);
    e.className = name;
    return e;
  };
  const box = make("div", "film"),
    lens = make("div", "lens"),
    floor = make("img", "floor"),
    beam = make("i", "beam"),
    dusk = make("i", "dusk"),
    it = {};
  const book = make("div", "nb-book"),
    leaf = make("div", "nb-leaf"),
    back = make("i", "nb-back"),
    page = make("div", "nb-page"),
    shade = make("i", "nb-shade");
  // How each piece comes in: from where (in % of the picture's width), how much it turns, when it starts and how long it takes.
  const IN = {
    "wheel-s": [70, 0, 0, 100, 1500],
    wheel: [70, 0, 200, 100, 1500],
    w14: [-48, 8, -10, 480, 1000],
    w17: [-48, 8, -10, 570, 1000],
    w19: [-48, 8, -10, 660, 1000],
    sockets: [-62, 0, 0, 860, 1000],
    ratchet: [-72, 6, -16, 960, 1050],
    plugs: [0, 62, 0, 1010, 950],
    driver: [70, 10, 12, 920, 1050],
    bolts: [60, 14, 0, 1100, 950],
  };
  const put = (e, [x, y, w, h]) => Object.assign(e.style, { left: x + "%", top: y + "%", width: w + "%", height: h + "%" }),
    pic = (n, name) => {
      const e = make("img", name);
      e.alt = "";
      e.src = src[n];
      put(e, loc[n]);
      return e;
    };
  const flat = (e, q) => {
    put(e, [q.x - q.w / 2, q.y - q.h / 2, q.w, q.h]);
    e.style.transform = `rotate(${q.a}deg)`;
  };
  box.setAttribute("aria-hidden", "true");
  floor.alt = "";
  floor.src = src.floor;
  lens.append(floor);
  for (const n of Object.keys(IN)) lens.append((it[n] = pic(n, "tool")));
  const r = (nb.page.a * Math.PI) / 180,
    axis = `${-Math.sin(r)}, ${Math.cos(r)}, 0`,
    flip = (deg) => `perspective(1100px) rotate3d(${axis}, ${deg}deg)`,
    OPEN = -168;
  flat(page, nb.page);
  flat(back, nb.cover);
  back.style.transform += " rotateY(180deg)";
  page.append(shade);
  leaf.append(pic("cover", "nb-front"), back);
  leaf.style.transformOrigin = `${nb.spine[0]}% ${nb.spine[1]}%`;
  leaf.style.transform = flip(0);
  const mid = `${nb.page.x}% ${nb.page.y}%`;
  book.style.transformOrigin = lens.style.transformOrigin = mid;
  book.append(pic("book", "tool"), page, leaf);
  lens.append(book, beam, dusk);
  box.append(lens);
  let moves = [],
    seen = false,
    open = false,
    run = 0;
  const play = (e, frames, o) => {
    const a = e.animate(frames, { fill: "backwards", easing: EASE, ...o });
    moves.push(a);
    return a;
  };
  function enter() {
    seen = true;
    const u = lens.clientWidth / 100;
    play(lens, [{ transform: "scale(1.16)" }, { transform: "scale(1)" }], { duration: 2400, easing: "cubic-bezier(.22, .8, .2, 1)" });
    play(floor, [{ opacity: 0 }, { opacity: 1 }], { duration: 700, easing: "ease-out" });
    for (const [n, [x, y, turn, delay, duration]] of Object.entries(IN))
      play(
        it[n],
        [{ transform: `translate(${x * u}px, ${y * u}px) rotate(${turn}deg)` }, { transform: "translate(0px, 0px) rotate(0deg)" }],
        { delay, duration },
      );
    play(book, [{ transform: `translate(${-8 * u}px, ${78 * u}px) rotate(-24deg)` }, { transform: "translate(0px, 0px) rotate(0deg)" }], {
      delay: 700,
      duration: 1150,
    });
    setTimeout(bake, 3200);
    play(
      beam,
      [
        { transform: "translateX(-130%) skewX(-18deg)", opacity: 1 },
        { transform: "translateX(230%) skewX(-18deg)", opacity: 1 },
      ],
      { delay: 1750, duration: 1300, easing: "cubic-bezier(.45, 0, .3, 1)" },
    );
  }
  const FAR = "translate(0px, 0px) scale(1) rotate(0deg)",
    lane = () => box.parentElement.querySelector(".lane");
  /* The trip between the bench and the car's page. While the view moves nothing is drawn again: the bench and the cover are ready-made pictures,
     and the page has its real size from the start and is only shown small, so the graphics chip just moves a few finished layers. */
  const baked = {};
  function bake() {
    // the bench as one picture, with the light of the theme already in it
    const key = night() ? "n" : "d";
    if (baked[key] || !box.isConnected || !floor.complete || !floor.naturalWidth) return baked[key];
    // as sharp as the bench itself, so nothing changes when the real one takes over
    const N = Math.min(1500, Math.max(960, Math.round(box.clientWidth * devicePixelRatio))),
      cv = document.createElement("canvas"),
      g = cv.getContext("2d");
    cv.width = cv.height = N;
    g.imageSmoothingQuality = "high";
    const put9 = (e, n) => {
      const [x, y, w, h] = n ? loc[n] : [0, 0, 100, 100];
      g.filter = getComputedStyle(e).filter;
      g.drawImage(e, (x * N) / 100, (y * N) / 100, (w * N) / 100, (h * N) / 100);
    };
    put9(floor);
    for (const n of Object.keys(IN)) put9(it[n], n);
    put9(book.firstChild, "book");
    g.filter = "none";
    g.globalCompositeOperation = "destination-out";
    const low = g.createLinearGradient(0, N * 0.84, 0, N);
    low.addColorStop(0, "transparent");
    low.addColorStop(1, "#000");
    g.fillStyle = low;
    g.fillRect(0, N * 0.84, N, N);
    const im = leaf.firstChild,
      cover = document.createElement("canvas"),
      c = cover.getContext("2d");
    cover.width = Math.min(im.naturalWidth, Math.round((loc.cover[2] * N) / 75)); // a little larger than it is seen: far larger would leave its edges jagged
    cover.height = Math.round((cover.width * im.naturalHeight) / im.naturalWidth);
    c.imageSmoothingQuality = "high";
    c.filter = getComputedStyle(im).filter;
    c.drawImage(im, 0, 0, cover.width, cover.height);
    const inner = document.createElement("canvas"),
      v = inner.getContext("2d"),
      q = nb.cover;
    inner.width = 240;
    inner.height = Math.round((240 * q.h) / q.w);
    const l = v.createLinearGradient(0, 0, 240, 0),
      tone = night() ? ["#5d5952", "#6b665e", "#625e57"] : ["#ded8cc", "#ece7dc", "#e6e0d4"];
    l.addColorStop(0, tone[0]);
    l.addColorStop(0.3, tone[1]);
    l.addColorStop(1, tone[2]);
    v.fillStyle = l;
    v.beginPath();
    v.roundRect ? v.roundRect(0, 0, 240, inner.height, 8) : v.rect(0, 0, 240, inner.height);
    v.fill();
    return (baked[key] = { bench: cv, cover, inner });
  }
  let trip = null;
  const land = () => {
    trip?.el.remove();
    trip = null;
    box.style.visibility = "";
  };
  function pack(face) {
    land();
    const b = bake(),
      home = box.parentElement,
      W = home.clientWidth,
      H = home.clientHeight,
      L = box.clientWidth,
      dy = -lane().scrollTop * 0.45,
      cx = (nb.page.x * L) / 100,
      cy = (nb.page.y * L) / 100 + dy,
      s = Math.max(W / ((nb.page.w * L) / 100), H / ((nb.page.h * L) / 100)) * 1.05;
    const el = make("div", "film deep trip"),
      bench = make("div", "far9"),
      cover = make("div", "far9"),
      sheet = make("div", "page9"),
      dark = make("i", "nb-shade"),
      veil = make("div", "film veil9"),
      vl = make("div", "lens"),
      hold = make("div", "nb-face"),
      turn = make("div", "nb-leaf"),
      under = make("div", "nb-back"),
      pw = ((nb.page.w * L) / 100) * s,
      ph = ((nb.page.h * L) / 100) * s;
    for (const e of [bench, cover]) Object.assign(e.style, { width: L + "px", height: L + "px", top: dy + "px", transformOrigin: mid });
    b.bench.className = "all9";
    bench.append(b.bench);
    b.cover.className = "nb-front";
    put(b.cover, loc.cover);
    flat(under, nb.cover);
    under.style.transform += " rotateY(180deg)";
    b.inner.className = "all9";
    under.append(b.inner);
    turn.append(b.cover, under);
    turn.style.transformOrigin = leaf.style.transformOrigin;
    cover.append(turn);
    Object.assign(hold.style, { width: W + "px", height: H + "px" });
    hold.append(face);
    // The page starts exactly at the corner of the screen and its paper is a wider piece behind it, so nothing shifts on arrival, not even by half a pixel.
    Object.assign(sheet.style, { width: W + "px", height: H + "px" });
    for (const [n, v] of [
      ["--w9", W],
      ["--x9", (pw - W) / 2],
      ["--t9", (ph - H) / 2],
    ])
      sheet.style.setProperty(n, v + "px");
    sheet.inert = true;
    sheet.append(hold, dark);
    vl.style.top = dy + "px";
    vl.append(make("i", "dusk"));
    veil.append(vl);
    el.setAttribute("aria-hidden", "true");
    el.append(bench, sheet, cover, veil);
    box.after(el);
    box.style.visibility = "hidden";
    // The bench and the page turn, move and grow by the same steps, so the page stays on its sheet all the way.
    return (trip = {
      el,
      bench,
      cover,
      sheet,
      turn,
      dark,
      veil,
      FAR,
      NEAR: `translate(${W / 2 - cx}px, ${H / 2 - cy}px) scale(${s}) rotate(${-nb.page.a}deg)`,
      small: `translate(${cx - W / 2}px, ${cy - H / 2}px) scale(${1 / s}) rotate(${nb.page.a}deg)`,
      full: "translate(0px, 0px) scale(1) rotate(0deg)",
    });
  }
  function start(place, face) {
    moves.forEach((m) => m.cancel());
    moves = [];
    land();
    place.replaceWith(box);
    lens.style.translate = "";
    const mine = ++run,
      l = lane();
    box.classList.remove("deep");
    l.addEventListener(
      "scroll",
      () => {
        lens.style.translate = `0 ${-l.scrollTop * 0.45}px`;
        $$(".home > .skin").forEach((b) => (b.style.translate = `0 ${-l.scrollTop}px`));
      },
      { passive: true },
    ); // the bench moves slower than the cards; the two buttons leave with them
    if (open && !calm.matches && bake()) {
      // coming back: the view leaves the page and the notebook closes
      open = false;
      box.style.visibility = "hidden";
      const hold = make("div", "film deep");
      hold.style.background = "none";
      box.after(hold);
      Promise.resolve().then(() => {
        hold.remove();
        if (mine !== run) return;
        const t = pack(face),
          o = { duration: 900, easing: "cubic-bezier(.3, 0, .15, 1)", fill: "both" }; // after the list has found its place
        setTimeout(() => t.el.classList.add("near9"), 520);
        play(t.bench, [{ transform: t.NEAR }, { transform: t.FAR }], o);
        play(t.sheet, [{ transform: t.full }, { transform: t.small }], o);
        play(t.cover, [{ transform: t.NEAR }, { transform: t.FAR }], o).finished.then(
          () => {
            if (mine !== run) return;
            // the ready-made picture melts into the real bench: the two are drawn a hair apart, and a sudden change would be seen
            box.style.visibility = "";
            play(t.el, [{ opacity: 1 }, { opacity: 0 }], { duration: 220, easing: "linear", fill: "both" }).finished.then(
              () => mine === run && land(),
              () => {},
            );
          },
          () => {},
        );
        play(t.turn, [{ transform: flip(OPEN) }, { transform: flip(0) }], {
          delay: 260,
          duration: 620,
          easing: "cubic-bezier(.5, 0, .3, 1)",
          fill: "both",
        });
        play(t.dark, [{ opacity: 0 }, { opacity: 0.4 }], { delay: 260, duration: 600, fill: "both" });
        play(t.veil, [{ opacity: 0 }, { opacity: 1 }], { delay: 380, duration: 500, easing: "linear", fill: "both" });
        play(
          l,
          [
            { opacity: 0, transform: "translateY(50px)" },
            { opacity: 1, transform: "none" },
          ],
          { delay: 480, duration: 620 },
        );
      });
      return;
    }
    open = false;
    if (seen || calm.matches) {
      seen = true;
      setTimeout(bake, 400);
      return;
    }
    box.classList.add("wait");
    const go = () => {
      if (mine !== run || seen || !box.isConnected) return;
      box.classList.remove("wait");
      enter();
    };
    Promise.all([...lens.querySelectorAll("img")].map((i) => i.decode().catch(() => {}))).then(go);
    setTimeout(go, 2500);
  }
  // The cover turns over and the view goes down into the page; resolves when the page fills the screen.
  const dive = (face) =>
    new Promise((ok) => {
      if (calm.matches || !box.isConnected || !bake()) return ok();
      seen = open = true;
      moves.forEach((m) => m.finish());
      moves = [];
      box.classList.remove("wait");
      const t = pack(face),
        mine = ++run,
        o = { fill: "both" },
        go = { ...o, delay: 120, duration: 1000, easing: "cubic-bezier(.62, 0, .2, 1)" };
      lane().inert = true;
      box.style.visibility = ""; // the same soft change at the start, before the view moves
      play(t.el, [{ opacity: 0 }, { opacity: 1 }], { ...o, duration: 120, easing: "linear" }).finished.then(
        () => mine === run && (box.style.visibility = "hidden"),
        () => {},
      );
      play(
        lane(),
        [
          { opacity: 1, transform: "none" },
          { opacity: 0, transform: "translateY(60px)" },
        ],
        { ...o, duration: 320, easing: "cubic-bezier(.5, 0, .9, .6)" },
      );
      play(t.veil, [{ opacity: 1 }, { opacity: 0 }], { ...o, duration: 420, easing: "linear" });
      play(t.turn, [{ transform: flip(0) }, { transform: flip(OPEN) }], { ...o, duration: 820, easing: "cubic-bezier(.45, 0, .25, 1)" });
      play(t.dark, [{ opacity: 0.4 }, { opacity: 0 }], { ...o, duration: 700, easing: "ease-out" });
      play(t.bench, [{ transform: t.FAR }, { transform: t.NEAR }], go);
      play(t.cover, [{ transform: t.FAR }, { transform: t.NEAR }], go);
      play(t.sheet, [{ transform: t.small }, { transform: t.full }], go).finished.then(
        () => {
          if (mine === run) ok();
        },
        () => {},
      );
    });
  return { start, dive, box };
})();
