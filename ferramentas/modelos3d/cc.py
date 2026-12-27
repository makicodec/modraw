# Subdivisão de Catmull-Clark com o relevo do multires aplicado como no Blender (posição limite + deslocamento em coordenadas tangentes).
import struct,numpy as np
from blend import Blend
ID=lambda b:b.structs[b.sidx['Object']][1]['id'][4]+b.structs[b.sidx['ID']][1]['name'][4]
def load(b,name):
    for o in b.of('OB'):
        if b.d[o[5]+ID(b):o[5]+ID(b)+66].split(b'\0')[0].decode()==name: break
    else: raise KeyError(name)
    m=b.by[b.get('Object',o[5],'data')]; loc=np.array(b.get('Object',o[5],'loc')); nl=b.tlen[b.types.index('CustomDataLayer')]
    def layer(cd,want,typ=None):
        p=b.get('Mesh',m[5],cd); n=b.get('CustomData',p,'totlayer')
        if not n: return None
        q=b.by[b.get('CustomData',p,'layers')][5]
        for i in range(n):
            z=q+i*nl
            if (typ is None or b.get('CustomDataLayer',z,'type')==typ) and (want is None or b.get('CustomDataLayer',z,'name')==want): return b.by.get(b.get('CustomDataLayer',z,'data'))
    nv,npoly,nloop=(b.get('Mesh',m[5],k) for k in('totvert','totpoly','totloop'))
    v=np.frombuffer(b.d,'<f4',nv*3,layer('vdata','position')[5]).reshape(-1,3).astype(float); f='size' if 'size' in b.structs[b.sidx['Object']][1] else 'scale'; k=np.array(b.get('Object',o[5],f)); rx,ry,rz=b.get('Object',o[5],'rot'); A=lambda t:(np.cos(t),np.sin(t)); (cx,sx),(cy,sy),(cz,sz)=A(rx),A(ry),A(rz); R=np.array([[cz,-sz,0],[sz,cz,0],[0,0,1]])@np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]])@np.array([[1,0,0],[0,cx,-sx],[0,sx,cx]]); rel=float(k.mean()); W=lambda z:(z*k)@R.T+loc; c=np.frombuffer(b.d,'<i4',nloop,layer('ldata','.corner_vert')[5]); off=np.frombuffer(b.d,'<i4',npoly+1,b.by[b.get('Mesh',m[5],'poly_offset_indices')][5]); D=None
    md=layer('ldata',None,19)
    if md:
        S=b.structs[b.sidx['MDisps']][1]; sz=b.tlen[b.types.index('MDisps')]; D=[]
        for i in range(nloop):
            z=md[5]+i*sz; t=b.get('MDisps',z,'totdisp'); p=b.get('MDisps',z,'disps'); D.append(np.frombuffer(b.d,'<f4',t*3,b.by[p][5]).reshape(-1,3) if t and p in b.by else None)
    return v,[c[off[i]:off[i+1]] for i in range(npoly)],D,W
