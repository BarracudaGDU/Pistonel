"""subs.py <html> <out> <light|dark> <w> <h>: films opening and closing of each page of a car, step by step on the page's own clock."""
import sys,io,base64
from playwright.sync_api import sync_playwright
from PIL import Image
src,out,sch,W,H=sys.argv[1],sys.argv[2],sys.argv[3],int(sys.argv[4]),int(sys.argv[5])
SH='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
rows=[]
with sync_playwright() as p:
    b=p.chromium.launch(executable_path=SH,args=['--no-sandbox']); g=b.new_page(viewport={"width":W,"height":H},color_scheme=sch); g.on("pageerror",lambda e:print("ERR",e)); g.goto("file://"+src)
    g.evaluate("d=>document.documentElement.classList.toggle('night',d)",sch=='dark'); g.wait_for_timeout(3000); c=g.context.new_cdp_session(g); got=[]
    c.on("Page.screencastFrame",lambda m:(got.append((m["metadata"]["timestamp"],m["data"])),c.send("Page.screencastFrameAck",{"sessionId":m["sessionId"]})))
    def film(sel,ms=1900):
        got.clear(); c.send("Page.startScreencast",{"format":"jpeg","quality":80,"everyNthFrame":1}); g.click(sel); g.wait_for_timeout(ms); c.send("Page.stopScreencast"); t0=got[0][0]; r=[]
        for k in range(16):
            t=t0+k*0.1; f=[x for x in got if x[0]<=t+.001][-1]; r.append(Image.open(io.BytesIO(base64.b64decode(f[1]))).convert("RGB").resize((160,160*H//W)))
        rows.append(r)
    for v in ("Service","Acte","Costuri","Date"): film(f".panel[data-go='{v}']"); film("[data-back]",1300)
    b.close()
h=160*H//W; T=Image.new("RGB",(16*164,len(rows)*(h+4)),"#777")
for i,r in enumerate(rows):
    for j,x in enumerate(r): T.paste(x,(j*164+2,i*(h+4)+2))
T.save(out+".jpg")
