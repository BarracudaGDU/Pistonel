"""titluri.py <html> <outdir> <w> <h> <light|dark>: no photo or PDF covers the title of its card on Date, in any mix of up to three, for a car's document and for the driver's."""
import itertools, json, pathlib, sys
from playwright.sync_api import sync_playwright
from PIL import Image
src, out, w, h, sch = sys.argv[1], pathlib.Path(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), sys.argv[5]
out.mkdir(exist_ok=True, parents=True); H = open(src).read(); PIC = pathlib.Path(__file__).parent.parent / "ui/picto"
im = Image.new("RGB", (900, 1200), (120, 92, 66)); c = Image.open(PIC / "permis.webp").convert("RGBA").crop((8, 45, 252, 215)).resize((860, 599)); im.paste(c, (20, 300), c); im.save(out / "poza.jpg"); JPG = (out / "poza.jpg").read_bytes()
MIXES = [m for n in (1, 2, 3) for m in itertools.product("fp", repeat=n)]
def one(cat, k): return {"cat": cat, "src": "/poze/a.jpg", "w": -1} if k == "f" else {"cat": cat, "src": "/poze/a.pdf", "pdf": True, "name": "permis.pdf", "size": 90000, "w": -1}
def data(m): return {"version": 1, "me": {"last": None}, "cars": [{"id": "a", "name": "Golf", "plate": "B 1 AAA", "km": 0, "step": 0, "facts": [], "docs": [{"end": None, "len": 365, "cost": 0, "firm": "", "seen": "", "hist": []}] * 3, "work": [], "photos": [one("Talon", k) for k in m] + [one("RCA", k) for k in m]}], "driver": [{x: y for x, y in one("Permis", k).items() if x != "w"} for k in m]}
LOOK = """()=>[...document.querySelectorAll('.cat')].flatMap(c=>{const t=c.querySelector('b').getBoundingClientRect(),r=c.getBoundingClientRect();return [...c.querySelectorAll('.papers > *')].flatMap(e=>{const q=e.getBoundingClientRect(),o=[];if(q.top<t.bottom-1&&q.left<t.right&&q.right>t.left||q.top<t.top+2)o.push('over the title');const own=c.querySelector('.own');if(own&&(q.left<r.left-1||q.right>r.right+1||q.bottom>r.bottom+1))o.push('out of the card');return o.map(x=>c.querySelector('b').textContent+': '+x+' '+Math.round(t.bottom-q.top))})})"""
bad, tiles = 0, []
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    g = b.new_page(viewport={"width": w, "height": h}, reduced_motion="reduce", color_scheme=sch, locale="ro-RO"); g.set_default_timeout(5000); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script("window.Telefon={top:()=>31,corner:()=>false,load:()=>sessionStorage.d||'',save(s){return true},night:()=>%s,bars(){},clean(){},askNotify(){},saveFile(){return 'x.jpg'}}" % ("true" if sch == "dark" else "false"))
    g.route("**/*", lambda r: r.fulfill(body=JPG, content_type="image/jpeg") if r.request.url.endswith(".jpg") else r.fulfill(body=H if r.request.url.endswith("/") else "", content_type="text/html")); g.goto("https://x.test/"); g.evaluate("localStorage.ghid='gata'")
    for m in MIXES:
        g.evaluate("s=>{sessionStorage.d=s}", json.dumps(data(m))); g.reload(); g.click("[data-car='0']"); g.click(".panel[data-go='Date']"); g.wait_for_timeout(200)
        q = g.evaluate(LOOK); bad += len(q); print("ok  " if not q else "FAIL", "".join(m), q or "")
        f = out / f"{''.join(m)}.png"; g.screenshot(path=str(f)); tiles.append(Image.open(f).convert("RGB").crop((0, 90, w, 480)))
        if m in (("p",), ("f", "p"), ("p", "p", "f")):
            g.locator(".cat", has_text="Permis").click(); g.wait_for_timeout(250); g.screenshot(path=str(out / f"{''.join(m)}-panou.png"))
s = Image.new("RGB", (7 * (w + 6), 2 * 396)); [s.paste(t, ((i % 7) * (w + 6), (i // 7) * 396)) for i, t in enumerate(tiles)]; s.save(out / "toate.png")
print("bad", bad); sys.exit(bad > 0)
