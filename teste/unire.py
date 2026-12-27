# "Asigurare", as versions up to 1.10 kept it, joins the RCA: merge.py <html>
import json, sys
from playwright.sync_api import sync_playwright
src = open('/tmp/fn.py').read(); exec(src[:src.index('with sync_playwright')])
D = lambda end, cost=0, firm="", hist=[]: {"end": end, "len": 365, "cost": cost, "firm": firm, "seen": "", "hist": hist}
ITP, ROAD = D("2027-01-10", 180), D("2027-06-01", 28)
CASES = {
  "only in Asigurare": (NONE, D("2027-05-01", 900, "X", [["2026-05-01", 800, "Y", 365]]), ("2027-05-01", 900, "X", 1)),
  "only in RCA": (D("2027-05-01", 900, "X"), NONE, ("2027-05-01", 900, "X", 0)),
  "the same twice": (D("2027-05-01"), D("2027-05-01", 900, "X"), ("2027-05-01", 900, "X", 0)),
  "two dates": (D("2027-02-01", 500, "Z"), D("2027-05-01", 900, "X", [["2026-05-01", 800, "Y", 365]]), ("2027-05-01", 900, "X", 2)),
  "none": (NONE, NONE, (None, 0, "", 0)),
}
with sync_playwright() as p:
    b = p.chromium.launch(executable_path=SHELL, args=['--no-sandbox'])
    for n, (rca, other, want) in CASES.items():
        g = b.new_page(viewport={"width": 390, "height": 844}, reduced_motion="reduce"); g.on("pageerror", lambda e: print("ERR", e)); g.add_init_script(MOCK); g.route("**/*", lambda r: r.fulfill(body=H, content_type="text/html")); g.goto("https://x.test/")
        s = json.loads(json.dumps(S)); s["cars"][0]["docs"] = [ITP, rca, other, ROAD]; s["cars"][0]["photos"] = [{"cat": "Asigurare", "src": "a.jpg"}]
        g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='ro'}", json.dumps(s)); g.reload(); g.wait_for_timeout(300); g.evaluate("pistonel.resume()")
        o = json.loads(g.evaluate("sessionStorage.d")); c = o["cars"][0]; d = c["docs"][1]
        ck(n, (d["end"], d["cost"], d["firm"], len(d["hist"])) == want and len(c["docs"]) == 3 and c["docs"][2]["end"] == "2027-06-01" and c["photos"][0]["cat"] == "RCA", (d, o["reminders"] if n == "none" else ""))
        g.reload(); g.wait_for_timeout(200); g.evaluate("pistonel.resume()"); ck("  stays so", json.loads(g.evaluate("sessionStorage.d"))["cars"][0]["docs"] == c["docs"]); g.close()
    b.close()
