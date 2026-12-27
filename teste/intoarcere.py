"""intoarcere.py <html> <out> <light|dark> <w> <h> <dpr>: closes each page into its card and compares the last frame of the movement with the page at rest."""
import sys, io
from playwright.sync_api import sync_playwright
from PIL import Image, ImageChops
src, out, sch, W, H, R = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5]), float(sys.argv[6])
SH = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
rows = []


def diff(a, b, name):
    d = ImageChops.difference(a, b).convert("L").point(lambda v: 255 if v > 5 else 0)
    n = d.histogram()[255]
    box = d.getbbox()
    print("ok  " if n < 900 else "FAIL", sch, name, n, "px differ", box and tuple(round(v / R) for v in box))
    return d.convert("RGB")


with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SH, args=['--no-sandbox'])
    g = b.new_page(viewport={"width": W, "height": H}, device_scale_factor=R)
    g.on("pageerror", lambda e: print("ERR", e))
    g.goto("file://" + src)
    g.add_style_tag(content=".give.give.give.give > * { animation: none !important; }")  # the light around the donation sign
    g.evaluate("d => document.documentElement.classList.toggle('night', d)", sch == 'dark')
    g.wait_for_timeout(2500)
    c = g.context.new_cdp_session(g)
    shot = lambda: Image.open(io.BytesIO(g.screenshot())).convert("RGB")

    def close(name):
        # the clock of the page's movements is held, moved by hand, then let go
        g.evaluate("""() => { const f = document.startViewTransition.bind(document); window.held = new Promise((ok) => {
            document.startViewTransition = (cb) => { const t = f(cb); document.startViewTransition = f;
              t.ready.then(() => { document.getAnimations().forEach((a) => a.pause()); ok(); }); return t; }; }); }""")
        g.click("[data-back]")
        g.evaluate("held")
        ims = []
        for q in (0.15, 0.4, 0.8, 1):
            g.evaluate("""(q) => document.getAnimations().forEach((a) => { if (a.effect.pseudoElement) a.currentTime = q * 600; })""", q)
            ims.append(shot())
        g.evaluate("() => document.getAnimations().forEach((a) => a.finish())")
        g.wait_for_timeout(900)
        rest = shot()
        rows.append(ims + [rest, diff(ims[-1], rest, name)])

    for sel, name in ((".panel[data-go='Service']", "Service"), (".panel[data-go='Acte']", "Acte"), (".panel[data-go='Costuri']", "Costuri"),
                      (".panel[data-go='Date']", "Date"), (".dial", "calendar")):
        g.click(sel)
        g.wait_for_timeout(1100)
        if name == "Costuri":
            g.click("[data-an]")
            g.wait_for_timeout(1100)
            close("year")
        close(name)
    b.close()
w, h = 190, 190 * H // W
T = Image.new("RGB", (6 * (w + 4), len(rows) * (h + 4)), "#777")
for i, r in enumerate(rows):
    for j, x in enumerate(r):
        T.paste(x.resize((w, h)), (j * (w + 4) + 2, i * (h + 4) + 2))
T.save(out + ".jpg")
