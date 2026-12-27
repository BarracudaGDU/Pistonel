# The app stays open overnight, or for three days, and is opened again: no date may move.
import json, sys, pathlib, datetime
from playwright.sync_api import sync_playwright
H = open(sys.argv[1]).read()
S = {"version":1,"me":{"last":None},"cars":[{"id":"a","name":"Golf","plate":"B 1 AAA","km":1000,"step":10000,"facts":[],"docs":[{"end":"2027-01-10","len":365,"cost":100,"firm":"","seen":"","hist":[["2026-01-10",90,"",30]]}]*4,"work":[{"date":"2026-11-02","kind":"Revizie","km":1000,"cost":500,"shop":"","note":""}],"photos":[]}]}
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    g = b.new_page(viewport={"width":390,"height":844}, reduced_motion="reduce"); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script("window.Telefon={top:()=>0,corner:()=>false,load:()=>sessionStorage.d||'',save(s){sessionStorage.d=s;return true},night:()=>false,bars(){},clean(){},askNotify(){},saveFile(){return ''}}")
    g.route("**/*", lambda r: r.fulfill(body=H, content_type="text/html")); g.clock.install(time=datetime.datetime(2026,12,26,22,0)); g.goto("https://x.test/")
    g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(S)); g.reload(); g.clock.run_for(3000)
    f = lambda: (lambda c: [c["docs"][0]["end"], c["docs"][0]["hist"][0][0], c["work"][0]["date"]])(json.loads(g.evaluate("sessionStorage.d"))["cars"][0])
    print("before ", f()); 
    for d in (1, 3): g.clock.set_system_time(datetime.datetime(2026,12,26+d,8,0)); g.evaluate("pistonel.resume()"); g.clock.run_for(500); print("day +%d" % d, f(), "card:", " ".join(g.inner_text(".due").split()))
