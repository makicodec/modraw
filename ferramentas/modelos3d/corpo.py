"""Lê corpo.mc (o mesmo arquivo do app) e monta um corpo, como BodyKit em engine/Rig.kt."""
import struct,numpy as np
class Body:
    def __init__(s,path):
        d=open(path,'rb').read(); assert d[:4]==b'MC03'; s.nv,nq,s.nb,nj,s.k,np_,nc=struct.unpack_from('<7i',d,4); nj+=s.nb; s.d=np.frombuffer(d,np.uint8); s.p=32; n=s.nv+nj
        s.mean=s.points(n); s.coef=np.frombuffer(d,'<f4',108*s.k,s.p).reshape(108,s.k).astype(float); s.p+=432*s.k; s.part=np.stack([np.stack([np.cumsum(s.nums(n)) for _ in range(3)],1) for _ in range(s.k)]).astype(float)
        r=lambda:s.d[s.p:s.p+s.nv*4].reshape(4,-1).T.astype(int); s.bi=r(); s.p+=s.nv*4; s.bw=r(); s.p+=s.nv*4; s.quads=np.stack([np.cumsum(s.nums(nq)) for _ in range(4)],1)
    def nums(s,n):
        e=s.p+n*5; b=s.d[s.p:e]; end=np.nonzero(b<128)[0][:n]; st=np.r_[0,end[:-1]+1]; v=np.zeros(n,np.int64)
        for h in range(5):
            i=st+h; m=i<=end; v[m]|=(b[i[m]].astype(np.int64)&127)<<(7*h)
        s.p+=int(end[-1])+1; return np.where(v&1,-(v>>1)-1,v>>1)
    def points(s,n): o=struct.unpack_from('<4f',s.d.tobytes()[s.p:s.p+16]); s.p+=16; return np.stack([o[c]+np.cumsum(s.nums(n))*o[3] for c in range(3)],1)
    def rest(s,sex=1.,age=28.,muscle=.1,weight=-.05):
        th=lambda m:[max(0,-m),1-abs(m),max(0,m)]; g=[1-sex,sex]; t=(age-25)/65; a=[1-t,t]; m=th(muscle); p=th(weight*1.25 if weight>0 else weight*.88); w=np.zeros(108)
        for i in range(36): w[i]=g[i//18]*a[i//9%2]*m[i//3%3]*p[i%3]
        v=s.mean+np.einsum('c,cij->ij',(w@s.coef)*5e-5,s.part); return v[:s.nv],v[s.nv:]
