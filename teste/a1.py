"""The app's page in a browser, with a stand-in for the phone's side."""
from playwright.sync_api import sync_playwright
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import sys, json, base64, pathlib, datetime, subprocess
w, h, sch, part = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3], sys.argv[4]; O = f"/tmp/a1-{part}-{sch}"; fs = []
UI = pathlib.Path("/home/claude/ap/ui"); OCR = pathlib.Path("/home/claude/ap/ocr"); HOST = "https://appassets.androidplatform.net"
MOCK = """window.T={files:{},log:[]};window.Telefon={siteOpen(u){T.log.push(["site",u])},sitePlace(){},siteRun(){},siteClose(){},load:()=>sessionStorage.data||"",save(s){JSON.parse(s);sessionStorage.data=s;return true},saveFile(b,e){const n="f"+Object.keys(T.files).length+Date.now()+"."+e;T.files[n]=b;window.__put(n,b);return n},openFile:(n,t)=>T.log.push(["open",n,t]),openSite:(u,c)=>T.log.push(["site",u,c]),night:()=>%s,top:()=>31,bars:d=>T.log.push(["bars",d]),askNotify:()=>T.log.push(["ask"]),google:a=>{T.log.push(["google",a]);setTimeout(()=>window.G&&G(a),50)},exportCopy:n=>T.log.push(["export",n]),importCopy:()=>T.log.push(["import"]),clean:n=>T.log.push(["clean",n])};""" % ("true" if sch == "dark" else "false")
files = {}
def serve(route):
    u = route.request.url[len(HOST):].split("?")[0]
    if u in ("/", "/index.html"): return route.fulfill(body=(UI / "index.html").read_bytes(), content_type="text/html")
    if u.startswith("/ocr/"): n = u[5:]; return route.fulfill(body=(OCR / n).read_bytes(), content_type="text/javascript" if n.endswith("js") else "application/octet-stream")
    if u.startswith("/poze/") and u[6:] in files: return route.fulfill(body=files[u[6:]], content_type="image/jpeg")
    print("404", u); route.fulfill(status=404)
