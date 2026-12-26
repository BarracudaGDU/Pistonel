"""Films the way back in real time and counts frames that are nearly empty."""
from playwright.sync_api import sync_playwright
from PIL import Image
import sys, base64, io, subprocess
import numpy as np
src, out = sys.argv[1], sys.argv[2]
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    g = b.new_page(viewport={"width": 390, "height": 780}); g.on("pageerror", lambda e: print("ERR", e)); g.goto("file://" + src); g.wait_for_timeout(4000); c = g.context.new_cdp_session(g); got = []
    c.on("Page.screencastFrame", lambda m: (got.append(m["data"]), c.send("Page.screencastFrameAck", {"sessionId": m["sessionId"]})))
    keep = []
    for go in ("Service", "Acte", "Costuri", "Date"):
        g.click(f".panel[data-go='{go}']"); g.wait_for_timeout(1400); got.clear(); c.send("Page.startScreencast", {"format": "jpeg", "quality": 70, "everyNthFrame": 1}); g.click("[data-back]"); g.wait_for_timeout(1500); c.send("Page.stopScreencast")
        im = [Image.open(io.BytesIO(base64.b64decode(x))).convert("RGB") for x in got]; sd = [round(float(np.asarray(i.convert("L")).std()), 1) for i in im]
        print(go, "frames", len(im), "least detail", min(sd), "first", sd[:14]); keep += im[:9]
    b.close()
for i, x in enumerate(keep): x.resize((195, 390)).save(f"{out}-{i:02}.png")
subprocess.run(["montage", *[f"{out}-{i:02}.png" for i in range(len(keep))], "-tile", "9x", "-geometry", "+4+4", "-background", "#777", out + ".jpg"])
