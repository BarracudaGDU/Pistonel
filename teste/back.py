"""Goes into a page and back, and records what the four cards do in every frame after the way back ends."""
from playwright.sync_api import sync_playwright
import sys, subprocess
src, out, W, sch = sys.argv[1], sys.argv[2], int(sys.argv[3]), sys.argv[4]
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    g = b.new_page(viewport={"width": W, "height": 780}, device_scale_factor=1, color_scheme=sch); g.set_default_timeout(6000); g.on("pageerror", lambda e: print("ERR", e)); ev = g.evaluate
    g.goto("file://" + src); g.wait_for_timeout(4200)
    for go in ("Service", "Acte", "Costuri", "Date"):
        g.click(f".panel[data-go='{go}']"); g.wait_for_timeout(1500)
        ev("""()=>{window.L=[];window.R=1;const t0=performance.now();(function f(){const l=[...document.querySelectorAll('.tiles .panel')];
          if(l.length)L.push([Math.round(performance.now()-t0),document.documentElement.classList.contains('moving'),l.map(e=>+(+getComputedStyle(e).opacity).toFixed(2)),l.map(e=>getComputedStyle(e).transform==='none'?0:1),[...document.querySelectorAll('.over')].flatMap(e=>e.getAnimations({subtree:true})).length,[...document.querySelectorAll('.tiles .cine canvas')].map(e=>getComputedStyle(e).opacity+e.className).join()]);
          R&&requestAnimationFrame(f)})()}""")
        g.click("[data-back]")
        if go == "Service":
            for i in range(9): g.screenshot(path=f"{out}-{i}.jpg", type="jpeg", quality=85); g.wait_for_timeout(60)
        g.wait_for_timeout(2200); l = ev("(R=0,L)"); a = [x for x in l if not x[1]]; faded = [x[0] for x in a if min(x[2]) < .99 or max(x[3])]
        print(go, "frames", len(l), "after the move", len(a), "| cards faded or shifted in", len(faded), "frames", faded[:1], faded[-1:], "| most animations running", max(x[4] for x in a), "| film", sorted({x[5] for x in a}))
    b.close()
subprocess.run(["montage", *[f"{out}-{i}.jpg" for i in range(9)], "-tile", "9x", "-geometry", "230x+4+4", "-background", "#777", out + ".jpg"])
