# Correcting a service: mend.py <html> <w> <h> <light|dark>
import json, sys, datetime
from playwright.sync_api import sync_playwright
src = open('/tmp/fn.py').read(); exec(src[:src.index('with sync_playwright')])
W, HH, sch = int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
S["cars"][0]["work"] = [{"date": "2026-11-02", "kind": "Revizie", "km": 21000, "cost": 500, "shop": "Ion", "note": "Ulei, Filtru ulei, Filtru polen"}, {"date": "2026-03-02", "kind": "Frâne", "km": 999999, "cost": 1240, "shop": "Service \"A\" & B", "note": "Plăcuțe <față>"}, {"date": "2025-05-02", "kind": "Baterie", "km": 9000, "cost": 0, "shop": "", "note": ""}]
S["cars"][0]["photos"] = [{"cat": "Facturi service", "src": "", "name": "f.pdf", "pdf": True, "w": 1}]
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SHELL, args=['--no-sandbox'])
    g = b.new_page(viewport={"width": W, "height": HH}, reduced_motion="reduce", device_scale_factor=2); g.set_default_timeout(4000); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script(MOCK.replace("night:()=>false", "night:()=>" + ("true" if sch == "dark" else "false")).replace("top:()=>0", "top:()=>31")); g.route("**/*", lambda r: r.fulfill(body=H, content_type="text/html")); g.clock.install(time=datetime.datetime(2026, 12, 26, 12, 0)); g.goto("https://x.test/")
    def w(n=1500): g.clock.run_for(n)
    def D(): return json.loads(g.evaluate("sessionStorage.d"))["cars"][0]
    n = [0]
    def shot(): w(); g.screenshot(path=f"/tmp/mend-{sch}-{n[0]}.png", animations="disabled"); n[0] += 1
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(S)); g.reload(); w(); g.click("[data-car='0']"); w(); g.click(".panel[data-go='Service']"); w()
    g.click("[data-fixlog]"); w(); g.click("#sheet .row"); shot(); g.click("[data-mend]"); shot()
    ck("filled in", [g.input_value(f"[name={x}]") for x in ("date", "cost", "km", "shop", "note")] == ["2026-03-02", "1.240", "999.999", "Service \"A\" & B", "Plăcuțe <față>"] and g.is_checked("[value='Frâne']"))
    ck("nothing wide", g.evaluate("document.querySelector('#sheet').scrollWidth<=innerWidth"))
    g.click("[data-relog]"); w(); ck("back to history, nothing changed", g.locator(".log.fix").count() == 1 and D()["work"][1]["cost"] == 1240)
    g.click("#sheet .row"); w(); g.click("[data-mend]"); w(); g.fill("[name=km]", "18.500"); g.fill("[name=cost]", "1300,50"); g.fill("[name=date]", "2025-04-10"); g.click(".kinds label:has([value='Altceva'])"); g.click("#sheet form .btn"); w(); shot()
    x = D(); q = [z for z in x["work"] if z["kind"] == "Altceva"]; ck("saved", len(x["work"]) == 3 and q and (q[0]["date"], q[0]["km"], q[0]["cost"], q[0]["note"]) == ("2025-04-10", 18500, 1300, "Plăcuțe <față>"), q)
    ck("invoice stays with it", x["work"][x["photos"][0]["w"]]["kind"] == "Altceva"); ck("mileage is right again", x["km"] == 21000, x["km"]); ck("opens its year and row", g.locator(".log").get_attribute("data-y") == "2025" and "Altceva" in g.inner_text(".work.open"))
    g.evaluate("pistonel.back()"); w(); ck("sheet closed by back", g.locator("#sheet.on").count() == 0)
    g.click("[data-log]"); w(); g.click("#sheet .row"); w(); g.click("[data-mend]"); shot(); ck("parts ticked", g.evaluate("[...document.querySelectorAll('[name=part]:checked')].map(x=>x.value).join()") == "Ulei,Filtru ulei,Filtru polen")
    g.click(".ticks label:has([value='Filtru aer'])"); g.fill("[name=km]", "22000"); g.fill("[name=date]", "2026-10-02"); g.click("#sheet form .btn"); w(); w(); x = D(); ck("service corrected", (x["work"][0]["note"], x["work"][0]["km"], x["work"][0]["date"]) == ("Ulei, Filtru ulei, Filtru aer, Filtru polen", 22000, "2026-10-02"), x["work"][0]); g.evaluate("pistonel.back()"); w()
    t = g.inner_text(".slab.rev .due"); ck("next one follows", "280" in t and "32.000 km" in t, t.replace("\n", " "))
    ck("reminder follows", any(r["service"] and r["date"] == "2027-10-02" for r in json.loads(g.evaluate("sessionStorage.d"))["reminders"]))
    b.close()
