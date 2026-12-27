"""The app's page in a browser, with a stand-in for the phone's side."""
from playwright.sync_api import sync_playwright
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import sys, json, base64, pathlib, datetime, subprocess
w, h, sch, part = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3], sys.argv[4]; O = f"/tmp/a1-{part}-{sch}"; fs = []
UI = pathlib.Path("/home/claude/ap/ui"); OCR = pathlib.Path("/home/claude/ap/ocr"); HOST = "https://appassets.androidplatform.net"
MOCK = """window.T={files:{},log:[]};window.Telefon={top:()=>31,corner:()=>false,load:()=>sessionStorage.data||"",save(s){JSON.parse(s);sessionStorage.data=s;return true},saveFile(b,e){const n="f"+Object.keys(T.files).length+Date.now()+"."+e;T.files[n]=b;window.__put(n,b);return n},openFile:(n,t)=>T.log.push(["open",n,t]),openSite:(u,c)=>T.log.push(["site",u,c]),night:()=>%s,bars:d=>T.log.push(["bars",d]),askNotify:()=>T.log.push(["ask"]),google:a=>{T.log.push(["google",a]);setTimeout(()=>window.G&&G(a),50)},exportCopy:n=>T.log.push(["export",n]),importCopy:()=>T.log.push(["import"]),clean:n=>T.log.push(["clean",n])};""" % ("true" if sch == "dark" else "false")
files = {}
def serve(route):
    u = route.request.url[len(HOST):].split("?")[0]
    if u in ("/", "/index.html"): return route.fulfill(body=(UI / "index.html").read_bytes(), content_type="text/html")
    if u.startswith("/ocr/"): n = u[5:].replace("ron.bin", "ron.gz"); return route.fulfill(body=(OCR / n).read_bytes(), content_type="text/javascript" if n.endswith("js") else "application/octet-stream")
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
    g.click("[data-tongue=ro]"); g.wait_for_selector("#guide"); n = 0; seen = []
    while n < 60:
        g.wait_for_function("()=>{const q=document.querySelector('#guide:not(.bye)');return !q||(!q.hasAttribute('aria-busy')&&q.querySelector('button[data-gnext]'))}", timeout=12000)
        if not g.locator("#guide:not(.bye)").count(): break
        n += 1; g.wait_for_timeout(100); seen.append(ev("document.querySelector('.tip8:not([data-old]) h2').textContent"))
        r = ev("(()=>{const c=document.querySelector('.tip8:not([data-old])').getBoundingClientRect();return c.top>=0&&c.bottom<=innerHeight&&c.right<=innerWidth})()")
        if not r: print("OFF SCREEN", seen[-1])
        if n % 4 == 1: shot(0)
        g.click(".tip8:not([data-old]) button[data-gnext]"); g.wait_for_timeout(60)
    shot(1200); print("steps", n, seen); print("own cars", len(data().get("cars", [])), "ghid", ev("localStorage.ghid"), "| inert", ev("document.querySelector('#app').inert"), "| sheet:", g.inner_text("#sheet")[:60].replace("\n", " / "))
    c.close()
subprocess.run(["montage", *fs, "-tile", "10x", "-geometry", "390x+5+5", "-background", "#777", O + ".jpg"])
