import numpy as np; from PIL import Image
def draw(v,t,yaw=30,size=420,flat=False,col=None,n=None,light=(-.45,-.6,.65)):
    """Prévia simples: pontos sobre os triângulos com profundidade. z para cima, frente em -y."""
    a=np.radians(yaw); R=np.array([[np.cos(a),-np.sin(a),0],[np.sin(a),np.cos(a),0],[0,0,1]]); p=v@R.T; lo,hi=p.min(0),p.max(0); k=size*.94/max(hi[0]-lo[0],hi[2]-lo[2]); p=(p-(lo+hi)/2)*k; A,B,C=p[t[:,0]],p[t[:,1]],p[t[:,2]]; fn=np.cross(B-A,C-A); ar=np.linalg.norm(fn,axis=1); fn/=np.maximum(ar,1e-12)[:,None]
    keep=fn[:,1]<.05; idx=np.nonzero(keep)[0]; m=np.clip(np.ceil(ar[idx]*1.6).astype(int),1,60000); r=np.repeat(idx,m); g=np.random.default_rng(1); u=g.random((len(r),2)); f=u.sum(1)>1; u[f]=1-u[f]; w=np.stack([1-u.sum(1),u[:,0],u[:,1]],1); P=A[r]*w[:,:1]+B[r]*w[:,1:2]+C[r]*w[:,2:]
    if flat: N=fn[r]
    else:
        nn=(n if n is not None else __import__('cc').normals(v,t))@R.T; N=nn[t[r,0]]*w[:,:1]+nn[t[r,1]]*w[:,1:2]+nn[t[r,2]]*w[:,2:]; N/=np.maximum(np.linalg.norm(N,axis=1,keepdims=True),1e-9)
    l=np.array(light); l/=np.linalg.norm(l); s=.22+.78*np.clip(N@l,0,1); base=np.array([215,195,170.]) if col is None else col[r]; c=base*s[:,None]; x=(P[:,0]+size/2).astype(int).clip(0,size-1); y=(size/2-P[:,2]).astype(int).clip(0,size-1); o=np.argsort(-P[:,1]); im=np.full((size,size,3),150,np.uint8); im[y[o],x[o]]=c[o].clip(0,255); return Image.fromarray(im)
def sheet(l,path,cols=4):
    s=l[0].width; r=(len(l)+cols-1)//cols; o=Image.new('RGB',(cols*s,r*s))
    for i,x in enumerate(l): o.paste(x,(i%cols*s,i//cols*s))
    o.save(path)
