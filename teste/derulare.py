# Each page of a car, scrolled step by step under its header: derulare.py <html> <outdir> <w> <h> <light|dark>
# Prints the cards one can see through; keeps a sheet with all the moments.
import json, sys, pathlib, re
from playwright.sync_api import sync_playwright
from PIL import Image
src, out, w, h, sch = sys.argv[1], pathlib.Path(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), sys.argv[5]
out.mkdir(exist_ok=True, parents=True); H = open(src).read()
cap = (pathlib.Path(__file__).parent / "cap.py").read_text(); ns = {}
exec("import datetime\n" + cap[cap.index("def d(n)"):cap.index("DATA =")], ns)
D = {"version": 1, "me": {"last": None}, "cars": [ns["FULL"]]}
SEE = """()=>[...document.querySelectorAll('.page :is(button,label,.box,.slab,.cat,.hist)')].filter(e=>e.getBoundingClientRect().width&&!e.closest('.box *,.slab *,.cat *,.lines9 *,.years *')).filter(e=>{const c=getComputedStyle(e),m=c.backgroundColor.match(/[\\d.]+/g).map(Number);return c.backgroundImage==='none'&&(m[3]??1)<1}).map(e=>e.className+' '+e.textContent.trim().slice(0,24))"""
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    g = b.new_page(viewport={"width": w, "height": h}, reduced_motion="reduce", color_scheme=sch, locale="ro-RO"); g.set_default_timeout(5000); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script("window.Telefon={top:()=>31,corner:()=>false,load:()=>sessionStorage.d||'',save(s){sessionStorage.d=s;return true},night:()=>%s,bars(){},clean(){},askNotify(){},saveFile(){return 'x.jpg'}};Date=class extends Date{constructor(...a){a.length?super(...a):super(2026,11,26,12)}static now(){return +new Date(2026,11,26,12)}}" % ("true" if sch == "dark" else "false"))
    g.route("**/*", lambda r: r.fulfill(body=H if r.request.url.endswith("/") else "", content_type="text/html")); g.goto("https://x.test/")
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata'}", json.dumps(D)); g.reload(); g.wait_for_timeout(300); g.click("[data-car='0']"); g.wait_for_timeout(300); bad = 0
    for name in ("Date", "Acte", "Service", "Costuri"):
        g.click(f".panel[data-go='{name}']"); g.wait_for_timeout(300); l = g.evaluate(SEE); print(name, "see-through:", l or "none"); bad += len(l)
        y, shots = 0, []
        while True:
            g.evaluate("y=>document.querySelector('.page').scrollTo(0,y)", y); g.wait_for_timeout(60); f = out / f"{name}-{y}.png"; g.screenshot(path=str(f)); shots.append(Image.open(f))
            if y >= g.evaluate("(()=>{const e=document.querySelector('.page');return e.scrollHeight-e.clientHeight})()"): break
            y += 60
        s = Image.new("RGB", (len(shots) * (w + 8), h)); [s.paste(im, (i * (w + 8), 0)) for i, im in enumerate(shots)]; s.save(out / f"{name}.png"); g.evaluate("pistonel.back()"); g.wait_for_timeout(200)
    sys.exit(bad > 0)
