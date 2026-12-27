# Choosing the notifications: clop.py <html> <w> <h> <light|dark>
import json, sys, datetime
from playwright.sync_api import sync_playwright
src = open('/tmp/fn.py').read(); exec(src[:src.index('with sync_playwright')])
W, HH, sch = int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
S["cars"][0]["docs"][1]["end"] = "2027-03-01"
S["cars"][0]["docs"][1]["bell"] = {"on": True, "before": 7, "times": 3, "day": True}  # as 1.7 saved it
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SHELL, args=['--no-sandbox'])
    g = b.new_page(viewport={"width": W, "height": HH}, reduced_motion="reduce", device_scale_factor=2); g.set_default_timeout(4000); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script(MOCK.replace("askNotify(){}", "askNotify(){window.asks=(window.asks||0)+1}").replace("night:()=>false", "canNotify:()=>!window.off,allowNotify(){window.asked=1},night:()=>" + ("true" if sch == "dark" else "false")).replace("top:()=>0", "top:()=>31")); g.route("**/*", lambda r: r.fulfill(body=H, content_type="text/html")); g.clock.install(time=datetime.datetime(2026, 12, 26, 14, 0)); g.goto("https://x.test/")
    def w(n=1500): g.clock.run_for(n)
    def R(i): return next(r for r in json.loads(g.evaluate("sessionStorage.d"))["reminders"] if r["id"] == i)
    n = [0]
    def shot(): w(); g.screenshot(path=f"/tmp/clop-{sch}-{n[0]}.png", animations="disabled"); n[0] += 1; ck("nothing wide", g.evaluate("[document.documentElement,document.querySelector('#sheet')].every(e=>e.scrollWidth<=innerWidth)"))
    row = lambda: g.inner_text(".open9 .bell9")
    on = lambda: g.get_attribute(".set9 [aria-checked=true]", "data-ring")
    def ring(v): g.click(f"[data-ring={v}]"); w()
    def acte(): g.click("[data-car='0']"); w(); g.click(".panel[data-go='Acte']"); w()
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(S)); g.reload(); w(); acte(); g.click("[data-sel='1']"); w()
    ck("choice from 1.7", row() == "Te anunț din scurt", row()); g.click(".open9 [data-bell]"); shot(); ck("ticked", on() == "scurt")
    ring("timp"); ck("one tap closes", g.evaluate("document.querySelector('#sheet').inert") and row() == "Te anunț din timp", row()); ck("saved", R("a-1")["days"] == [30, 7, 1, 0] and R("a-1")["from"] == "2026-12-27", R("a-1")); ck("asks the phone once", g.evaluate("window.asks") == 1)
    ck("the others keep theirs", R("a-0")["days"] == [30, 7, 1, 0] and "from" not in R("a-0"))
    g.click(".open9 [data-bell]"); w(); ring("fara"); ck("none", R("a-1")["days"] == [] and row() == "Fără notificări" and g.evaluate("window.asks") == 1); shot()
    g.reload(); w(); ck("kept after reload", R("a-1")["days"] == []); acte(); g.click("[data-sel='1']"); w(); ck("row after reload", row() == "Fără notificări")
    g.click("[data-sel='0']"); w(); g.evaluate("window.off=1"); g.click(".open9 [data-bell]"); w(); ck("phone blocks them", g.is_visible(".allow9")); shot(); g.click("[data-allow]"); ck("opens the settings", g.evaluate("window.asked") == 1); g.evaluate("window.off=0;pistonel.resume()"); ck("line leaves", not g.is_visible(".allow9"))
    ring("una"); ck("once", R("a-0")["days"] == [7]); g.click(".open9 [data-renew]"); w(); g.click("#sheet form > .btn"); w(); w(); ck("renewed keeps the choice", R("a-0")["days"] == [7] and R("a-0")["date"] == "2028-01-10", R("a-0"))
    g.click(".open9 [data-bell]"); w(); g.evaluate("pistonel.back()"); w(); ck("back closes, nothing changes", R("a-0")["days"] == [7]); g.evaluate("pistonel.back()"); w()
    g.click(".panel[data-go='Service']"); shot(); g.click(".slab.rev [data-bell]"); shot(); ring("scurt"); ck("service", R("a-rev")["days"] == [7, 1, 0] and "din scurt" in g.inner_text(".slab.rev .bell9"))
    b.close()
