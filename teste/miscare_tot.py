"""miscare_tot.py <html> <outdir> <w> <h> <light|dark> [a|b]: every movement in the app, held at its first and last moment, against the page before and after it.
A jump at either end (a shadow that appears late, an edge that moves, a neighbour painted over) shows as a difference."""
import sys, io, json, pathlib, runpy, re
from playwright.sync_api import sync_playwright
from PIL import Image, ImageChops
src, out, W, H, sch = sys.argv[1], pathlib.Path(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), sys.argv[5]
part = sys.argv[6] if len(sys.argv) > 6 else "ab"
out.mkdir(parents=True, exist_ok=True)
cap = pathlib.Path(__file__).with_name("cap.py").read_text()
import datetime
ns = {"datetime": datetime}
exec(cap[cap.index("def d(n)"):cap.index("DATA =")], ns)
second = {**ns["ODD"][2], "id": "z"}
DATA = {"version": 1, "me": {"last": None}, "cars": [ns["FULL"], second]}
# The light around the donation sign runs on its own after a page has arrived, so it stays off here.
PAGE = open(src).read().replace("</head>", "<style>.give.give.give.give > * { animation: none !important; }</style></head>", 1)
SH = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
HOLD = """(q) => { for (const a of document.getAnimations()) { if (a.__old) continue; const t = a.effect.getComputedTiming(); if (!isFinite(t.endTime)) { a.pause(); a.currentTime = 0; continue; } a.pause(); a.currentTime = q === 1 ? t.endTime - 0.01 : q * t.endTime; } return document.getAnimations().length; }"""
bad = 0
RR = float(sys.argv[7]) if len(sys.argv) > 7 else 2
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SH, args=["--no-sandbox"])
    g = b.new_page(viewport={"width": W, "height": H}, device_scale_factor=2, color_scheme=sch)
    g.set_default_timeout(5000)
    g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script("window.Telefon={siteOpen(){},sitePlace(){},siteRun(){},siteClose(){},top:()=>31,corner:()=>false,load:()=>sessionStorage.d||'',save(s){sessionStorage.d=s;return true},night:()=>%s,bars(){},clean(){},askNotify(){},openSite(){},openFile(){},exportCopy(){},importCopy(){},saveFile(){return 'x.jpg'}}" % ("true" if sch == "dark" else "false"))
    g.route("**/*", lambda r: r.fulfill(body=PAGE if r.request.url.endswith("/") else "", content_type="text/html"))
    g.goto("https://x.test/")
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='%s'}" % (sys.argv[8] if len(sys.argv) > 8 else 'ro'), json.dumps(DATA))
    g.reload()
    g.wait_for_timeout(4200)
    shot = lambda: Image.open(io.BytesIO(g.screenshot())).convert("RGB")
    n = [0]

    def diff(a, z):
        d = ImageChops.difference(a, z).convert("L").point(lambda v: 255 if v > 4 else 0)
        bx = d.getbbox()
        return d.histogram()[255], bx and tuple(int(v / RR) for v in bx)

    def step(name, act, wait=1000, start=True):
        global bad
        before = shot()
        g.evaluate("() => document.getAnimations().forEach((a) => (a.__old = isFinite(a.effect.getComputedTiming().endTime)))")
        g.evaluate(act) if act.startswith("(") else g.click(act)
        k = 0
        for _ in range(12):
            g.wait_for_timeout(16)
            k = g.evaluate(HOLD, 0)
            if k:
                break
        g.wait_for_timeout(50)
        g.evaluate(HOLD, 0)
        ims = [before, shot()]
        g.evaluate(HOLD, 0.5); ims.append(shot())
        g.evaluate(HOLD, 1); ims.append(shot())
        g.evaluate("() => document.getAnimations().forEach((a) => { if (isFinite(a.effect.getComputedTiming().endTime)) a.finish(); })")
        g.wait_for_timeout(wait)
        g.evaluate("() => document.getAnimations().forEach((a) => { if (!isFinite(a.effect.getComputedTiming().endTime)) { a.pause(); a.currentTime = 0; } })")
        ims.append(shot())
        s, e = diff(ims[0], ims[1]), diff(ims[3], ims[4])
        flag = "ok  " if e[0] < 900 else "LOOK"
        bad += flag != "ok  "
        print(flag, sch, f"{n[0]:02} {name}: {k} moving, start {s[0]} {s[1]}, end {e[0]} {e[1]}")
        w = 300; h = w * H // W
        T = Image.new("RGB", (5 * (w + 4), h), "#a0a")
        for i, x in enumerate(ims):
            T.paste(x.resize((w, h)), (i * (w + 4), 0))
        T.save(out / f"{n[0]:02}-{name}.jpg", quality=88)
        if flag != "ok  ":
            x0, y0, x1, y1 = [int(v * RR) for v in e[1]]
            box = (max(0, x0 - 20), max(0, y0 - 20), min(int(W * RR), x1 + 20), min(int(H * RR), y1 + 20))
            c = [ims[3].crop(box), ims[4].crop(box), ImageChops.difference(ims[3], ims[4]).crop(box).point(lambda v: min(255, v * 6))]
            T = Image.new("RGB", (sum(i.width for i in c) + 20, c[0].height), "#a0a")
            x = 0
            for i in c:
                T.paste(i, (x, 0)); x += i.width + 10
            T.save(out / f"{n[0]:02}-{name}-dif.png")
        n[0] += 1

    back = "() => pistonel.back()"
    esc = lambda name: step(name, "(" + back + ")()")
    if "a" in part:
        step("setari", "[data-setup]"); step("tema", ".setup label:has([value=noapte])" if sch == "light" else ".setup label:has([value=zi])"); step("tema-inapoi", ".setup label:has([value=tel])"); step("limba", ".setup label:has([value=hu])"); step("limba-inapoi", ".setup label:has([value=ro])"); esc("setari-inchis")

        step("masina", "[data-car='0']", 3500); esc("acasa")
        step("masina2", "[data-car='1']", 3500); esc("acasa2")
        g.evaluate("document.querySelector('.lane').scrollTo(0, 90)"); g.wait_for_timeout(200)
        step("masina-derulat", "[data-car='0']", 3500); esc("acasa-derulat")
        g.click("[data-car='0']"); g.wait_for_timeout(4200)
        for v in ("Service", "Acte", "Costuri", "Date"):
            step(v, f".panel[data-go='{v}']"); esc(v + "-inapoi")
        step("calendar", ".dial"); esc("calendar-inapoi")
        step("sterge-masina", ".over .bar [data-drop], .over .bar button:not([data-back])"); esc("sterge-inchis")
    if "b" in part:
        if "a" not in part:
            g.click("[data-car='0']"); g.wait_for_timeout(4200)
        go = lambda v: (g.click(f".panel[data-go='{v}']"), g.wait_for_timeout(1300))
        ret = lambda: (g.evaluate("pistonel.back()"), g.wait_for_timeout(1300))
        go("Service")
        step("anunt", ".slab [data-bell], .slab .bell9"); esc("anunt-inchis")
        step("revizie", "[data-add='rev']"); step("revizie2", "#sheet form > .btn"); step("revizie3", "#sheet form > .btn"); esc("revizie-inchis")
        step("reparatie", "[data-add='fix']"); step("mai-demult", "#sheet .seg label:nth-of-type(2)"); step("alt-fel", "#sheet .kinds label >> nth=2"); esc("reparatie-inchis")
        step("istoric", "[data-fixlog]"); step("rand", "#sheet .row >> nth=0"); step("rand-inchis", "#sheet .row >> nth=0")
        step("ani", ".yb"); step("alt-an", ".years4 button >> nth=1")
        esc("istoric-inchis"); ret()
        go("Acte")
        step("act", "[data-sel] >> nth=0"); step("alt-act", "[data-sel] >> nth=1"); step("act-inchis", "[data-sel] >> nth=1")
        step("site", "[data-check]"); step("site-inchis", "#site [data-back]"); ret()
        go("Costuri")
        step("pe-ce", "[data-whatfor]"); esc("pe-ce-inchis"); step("an", ".yrow >> nth=1"); step("an-urmator", "[data-hop='1']"); esc("an-inapoi"); ret()
        go("Date")
        step("cat", ".cat >> nth=2"); esc("cat-inchis"); step("foto", "[data-shoot]"); esc("foto-inchis"); ret()
    b.close()
print("to look at:", bad)
