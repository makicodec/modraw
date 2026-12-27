"""desenhista rápido só para conferir: amostra cada triângulo e guarda o mais perto"""
import numpy as np
from PIL import Image
def norm(a): return a/np.maximum(np.linalg.norm(a,axis=-1,keepdims=True),1e-12)
def vnor(v,t):
    n=np.zeros_like(v); c=np.cross(v[t[:,1]]-v[t[:,0]],v[t[:,2]]-v[t[:,0]])
    for i in range(3):
        for k in range(3): n[:,k]+=np.bincount(t[:,i],c[:,k],len(v))
    return norm(n)
def shot(v,t,col,yaw=0,pitch=0,c=None,h=1.9,W=500,H=900,n=None,ss=2,light=(-.5,.6,.65),face=None,extra=None):
    """col: cor por ponto (0-1) ou por face; extra(bary,tri)->multiplicador"""
    a,b=np.radians(yaw),np.radians(pitch); R=np.array([[np.cos(a),0,-np.sin(a)],[np.sin(a)*np.sin(b),np.cos(b),np.cos(a)*np.sin(b)],[np.sin(a)*np.cos(b),-np.sin(b),np.cos(a)*np.cos(b)]])
    c=(v.min(0)+v.max(0))/2 if c is None else np.array(c); n=vnor(v,t) if n is None else n; p=(v-c)@R.T; q=n@R.T; W*=ss;H*=ss; k=H/h; x=np.stack([W/2+p[:,0]*k,H/2-p[:,1]*k],1); T=x[t]
    fz=q[t].mean(1)[:,2]; m=(fz>-.35)&(T[:,:,0].max(1)>0)&(T[:,:,0].min(1)<W)&(T[:,:,1].max(1)>0)&(T[:,:,1].min(1)<H); ti=np.nonzero(m)[0]; T=T[ti]
    e=np.max([np.abs(T[:,0]-T[:,1]).max(1),np.abs(T[:,1]-T[:,2]).max(1),np.abs(T[:,0]-T[:,2]).max(1)],0); N=np.clip(np.ceil(e*1.25).astype(int)+1,1,60); Z=np.full(W*H,-9.); out=np.zeros((W*H,3)); L=norm(np.array(light,float)); I=np.full(W*H,-1); B=np.zeros((W*H,3))
    for s in np.unique(N):
        g=np.array([(i+1/3,j+1/3) for i in range(s) for j in range(s-i)]+[(i+2/3,j+2/3) for i in range(s-1) for j in range(s-1-i)])/s; g=np.c_[g,1-g.sum(1)]; f=ti[N==s]
        for o in range(0,len(f),max(1,3000000//len(g))):
            u=f[o:o+max(1,3000000//len(g))]; tt=t[u]; P=np.einsum('gk,fkd->fgd',g,np.concatenate([x[tt],p[tt][:,:,2:]],2)).reshape(-1,3); ix=P[:,0].astype(int);iy=P[:,1].astype(int); ok=(P[:,0]>=0)&(ix<W)&(P[:,1]>=0)&(iy<H); key=(iy*W+ix)[ok]; z=P[ok,2]; fi=np.repeat(u,len(g))[ok]; bb=np.tile(g,(len(u),1))[ok]
            r=np.argsort(z,kind='stable'); key,z,fi,bb=key[r],z[r],fi[r],bb[r]; w=z>=Z[key]; key,z,fi,bb=key[w],z[w],fi[w],bb[w]; Z[key]=z; I[key]=fi; B[key]=bb
    k=np.nonzero(I>=0)[0]; f=t[I[k]]; b=B[k]; nn=norm((q[f]*b[:,:,None]).sum(1)); cc=col[I[k]] if face else (col[f]*b[:,:,None]).sum(1)
    if extra is not None: cc=extra(cc,I[k],b)
    d=np.clip(nn@L*.9+.1,0,1); hh=norm(L+[0,0,1]); sp=np.clip(nn@hh,0,1)**30*.12; am=.26+.12*nn[:,1]; o=cc**2.2*(am+d)[:,None]+sp[:,None]; out[:]=.55**2.2; out[k]=o; im=np.clip(out,0,1).reshape(H,W,3).reshape(H//ss,ss,W//ss,ss,3).mean((1,3))**(1/2.2); return (im*255).astype(np.uint8)
def sheet(l,f): Image.fromarray(np.hstack(l)).save(f)
