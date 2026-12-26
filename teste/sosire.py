"""land.py <html> <out> <light|dark> <w> <h> <dpr>: the page at the very end of the flight against the same page at rest, pixel by pixel."""
import sys,io
from playwright.sync_api import sync_playwright
from PIL import Image,ImageChops
src,out,sch,W,H,R=sys.argv[1],sys.argv[2],sys.argv[3],*(int(sys.argv[4]),int(sys.argv[5]),float(sys.argv[6]))
SH='/opt/pw-browsers/chromium_headless_shell-1243/chrome-headless-shell-linux64/chrome-headless-shell'
with sync_playwright() as p:
    b=p.chromium.launch(executable_path=SH,args=['--no-sandbox']); g=b.new_page(viewport={"width":W,"height":H},color_scheme=sch,device_scale_factor=R); g.on("pageerror",lambda e:print("ERR",e)); g.goto("file://"+src)
    g.evaluate("d=>document.documentElement.classList.toggle('night',d)",sch=='dark'); g.wait_for_timeout(4000)
    if g.locator('.over').count(): g.click('[data-back]'); g.wait_for_timeout(2500)
    def at(t):
        g.evaluate("t=>{for(const a of document.getAnimations()){a.pause();a.currentTime=Math.min(t,a.effect.getComputedTiming().endTime)}}",t); g.wait_for_timeout(250); return Image.open(io.BytesIO(g.screenshot())).convert("RGB")
    ims=[Image.open(io.BytesIO(g.screenshot())).convert("RGB")]
    g.evaluate("()=>{const f=Element.prototype.animate;Element.prototype.animate=function(...a){const x=f.apply(this,a);x.pause();return x}}")
    g.click("[data-car='0']"); g.wait_for_timeout(300)
    ims+=[at(t) for t in (1,120,400,900)]
    end=at(99999); ims.append(end); print("in flight",g.locator('.trip .over').count())
    g.evaluate("()=>{for(const a of document.getAnimations())if(a.effect.target.closest('.trip,.lane'))a.finish()}"); g.wait_for_timeout(60); s0=Image.open(io.BytesIO(g.screenshot())).convert("RGB")
    g.evaluate("()=>document.getAnimations().forEach(a=>{try{a.play()}catch{}})"); g.wait_for_timeout(4500); s1=Image.open(io.BytesIO(g.screenshot())).convert("RGB"); b.close()
def box(a,b,n):
    d=ImageChops.difference(a,b).convert("L").point(lambda v:255 if v>14 else 0); bb=d.getbbox(); print(n,"changed",sum(1 for v in d.resize((W,H)).getdata() if v),"px",bb and tuple(round(v/R) for v in bb)); return d
d1=box(end,s0,"last of flight -> landed"); d2=box(s0,s1,"landed -> rest"); ims+=[s0,s1,d1.convert("RGB"),d2.convert("RGB")]
T=Image.new("RGB",(len(ims)*250,int(244*H/W)+4),"#777")
for i,x in enumerate(ims): T.paste(x.resize((244,int(244*H/W))),(i*250+3,2))
T.save(out+".jpg")
