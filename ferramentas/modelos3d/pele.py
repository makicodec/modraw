"""Gera corpo-uv.mc: onde cada canto de cada quadrado de corpo.mc cai na folha de desenho, e qual quadrado é o espelho dele do outro lado.
Uso: pele.py base.obj(MakeHuman, CC0) pasta-dos-modelos [previa.png]
Formato MU01: nq, nt | nt pontos (u, v em 1/65535, v para baixo) | nq×4 pontos usados | nq espelhos | nq trocas de canto. Números como diferença, em inteiros de tamanho variável."""
import sys,struct,zlib,numpy as np
v=[];vt=[];g=None;G={}
for l in open(sys.argv[1]):
    if l.startswith('v '): v.append([float(x) for x in l.split()[1:4]])
    elif l.startswith('vt '): vt.append([float(x) for x in l.split()[1:3]])
    elif l.startswith('g '): g=l.split()[1]
    elif l.startswith('f '): G.setdefault(g,[]).append([[int(a)-1 for a in x.split('/')[:2]] for x in l.split()[1:]])
v=np.array(v);vt=np.array(vt); F=np.array(G['body']+G['helper-l-eye']+G['helper-r-eye']); q=F[:,:,0]; t=F[:,:,1]; nq=len(q)
# confere que a ordem é a mesma de corpo.mc
back=np.full(len(v),-1); sel=np.r_[np.arange(13380),np.unique(q[q>=13380])]; back[sel]=np.arange(len(sel)); Q=back[q]
def quads(b):
    p=4; nv,n,nb,nx,k,npl,nc=struct.unpack_from('<7i',b,p); p+=28
    def skip(p,n):
        a=np.frombuffer(b,np.uint8,offset=p); e=np.nonzero(a<128)[0][n-1]; return p+int(e)+1
    p=skip(p+16,(nv+nb+nx)*3)+108*k*4
    for _ in range(k): p=skip(p,(nv+nb+nx)*3)
    p+=nv*8; r=[]
    for c in range(4):
        x=0
        for i in range(n):
            s=h=0
            while True:
                y=b[p]; p+=1; s|=(y&127)<<h; h+=7
                if y<128: break
            x+=(s>>1)^-(s&1); r.append(x)
    return np.array(r).reshape(4,n).T
D=sys.argv[2]; assert (quads(open(D+'/corpo.mc','rb').read())==Q).all(),'a ordem dos quadrados não é a de corpo.mc'
# espelho: cada quadrado e o irmão do outro lado; canto k vira canto (troca-k)%4
P=v[sel]; key={tuple(np.round(p*2000).astype(int)):i for i,p in enumerate(P)}; far=0.; M=np.zeros(len(P),int)
for i,p in enumerate(P):
    a=p*[-1,1,1]; j=key.get(tuple(np.round(a*2000).astype(int)))
    if j is None: d=((P-a)**2).sum(1); j=int(d.argmin()); far=max(far,d[j]**.5)
    M[i]=j
assert (M[M]==np.arange(len(P))).all(),'espelho sem par'
at={frozenset(x.tolist()):i for i,x in enumerate(Q)}; twin=np.array([at[frozenset(M[x].tolist())] for x in Q]); swap=np.array([Q[twin[i]].tolist().index(M[Q[i,0]]) for i in range(nq)])
for k in range(4): assert (Q[twin,(swap-k)%4]==M[Q[:,k]]).all()
print('maior diferença entre os lados:',round(far*100,3),'mm')
# folha: sem sobreposição e com folga entre as peças
used,inv=np.unique(t,return_inverse=True); T=inv.reshape(-1,4); uv=np.round(np.c_[vt[used,0],1-vt[used,1]]*65535).astype(int); N=2048; own=np.zeros((N,N),int); U=uv[T]*N/65535; twice=0
p=list(range(len(uv)))
def root(a):
    while p[a]!=a: p[a]=p[p[a]]; a=p[a]
    return a
for x in T:
    for i in range(3): p[root(x[i])]=root(x[i+1])
isl=np.unique([root(x[0]) for x in T],return_inverse=True)[1]
for k in range(nq):
    a=U[k]; x0,y0=np.floor(a.min(0)).astype(int); x1,y1=np.ceil(a.max(0)).astype(int); X,Y=np.meshgrid(np.arange(x0,x1)+.5,np.arange(y0,y1)+.5)
    for tr in((0,1,2),(0,2,3)):
        b=a[list(tr)]; m=np.ones(X.shape,bool)
        for i in range(3): j=(i+1)%3; m&=((b[j,0]-b[i,0])*(Y-b[i,1])-(b[j,1]-b[i,1])*(X-b[i,0]))<0
        o=own[y0:y1,x0:x1]; twice+=(o[m]>0).sum(); o[m]=isl[k]+1
gap=0; o=own.copy()
while gap<40:
    n=o.copy(); hit=False
    for d,s in((1,0),(-1,0),(1,1),(-1,1)): r=np.roll(o,d,s); hit|=bool(((r>0)&(o>0)&(r!=o)).any()); n=np.where((n==0)&(r>0),r,n)
    if hit: break
    o=n; gap+=1
print('peças',isl.max()+1,'| texels com dono',round(float((own>0).mean()),3),'| sobrepostos',int(twice),'| folga entre peças: pelo menos',2*gap,'px em 2048'); assert twice==0
def var(u):
    o=bytearray()
    for x in u.tolist():
        while x>127: o.append(x&127|128); x>>=7
        o.append(x)
    return bytes(o)
def diff(a):
    a=a.reshape(len(a),-1); d=np.diff(a,axis=0,prepend=0); z=np.where(d>=0,2*d,-2*d-1).astype(np.uint32); return b''.join(var(z[:,i]) for i in range(a.shape[1]))
s=b'MU01'+struct.pack('<2i',nq,len(uv))+diff(uv)+diff(T)+diff(twin)+diff(swap); open(D+'/corpo-uv.mc','wb').write(s); print('corpo-uv.mc',len(s)//1024,'KB, comprimido',len(zlib.compress(s,9))//1024,'KB')
if len(sys.argv)>3:
    from PIL import Image,ImageDraw
    c=np.random.default_rng(3).integers(90,230,(isl.max()+2,3)); c[0]=20; im=Image.fromarray(c[own].astype(np.uint8)); d=ImageDraw.Draw(im); [d.polygon([tuple(x) for x in a],outline=(40,40,40)) for a in U]; im.resize((1024,1024),1).save(sys.argv[3])