def refine(v,q,uv):
    # q: (n,4) vértices; uv: (n,4,3) = face base e posição na face; devolve o nível seguinte
    n=len(v); f=v[q].mean(1); e=np.stack([q,np.roll(q,-1,1)],2).reshape(-1,2); k=np.sort(e,1); E,inv=np.unique(k,axis=0,return_inverse=True); inv=inv.reshape(-1); cnt=np.bincount(inv,minlength=len(E)); fs=np.zeros((len(E),3)); np.add.at(fs,inv,np.repeat(f,4,0)); mid=(v[E[:,0]]+v[E[:,1]])/2; bd=cnt==1; ep=np.where(bd[:,None],mid,(v[E[:,0]]+v[E[:,1]]+fs)/4)
    val=np.bincount(E.reshape(-1),minlength=n); R=np.zeros((n,3)); np.add.at(R,E[:,0],mid); np.add.at(R,E[:,1],mid); fv=np.bincount(q.reshape(-1),minlength=n); F=np.zeros((n,3)); np.add.at(F,q.reshape(-1),np.repeat(f,4,0)); N=np.maximum(val,1)[:,None]; nv=(F/np.maximum(fv,1)[:,None]+2*R/N+(N-3)*v)/N
    B=np.zeros(n); S=np.zeros((n,3))
    for a,c in((0,1),(1,0)): np.add.at(B,E[bd,a],1); np.add.at(S,E[bd,a],v[E[bd,c]])
    w=B>=2; nv[w]=(6*v[w]+S[w])/8
    P=np.vstack([nv,ep,f]); ei=inv.reshape(-1,4)+n; fi=np.arange(len(q))+n+len(E); prev=np.roll(ei,1,1); pm=np.roll(uv,1,1); nx=np.roll(uv,-1,1); c=uv.mean(1); Q=[];U=[]
    for i in range(4):
        # mantém o canto 0 da face base no canto 0 de cada filha, para o (u,v) ficar alinhado
        a=[None]*4; u=[None]*4; a[i]=q[:,i]; u[i]=uv[:,i]; a[(i+1)%4]=ei[:,i]; u[(i+1)%4]=(uv[:,i]+nx[:,i])/2; a[(i+2)%4]=fi; u[(i+2)%4]=c; a[(i+3)%4]=prev[:,i]; u[(i+3)%4]=(uv[:,i]+pm[:,i])/2; Q.append(np.stack(a,1)); U.append(np.stack(u,1))
    return P,np.stack(Q,1).reshape(-1,4),np.stack(U,1).reshape(-1,4,3)
def limit(v,q):
    n=len(v); f=v[q].sum(1); e=np.stack([q,np.roll(q,-1,1)],2).reshape(-1,2); E,cnt=np.unique(np.sort(e,1),axis=0,return_counts=True); val=np.bincount(E.reshape(-1),minlength=n); s=np.zeros((n,3)); np.add.at(s,E[:,0],v[E[:,1]]); np.add.at(s,E[:,1],v[E[:,0]]); F=np.zeros((n,3)); np.add.at(F,q[:,0],v[q[:,2]]); np.add.at(F,q[:,2],v[q[:,0]]); np.add.at(F,q[:,1],v[q[:,3]]); np.add.at(F,q[:,3],v[q[:,1]])
    N=np.maximum(val,1)[:,None].astype(float); L=(N*N*v+4*s+F)/(N*(N+5)); bd=cnt==1; B=np.zeros(n); S=np.zeros((n,3))
    for a,c in((0,1),(1,0)): np.add.at(B,E[bd,a],1); np.add.at(S,E[bd,a],v[E[bd,c]])
    w=B>=2; L[w]=(4*v[w]+S[w])/6; return L
