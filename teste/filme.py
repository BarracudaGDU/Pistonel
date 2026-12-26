"""filme.py <html> <out> <light|dark> <w> <h>: the two films on the car's page. Between two neighbouring frames the pictures may never change by a leap."""
import sys, io, base64
from playwright.sync_api import sync_playwright
from PIL import Image, ImageChops, ImageStat
src, out, sch, W, H = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5])
SH = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
def ck(n, ok, x=""): print("ok  " if ok else "FAIL", sch, n, x)
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SH, args=['--no-sandbox'])
    g = b.new_page(viewport={"width": W, "height": H})
    g.on("pageerror", lambda e: print("ERR", e))
    g.goto("file://" + src)
    g.evaluate("d => document.documentElement.classList.toggle('night', d)", sch == 'dark')
    g.wait_for_timeout(1500)
    if g.locator('.over').count():
        g.click('[data-back]')
        g.wait_for_timeout(3000)
    c = g.context.new_cdp_session(g)
    got = []
    c.on("Page.screencastFrame", lambda m: (got.append((m["metadata"]["timestamp"], m["data"])), c.send("Page.screencastFrameAck", {"sessionId": m["sessionId"]})))
    g.evaluate("""() => { window.landed = 0; new MutationObserver(() => { if (!landed && document.querySelector('#app > .over')) landed = Date.now() / 1000; }).observe(document.querySelector('#app'), { childList: true }); }""")
    c.send("Page.startScreencast", {"format": "jpeg", "quality": 85, "everyNthFrame": 1})
    g.click("[data-car='0']")
    g.wait_for_timeout(5200)
    c.send("Page.stopScreencast")
    at = g.evaluate("landed")
    boxes = {n: g.evaluate("n => { const r = document.querySelector('.c-' + n).parentElement.getBoundingClientRect(); return [r.left + 8, r.top + 34, r.right - 8, r.bottom - 8].map(Math.round) }", n) for n in ("cheie", "aparat")}
    fr = [(t - at, Image.open(io.BytesIO(base64.b64decode(d))).convert("RGB")) for t, d in got if t > at - 0.02]
    for n, box in boxes.items():
        crops = [(t, x.crop(box)) for t, x in fr]
        steps = [(sum(ImageStat.Stat(ImageChops.difference(a[1], z[1])).mean) / 3, round(z[0], 2)) for a, z in zip(crops, crops[1:])]
        early = max((s for s in steps if s[1] < 0.3), default=(0, 0))
        roll = [s for s in steps if s[1] < 2.0]
        ck(n + " starts from the frame that is shown", early[0] < 3, early)
        ck(n + " moves without a leap", max(roll)[0] < 9, max(roll))
        ck(n + " really moves", sum(s[0] for s in roll) > 15, round(sum(s[0] for s in roll), 1))
    pick = [min(fr, key=lambda x: abs(x[0] - q))[1] for q in (0, .2, .4, .6, .8, 1, 1.2, 1.4, 1.6, 1.8, 2, 2.2, 2.6, 3.4)]
    T = Image.new("RGB", (len(pick) * 184, 184 * H // W), "#777")
    for i, x in enumerate(pick):
        T.paste(x.resize((180, 180 * H // W)), (i * 184, 0))
    T.save(out + ".jpg")
    # leaving in the middle of the films: on the way back everything is at rest
    g.click('[data-back]')
    g.wait_for_timeout(1600)
    g.click("[data-car='0']")
    g.wait_for_selector("#app > .over")
    g.wait_for_timeout(500)
    ck("films on", g.locator("#app > .over canvas:not([hidden])").count() == 2)
    g.click(".panel[data-go='Acte']")
    g.wait_for_timeout(900)
    g.click("[data-back]")
    g.wait_for_timeout(60)
    ck("back at rest", g.evaluate("[...document.querySelectorAll('#app > .over .cine')].every((e) => e.querySelector('canvas').hidden && !e.style.transform && !e.getAnimations().length)"))
    b.close()
