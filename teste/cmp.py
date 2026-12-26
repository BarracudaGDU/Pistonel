import sys,glob,os
from PIL import Image, ImageChops
n=bad=0
for k in sys.argv[3:]:
    for f in sorted(glob.glob(f'/tmp/v/{sys.argv[1]}-{k}/*.png')):
        g=f.replace(f'/{sys.argv[1]}-',f'/{sys.argv[2]}-'); n+=1
        if not os.path.exists(g): print('missing',g); bad+=1; continue
        a,b=Image.open(f).convert('RGB'),Image.open(g).convert('RGB'); d=ImageChops.difference(a,b); m=max(x[1] for x in d.getextrema())
        if m>6: bad+=1; print(k,os.path.basename(f),m,d.point(lambda v:255 if v>6 else 0).getbbox())
print(n,'pairs',bad,'different')