def build(v,faces,D,level,top):
    """level: quantas subdivisões devolver; top: nível do relevo guardado. As faces que não são quadradas viram quadrados no primeiro passo."""
    quad=np.array([len(f)==4 for f in faces]); start=np.concatenate([[0],np.cumsum([len(f) for f in faces])]); L=max(level,1)
    # tudo passa por cantos: cada canto da malha base vira um quadrado, com a grade do multires inteira sobre ele
    q0=[];uv0=[];pt=[]
    n=len(v); f=np.array([v[x].mean(0) for x in faces]); em={};fs=[]
    for i,x in enumerate(faces):
        for a in range(len(x)):
            k=(min(x[a],x[a-1]),max(x[a],x[a-1])); em.setdefault(k,[]).append(i)
    keys=list(em); ix={k:j+n for j,k in enumerate(keys)}; ep=np.array([(v[k[0]]+v[k[1]])/2 if len(em[k])==1 else (v[k[0]]+v[k[1]]+f[em[k][0]]+f[em[k][1]])/4 for k in keys])
    R=np.zeros((n,3));val=np.zeros(n);F=np.zeros((n,3));fv=np.zeros(n);S=np.zeros((n,3));B=np.zeros(n)
    for k in keys:
        m=(v[k[0]]+v[k[1]])/2
        for a,b in((k[0],k[1]),(k[1],k[0])):
            R[a]+=m;val[a]+=1
            if len(em[k])==1: S[a]+=v[b];B[a]+=1
    for i,x in enumerate(faces):
        for a in x: F[a]+=f[i];fv[a]+=1
    N=np.maximum(val,1)[:,None]; nv=(F/np.maximum(fv,1)[:,None]+2*R/N+(N-3)*v)/N; w=B>=2; nv[w]=(6*v[w]+S[w])/8
    P=np.vstack([nv,ep,f]); base=n+len(keys)
    for i,x in enumerate(faces):
        m=len(x)
        for a in range(m):
            nx,pv=x[(a+1)%m],x[a-1]; q0.append([base+i,ix[(min(x[a],nx),max(x[a],nx))],x[a],ix[(min(x[a],pv),max(x[a],pv))]]); g=start[i]+a; uv0.append([[g,0,0],[g,1,0],[g,1,1],[g,0,1]])
    q=np.array(q0);uv=np.array(uv0,float); v=P
    for _ in range(L-1): v,q,uv=refine(v,q,uv)
    lim=limit(v,q)
    if D is None: return lim,q
    # grade: (0,0) no centro da face, x na direção da aresta seguinte, y na da anterior; dPdx e dPdy vêm da superfície limite
    side=int(round(len(next(d for d in D if d is not None))**.5)); out=np.zeros_like(lim); cnt=np.zeros(len(lim)); a=lim[q]
    dx=[a[:,1]-a[:,0],a[:,1]-a[:,0],a[:,2]-a[:,3],a[:,2]-a[:,3]]; dy=[a[:,3]-a[:,0],a[:,2]-a[:,1],a[:,2]-a[:,1],a[:,3]-a[:,0]]
    G=np.zeros((len(D),side,side,3))
    for i,d in enumerate(D):
        if d is not None: G[i]=d.reshape(side,side,3)
    # tangentes médias por (grade, vértice): junta os quadrados da mesma grade
    key=np.round(uv[:,:,0]).astype(np.int64)*len(lim)+q; K,inv=np.unique(key.reshape(-1),return_inverse=True); inv=inv.reshape(-1); X=np.zeros((len(K),3));Y=np.zeros((len(K),3)); np.add.at(X,inv,np.stack(dx,1).reshape(-1,3)); np.add.at(Y,inv,np.stack(dy,1).reshape(-1,3)); g=(K//len(lim)).astype(int); vi=(K%len(lim)).astype(int); pos=np.zeros((len(K),2)); pos[inv]=uv.reshape(-1,3)[:,1:]
    nrm=lambda z:z/np.maximum(np.linalg.norm(z,axis=1,keepdims=True),1e-12); T=nrm(X);U=nrm(Y);W=nrm(np.cross(X,Y)); return lim,q,(G,side,g,vi,pos,T,U,W)
def model(b,name,level):
    v,f,D,W3=load(b,name); r=build(v,f,D,level,0)
    if D is None: lim,q=r; return W3(lim),q[:,::-1]
    lim,q,(G,side,g,vi,pos,T,U,W)=r; x=pos[:,0]*(side-1); y=pos[:,1]*(side-1); x0=np.minimum(x.astype(int),side-2); y0=np.minimum(y.astype(int),side-2); a=(x-x0)[:,None]; c=(y-y0)[:,None]
    d=(G[g,y0,x0]*(1-a)+G[g,y0,x0+1]*a)*(1-c)+(G[g,y0+1,x0]*(1-a)+G[g,y0+1,x0+1]*a)*c
    o=T*d[:,:1]+U*d[:,1:2]-W*d[:,2:]; s=np.zeros_like(lim); n=np.zeros(len(lim)); np.add.at(s,vi,o); np.add.at(n,vi,1); return W3(lim+s/np.maximum(n,1)[:,None]),q[:,::-1]
def tris(q): return np.vstack([q[:,[0,1,2]],q[:,[0,2,3]]])
def normals(v,t):
    n=np.cross(v[t[:,1]]-v[t[:,0]],v[t[:,2]]-v[t[:,0]]); o=np.zeros_like(v)
    for i in range(3): np.add.at(o,t[:,i],n)
    return o/np.maximum(np.linalg.norm(o,axis=1,keepdims=True),1e-20)
