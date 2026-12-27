"""Partes comuns: tira o que nunca aparece e copia a cor do ponto mais próximo."""
import numpy as np
def near(a,v,c):
    o=np.zeros((len(a),3))
    for i in range(0,len(a),400): d=((a[i:i+400,None]-v[None])**2).sum(2); o[i:i+400]=c[d.argmin(1)]
    return o
def visible(ps,px=700,eps=.0045):
    V=np.vstack([p['v'] for p in ps]); off=np.cumsum([0]+[len(p['v']) for p in ps]); T=np.vstack([p['t']+o for p,o in zip(ps,off)]); C=V[T]; pts=np.concatenate([C.mean(1),(C[:,0]+C[:,1])/2,(C[:,1]+C[:,2])/2,(C[:,0]+C[:,2])/2]); n=len(T); see=np.zeros(n,bool); ext=np.ptp(V,0).max()*1.5; mid=(V.min(0)+V.max(0))/2; N=np.cross(C[:,1]-C[:,0],C[:,2]-C[:,0]); g=(1+5**.5)/2
    for i in range(40):
        z=1-2*(i+.5)/40; r=(1-z*z)**.5; a=2*np.pi*i/g; d=np.array([r*np.cos(a),z,r*np.sin(a)]); u=np.cross(d,[0,1,0] if abs(z)<.9 else [1,0,0]); u/=np.linalg.norm(u); w=np.cross(d,u); q=pts-mid; x=((q@u)/ext+.5)*px; y=((q@w)/ext+.5)*px; k=x.astype(int)*px+y.astype(int); h=q@d; B=np.full(px*px,-9.); np.maximum.at(B,k,h); see|=((h>B[k]-eps).reshape(4,n).any(0))&(N@d>-.2*np.linalg.norm(N,axis=1))
    o=[]
    for p,a in zip(ps,np.cumsum([0]+[len(p['t']) for p in ps])):
        k=see[a:a+len(p['t'])]
        if k.any(): o.append(dict(p,t=p['t'][k]))
    return o
