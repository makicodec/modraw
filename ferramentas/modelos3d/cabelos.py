"""Gera cabelos.mc: penteados feitos de mechas (curvas com largura), presos à cabeça do corpo de corpo.mc.
A forma geral de 30 deles vem dos cascos de cabelo do OverScore Proxy (CC0); as mechas, a touca e os outros penteados são do Modraw.
Uso: cabelos.py proxy_1.5.blend corpo.mc cabelos.mc      (para ver: HairTestKt previa pasta MULHER nada, depois cabelos_ver.py)
Medidas em metros, y para cima, frente em +z, no corpo médio (mulher, 28 anos, altura natural)."""
import sys,os,struct,zlib; sys.path[:0]=[os.path.dirname(os.path.abspath(__file__))]
import numpy as np, cc; from blend import Blend; from corpo import Body
R=np.random.default_rng(7); A3=lambda *a:np.array(a,float); nrm=lambda z:z/np.maximum(np.linalg.norm(z,axis=-1,keepdims=True),1e-9); mix=lambda a,b,t:a+(b-a)*t
def smo(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
B=Body(sys.argv[2]); V,J=B.rest(); Q=B.quads; dom=B.bi[:,0]; C=A3(0,.69,.045)
def vnor(v,q): n=np.zeros_like(v); f=np.cross(v[q[:,2]]-v[q[:,0]],v[q[:,3]]-v[q[:,1]]); [np.add.at(n,q[:,i],f) for i in range(4)]; return nrm(n)
N=vnor(V,Q)
# ---- linha do cabelo: altura por volta da cabeça (0 = testa, 90 = orelha, 180 = nuca)
KA=[0,20,38,48,56,62,67,73,78,90,102,112,125,150,180]; KY=[.737,.739,.735,.715,.695,.675,.650,.648,.672,.680,.672,.645,.622,.612,.610]
az=lambda p:np.degrees(np.arctan2(np.abs(p[...,0]),p[...,2]-C[2])); saz=lambda p:np.degrees(np.arctan2(p[...,0],p[...,2]-C[2]))
def hairline(p): return p[...,1]-np.interp(az(p),KA,KY)
outer=np.isin(dom,(9,8,7))&(np.arange(len(V))<13380)&(np.abs(V[:,0])<.0712)&(((V-C)*N).sum(1)>0)
ear=np.hypot((V[:,1]-.646)/.031,(V[:,2]-.044)/.021)-1; ear=np.where(np.abs(V[:,0])>.045,np.maximum(ear*.025,-.018),1)     # a orelha fica de fora
outer|=(ear<.01)&np.isin(dom,(9,8))&(np.arange(len(V))<13380)&(np.abs(V[:,0])>.055); H=np.where(outer,np.minimum(hairline(V),ear),-1); cap=np.nonzero(H>-.022)[0]; inc=np.zeros(len(V),bool); inc[cap]=True; cq=Q[inc[Q].all(1)]; cap=np.unique(cq); H=H[cap]; ci=np.full(len(V),-1); ci[cap]=np.arange(len(cap)); cq=ci[cq]; CV=V[cap]; CN=N[cap]; print('touca',len(cap),'pontos',len(cq),'faces')
# ---- superfícies: ponto mais perto por média dos vizinhos
class Surf:
    def __init__(s,v,q,n=None):
        u=np.unique(q); m=np.full(len(v),-1); m[u]=np.arange(len(u)); s.v=v[u]; s.q=m[q]; s.n=vnor(s.v,s.q) if n is None else n[u]
        e=np.sort(np.stack([s.q,np.roll(s.q,-1,1)],2).reshape(-1,2),1); E,c=np.unique(e,axis=0,return_counts=True); s.E=E; s.b=np.zeros(len(u),bool); s.b[E[c==1]]=True; s.out()
    def out(s):
        a=np.zeros_like(s.v); k=np.zeros(len(s.v)); [(np.add.at(a,s.E[:,i],s.v[s.E[:,1-i]]),np.add.at(k,s.E[:,i],1)) for i in(0,1)]; s.avg=a/np.maximum(k,1)[:,None]; d=s.v-s.avg; d-=(d*s.n).sum(1,keepdims=True)*s.n; s.o=nrm(d)*s.b[:,None]
    def near(s,p,k=6):
        
        # candidatos por caixinha de 1 cm, achados uma vez só
        if getattr(s,'_v',None) is not s.v: o=np.argsort(~s.b,kind='stable'); s._v=s.v; s.w=o[np.unique(np.round(s.v[o]/.0022).astype(int),axis=0,return_index=True)[1]]; s.g=np.full((90,90,90),-1,np.int32); s.l=np.zeros((0,min(40,len(s.w))),np.int32); s.f=(s.v[s.w]-C).astype(np.float32); s.f2=(s.f**2).sum(1)
        x=np.clip(np.floor((p-C)/.01).astype(int)+[45,60,45],0,89); u=s.g[x[:,0],x[:,1],x[:,2]]
        if (u<0).any():
            z=np.unique(x[u<0],axis=0); a=((z-[45,60,45]+.5)*.01).astype(np.float32); m=s.l.shape[1]; new=[s.w[np.argpartition(s.f2-2*(a[i:i+400]@s.f.T),m-1,1)[:,:m]] for i in range(0,len(a),400)]; s.g[z[:,0],z[:,1],z[:,2]]=len(s.l)+np.arange(len(z)); s.l=np.vstack([s.l]+new).astype(np.int32); u=s.g[x[:,0],x[:,1],x[:,2]]
        i=s.l[u]; d=((p[:,None]-s.v[i])**2).sum(2); o=np.argpartition(d,k,1)[:,:k]; w=np.take_along_axis(d,o,1); i=np.take_along_axis(i,o,1); j=i[np.arange(len(p)),w.argmin(1)]; w=1/(w+4e-6)**1.5; w/=w.sum(1,keepdims=True); c=(s.v[i]*w[:,:,None]).sum(1); n=nrm((s.n[i]*w[:,:,None]).sum(1)); return c,n,j
    def smooth(s,t=1,k=.5):
        for _ in range(t): s.out(); s.v=np.where(s.b[:,None],s.v,mix(s.v,s.avg,k))
        s.n=vnor(s.v,s.q); s.out()
near=(V[:,1]>.2)&(np.abs(V[:,0])<.24)&(np.arange(len(V))<13380); skin=Surf(V,Q[near[Q].all(1)])
def push(p,m,k=1):
    """tira da pele o que ficou a menos de m dela"""
    for _ in range(3): c,n,_=skin.near(p,4); d=((p-c)*n).sum(1); p=p+n*(np.maximum(0,m-d)*(np.linalg.norm(p-c,axis=1)<.06)*k)[:,None]
    return p
# ---- cascos da fonte
BL=Blend(sys.argv[1])
def raw(name):
    v,f,_,W=cc.load(BL,'OB'+name); v=W(v); v=np.stack([v[:,0]*.34,.771+(v[:,2]-4.91)*.369,-.044+(.16-v[:,1])*.332],1); O=BL.structs[BL.sidx['ID']][1]['name'][4]; f=[[int(i) for i in q] for q in f]
    ob=[o for o in BL.of('OB') if BL.d[o[5]+O:o[5]+O+66].split(b'\0')[0].decode()=='OB'+name][0]
    if any(BL.structs[m[3]][0]=='MirrorModifierData' for m in BL.listb('Object',ob[5],'modifiers')): k=len(v); x=np.abs(v[:,0])<.0012; v[x,0]=0; ix=np.where(x,np.arange(k),np.arange(k)+k); v=np.vstack([v,v*[-1,1,1]]); f+=[[int(ix[i]) for i in q[::-1]] for q in f]
    return v,f
def shell(name,m=.009,keep=None,lvl=2,sm=2):
    """casco da fonte, liso e afastado da pele"""
    v,f=raw(name); f=[q for q in f if keep is None or keep(v[q]).all()]; u=np.unique([i for q in f for i in q]); ix={int(k):i for i,k in enumerate(u)}; v,q=cc.build(v[u],[[ix[i] for i in x] for x in f],None,lvl,0); s=Surf(v,q)
    if ((s.v-C)*s.n).sum(1).mean()<0: s.q=s.q[:,::-1]; s.n=-s.n
    s.v=push(s.v,m); s.smooth(sm); s.v=push(s.v,m); s.n=vnor(s.v,s.q); s.out(); return s
# ---- cascos próprios: raio por volta da cabeça, desce reto depois da parte mais larga
up=skin.v[(skin.v[:,1]>.6)&(np.abs(skin.v[:,0])<.0712)]; UD=nrm(up-C); UR=np.linalg.norm(up-C,axis=1); tor=skin.v[skin.v[:,1]<.56]; ta=np.degrees(np.arctan2(tor[:,0],tor[:,2]-.02)); tr=np.hypot(tor[:,0],tor[:,2]-.02)
def curtain(hem,vol,flare=.05,drape=.012,na=72,ny=46,bot=None):
    """hem(volta): altura da barra; vol(volta, altura): distância da pele"""
    G=[]
    for a in np.arange(na)*360/na-180:
        d=A3(np.sin(np.radians(a)),0,np.cos(np.radians(a))); h=float(hem(a)); t=np.radians(np.linspace(1,112,90)); u=np.sin(t)[:,None]*d+np.cos(t)[:,None]*A3(0,1,0); w=np.exp((u@UD.T-1)*900); r=(w*UR).sum(1)/w.sum(1); p=C+u*r[:,None]; p=p+u*np.array([vol(mix(90.,abs(a),smo(3,40,e)),y) for y,e in zip(p[:,1],np.degrees(t))])[:,None]; hr=np.hypot(p[:,0],p[:,2]-C[2]); i=int(hr.argmax()); top=p[:i+1]; y=np.arange(p[i,1],min(h,p[i,1])-.004,-.004)[1:]; rr=hr[i]+flare*(p[i,1]-y)
        low=[]
        for yy,r1 in zip(y,rr):
            if yy<.545: s=(np.abs(tor[:,1]-yy)<.012)&(np.abs((ta-a+180)%360-180)<9)&(np.abs(tor[:,0])<.17); r1=max(r1,(tr[s].max() if s.any() else 0)+drape)
            low.append(r1)
        low=np.array(low)
        if len(low)>8: low=np.convolve(np.pad(low,4,'edge'),np.ones(9)/9,'valid')
        p=np.vstack([top,C*[1,0,1]+d*low[:,None]+y[:,None]*A3(0,1,0)]) if len(y) else top; p=p[p[:,1]>=h] if (p[:,1]>=h).sum()>3 else p[:4]; s=np.r_[0,np.cumsum(np.linalg.norm(np.diff(p,axis=0),axis=1))]; G.append(np.stack([np.interp(np.linspace(0,s[-1],ny),s,p[:,c]) for c in range(3)],1))
    v=np.array(G).reshape(-1,3); i=np.arange(na)[:,None]*ny+np.arange(ny-1); j=np.roll(np.arange(na),-1)[:,None]*ny+np.arange(ny-1); q=np.stack([i,i+1,j+1,j],2).reshape(-1,4); s=Surf(v,q)
    if ((s.v-C)*s.n).sum(1).mean()<0: s.q=s.q[:,::-1]; s.n=-s.n
    s.b[(s.v[:,1]>.76)]=False; s.out(); return s
def tab(x,y): return lambda a:np.interp(abs(a),x,y)
# ---- mechas
rim=lambda t:np.minimum(t,np.maximum(H*.5,-.005))      # a touca afunda na pele na linha do cabelo
LOCK,TUBE,BRAID,TWIST,TIE=0,1,2,3,4      # chata, roliça, trança de três, trancinha/nagô, elástico
class Hair:
    def __init__(s,typ,name,src=''): s.typ=typ;s.name=name;s.src=src;s.l=[];s.cap=rim(.0028); s.shade=np.full(len(cap),-26.); ALL.append(s)
    def add(s,p,n,w,h,shade=0,kind=LOCK,taper=0,amp=0.,per=.05,ph=0.,gap=.016):
        """p: caminho; n: lado de fora; w e h: meia largura e meia altura; amp e per: onda (amp>0: cacho em mola; <0: onda no plano)"""
        p=np.asarray(p,float); n=np.asarray(n,float); d=np.linalg.norm(np.diff(p,axis=0),axis=1); L=d.sum()
        if L<.006: return
        t=np.r_[0,np.cumsum(d)]; m=int(np.clip(round(L/gap)+1,4,60)); x=np.linspace(0,L,m); s.l.append((kind,taper,w,h,float(np.clip(shade,-120,120)),amp,per,ph%1,np.stack([np.interp(x,t,p[:,c]) for c in range(3)],1),nrm(np.stack([np.interp(x,t,n[:,c]) for c in range(3)],1))))
ALL=[]
def roots(n,sel=None,dens=None,seed=1,lift=.001):
    """pontos espalhados pelo couro cabeludo"""
    g=np.random.default_rng(seed); q=cq; f=CV[q]; a=np.linalg.norm(np.cross(f[:,2]-f[:,0],f[:,3]-f[:,1]),axis=1); i=g.choice(len(q),n*14,p=a/a.sum()); u=g.random((len(i),2)); w=np.stack([(1-u[:,0])*(1-u[:,1]),u[:,0]*(1-u[:,1]),u[:,0]*u[:,1],(1-u[:,0])*u[:,1]],1)[:,:,None]; p=(f[i]*w).sum(1); m=(CN[q[i]]*w).sum(1); k=(hairline(p)>.001)&((np.hypot((p[:,1]-.646)/.031,(p[:,2]-.044)/.021)>1)|(np.abs(p[:,0])<.045))&(np.abs(p[:,0])<.072)
    if sel is not None: k&=sel(p)
    p=p[k];m=nrm(m[k]); n=min(n,len(p)); e=np.ones(len(p)) if dens is None else dens(p); o=[int(e.argmax())]; d=np.full(len(p),9.)
    for _ in range(n-1): d=np.minimum(d,np.linalg.norm(p-p[o[-1]],axis=1)); o.append(int((d*e).argmax()))
    return p[o]+m[o]*lift
def comb(s,r,D,L,depth=0.,ds=.005,ramp=.03,over=.01,rise=0.,stop=None,hold=.55,clear=.004,wob=0.):
    """penteia: cada mecha sai da raiz, sobe até o casco e segue por ele na direção D, até a barra do casco ou até o tamanho L"""
    n=len(r); L=np.broadcast_to(np.asarray(L,float),n); depth=np.broadcast_to(np.asarray(depth,float),n); over=np.broadcast_to(np.asarray(over,float),n); p=r.copy(); c,m,_=s.near(p); o0=((p-c)*m).sum(1); w=D(p); u=nrm(w-(w*m).sum(1,keepdims=True)*m); live=np.ones(n,bool); P=[[x] for x in p]; M=[[x] for x in m]; g=np.random.default_rng(3); a=g.normal(0,1,n)*wob; l=0.
    for _ in range(int(L.max()/ds)+1):
        w=D(p); t=nrm(w-(w*m).sum(1,keepdims=True)*m); u=nrm(u*hold+t*(1-hold)+np.cross(m,u)*(a*np.sin(l*40+a*9))[:,None]); p=p+u*ds; l+=ds; c,m,j=s.near(p); d=((p-c)*m).sum(1); q=mix(o0,depth,smo(0,ramp,l))+rise*(l/L)**2; p=p+m*((q-d)*.75)[:,None]
        if clear: p=push(p,clear)
        live&=~((((p-s.v[j])*s.o[j]).sum(1)>over)&s.b[j])&(l<=L)
        if stop is not None: live&=~stop(p)
        if not live.any(): break
        for i in np.nonzero(live)[0]: P[i].append(p[i]); M[i].append(m[i])
    return [(np.array(a),np.array(b)) for a,b in zip(P,M)]
def drape(p):
    """perto do ombro o cabelo escolhe cair na frente ou atrás"""
    k=smo(.60,.545,p[:,1])*smo(.040,.065,np.abs(p[:,0]))*smo(.36,.44,p[:,1])*smo(58,72,az(p))*smo(138,124,az(p)); return np.stack([-np.sign(p[:,0])*k*.9,0*k,np.where(p[:,2]>.045,1.2,-1.5)*k],1)
def radial(c=(0,.775,.0),g=.5,fwd=0.):
    c=A3(*c); return lambda p:drape(p)+nrm((p-c)*[1,0,1])+A3(0,-g,fwd)-(smo(.70,.62,p[:,1])*2)[:,None]*A3(0,1,0)
def parted(x0=0.,back=.35,g=.6,zf=.09,front=.0):
    def f(p):
        b=smo(.035,-.025,p[:,2]); s=np.tanh((p[:,0]-x0)*160)*(1-b)+b*p[:,0]*9; k=smo(.72,.60,p[:,1])[:,None]; return drape(p)+np.stack([s,-g*np.ones(len(p)),mix(-back,front,smo(.05,zf,p[:,2]))],1)*(1-k*.85)-k*A3(0,1.6,0)
    return f
def to(T): T=A3(*T); return lambda p:nrm(T-p)
def fringe(D,sel,F):
    """nas raízes de sel usa a direção F"""
    def f(p): k=sel(p)[:,None]; return np.where(k,F(p),D(p))
    return f
def lay(h,paths,w,t=.0028,tone=14,rank=None,**k):
    """guarda as mechas com largura, tom e onda um pouco diferentes"""
    for i,(p,n) in enumerate(paths):
        L=np.linalg.norm(np.diff(p,axis=0),axis=1).sum(); q=1 if L>.05 else max(.45,L/.05); e={a:(b() if callable(b) else b) for a,b in k.items()}; ww=w*R.uniform(.72,1.28)*q; h.add(p,n,ww,t*R.uniform(.8,1.2),R.normal(0,tone)-(0 if rank is None else rank[i]*26),**e)
def rnd(a,b): return lambda:R.uniform(a,b)
def curve(P,n=40):
    """curva lisa por pontos; as colunas depois da terceira vão junto"""
    P=np.asarray(P,float); t=np.r_[0,np.cumsum(np.linalg.norm(np.diff(P[:,:3],axis=0),axis=1)**.5)]; x=np.linspace(0,t[-1],n); m=np.gradient(P,t,axis=0); i=np.clip(np.searchsorted(t,x,'right')-1,0,len(t)-2); h=(t[i+1]-t[i])[:,None]; u=((x-t[i])[:,None])/h; return (2*u**3-3*u**2+1)*P[i]+(u**3-2*u**2+u)*h*m[i]+(-2*u**3+3*u**2)*P[i+1]+(u**3-u**2)*h*m[i+1]
def frames(p,ref=(0,0,1)):
    t=nrm(np.gradient(p,axis=0)); a=np.zeros_like(p); a[0]=nrm(A3(*ref)-t[0]*(t[0]@A3(*ref)))
    for i in range(1,len(p)): a[i]=nrm(a[i-1]-t[i]*(a[i-1]@t[i]))
    return t,a,np.cross(t,a)
def tail(h,P,n,w,t=.0035,tone=14,tip=.22,open_=1.,wave=0.,clear=.004,**k):
    """rabo: feixe de mechas em volta da curva P (x,y,z,raio)"""
    c=curve(P,46); T,a,b=frames(c[:,:3])
    for i in range(n):
        g=i*2.39996+R.uniform(-.2,.2); q=((i+.5)/n)**.5; q=.35+.65*q; e=1-R.uniform(0,tip)*(1-.3*q); m=int(len(c)*e); m=max(6,m); s=np.linspace(0,1,len(c)); r=c[:,3]*q*(1+(open_-1)*s**2); g=g+wave*np.sin(s*7+i)*.25; o=(np.cos(g)*a.T*r+np.sin(g)*b.T*r).T; p=c[:,:3]+o
        if clear: p=push(p,clear)
        e={x:(y() if callable(y) else y) for x,y in k.items()}; h.add(p[:m],nrm(o)[:m],w*R.uniform(.75,1.25),t*R.uniform(.8,1.2),R.normal(0,tone)-(1-q)*50,**e)
def ring(h,c,axis,r,w,shade=-70):
    """elástico"""
    x=nrm(np.cross(axis,A3(.3,.2,1))); y=np.cross(nrm(A3(*axis)),x); g=np.linspace(0,2*np.pi,20); o=np.cos(g)[:,None]*x+np.sin(g)[:,None]*y; h.add(A3(*c)+o*r,o,w,w,shade,TIE,2,gap=.006)
def ball(h,c,axis,r,n=46,w=.008,turns=.55,flat=.85,seed=5,**k):
    """coque: mechas enroladas em volta de uma bola"""
    c=A3(*c); ax=nrm(A3(*axis)); x=nrm(np.cross(ax,A3(.31,.17,.9))); h.add(c+np.linspace(-1,1,6)[:,None]*ax*r*flat*.8,np.tile(x,(6,1)),r*.72,r*.72,-40,TUBE,1); y=np.cross(ax,x); g=np.random.default_rng(seed)
    for i in range(n):
        t=np.linspace(0,1,26); f=2*np.pi*(i/n+turns*t*g.uniform(.8,1.2)); e=mix(-1.2,1.45,t)*g.uniform(.86,1.); rr=r*g.uniform(.93,1.05); o=(np.cos(e)*np.cos(f))[:,None]*x+(np.cos(e)*np.sin(f))[:,None]*y+(np.sin(e)*flat)[:,None]*ax; h.add(c+o*rr,nrm(o),w*g.uniform(.8,1.2),w*.42,g.normal(0,13),**dict(dict(taper=1,gap=.009),**k))
from estilos import make
if __name__=='__main__':
    make(globals()); zz=lambda d:np.where(d>=0,2*d,-2*d-1).astype(np.uint32)
    def var(u):
        o=bytearray()
        for x in np.asarray(u).reshape(-1).tolist():
            while x>127: o.append(x&127|128); x>>=7
            o.append(x)
        return bytes(o)
    df=lambda a:var(zz(np.diff(np.asarray(a,np.int64),prepend=0))); st=lambda t:struct.pack('<B',len(t.encode()))+t.encode(); TY=[]; [TY.append(h.typ) for h in ALL if h.typ not in TY]
    U=5000; hd=b'MH01'+struct.pack('<4i',len(cap),len(TY),len(ALL),B.nv)+df(cap)+b''.join(df(np.round(CV[:,i]*U)) for i in range(3))+b''.join(st(t) for t in TY); body=b''
    for h in ALL:
        l=h.l; P=np.vstack([x[8] for x in l]) if l else np.zeros((0,3)); M=np.vstack([x[9] for x in l]) if l else np.zeros((0,3)); s=struct.pack('<B',TY.index(h.typ))+st(h.name)+st(h.src)+struct.pack('<2i',len(l),len(P)); s+=df(np.clip(np.round(h.cap*8000),-120,4000))+df(np.round(h.shade))
        for i,k in ((0,1),(1,1),(2,20000),(3,20000),(4,1),(5,20000),(6,2000),(7,60)): s+=df([round(x[i]*k) for x in l])
        s+=df([len(x[8]) for x in l]); s+=b''.join(df(np.round(P[:,i]*U)) for i in range(3))+b''.join(df(np.round(M[:,i]*24)) for i in range(3)); body+=s; print(f'{h.typ:20} {h.name:26} {len(l):4} mechas {len(P):6} pontos {len(s)//1024:4} KB',h.src)
    out=hd+body; open(sys.argv[3],'wb').write(out); print(len(ALL),'penteados',len(out)//1024,'KB, comprimido',len(zlib.compress(out,9))//1024,'KB')
