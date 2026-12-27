"""Gera os modelos do app a partir do Human Base Meshes (CC0) e do Écorché (CC BY-SA 4.0). Uso: gera.py blend glb saida previa.png"""
import sys,os,struct,zlib,time; sys.path[:0]=[os.path.dirname(os.path.abspath(__file__)),os.path.dirname(os.path.abspath(__file__))+'/lib']
import numpy as np, fast_simplification as fs
from blend import Blend; from cc import model,tris,normals; from previa import draw,sheet; import glb
b=Blend(sys.argv[1]); out=sys.argv[3]; pics=[]
Z=lambda v:np.stack([v[:,0],v[:,2],-v[:,1]],1)
def surf(names,levels):
    V=[];T=[];n=0
    for nm,l in zip(names,levels): v,q=model(b,nm,l); V.append(Z(v)); T.append(tris(q)+n); n+=len(v)
    return np.vstack(V),np.vstack(T)
def dec(v,t,n,agg=3):
    c=v.mean(0); k=1/np.ptp(v,0).max(); a,f=fs.simplify(((v-c)*k).astype(np.float32),t.astype(np.int32),target_count=int(n),agg=agg); return a/k+c,f.astype(np.int64)
def near(a,v,c):
    o=np.zeros((len(a),3))
    for i in range(0,len(a),400): d=((a[i:i+400,None]-v[None])**2).sum(2); o[i:i+400]=c[d.argmin(1)]
    return o
def zz(d): return np.where(d>=0,2*d,-2*d-1).astype(np.uint32)
def var(u):
    o=bytearray()
    for x in u.tolist():
        while x>127: o.append(x&127|128); x>>=7
        o.append(x)
    return bytes(o)
