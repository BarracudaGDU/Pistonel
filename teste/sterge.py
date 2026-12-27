# Deleting a car with everything about it: sterge.py <html> <w> <h> <light|dark>
import json, sys, datetime
from playwright.sync_api import sync_playwright
src = open(__file__.replace("sterge.py", "fn.py")).read(); exec(src[:src.index('with sync_playwright')])
W, HH, sch = int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
d = lambda e: {"end": e, "len": 365, "cost": 100, "firm": "", "seen": "", "hist": []}
car = lambda i, name, n, ph: {"id": i, "name": name, "plate": f"B 1{n} AAA", "km": 1000, "step": 10000, "facts": [["Culoare", "Gri"]], "docs": [d("2027-05-10"), d("2027-01-05"), NONE],
    "work": [{"date": "2026-11-02", "kind": "Revizie", "km": 1000, "cost": 500, "shop": "", "note": ""}, {"date": "2026-03-02", "kind": "Frâne", "km": 900, "cost": 700, "shop": "", "note": ""}],
    "photos": [{"cat": "Talon", "src": f"/poze/{p}.jpg", "w": -1} for p in ph]}
S["cars"] = [car("a", "Golf", 1, ["a1", "a2"]), car("b", "Volkswagen <Golf> Variant Comfortline", 2, ["b1"]), car("c", "Logan", 3, ["c1"])]
M = MOCK.replace("clean(){}", "clean(n){(window.C||=[]).push(JSON.parse(n))},forget(){window.F=(window.F||0)+1},exportCopy(){window.X=1}").replace("night:()=>false", "night:()=>" + ("true" if sch == "dark" else "false")).replace("top:()=>0", "top:()=>31")
def run(b, calm):
    g = b.new_page(viewport={"width": W, "height": HH}, reduced_motion="reduce" if calm else "no-preference", device_scale_factor=2); g.set_default_timeout(4000); g.on("pageerror", lambda e: print("ERR", e))
    PX = bytes.fromhex("ffd8ffe000104a46494600010100000100010000ffd9")
    g.add_init_script(M); g.route("**/*", lambda r: r.fulfill(body=PX, content_type="image/jpeg") if "/poze/" in r.request.url else r.fulfill(body=H, content_type="text/html")); g.goto("https://x.test/")
    D = lambda: json.loads(g.evaluate("sessionStorage.d")); w = g.wait_for_timeout; n = [0]; tag = f"{sch}-{'c' if calm else 'm'}"
    def shot(): g.screenshot(path=f"/tmp/del-{W}-{tag}-{n[0]}.png"); n[0] += 1
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(S)); g.reload(); w(500 if calm else 2600)
    g.click("[data-car='1']"); w(400 if calm else 3000); shot(); g.click(".over [data-wipe]"); w(600); shot()
    t = g.inner_text("#sheet"); ck(tag + " says what goes", all(x in t for x in ("Volkswagen <Golf> Variant Comfortline", "RCA", "ITP", "2 lucrări", "1 document")) and "Rovinietă" not in t, t.replace("\n", " | "))
    ck(tag + " nothing wide", g.evaluate("document.querySelector('#sheet').scrollWidth<=innerWidth&&[...document.querySelectorAll('.over *:not(.give > i)')].every(e=>e.getBoundingClientRect().right<=innerWidth+1)"))
    g.click("#sheet [data-later]"); w(500); ck(tag + " giving up changes nothing", len(D()["cars"]) == 3 and g.locator(".over").count() == 1 and g.evaluate("!window.F"))
    g.click(".over [data-wipe]"); w(500); g.click("#sheet [data-uncar]")
    if not calm:
        for _ in range(4): shot(); w(120)
    w(1500); shot(); x = D()
    ck(tag + " only that car is gone", [c["id"] for c in x["cars"]] == ["a", "c"] and [e.split("\n")[0] for e in g.locator(".car").all_inner_texts()] == ["Golf", "Logan"], g.locator(".car").all_inner_texts())
    ck(tag + " no reminders left", not any(r["id"].startswith("b-") for r in x["reminders"]) and any(r["id"].startswith("c-") for r in x["reminders"]))
    ck(tag + " its files are removed, the others stay", g.evaluate("window.C.at(-1)") == ["a1.jpg", "a2.jpg", "c1.jpg"] and g.evaluate("window.F") == 1, g.evaluate("window.C"))
    g.click("[data-car='1']"); w(400 if calm else 3000); ck(tag + " the next card opens its own car", "Logan" in g.inner_text(".over .bar"))
    g.click(".panel[data-go='Date']"); w(900); g.click("[data-editcar]"); w(500); g.click("#sheet [data-wipe]"); w(500); ck(tag + " also from its data", "Ștergi Logan" in g.inner_text("#sheet h2")); g.click("#sheet [data-uncar]"); w(1500)
    g.click("[data-car='0']"); w(400 if calm else 3000); g.click(".over [data-wipe]"); w(500); g.click("#sheet [data-uncar]"); w(1500); shot()
    ck(tag + " the last one leaves an empty list", D()["cars"] == [] and "Nicio mașină încă" in g.inner_text(".garage") and g.evaluate("window.C.at(-1).length") == 0)
    # the phone could not write: the files must stay
    g.evaluate("s=>{sessionStorage.d=s}", json.dumps(S)); g.reload(); w(500 if calm else 2600); g.click("[data-car='0']"); w(400 if calm else 3000); g.evaluate("Telefon.save=()=>false;window.C=[];window.F=0"); g.click(".over [data-wipe]"); w(500); g.click("#sheet [data-uncar]"); w(1500)
    ck(tag + " not saved, so nothing is removed", g.evaluate("[C.length,F].join()") == "0,0" and "Nu am putut salva" in g.inner_text("#sheet") and g.locator(".over").count() == 1)
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SHELL, args=['--no-sandbox']); run(b, True); run(b, False); b.close()
