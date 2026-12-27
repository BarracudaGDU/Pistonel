# Every page and panel, standing still, for a pixel comparison and a look: cap.py <html> <outdir> <w> <h> <light|dark> <full|odd|new>
import json, sys, pathlib, datetime
from playwright.sync_api import sync_playwright
src, out, w, h, sch, kind = sys.argv[1], pathlib.Path(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), sys.argv[5], sys.argv[6]; out.mkdir(exist_ok=True, parents=True); H = open(src).read()
def d(n): return (datetime.date(2026,12,26)+datetime.timedelta(n)).isoformat()
def doc(end, cost=0, firm="", hist=(), seen=""): return {"end": None if end is None else d(end), "len":365, "cost":cost, "firm":firm, "seen":seen, "hist":[[d(a),c,f] for a,c,f in hist]}
def wk(a, k, km=0, cost=0, shop="", note=""): return {"date": d(-a), "kind": k, "km": km, "cost": cost, "shop": shop, "note": note}
FULL = {"id":"a","name":"Volkswagen Golf Variant","plate":"B 123 XYZ","km":214860,"step":10000,"facts":[["Serie șasiu","WVWZZZ1KZAW000001"],["Serie CIV","K123456"],["Prima înmatriculare","2011"],["Motor","1.461 cm³, motorină"],["Putere","103 kW"],["Culoare","Gri"]],
 "docs":[doc(143,180,"Stația din cartier",[(-222,160,""),(-952,140,"")]),doc(12,940,"Asigurător 1",[(-353,870,""),(-718,1120,"")],d(-1)),doc(190,2300,"Asigurător 3"),doc(236,254)],
 "work":[wk(158,"Revizie",207700,780,"Service-ul meu","Ulei, Filtru ulei, Filtru aer, Filtru habitaclu"),wk(246,"Frâne",203900,1240,"Service-ul meu","Plăcuțe și discuri față"),wk(402,"Baterie",197200,620,"","70 Ah"),wk(523,"Revizie",192700,690,"","Ulei, Filtru ulei"),wk(655,"Distribuție",186400,2350),wk(1150,"Anvelope",166000,2080),wk(1255,"Revizie",161900,590)],
 "photos":[{"cat":"Altele","w":-1},{"cat":"Altele","w":-1},{"cat":"Talon","w":-1},{"cat":"RCA","w":-1},{"cat":"Facturi service","w":0,"name":"factura.jpg"},{"cat":"Facturi service","w":1,"pdf":True,"name":"factura foarte lunga cu nume mare 2026.pdf","size":234567}]}
ODD = [{"id":"b","name":"Mercedes-Benz Clasa E 220 d 4MATIC All-Terrain","plate":"BV 123 ABC","km":1214860,"step":15000,"facts":[["Serie șasiu","WVWZZZ1KZAW000001"],["Motor","1.968 cm³, motorină și hibrid plug-in"]],
 "docs":[doc(-3,1234567,"O firmă de asigurări cu nume foarte lung SRL"),doc(0,940),doc(1,0),doc(None)],"work":[wk(400,"Revizie",1207700,1234567,"Un service cu un nume deosebit de lung, Brașov","Ulei, Filtru ulei, Filtru aer, Filtru habitaclu, Filtru combustibil, Lichid de frână"),wk(20,"Altceva",0,123456,"","Un text lung despre ce s-a făcut, ca să văd dacă încape bine pe rând și nu iese din card"),wk(20,"Frâne",0,98765),wk(21,"Baterie",0,5000),*[wk(300+365*i,"Anvelope",0,1000+i*37) for i in range(26)]],"photos":[]},
 {"id":"c","name":"Dacia Logan","plate":"","km":0,"step":0,"facts":[],"docs":[doc(None)]*4,"work":[],"photos":[]},{"id":"d","name":"Skoda","plate":"IF 22 AAA","km":0,"step":0,"facts":[],"docs":[doc(730,5),doc(None),doc(None),doc(None)],"work":[],"photos":[]}]
