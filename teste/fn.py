# The smaller repairs, each in the running page.
import json, sys, datetime
from playwright.sync_api import sync_playwright
H = open(sys.argv[1]).read()
NONE = {"end": None, "len": 365, "cost": 0, "firm": "", "seen": "", "hist": []}
S = {"version": 1, "me": {"last": None}, "cars": [{"id": "a", "name": "Golf", "plate": "B 1 AAA", "km": 1000, "step": 10000, "facts": [],
     "docs": [{"end": "2027-01-10", "len": 365, "cost": 180, "firm": "", "seen": "", "hist": []}, {"end": "2027-01-20", "len": 30, "cost": 28, "firm": "", "seen": "", "hist": []}, NONE, NONE],
     "work": [{"date": "2026-11-02", "kind": "Revizie", "km": 1000, "cost": 500, "shop": "", "note": ""}], "photos": []}]}
SHELL = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
MOCK = "window.Telefon={top:()=>0,corner:()=>false,load:()=>sessionStorage.d||'',save(s){sessionStorage.d=s;return true},night:()=>false,bars(){},clean(){},askNotify(){},saveFile(){return ''}}"
def ck(n, ok, x=""): print("ok  " if ok else "FAIL", n, x)
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SHELL, args=['--no-sandbox'])
    g = b.new_page(viewport={"width": 390, "height": 844}, reduced_motion="reduce"); g.set_default_timeout(4000); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script(MOCK); g.route("**/*", lambda r: r.fulfill(body=H, content_type="text/html")); g.clock.install(time=datetime.datetime(2026, 12, 26, 12, 0)); g.goto("https://x.test/")
    def w(n=1500): g.clock.run_for(n)
    def D(): return json.loads(g.evaluate("sessionStorage.d"))["cars"][0]
    def back(): g.evaluate("pistonel.back()"); w()
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(S)); g.reload(); w()
    g.click("[data-car='0']"); w(); g.click(".panel[data-go='Acte']"); w(); g.click("[data-sel='1']"); w(); g.click(".open9 [data-renew]"); w()
    g.fill("[name=cost]", "1.240,50"); g.fill("[name=end]", "2027-02-19"); g.click("#sheet form > .btn"); w(); w()
    x = D()["docs"][1]; ck("cost with decimals", x["cost"] == 1240, x["cost"]); ck("old one keeps its length", x["hist"][0][:4] == ["2027-01-20", 28, "", 30], x["hist"])
    g.click("[data-actlog]"); w(); t = g.inner_text("#sheet"); ck("30 day document is paid 30 days before", "21 dec" in t, [l for l in t.split("\n") if "dec" in l]); back()
    if not g.locator(".open9").count(): g.click("[data-sel='1']"); w()
    g.click(".open9 [data-amend]"); w(); g.click("[data-undoc]"); g.click("[data-undoc]"); w(); x = D()["docs"][1]; ck("deleting brings back the one before", (x["end"], x["len"], x["cost"]) == ("2027-01-20", 30, 28), x); back()
    g.click(".panel[data-go='Service']"); w(); t = g.inner_text(".slab.rev .due em"); ck("next at 11.000 km", "11.000 km" in t, t)
    g.click("[data-add='fix']"); w(); g.fill("[name=cost]", "940,5"); g.fill("[name=km]", "999999"); g.click("#sheet form > .btn"); w(); w(); ck("mistyped mileage is in", D()["km"] == 999999); ck("cost 940", D()["work"][0]["cost"] == 940, D()["work"][0]["cost"])
    g.click("[data-fixlog]"); w(); g.click("#sheet .row"); w(); g.click("[data-del]"); g.click("[data-del]"); w(); ck("and leaves with its repair", D()["km"] == 1000, D()["km"])
    b.close()
