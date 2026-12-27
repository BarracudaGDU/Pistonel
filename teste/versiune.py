"""The news about a newer version, its panel and its place in the settings. versiune.py <page> <W> <H> <light|dark> <ro|hu|en>"""
import json, sys, datetime, pathlib
from playwright.sync_api import sync_playwright
H = open(sys.argv[1]).read(); W, HH, sch, l = int(sys.argv[2]), int(sys.argv[3]), sys.argv[4], sys.argv[5]
cap = (pathlib.Path(__file__).parent / "cap.py").read_text(); ns = {"datetime": datetime}; exec(cap[cap.index("def d(n)"):cap.index("DATA =")], ns)
DATA = json.dumps({"version": 1, "me": {"last": None}, "cars": [{**ns["FULL"], "id": f"c{i}"} for i in range(3)]})
NEW = {"version": "1.23", "size": 4180000, "ready": False, "notes": "Text.\r\n\r\n**Nou în 1.23**\r\n- Primul lucru `nou` <b>.\r\n- Al doilea.\r\n\r\n**Újdonságok**\r\n- Első.\r\n\r\n**New in 1.23**\r\n- First.\r\n\r\n**Instalare:** x"}
def ck(what, ok, *more): print("ok  " if ok else "FAIL", what, *([] if ok else more))
with sync_playwright() as p:
    b = p.chromium.launch(executable_path="/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell", args=["--no-sandbox"])
    x = b.new_context(viewport={"width": W, "height": HH}, color_scheme=sch, locale={"ro": "ro-RO", "hu": "hu-HU", "en": "en-GB"}[l]); g = x.new_page(); g.set_default_timeout(6000); g.on("pageerror", lambda e: print("FAIL", e)); ev = g.evaluate; w = g.wait_for_timeout
    g.add_init_script("sessionStorage.d??=%s;localStorage.ghid='gata';window.T=[];window.Telefon={top:()=>31,corner:()=>false,load:()=>sessionStorage.d,save(s){sessionStorage.d=s;return true},night:()=>%s,bars(){},clean(){},askNotify(){},language(){},version:()=>'1.22',newer:()=>sessionStorage.n||'',search(){T.push(['search'])},fetch(){T.push(['fetch'])}}" % (json.dumps(DATA), "true" if sch == "dark" else "false"))
    g.route("**/*", lambda r: r.fulfill(body=H if r.request.url.endswith("/") else "", content_type="text/html")); g.goto("https://x.test/"); w(1500); n = [0]
    def shot(name): w(500); g.screenshot(path=f"/tmp/g/ver-{l}-{sch}-{W}-{n[0]}-{name}.png"); n[0] += 1
    say = lambda q: ev("e=>pistonel.fresh(e)", q); have = lambda s: g.locator(s).count()
    asked = lambda: ev("T.filter(t=>t[0]==='search').length")
    wide = lambda s: ev("s=>[...document.querySelectorAll(s)].filter(e=>e.scrollWidth>e.clientWidth+1).map(e=>e.className||e.tagName)", s)
    ck("asks by itself, quietly", ev("T") == [["search"]], ev("T")); ck("nothing before the answer", not have(".new9") and not have(".has9"))
    g.click("[data-setup]"); w(700); g.click("[data-look]"); ck("search on request", ev("T").__len__() == 2); ck("button waits", g.locator("[data-look]").is_disabled()); say({"act": "bad"}); ck("says when it fails", have(".ver9 .wrong9") == 1)
    g.click("[data-look]"); say({"act": "same"}); ck("says there is nothing newer", have(".ver9 .fact") == 2 and not have(".ver9 .wrong9")); ev("document.querySelector('.setup .page').scrollTo(0,1e5)"); shot("la-zi"); ev("pistonel.back()"); w(700); ck("the cards do not come in again", ev("document.querySelector('.lane').getAnimations({subtree:true}).length") == 0)
    before = ev("[...document.querySelectorAll('.car')].map(e=>e.getBoundingClientRect().y)"); ev("s=>{sessionStorage.n=s}", json.dumps(NEW)); say({"act": "found"}); shot("anunt")
    ck("the news comes", have(".new9") == 1 and have(".has9") == 1); ck("the cards stay in place", (after := ev("[...document.querySelectorAll('.car')].map(e=>e.getBoundingClientRect().y)")) == before, before, after); ck("fits", not wide(".new9, .new9 *"), wide(".new9, .new9 *"))
    ev("document.querySelector('.lane').scrollTo(0,1e5)"); w(200); ck("the last button clears it", ev("document.querySelector('.another').getBoundingClientRect().bottom<=document.querySelector('.new9').getBoundingClientRect().top")); shot("jos"); ev("document.querySelector('.lane').scrollTo(0,0)")
    g.reload(); w(1200); ck("there from the start next time", have(".new9") == 1 and ev("document.querySelector('.new9').getAnimations().length") == 0)
    g.click(".new9 [data-update]"); shot("panou"); ck("its own list", ev("[...document.querySelectorAll('.nou9 li')].map(e=>e.textContent)") == (["Első."] if l == "hu" else ["First."] if l == "en" else ["Primul lucru nou <b>.", "Al doilea."]), ev("document.querySelector('.nou9').textContent"))
    g.click("[data-fetch]"); ck("asks for the file", ev("T.at(-1)") == ["fetch"]); say({"act": "load", "got": 1900000}); shot("descarca"); say({"act": "fail"}); shot("esec"); ck("can try again", have("#sheet .wrong9") == 1 and have("#sheet [data-fetch]") == 1)
    g.click("[data-fetch]"); ev("s=>{sessionStorage.n=s}", json.dumps({**NEW, "ready": True})); say({"act": "ready"}); shot("gata"); ck("the button installs", have("#sheet [data-fetch]") == 1); ck("panel fits", not wide("#sheet, #sheet *:not(h2)"), wide("#sheet, #sheet *:not(h2)")); ev("pistonel.back()"); w(500)
    g.click("[data-setup]"); w(700); ev("pistonel.back()"); w(700); g.click("[data-car='0']"); w(2300); ck("not on the car's page", have(".new9") == 0); ev("pistonel.back()"); w(2300); ck("back on the first page", have(".new9") == 1)
    g.click("[data-hush]"); w(400); ck("put aside", have(".new9") == 0 and have(".has9") == 1); ev("pistonel.resume()"); w(200); ck("a short leave is not an opening", have(".new9") == 0 and asked() == 1); ev("()=>{const n=Date.now();Date.now=()=>n+6e5;pistonel.resume()}"); w(700); ck("back after a while it warns and asks again", have(".new9") == 1 and asked() == 2); g.click("[data-hush]"); w(400)
    g.reload(); w(1000); ck("every start warns again", have(".new9") == 1 and have(".has9") == 1); g.click("[data-hush]"); w(400)
    g.click("[data-setup]"); w(700); ev("document.querySelector('.setup .page').scrollTo(0,1e5)"); ck("still in the settings", have(".ver9 [data-update]") == 1); shot("setari")
    ev("s=>{sessionStorage.n=s}", json.dumps({**NEW, "version": "1.24"})); g.reload(); w(1000); ck("the next one shows again", have(".new9") == 1)
    ev("()=>{delete Telefon.newer}"); b.close()
