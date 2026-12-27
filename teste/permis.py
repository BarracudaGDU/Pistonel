"""permis.py <html> <outdir> <w> <h> <light|dark>: the driver's licence and the identity card, several photos at once, kept for every car; the photos are drawn here."""
import io, json, pathlib, sys
from playwright.sync_api import sync_playwright
from PIL import Image
src, out, w, h, sch = sys.argv[1], pathlib.Path(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), sys.argv[5]
out.mkdir(exist_ok=True, parents=True); H = open(src).read(); PIC = pathlib.Path(__file__).parent.parent / "ui/picto"
cap = (pathlib.Path(__file__).parent / "cap.py").read_text(); ns = {}
exec("import datetime\n" + cap[cap.index("def d(n)"):cap.index("DATA =")], ns)


def photo(name, size, wood):  # a card on a table, taken upright or on its side
    im = Image.new("RGB", size, wood); c = Image.open(PIC / f"{name}.webp").convert("RGBA").crop((8, 45, 252, 215)); q = min(size) * .96 / c.width
    c = c.resize((int(c.width * q), int(c.height * q))); im.paste(c, ((size[0] - c.width) // 2, (size[1] - c.height) // 2), c); b = io.BytesIO(); im.save(b, "JPEG", quality=85); return b.getvalue()


SHOTS = [photo("permis", (900, 1200), (120, 92, 66)), photo("permis", (1200, 900), (96, 74, 54)), photo("buletin", (900, 1200), (60, 66, 72))]
F = [{"name": f"p{i}.jpg", "mimeType": "image/jpeg", "buffer": b} for i, b in enumerate(SHOTS)]
A = {**ns["FULL"], "photos": [{"cat": "Carte de identitate", "w": -1}, {"cat": "Talon", "w": -1}]}
D = {"version": 1, "me": {"last": None}, "cars": [A, {**ns["ODD"][1]}]}
bad = 0
def ck(name, ok, more=""):
    global bad; bad += not ok; print("ok  " if ok else "FAIL", name, "" if ok else more)
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    g = b.new_page(viewport={"width": w, "height": h}, reduced_motion="reduce", color_scheme=sch, device_scale_factor=1.5, locale="ro-RO"); g.set_default_timeout(5000); g.on("pageerror", lambda e: ck("no error", False, e))
    g.add_init_script("window.N=+(sessionStorage.n||0);window.T=[];window.Telefon={top:()=>31,corner:()=>false,load:()=>sessionStorage.d||'',save(s){if(window.FULLDISK)return false;sessionStorage.d=s;return true},night:()=>%s,bars(){},clean(s){T.push(JSON.parse(s))},askNotify(){},openFile(n){T.push(n)},saveFile(){sessionStorage.n=++N;return 'p'+N+'.jpg'}}" % ("true" if sch == "dark" else "false"))
    def serve(r):
        u = r.request.url
        if "/poze/" in u: return r.fulfill(body=SHOTS[(int(u.split("/p")[-1][:-4]) - 1) % 3], content_type="image/jpeg")
        r.fulfill(body=H if u.endswith("/") else "", content_type="text/html")
    g.route("**/*", serve); g.goto("https://x.test/"); g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata'}", json.dumps(D)); g.reload(); g.wait_for_timeout(300)
    data = lambda: json.loads(g.evaluate("sessionStorage.d")); shot = lambda n: (g.wait_for_timeout(350), g.screenshot(path=str(out / f"{n}.png"), animations="disabled"))
    esc = lambda: (g.evaluate("pistonel.back()"), g.wait_for_timeout(250)); have = lambda s: g.locator(s).count()
    names = lambda s: g.evaluate("s=>[...document.querySelectorAll(s)].map(e=>e.innerText.replace(/\\s+/g,' ').trim())", s)
    ck("old name of the car's book is changed", [x["cat"] for x in data()["cars"][0]["photos"]] == ["Cartea mașinii", "Talon"], data()["cars"][0]["photos"])
    g.click("[data-car='0']"); g.click(".panel[data-go='Date']"); shot("1-gol"); ck("missing ones", names(".gaps label") == ["Permis", "Buletin", "RCA", "ITP", "Altele", "Facturi service"], names(".gaps label"))
    ck("every document takes several photos", have(".gaps input[multiple]") == 6)
    g.set_input_files(".gaps [data-cat='Permis']", F[:2]); shot("2-permis"); ck("two photos at once", len(data()["driver"]) == 2 and "Permis 2" in names(".cat"), names(".cat"))
    g.set_input_files(".gaps [data-cat='Buletin']", F[2:]); shot("3-buletin"); ck("identity card", [x["cat"] for x in data()["driver"]] == ["Permis", "Permis", "Buletin"])
    g.set_input_files(".gaps [data-cat='RCA']", F[:3]); g.wait_for_timeout(300); ck("the car's own go to the car", len(data()["cars"][0]["photos"]) == 5 and len(data()["driver"]) == 3)
    g.locator(".cat", has_text="Permis").click(); shot("4-permis-deschis"); ck("both are shown", have("#sheet .rack .shot") == 2)
    g.set_input_files("#sheet [data-cat='Permis']", F[:1]); shot("5-trei"); ck("one more", "Permis 3" in names(".cat"))
    g.locator(".cat", has_text="Permis").click(); g.click("#sheet .rack .shot >> nth=1"); shot("6-poza"); g.click("#sheet [data-show]"); ck("opens the right file", g.evaluate("T.at(-1)") == "p2.jpg", g.evaluate("T"))
    g.click("#sheet [data-unphoto]"); g.click("#sheet [data-unphoto]"); g.wait_for_timeout(300); ck("deletes the right one", [x["src"][-6:] for x in data()["driver"]] == ["p1.jpg", "p3.jpg", "p7.jpg"], data()["driver"]); ck("the car's stay", len(data()["cars"][0]["photos"]) == 5)
    g.set_input_files(".gaps [data-cat='ITP']", [F[0], {"name": "x.txt", "mimeType": "text/plain", "buffer": b"abc"}]); shot("7-fisier-gresit"); ck("the good one is kept, the other is named", "x.txt" in g.inner_text("#sheet") and any(x["cat"] == "ITP" for x in data()["cars"][0]["photos"])); esc()
    g.evaluate("document.querySelector('.page').scrollTo(0,1e5)"); shot("8-jos"); g.click("[data-shoot]"); shot("9-alege"); ck("eight kinds", have("#sheet .cats label") == 8); esc(); esc(); esc()
    g.click("[data-car='1']"); g.click(".panel[data-go='Date']"); shot("10-alta-masina"); ck("the other car shows them too", names(".cat") == ["Permis 2", "Buletin"], names(".cat")); esc()
    g.reload(); g.wait_for_timeout(300); ck("files are kept after a restart", {"p1.jpg", "p3.jpg", "p7.jpg"} <= set(g.evaluate("T")[0]), g.evaluate("T"))
    def wipe(i): g.click(f"[data-car='{i}']"); g.click(".bar [data-wipe]"); g.wait_for_timeout(300)
    wipe(0); ck("not named while another car stays", "Permis și buletin" not in g.inner_text("#sheet")); g.click("#sheet [data-uncar]"); g.wait_for_timeout(400); ck("they stay with the other car", len(data()["driver"]) == 3)
    wipe(0); shot("11-ultima"); ck("named with the last car", "Permis și buletin" in g.inner_text("#sheet")); g.evaluate("window.FULLDISK=1"); g.click("#sheet [data-uncar]"); g.wait_for_timeout(400); ck("nothing is lost when the phone can't write", len(data()["driver"]) == 3); g.evaluate("window.FULLDISK=0"); esc()
    g.evaluate("pistonel.resume()"); g.wait_for_timeout(100); esc() if have("#sheet.on") else 0
    if not have("[data-uncar]") or not g.locator("#sheet.on").count(): g.click(".bar [data-wipe]"); g.wait_for_timeout(300)
    g.click("#sheet [data-uncar]"); g.wait_for_timeout(500); ck("gone with the last car", data()["driver"] == [] and data()["cars"] == [] and g.evaluate("T.at(-1)") == [], data())
print("bad", bad); sys.exit(bad > 0)