def talon(p):
    im = Image.new("RGB", (1500, 1050), "#e9efe6"); d = ImageDraw.Draw(im); f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 30); b = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 36)
    d.text((60, 40), "ROMÂNIA   CERTIFICAT DE ÎNMATRICULARE", font=b, fill="#222")
    L = [("A", "B 123 XYZ"), ("B", "14.05.2010"), ("D.1", "VOLKSWAGEN"), ("D.2", "1K / ABCDEF01"), ("D.3", "GOLF VARIANT"), ("E", "WVWZZZ1KZAW000001"), ("P.1", "1968"), ("P.2", "103"), ("P.3", "MOTORINA"), ("R", "GRI"), ("X", "K123456"), ("G", "1571")]
    for i, (c, v) in enumerate(L): d.text((60 + 720 * (i // 6), 160 + 130 * (i % 6)), c, font=f, fill="#456"); d.text((170 + 720 * (i // 6), 154 + 130 * (i % 6)), v, font=b, fill="#111")
    im.rotate(1.2, fillcolor="#7d7468").filter(ImageFilter.GaussianBlur(.8)).save(p, quality=85)
def iso(n): return (datetime.date.today() + datetime.timedelta(n)).isoformat()
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    c = b.new_context(viewport={"width": w, "height": h}, device_scale_factor=2, color_scheme=sch); g = c.new_page(); g.set_default_timeout(8000); ev = g.evaluate
    g.on("pageerror", lambda e: print("ERR", e)); g.on("console", lambda m: m.type == "error" and print("LOG", m.text)); g.expose_function("__put", lambda n, x: files.__setitem__(n, base64.b64decode(x)) or None); g.add_init_script(MOCK); g.route("**/*", serve)
    def shot(t=700): g.wait_for_timeout(t); f = f"{O}-{len(fs):02}.png"; g.screenshot(path=f); fs.append(f)
    data = lambda: json.loads(ev("sessionStorage.data||'{}'"))
    g.goto(HOST + "/index.html"); g.wait_for_timeout(2600)
    if part == "car":
        shot(0); g.click("[data-tongue=ro]"); g.wait_for_selector("#guide [data-gnext]"); g.wait_for_timeout(700); shot(); print("saved while the guide runs:", len(data()["cars"]), "cars"); g.click("[data-gskip]"); shot(1100)
        g.click("[data-newcar]"); shot(); talon("/tmp/talon.jpg")
        g.set_input_files("[data-talon]", "/tmp/talon.jpg"); g.wait_for_selector(".read", timeout=45000); shot(1200); print("talon:", ev("[...document.querySelectorAll('.read input')].map(i=>i.value)"))
        g.click("#sheet .btn"); shot(2200); x = data()["cars"][0]; print(x["name"], x["plate"], x["facts"], x["photos"])
        g.wait_for_timeout(900); g.click("[data-later]"); g.wait_for_timeout(500); g.click("[data-car='0']"); shot(2600); g.click(".panel[data-go='Acte']"); shot(1200)
        for i, n, cost in ((1, 12, "940"), (0, 400, "180"), (2, -3, "250")):
            if not g.locator(f".line9.open9 [data-renew='{i}']").count(): g.click(f"[data-sel='{i}']"); g.wait_for_timeout(600)
            g.click(f"[data-renew='{i}']"); g.wait_for_timeout(500); g.fill("[name=end]", iso(n)); g.fill("[name=cost]", cost)
            if i == 1: shot(300)
            g.click("#sheet .btn"); g.wait_for_timeout(1500)
        shot(600); print("docs", [(d["end"], d["cost"], d["len"]) for d in data()["cars"][0]["docs"]]); print("reminders", data()["reminders"])
        g.click("[data-check]"); g.wait_for_timeout(700); shot(400); print("site", g.inner_text("#site header").split("\n")); g.click("#site [data-back]"); g.wait_for_timeout(500)
        if not g.locator(".line9.open9 [data-amend='1']").count(): g.click("[data-sel='1']"); g.wait_for_timeout(600)
        g.click("[data-amend='1']"); shot(600); g.fill("[name=end]", iso(20)); g.click("#sheet .btn"); g.wait_for_timeout(1500); d = data()["cars"][0]["docs"][1]; print("amended", d["end"] == iso(20), "hist", len(d["hist"])); g.click("[data-renew='1']"); g.wait_for_timeout(500); print("renew suggests", g.input_value("[name=end]") == iso(385)); g.click("#sheet .btn"); g.wait_for_timeout(1500); d = data()["cars"][0]["docs"][1]; print("renewed", d["end"] == iso(385), d["hist"]); shot(300)
        ev("pistonel.back()"); g.wait_for_timeout(900); ev("pistonel.back()"); g.wait_for_timeout(1500); print("back out:", ev("pistonel.back()")); shot(300)
    else:
        seed = {"version": 1, "me": {"last": None}, "cars": [{"id": "a1", "name": "Golf 6", "plate": "B 123 XYZ", "km": 0, "step": 0, "facts": [], "docs": [{"end": None, "len": 365, "cost": 0, "firm": "", "seen": "", "hist": []}] * 4, "work": [], "photos": []}]}
        g.evaluate("s=>{sessionStorage.data=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(seed)); g.reload(); shot(2600); g.click("[data-car='0']"); shot(2600); g.click(".panel[data-go='Service']"); shot(1000)
        g.click("[data-add='rev']"); g.wait_for_timeout(600); g.fill("[name=km]", "214860"); g.click("#sheet .btn"); g.wait_for_timeout(500); g.click("#sheet .btn"); g.wait_for_timeout(500); g.fill("[name=cost]", "780"); pathlib.Path("/tmp/f.pdf").write_bytes(b"%PDF-1.4 test"); talon("/tmp/talon2.jpg"); g.set_input_files("[multiple][data-bag]", ["/tmp/f.pdf", "/tmp/talon2.jpg"]); g.wait_for_timeout(1200); shot(0); g.click("#sheet form > .btn"); g.wait_for_timeout(1600); shot(300)
        g.click("[data-add='fix']"); g.wait_for_timeout(600); g.click(".seg label:nth-of-type(2)"); g.fill("[name=date]", iso(-400)); g.fill("[name=cost]", "1240"); g.click("#sheet form > .btn"); g.wait_for_timeout(1700); shot(); ev("pistonel.back()"); g.wait_for_timeout(600)
        x = data()["cars"][0]; print("work", [(q["date"], q["kind"], q["km"], q["cost"]) for q in x["work"]], "photos", [(q["cat"], q["src"][-4:], q["w"]) for q in x["photos"]], "step", x["step"])
        ev("pistonel.back()"); g.wait_for_timeout(900); g.click(".panel[data-go='Date']"); shot(1000); g.click("[data-cats].cat"); g.wait_for_timeout(500); g.click("#sheet .item9"); shot(700); g.click("[data-show]"); print([l for l in ev("T.log") if l[0] == "open"]); g.click("[data-unphoto]"); g.wait_for_timeout(200); print("after one press", len(data()["cars"][0]["photos"])); g.click("[data-unphoto]"); g.wait_for_timeout(600); print("after two", len(data()["cars"][0]["photos"]))
        g.click("[data-editcar]"); g.wait_for_timeout(500); g.fill("[name=x0]", "WVWZZZ1KZAW000001"); shot(300); g.click("#sheet form > .btn"); g.wait_for_timeout(1500); shot(300); g.reload(); g.wait_for_timeout(2600); y = data()["cars"][0]; print("facts", y["facts"], "same after reload", y["work"] == data()["cars"][0]["work"])
        g.click("[data-car='0']"); g.wait_for_timeout(2200); g.click(".panel[data-go='Costuri']"); shot(1200); ev("pistonel.back()"); g.wait_for_timeout(900); ev("pistonel.back()"); g.wait_for_timeout(1400)
        # copies
        g.click("[data-setup]"); shot(600); full0 = ev("sessionStorage.data"); g.click("[data-export]"); ev("pistonel.copied({act:'export',ok:true})"); shot(900); print("log", ev("T.log")[-1], "me", data()["me"], "dirty", data()["dirty"]); ev("pistonel.back()"); shot(600); ev("pistonel.back()"); g.wait_for_timeout(700)
        g.click("[data-car='0']"); g.wait_for_timeout(2200); g.click(".panel[data-go='Date']"); g.wait_for_timeout(900); g.click("[data-editcar]"); g.wait_for_timeout(500); g.click("#sheet [data-wipe]"); g.wait_for_timeout(500); g.click("[data-uncar]"); shot(1500); print("cars", len(data()["cars"])); g.click("[data-setup]"); shot(600); g.click("[data-import]"); shot(500); g.click("[data-pickcopy]"); ev("s=>{sessionStorage.data=s;pistonel.copied({act:'import',ok:true})}", full0); shot(1200); print("brought back", len(data()["cars"]), data()["me"]["last"] is not None, data()["dirty"])
        ev("()=>{sessionStorage.removeItem('data')}"); g.reload(); g.wait_for_timeout(2600); g.click("[data-tongue=ro]"); g.wait_for_timeout(1200); g.click("[data-setup]"); g.wait_for_timeout(700); g.click("[data-import]"); shot(600); g.click("[data-pickcopy]"); ev("pistonel.copied({act:'import',ok:false})"); shot(800); ev("pistonel.back()"); g.wait_for_timeout(500); g.click("[data-import]"); g.wait_for_timeout(500); ev("s=>{sessionStorage.data=s;pistonel.copied({act:'import',ok:true})}", full0); g.wait_for_timeout(900); ev("pistonel.back()"); shot(900); print("new phone", len(data()["cars"]), g.locator(".car").count())
        old = json.loads(full0); old["me"] = {"name": "ana", "mail": "x", "auto": True, "last": None}; ev("s=>{sessionStorage.data=s}", json.dumps(old)); g.reload(); g.wait_for_timeout(2300); print("from 1.0", g.locator(".car").count())
    print("over", ev("document.documentElement.scrollWidth-innerWidth")); b.close()
subprocess.run(["montage", *fs, "-tile", "9x", "-resize", "31%", "-geometry", "+5+5", "-background", "#777", O + ".jpg"])
