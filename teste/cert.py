# The certificate's number, from the photo of the talon to the vignette's form: cert.py <w> <h> <light|dark>. Invented data.
import sys, json, base64, random
from playwright.sync_api import sync_playwright
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import pathlib
ROOT = pathlib.Path(__file__).resolve().parent.parent; HOST = "https://appassets.androidplatform.net"
W, HH, sch = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
src = (ROOT / "teste/site.py").read_text(); PHONE = src[src.index('PHONE = """') + 11:]; PHONE = PHONE[:PHONE.index('"""')].replace("\n", "")
SHELL = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
F = "/usr/share/fonts/truetype/dejavu/"
bad = 0
def ck(n, ok, x=""):
    global bad; bad += not ok; print("ok  " if ok else "FAIL", n, x)
def talon(number):
    random.seed(4); im = Image.new("RGB", (1500, 1500), "#c3d5e4"); d = ImageDraw.Draw(im); b = ImageFont.truetype(F + "DejaVuSerif-Bold.ttf", 34); s = ImageFont.truetype(F + "DejaVuSans.ttf", 26); m = ImageFont.truetype(F + "DejaVuSansMono.ttf", 36)
    for _ in range(900): x, y = random.randrange(1500), random.randrange(1500); d.arc((x, y, x + 90, y + 40), 0, 200, fill="#b4c8da")
    for i, (c, v) in enumerate([("A", "B 123 XYZ"), ("B", "14.05.2010"), ("D.1", "VOLKSWAGEN"), ("D.3", "GOLF"), ("E", "WVWZZZ1KZAW000001"), ("P.1", "1968"), ("P.2", "103"), ("P.3", "MOTORINA"), ("X", "K123456"), ("C.3.3", "")]): d.text((80, 60 + 115 * i), c, font=s, fill="#4a5f8f"); d.text((230, 54 + 115 * i), v, font=b, fill="#222")
    if number: d.text((80, 1320), "Numărul certificatului:", font=s, fill="#4a5f8f"); d.text((430, 1312), number, font=m, fill="#50545c")
    p = "/tmp/cert-talon.jpg"; im.rotate(1.1, fillcolor="#222").filter(ImageFilter.GaussianBlur(.7)).save(p, quality=84); return open(p, "rb").read()
NUM = "C00412378M"; files = {"t.jpg": talon(NUM), "fara.jpg": talon("")}
NONE = {"end": None, "len": 365, "cost": 0, "firm": "", "seen": "", "hist": []}
def car(photo, facts=()): return {"version": 1, "me": {"last": None}, "cars": [{"id": "a", "name": "Golf", "plate": "B 1 AAA", "km": 0, "step": 0, "facts": [["Serie șasiu", "WVWZZZ1KZAW000001"], *facts], "docs": [NONE] * 3, "work": [], "photos": [{"cat": "Talon", "src": "/poze/" + photo, "w": -1}] if photo else []}]}
MOCK = "if(top===window){window.Telefon={" + PHONE + "top:()=>31,corner:()=>false,load:()=>sessionStorage.d||'',save(s){sessionStorage.d=s;return true},night:()=>" + ("true" if sch == "dark" else "false") + ",bars(){},clean(){},askNotify(){},saveFile(){return 't.jpg'}}}"
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SHELL, args=['--no-sandbox']); g = b.new_page(viewport={"width": W, "height": HH}, reduced_motion="reduce", device_scale_factor=2, color_scheme=sch); g.set_default_timeout(20000)
    g.on("pageerror", lambda e: print("ERR", e)); g.add_init_script(MOCK); w = g.wait_for_timeout
    def serve(r):
        u = r.request.url[len(HOST) + 1:]
        if u.startswith("ocr/"): n = u[4:].replace("ron.bin", "ron.gz"); return r.fulfill(body=(ROOT / "ocr" / n).read_bytes(), content_type="text/javascript" if n.endswith("js") else "application/octet-stream")
        if u.startswith("poze/"): return r.fulfill(body=files[u[5:]], content_type="image/jpeg")
        r.fulfill(body=(ROOT / f"teste/site/{u}.html").read_text() if u in ("etoll", "home", "rar") else (ROOT / "ui/index.html").read_text(), content_type="text/html")
    g.route("**/*", serve); g.goto(HOST + "/")
    D = lambda: json.loads(g.evaluate("sessionStorage.d"))["cars"][-1]; say = lambda: g.inner_text("#site footer p")
    form = lambda: next((f for f in g.frames if f.url.endswith("/etoll")), None)
    def start(s): g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(s)); g.reload(); w(500); g.click("[data-car='0']"); w(400); g.click(".panel[data-go='Acte']"); w(400); g.click("[data-sel='2']"); w(400); g.click(".open9 [data-checkone]"); w(1700)
    n = [0]
    def shot(): w(250); g.screenshot(path=f"/tmp/cert-{sch}-{W}-{n[0]}.png", animations="disabled"); n[0] += 1; ck("nothing wide", g.evaluate("document.documentElement.scrollWidth<=innerWidth"))
    start(car("t.jpg")); ck("says that it reads the talon", "Citesc numărul certificatului" in say(), say()); shot()
    try: form().wait_for_function("document.querySelector('#c').value", timeout=20000)
    except Exception: pass
    w(1500); ck("the car already added: number filled in from its photo", form().input_value("#c") == NUM, form().input_value("#c")); ck("kept with the car", ["Nr. certificat", NUM] in D()["facts"], D()["facts"]); ck("says to compare it", "certificat" in say() and "Compar" in say(), say()); ck("and under the site", NUM in g.inner_text(".keys9")); shot()
    form().fill("#c", "C00412379M"); form().click("#go"); w(1600); ck("the end, not the start, from the table", g.input_value("#site footer input") == "2027-08-19", g.input_value("#site footer input")); g.click("[data-siteok]"); w(500); ck("a correction on the site is kept", ["Nr. certificat", "C00412379M"] in D()["facts"], D()["facts"])
    start(car("fara.jpg")); g.wait_for_function("document.querySelector('#site footer p').textContent.includes('Scrie numărul')", timeout=30000); ck("not on the photo: asked for", form().input_value("#c") == ""); shot()
    start(car("", [["Serie certificat", NUM]])); ck("old name of the fact still works", form().input_value("#c") == NUM and D()["facts"][-1] == ["Nr. certificat", NUM], D()["facts"])
    g.evaluate("pistonel.back()"); w(400); g.evaluate("pistonel.back()"); w(500); g.evaluate("pistonel.back()"); w(500)
    g.click("[data-newcar]"); w(400); g.set_input_files("[data-talon]", "/tmp/cert-talon.jpg" if (open("/tmp/cert-talon.jpg", "wb").write(files["t.jpg"])) else ""); g.wait_for_selector(".read", timeout=45000); w(500)
    v = g.evaluate("[...document.querySelectorAll('.read input')].map(i=>i.value)"); ck("new car: in the form", v[-1] == NUM and len(v) == 11, v); g.evaluate("document.querySelector('#sheet').scrollTop=9999"); shot()
    g.click("#sheet form > .btn"); w(900); ck("new car: kept", ["Nr. certificat", NUM] in D()["facts"], D()["facts"])
    b.close()
sys.exit(1 if bad else 0)