def write(name,v,t,c=None):
    d=(v[t[:,0]]!=v[t[:,1]]).any(1)&(v[t[:,1]]!=v[t[:,2]]).any(1)&(v[t[:,0]]!=v[t[:,2]]).any(1); t=t[d]; _,first=np.unique(t.reshape(-1),return_index=True); order=t.reshape(-1)[np.sort(first)]; m=np.full(len(v),-1); m[order]=np.arange(len(order)); v=v[order]; t=m[t]; c=None if c is None else c[order]
    lo=v.min(0); k=np.ptp(v,0).max()/65535; q=np.round((v-lo)/k).astype(np.int64); s=b'MD31'+struct.pack('<iii4f',len(v),len(t),0 if c is None else 1,*lo,k)
    for i in range(3): s+=var(zz(np.diff(q[:,i],prepend=0)))
    if c is not None:
        srgb=np.where(c<=.0031308,c*12.92,1.055*np.maximum(c,1e-9)**(1/2.4)-.055); u=(srgb*255).round().clip(0,255).astype(np.int64)
        for i in range(3): s+=(np.diff(u[:,i],prepend=0)%256).astype(np.uint8).tobytes()
    s+=var(zz(np.diff(t.reshape(-1),prepend=0))); open(f'{out}/{name}.m3d','wb').write(s); print(name,len(v),'pontos',len(t),'triângulos',len(s)//1024,'KB, comprimido',len(zlib.compress(s,9))//1024,'KB',np.ptp(v,0).round(3),flush=True); return v,t,c
def show(v,t,c=None,flat=False,yaw=30):
    w=np.stack([v[:,0],-v[:,2],v[:,1]],1); col=None
    if c is not None: col=((c[t].mean(1))**(1/2.2)*255*1.25).clip(0,255)
    pics.append(draw(w,t,yaw,flat=flat,col=col))
def put(name,v,t,o,c=None,flat=False): v,t,c=write(name,v-o,t,c); show(v,t,c,flat)
P=glb.load(sys.argv[2])
def clip(p,f,g):
    # guarda os triângulos que encostam na região e puxa para o plano de corte os pontos que passaram dele
    k=f(p['v']); t=p['t'][k[p['t']].any(1)]
    if not len(t): return None
    v=p['v'].copy(); u=np.unique(t); u=u[~k[u]]; v[u]=g(v[u]); return dict(p,v=v,t=t)
def visible(ps,px=700,eps=.0045):
    V=np.vstack([p['v'] for p in ps]); off=np.cumsum([0]+[len(p['v']) for p in ps]); T=np.vstack([p['t']+o for p,o in zip(ps,off)]); C=V[T]; pts=np.concatenate([C.mean(1),(C[:,0]+C[:,1])/2,(C[:,1]+C[:,2])/2,(C[:,0]+C[:,2])/2]); n=len(T); see=np.zeros(n,bool); ext=np.ptp(V,0).max()*1.5; mid=(V.min(0)+V.max(0))/2; N=np.cross(C[:,1]-C[:,0],C[:,2]-C[:,0]); g=(1+5**.5)/2
    for i in range(40):
        z=1-2*(i+.5)/40; r=(1-z*z)**.5; a=2*np.pi*i/g; d=np.array([r*np.cos(a),z,r*np.sin(a)]); u=np.cross(d,[0,1,0] if abs(z)<.9 else [1,0,0]); u/=np.linalg.norm(u); w=np.cross(d,u); q=pts-mid; x=((q@u)/ext+.5)*px; y=((q@w)/ext+.5)*px; k=x.astype(int)*px+y.astype(int); h=q@d; B=np.full(px*px,-9.); np.maximum.at(B,k,h); see|=((h>B[k]-eps).reshape(4,n).any(0))&(N@d>-.2*np.linalg.norm(N,axis=1))
    o=[]
    for p,a in zip(ps,np.cumsum([0]+[len(p['t']) for p in ps])):
        k=see[a:a+len(p['t'])]
        if k.any(): o.append(dict(p,t=p['t'][k]))
    return o
def muscle(name,ps,target,o,R=None,keep=60):
    ps=visible(ps); tot=sum(len(p['t']) for p in ps); print(' visíveis',len(ps),tot); V=[];T=[];C=[];n=0; r=min(1,target/tot)
    for p in ps:
        used,inv=np.unique(p['t'],return_inverse=True); v=p['v'][used]; c=p['c'][used]; t=inv.reshape(-1,3); a,f=(v,t) if len(t)*r<keep/2 or r==1 else dec(v,t,max(keep,len(t)*r)); c=near(a,v,c) if a is not v else c; V.append(a);T.append(f+n);C.append(c);n+=len(a)
    V=np.vstack(V)
    if R is not None: V=(V-o)@R.T; o=0
    put(name,V,np.vstack(T),o,np.vstack(C))
E='GEO-head_sculpting_realistic'
# cabeça: medidas reais, com a origem no meio do rosto
v,t=surf(['OB'+E,'OB'+E+'.sclera.L','OB'+E+'.sclera.R'],[2,1,1]); top=v[:,1].max(); cx=v[np.abs(v[:,1]-top)<.02][:,0].mean(); zc=v[v[:,1]>top-.2][:,2]; o=np.array([cx,top-.15,(zc.min()+zc.max())/2]); put('cabeca',*dec(v,t,72000),o)
v,t=surf(['OBHead - Planar'],[4]); v,t=dec(v,t,30000); o=np.array([(v[:,0].min()+v[:,0].max())/2,v[:,1].max()-.112,(v[:,2].min()+v[:,2].max())/2]); put('cabeca-planos',v,t,o,flat=True)
hd=[p for p in P if 'nterior' not in p['name'] or p['layer']!='skeleton']; f=lambda v:(v[:,1]>1.372+.03*np.abs(v[:,0])/.15)&(np.abs(v[:,0])<.165)
def g(v): v=v.copy(); v[:,0]=v[:,0].clip(-.165,.165); v[:,1]=np.maximum(v[:,1],1.372+.03*np.abs(v[:,0])/.15); return v
ps=[q for q in(clip(p,f,g) for p in hd) if q]; o=np.array([0,1.7144-.15,.015]); muscle('cabeca-musculos',ps,80000,o)
# mão direita, dorso para a frente
v,t=surf(['OBHand  - Realistic'],[2]); o=(v.min(0)+v.max(0))/2; put('mao',v,t,o); put('mao-planos',*dec(v,t,900),o,flat=True); H=np.ptp(v,0)[1]
f=lambda v:(v[:,0]<-.17)&(v[:,1]<.99); g=lambda v:np.stack([np.minimum(v[:,0],-.17),np.minimum(v[:,1],.99),v[:,2]],1); ps=[q for q in(clip(p,f,g) for p in P) if q]; A=np.vstack([p['v'][np.unique(p['t'])] for p in ps]); hi=A[A[:,1]>.96].mean(0); tip=np.vstack([p['v'] for p in ps if p['name'].startswith('Distal phalanx of right middle')]).mean(0); d=hi-tip; d/=np.linalg.norm(d); x=np.cross([0,0,-1.],-d); x/=np.linalg.norm(x); x=np.cross(d,[0,0,-1.]); x/=np.linalg.norm(x); z=np.cross(x,d); R=np.stack([x,d,z]); W=(A-tip)@R.T; m=(W.min(0)+W.max(0))/2; muscle('mao-musculos',ps,45000,tip+m@R,R)
# corpo
E='OBGEO-body_male_realistic'; v,t=surf([E,E+'.eye.L',E+'.eye.R'],[1,0+1,1]); o=(v.min(0)+v.max(0))/2; o[2]=v[v[:,1]<v[:,1].max()-.3][:,2].mean(); put('corpo',v,t,o); a,f=dec(v[:0+len(v)],t,1700); put('corpo-planos',a,f,o,flat=True)
o=np.array([0,.858,0.]); muscle('corpo-musculos',P,100000,o,keep=30)
sheet(pics,sys.argv[4],3)
