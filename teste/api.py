# Every android/java member the dex refers to, looked for in the classes of a given Android (jar) and of Java 8.
import struct,sys,zipfile
dex,*jars=sys.argv[1:]; d=open(dex,'rb').read(); u=lambda f,o:struct.unpack_from(f,d,o)
zs=[zipfile.ZipFile(j) for j in jars]; names=[set(z.namelist()) for z in zs]
def st(i):
    p=u('<I',u('<I',0x3c)[0]+4*i)[0]
    while d[p]&128:p+=1
    p+=1; return d[p:d.index(0,p)].decode('utf8','replace')
T=u('<I',0x44)[0]; ty=lambda i:st(u('<I',T+4*i)[0])
P=u('<I',0x4c)[0]; F,Fo=u('<II',0x50); M,Mo=u('<II',0x58); C,Co=u('<II',0x60)
def proto(i):
    _,r,a=u('<III',P+12*i); ps=''
    if a: ps=''.join(ty(u('<H',a+4+2*k)[0]) for k in range(u('<I',a)[0]))
    return '('+ps+')'+ty(r)
own={ty(u('<I',Co+32*i)[0]) for i in range(C)}; sup={}
for i in range(C):
    b=Co+32*i; c,_,s,it=u('<IIII',b); sup[ty(c)]=[ty(s)]+([ty(u('<H',it+4+2*k)[0]) for k in range(u('<I',it)[0])] if it else [])
cache={}
def cls(n):
    if n in cache: return cache[n]
    f=n[1:-1]+'.class'; b=next((z.read(f) for z,s in zip(zs,names) if f in s),None)
    if b is None: cache[n]=None; return None
    g=lambda f,o:struct.unpack_from(f,b,o); k,=g('>H',8); p=10; cp=[None]*k; i=1
    while i<k:
        t=b[p]
        if t==1: l,=g('>H',p+1); cp[i]=b[p+3:p+3+l].decode('utf8','replace'); p+=3+l
        elif t in(7,8,16,19,20): cp[i]=g('>H',p+1)[0]; p+=3
        elif t==15: p+=4
        elif t in(5,6): p+=9; i+=1
        else: p+=5
        i+=1
    s,=g('>H',p+4); n_,=g('>H',p+6); ss=([cp[cp[s]]] if s else [])+[cp[cp[g('>H',p+8+2*q)[0]]] for q in range(n_)]; p+=8+2*n_; mem=set()
    for kind in 'fm':
        q,=g('>H',p); p+=2
        for _ in range(q):
            _,a,t,ac=g('>HHHH',p); mem.add((cp[a],cp[t])); p+=8
            for _ in range(ac): p+=6+g('>I',p+2)[0]
    cache[n]=(['L%s;'%x for x in ss],mem); return cache[n]
def has(n,m,seen=()):
    if n in own: return any(has(s,m) for s in sup[n])
    c=cls(n); return bool(c) and (m in c[1] or any(has(s,m) for s in c[0]))
bad=[]; tot=0
def ext(c):
    if c[0]!='L': return None
    return c
for cnt,o,kind in((M,Mo,'m'),(F,Fo,'f')):
    for i in range(cnt):
        c,t,n=u('<HHI',o+8*i); c=ty(c)
        if c[0]!='L': continue
        m=(st(n), proto(t) if kind=='m' else ty(t))
        if c in own: 
            continue
        tot+=1
        if cls(c) is None: bad.append((c,'(class)',m[0]))
        elif not has(c,m) and not has('Ljava/lang/Object;',m): bad.append((c,)+m)
print('references checked',tot,'missing',len(bad)); print(*(' '.join(b) for b in sorted(set(bad))),sep='\n')