DATA = {"version":1,"me":{"last":None},"cars":[FULL] if kind=="full" else ODD}
USED = """()=>{window.__u??=new Set;const st=s=>s.replace(/::?(before|after|active|focus-visible|focus|hover|disabled|placeholder|-webkit-[a-z-]+|view-transition[^ ,]*(\\([^)]*\\))?)/g,'').trim();const go=l=>{for(const r of l){if(r.selectorText){for(const s of r.selectorText.split(/,(?![^(]*\\))/)){const k=s.trim();if(__u.has(k))continue;try{if(document.querySelector(st(k)||'*'))__u.add(k)}catch{__u.add(k)}}}if(r.cssRules?.length)go(r.cssRules)}};for(const s of document.styleSheets)go(s.cssRules)}"""
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell', args=['--no-sandbox'])
    g = b.new_page(viewport={"width":w,"height":h}, reduced_motion="reduce", color_scheme=sch, device_scale_factor=1.5, locale={"hu": "hu-HU", "en": "en-GB"}.get("".join(sys.argv[7:]), "ro-RO")); g.set_default_timeout(5000); g.on("pageerror", lambda e: print("ERR", e))
    g.add_init_script("window.Telefon={siteOpen(){},sitePlace(){},siteRun(){},siteClose(){},top:()=>31,corner:()=>false,load:()=>sessionStorage.d||'',save(s){sessionStorage.d=s;return true},version:()=>'1.22',night:()=>%s,bars(){},clean(){},askNotify(){},openSite(){},openFile(){},exportCopy(){},importCopy(){},saveFile(){return 'x.jpg'}};Date=class extends Date{constructor(...a){a.length?super(...a):super(2026,11,26,12)}static now(){return +new Date(2026,11,26,12)}}" % ("true" if sch=="dark" else "false"))
    g.route("**/*", lambda r: r.fulfill(body=H if r.request.url.endswith("/") else "", content_type="text/html")); g.goto("https://x.test/")
    n = [0]; low = []
    def shot(name):
        g.wait_for_timeout(230); g.screenshot(path=str(out/f"{n[0]:02}-{name}.png"), animations="disabled"); n[0] += 1; g.evaluate(USED)
        q = g.evaluate("""()=>{const o=[];const app=document.querySelector('#sheet.on')||document.querySelector('.years4')||document.querySelector('#app');if(document.documentElement.scrollWidth>innerWidth)o.push('page wide');for(const e of app.querySelectorAll('*')){const c=getComputedStyle(e),r=e.getBoundingClientRect();if(!r.width||e.closest('.film,svg,.cine,[aria-hidden=true]'))continue;if((r.right>innerWidth+1||r.left<-1)&&!e.closest('.papers,.year0'))o.push('out '+e.className+' '+Math.round(r.right));if([...e.childNodes].some(x=>x.nodeType==3&&x.data.trim())&&e.scrollWidth>e.clientWidth+1&&c.display!='inline')o.push((c.textOverflow=='ellipsis'?'cut ':'spill ')+e.tagName+'.'+e.className+' '+e.textContent.slice(0,40));if(/^(BUTTON|LABEL)$/.test(e.tagName)&&(r.height<40||r.width<40)&&!e.closest('.seg,.pace'))o.push('small '+e.className+' '+Math.round(r.width)+'x'+Math.round(r.height)+' '+e.textContent.slice(0,20))}return [...new Set(o)].slice(0,12)}""")
        if q: low.append((name, q))
    def tap(s): g.click(s)
    def esc(): g.evaluate("pistonel.back()"); g.wait_for_timeout(60)
    def down(): g.evaluate("document.querySelector('.page,.lane')?.scrollTo(0,1e5)")
    if kind == "new": shot("hello"); g.evaluate("localStorage.ghid='gata'"); tap("[data-start]"); shot("gol"); tap("[data-newcar]"); shot("nou"); tap("[data-manual]"); shot("scris"); esc(); tap("[data-setup]"); shot("setari"); down(); shot("setari-jos"); esc()
    else:
        g.evaluate("s=>{sessionStorage.d=s;localStorage.ghid='gata';localStorage.limba='%s'}" % (sys.argv[7] if len(sys.argv) > 7 else 'ro'), json.dumps(DATA)); g.reload(); shot("start"); down(); shot("start-jos")
        for i in range(len(DATA["cars"])):
            t = f"m{i}-"; tap(f"[data-car='{i}']"); shot(t+"vedere"); tap(".panel[data-go='Service']"); shot(t+"service"); down(); shot(t+"service-jos")
            for q in ("log","fixlog"):
                if g.locator(f"[data-{q}]").count():
                    tap(f"[data-{q}]"); shot(t+q); tap("#sheet .row >> nth=0"); shot(t+q+"-rand"); tap(".yb"); shot(t+q+"-ani"); esc()
                    if g.locator("#sheet [data-photo]").count(): tap("#sheet [data-photo] >> nth=0"); shot(t+q+"-factura")
                    esc()
            tap("[data-add='rev']"); shot(t+"rev1"); tap("#sheet .picks label >> nth=2"); g.fill("[name=km]","214860"); tap("#sheet form > .btn"); shot(t+"rev2"); tap("#sheet form > .btn"); shot(t+"rev3"); esc()
            tap("[data-add='fix']"); shot(t+"rep"); tap(".seg label:nth-of-type(2)"); shot(t+"rep2"); esc(); esc()
            tap(".panel[data-go='Acte']"); shot(t+"acte"); tap("[data-sel] >> nth=0"); shot(t+"act"); 
            if g.locator(".open9 [data-amend]").count(): tap(".open9 [data-amend]"); shot(t+"modifica"); esc()
            tap(".open9 [data-renew]"); shot(t+"innoire"); esc()
            if g.locator("[data-check]").count(): tap("[data-check]"); shot(t+"verifica"); tap("#site [data-back]")
            if g.locator("[data-actlog]").count(): tap("[data-actlog]"); shot(t+"actlog"); esc()
            esc(); tap(".panel[data-go='Costuri']"); shot(t+"costuri"); down(); shot(t+"costuri-jos")
            if g.locator("[data-whatfor]").count(): tap("[data-whatfor]"); shot(t+"pece"); esc(); tap(".yrow >> nth=0"); shot(t+"an"); esc()
            esc(); tap(".panel[data-go='Date']"); shot(t+"date"); down(); shot(t+"date-jos"); tap("[data-shoot]"); shot(t+"foto"); esc()
            for q in range(g.locator("[data-cats].cat").count()): tap(f"[data-cats].cat >> nth={q}"); shot(t+f"cat{q}"); esc()
            tap("[data-editcar]"); shot(t+"edit"); esc(); esc(); esc()
        g.evaluate("document.querySelector('.lane').scrollTo(0,0)"); tap("[data-setup]"); shot("setari"); down(); shot("setari-jos"); esc()
    pathlib.Path(str(out)+".used.json").write_text(json.dumps(g.evaluate("[...__u]"))); print(out.name, n[0], "captures")
    for a, q in low: print("  ", a, q)
