"""left.py <html>: animations that still run by themselves after a page is opened."""
import sys
from playwright.sync_api import sync_playwright
SH = '/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
JS = """() => [...new Set(document.getAnimations().map((a) => {
  const t = a.effect.target, n = (e) => e?.className?.baseVal ?? e?.className ?? '';
  return [a.animationName || a.transitionProperty || 'js', a.effect.pseudoElement || '', n(t) || t.tagName, '<', n(t.parentElement)].join(' ');
}))].filter((x) => !x.includes('view-transition'))"""
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SH, args=['--no-sandbox'])
    for dark in (False, True):
        g = b.new_page(viewport={"width": 390, "height": 844})
        g.on("pageerror", lambda e: print("ERR", e))
        g.goto("file://" + sys.argv[1])
        g.evaluate("d => document.documentElement.classList.toggle('night', d)", dark)
        g.wait_for_timeout(3000)

        def go(sel, name):
            g.click(sel)
            g.wait_for_timeout(250)
            print(dark, name, g.evaluate(JS))
            g.wait_for_timeout(700)
        for v in ("Service", "Acte", "Costuri", "Date"):
            go(f".panel[data-go='{v}']", v)
            if v == "Costuri":
                go("[data-an]", "an")
                go("[data-back]", "back from an")
            go("[data-back]", "back")
    b.close()
