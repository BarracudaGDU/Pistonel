"""contrast.py <html> <light|dark> <full|odd>: the contrast of every written word against what is painted behind it, on every main page; lists what is under 4.5."""
import io, json, pathlib, sys, datetime
from playwright.sync_api import sync_playwright
from PIL import Image
src, sch, kind = sys.argv[1:4]
cap = pathlib.Path(__file__).with_name("cap.py").read_text()
ns = {"datetime": datetime}
exec(cap[cap.index("def d(n)"):cap.index("DATA =")], ns)
DATA = {"version": 1, "me": {"last": None}, "cars": [ns["FULL"]] if kind == "full" else ns["ODD"]}
PAGE = open(src).read()
SH = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
WORDS = """()=>{const o=[],w=document.createTreeWalker(document.body,4);let n;const top=document.querySelector('#sheet.on');while(n=w.nextNode()){if(!n.data.trim())continue;const e=n.parentElement;if(!e||e.closest('script,style,[hidden],.film,.photo,.paper')||top&&!top.contains(e))continue;const r=document.createRange();r.selectNodeContents(n);const b=r.getBoundingClientRect(),c=getComputedStyle(e);if(b.width<3||c.visibility=='hidden'||b.bottom>innerHeight||b.top<0)continue;const h=document.elementFromPoint(b.x+b.width/2,b.y+b.height/2);if(!h||!(e.contains(h)||h.contains(e)))continue;let op=1;for(let p=e;p;p=p.parentElement)op*=+getComputedStyle(p).opacity;o.push([n.data.trim().slice(0,30),b.x,b.y,b.width,b.height,c.color,op,parseFloat(c.fontSize),e.className||e.tagName])}return o}"""


def lum(c):
    v = [x / 255 / 12.92 if x / 255 <= .03928 else ((x / 255 + .055) / 1.055) ** 2.4 for x in c]
    return .2126 * v[0] + .7152 * v[1] + .0722 * v[2]


low, seen = {}, 0
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SH, args=["--no-sandbox"])
    g = b.new_page(viewport={"width": 390, "height": 844}, reduced_motion="reduce", color_scheme=sch)
    g.set_default_timeout(5000)
    g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script("window.Telefon={siteOpen(){},sitePlace(){},siteRun(){},siteClose(){},top:()=>31,corner:()=>false,load:()=>sessionStorage.d||'',save(s){sessionStorage.d=s;return true},night:()=>%s,bars(){},clean(){},askNotify(){},openSite(){},openFile(){},exportCopy(){},importCopy(){},saveFile(){return 'x.jpg'}}" % ("true" if sch == "dark" else "false"))
    g.route("**/*", lambda r: r.fulfill(body=PAGE if r.request.url.endswith("/") else "", content_type="text/html"))
    g.goto("https://x.test/")
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='%s'}" % (sys.argv[4] if len(sys.argv) > 4 else 'ro'), json.dumps(DATA))
    g.reload()

    def look(name):
        global seen
        g.wait_for_timeout(250)
        words = g.evaluate(WORDS)
        tag = g.add_style_tag(content="*{color:transparent!important;text-shadow:none!important;-webkit-text-fill-color:transparent!important;transition:none!important}")
        g.wait_for_timeout(80)
        im = Image.open(io.BytesIO(g.screenshot())).convert("RGB")
        tag.evaluate("e=>e.remove()")
        for t, x, y, w, h, col, op, fs, cls in words:
            v = [float(k) for k in col[col.index("(") + 1:-1].replace("/", ",").replace(" ", ",").split(",") if k] if col.startswith("rgb") else None
            if not v:
                continue
            a = (v[3] if len(v) > 3 else 1) * op
            seen += 1
            worst = 99
            for i in range(5):
                q = im.getpixel((min(389, max(0, int(x + w * (i + .5) / 5))), min(843, int(y + h / 2))))
                f = [k * a + z * (1 - a) for k, z in zip(v, q)]
                l1, l2 = sorted((lum(f), lum(q)), reverse=True)
                worst = min(worst, (l1 + .05) / (l2 + .05))
            if worst < (3 if fs >= 24 else 4.5):
                low.setdefault((cls, col), (round(worst, 2), name, t))

    esc = lambda: (g.evaluate("pistonel.back()"), g.wait_for_timeout(80))
    look("start")
    g.click("[data-setup]"); look("setari"); esc()
    g.click("[data-car='0']"); look("masina")
    g.click(".panel[data-go='Service']"); look("service")
    for q in ("log", "fixlog"):
        g.click(f"[data-{q}]"); g.click("#sheet .row >> nth=0"); look(q); esc()
    g.click("[data-add='rev']"); look("rev1"); g.fill("[name=km]", "1300000"); g.click("#sheet form > .btn"); look("rev2"); g.click("#sheet form > .btn"); look("rev3"); esc()
    g.click("[data-add='fix']"); look("rep"); esc(); esc()
    g.click(".panel[data-go='Acte']"); g.click("[data-sel] >> nth=0"); look("acte")
    g.click(".open9 [data-amend]"); look("modifica"); esc()
    g.click("[data-actlog]"); look("actlog"); esc(); esc()
    g.click(".panel[data-go='Costuri']"); look("costuri"); g.click(".yrow >> nth=0"); look("an"); esc(); esc()
    g.click(".panel[data-go='Date']"); look("date"); g.click("[data-shoot]"); look("foto"); esc()
    b.close()
print(sch, kind, seen, "words;", len(low), "kinds under the limit")
for k, v in sorted(low.items(), key=lambda x: x[1][0]):
    print("  ", v, k)
