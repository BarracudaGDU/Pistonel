# The official sites in the panel, imitated after what guides say of the real ones (folder site/): site.py <html> <w> <h> <light|dark>
import json, sys, datetime
from playwright.sync_api import sync_playwright
src = open('/tmp/fn.py').read(); exec(src[:src.index('with sync_playwright')])
W, HH, sch = int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]
S["cars"][0]["facts"] = [["Serie șasiu", "WVWZZZ1KZAW000001"], ["Serie CIV", "K123456"]]
S["cars"][0]["docs"][1]["end"] = "2026-12-30"
S["cars"][0]["docs"][0]["end"] = "2027-05-08"
PHONE = """siteOpen(u,l,t,w,h){this.siteClose();const f=document.createElement('iframe');f.id='site-phone';f.src=window.no?'/nu':window.odd?'/straniu':u.includes('aida')?'/home':u.includes('rarpol')?'/rar':'/etoll';f.onload=()=>pistonel.site(window.off?'failed':'loaded');document.body.append(f);this.sitePlace(l,t,w,h)},
sitePlace(l,t,w,h){const f=document.querySelector('#site-phone');if(f)f.style.cssText=`position:fixed;z-index:99;border:0;border-radius:22px;background:#fff;left:${l}px;top:${t}px;width:${w}px;height:${h}px`},
siteRun(s){const f=document.querySelector('#site-phone');if(f)pistonel.site('said',JSON.stringify(f.contentWindow.eval(s)))},siteClose(){document.querySelector('#site-phone')?.remove()},openSite(u,c){window.out=u+" "+c},""".replace("\n","")
PAGES = ("home", "polite-rca", "rar", "rar2", "etoll", "nu", "straniu")
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SHELL, args=['--no-sandbox'])
    g = b.new_page(viewport={"width": W, "height": HH}, reduced_motion="reduce", device_scale_factor=2); g.set_default_timeout(4000); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script("if(top===window){" + MOCK.replace("Telefon={", "Telefon={" + PHONE.replace("\n", "")).replace("night:()=>false", "night:()=>" + ("true" if sch == "dark" else "false")).replace("top:()=>0", "top:()=>31") + "}")
    def serve(r):
        n = r.request.url.split("/")[-1]
        r.fulfill(body=open(f"/tmp/st/{n.replace('polite-','')}.html").read() if n in PAGES else H, content_type="text/html")
    g.route("**/*", serve); g.goto("https://x.test/"); w = g.wait_for_timeout
    D = lambda: json.loads(g.evaluate("sessionStorage.d"))["cars"][-1]
    n = [0]
    def shot(): w(300); g.screenshot(path=f"/tmp/site-{sch}-{n[0]}.png", animations="disabled"); n[0] += 1; ck("nothing wide", g.evaluate("document.documentElement.scrollWidth<=innerWidth"))
    val = lambda: g.input_value("#site footer input")
    say = lambda: g.inner_text("#site footer p")
    iso = lambda s: s
    out = lambda: g.evaluate("window.out"); hole = lambda: g.inner_text("#hole9"); bar = lambda: g.inner_text("#site header"); gone = lambda: g.evaluate("document.querySelector('#site').hidden && !document.querySelector('#site-phone')")
    F = lambda *a: next((f for f in g.frames if f.url.split("/")[-1] in a), None)
    val = lambda: g.input_value("#site footer input")
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(S)); g.reload(); w(500)
    g.click("[data-car='0']"); w(500); g.click(".panel[data-go='Acte']"); w(500); g.click("[data-check]"); w(1500)
    ck("RCA first", "RCA la AIDA" in bar() and "1 din 3" in bar()); f = F("polite-rca"); ck("from the first page to the form", f is not None); w(1300)
    ck("plate chosen", f.evaluate("document.querySelector('[value=numar]').checked")); ck("plate written, date left alone", [f.input_value("#SerieNumar"), f.input_value("#DataReferinta")] == ["B1AAA", "26.12.2026"], f.input_value("#SerieNumar")); ck("says so", "Am completat" in say(), say()); shot()
    f.click("#go"); w(1500); ck("date read", val() == "2027-12-30", val()); shot(); g.click("[data-siteok]"); w(2300)
    d = D()["docs"][1]; ck("renewed, the old one in history", d["end"] == "2027-12-30" and len(d["hist"]) == 1 and d["seen"], d)
    f = F("rar2"); ck("ITP inside a frame: VIN only", [f.input_value(f"[name=f{i}]") for i in (1, 2, 3)] == ["", "WVWZZZ1KZAW000001", ""], [f.input_value(f"[name=f{i}]") for i in (1, 2, 3)]); shot()
    f.fill("[name=f3]", "x7"); f.click("#go"); w(1500); ck("ITP date", val() == "2027-05-18", val()); g.click("[data-siteok]"); w(3800)
    f = F("etoll"); ck("late form, cleared once: filled again", [f.input_value("#" + i) for i in "pvcs"] == ["B1AAA", "WVWZZZ1KZAW000001", "", ""], [f.input_value("#" + i) for i in "pvcs"]); ck("asks for the certificate", "Scrie numărul certificatului" in say(), say()); shot()
    f.fill("#c", "b01234567p"); f.click("#go"); w(1500); ck("vignette date", val() == "2027-08-19", val()); g.click("[data-siteok]"); w(600); ck("closed", gone()); ck("certificate kept", ["Nr. certificat", "B01234567P"] in D()["facts"]); ck("vignette saved", D()["docs"][2]["end"] == "2027-08-19"); shot()
    if g.locator(".open9").count(): g.click(".open9 [data-sel]"); w(300)
    g.click("[data-sel='2']"); w(500); g.click(".open9 [data-checkone]"); w(3500); f = F("etoll"); ck("next time the certificate too", f.input_value("#c") == "B01234567P" and not g.locator(".jump9").count()); g.evaluate("pistonel.back()"); w(500); ck("back closes it", gone())
    g.evaluate("window.odd=1"); g.click(".open9 [data-checkone]"); w(1500); f = F("straniu"); ck("unknown form left alone", f.input_value("#u1") == "" == f.input_value("#u2")); f.click("#u2"); g.click("[data-sitefill]:nth-child(2)"); w(200); g.click("[data-sitefill]:nth-child(1)"); f.click("#u1"); g.click("[data-sitefill]:nth-child(1)"); w(200); ck("touch, then the data", f.input_value("#u1") == "B1AAA", [f.input_value("#u1"), f.input_value("#u2")]); shot(); g.click("#site [data-back]"); w(400); g.evaluate("window.odd=0")
    g.evaluate("window.no=1"); g.click("[data-sel='1']"); w(400); g.click(".open9 [data-checkone]"); w(1500); RCA = "https://www.aida.info.ro/polite-rca B1AAA"; ck("a site that refuses opens over the app, plate copied", out() == RCA and "B1AAA" in hole() and F("nu") is None, hole()); shot()
    g.evaluate("window.out=''"); g.click("[data-siteout]"); ck("again by hand", out() == RCA, out()); g.evaluate("window.out='';window.no=0"); g.click("#site [data-back]"); w(400); g.click(".open9 [data-checkone]"); w(900); ck("remembered: straight there next time", out() == RCA and F("polite-rca", "home") is None, out()); g.evaluate("localStorage.removeItem('aida')"); g.fill("#site footer input", "2027-12-29"); g.click("[data-siteok]"); w(500); ck("one saved, its row open", D()["docs"][1]["end"] == "2027-12-29" and gone() and g.locator(".open9 [data-checkone='1']").count() == 1)
    g.evaluate("window.off=1"); g.click("[data-check]"); w(700); ck("did not open", "nu s-a deschis" in hole()); shot(); g.evaluate("window.off=0"); g.click("#hole9 [data-sitego]"); w(1500); ck("again", F("polite-rca") is not None); g.click(".jump9"); w(600); ck("skip", "2 din 3" in bar()); g.evaluate("pistonel.back()"); w(500)
    g.evaluate("pistonel.back()"); w(500); g.evaluate("pistonel.back()"); w(700)
    g.click("[data-newcar]"); w(400); g.click("[data-manual]"); w(400)
    for i, v in enumerate(["CJ 10 XYZ", "Dacia", "Logan", "UU1LSDAAH00000001"]): g.fill(f"[name=t{i}]", v)
    g.click("#sheet form > .btn"); w(1200); ck("offered after a new car", "Luăm și datele actelor" in g.inner_text("#sheet")); shot(); g.click("[data-sites]"); w(2800); ck("new car's plate", F("polite-rca").input_value("#SerieNumar") == "CJ10XYZ"); g.click("#site [data-back]"); w(400); ck("nothing left", gone())
    b.close()
