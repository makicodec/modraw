"""Junta em uma imagem as malhas gravadas por HairTestKt previa. Uso: cabelos_ver.py saida.png colunas tamanho giros arquivo..."""
import sys,os; sys.path[:0]=[os.path.dirname(os.path.abspath(__file__))]
import numpy as np; from PIL import Image,ImageDraw,ImageFont
def draw(f,yaws,S,ss=2,pitch=0):
    b=open(f,'rb').read(); n,t,_=np.frombuffer(b,'<i4',3); p=np.frombuffer(b,'<f4',n*3,12).reshape(-1,3).astype(float); N=np.frombuffer(b,'<f4',n*3,12+n*12).reshape(-1,3).astype(float); C=np.frombuffer(b,'u1',n*4,12+n*24).reshape(-1,4)[:,:3]/255.; T=np.frombuffer(b,'<i4',t*3,12+n*28).reshape(-1,3); C=np.minimum(C**2.2*1.55,1); u,T=np.unique(T,return_inverse=True); T=T.reshape(-1,3); p=p[u]; N=N[u]; C=C[u]; u=slice(None); lo,hi=p[u].min(0),p[u].max(0); c=(lo+hi)/2; c[0]=0; k=S*ss*.95/(hi[1]-lo[1]); o=[]; s=S*ss
    def ras(q,W,H):
        """guarda o triângulo mais perto de cada ponto da imagem"""
        q=q.astype(np.float32); a,b_,c_=(q[T[:,i]] for i in range(3)); x0=np.ceil(q[T][:,:,0].min(1)-.5).astype(int).clip(0,W-1); x1=np.floor(q[T][:,:,0].max(1)-.5).astype(int).clip(0,W-1); y0=np.ceil(q[T][:,:,1].min(1)-.5).astype(int).clip(0,H-1); y1=np.floor(q[T][:,:,1].max(1)-.5).astype(int).clip(0,H-1); w=(x1-x0+1); h=(y1-y0+1); m=w*h; Z=np.full(W*H,-1e9); F=np.full(W*H,-1); B=np.zeros((W*H,3)); den=(b_[:,0]-a[:,0])*(c_[:,1]-a[:,1])-(b_[:,1]-a[:,1])*(c_[:,0]-a[:,0]); ok=np.nonzero((den<-1e-6)&(x1>=x0)&(y1>=y0))[0]; cs=np.cumsum(m[ok]); st=0
        while st<len(ok):
            e=max(st+1,int(np.searchsorted(cs,(cs[st-1] if st else 0)+1_000_000))); g=ok[st:e]; st=e; r=np.repeat(g,m[g]); i=np.arange(len(r))-np.repeat(np.cumsum(m[g])-m[g],m[g]); x=x0[r]+i%w[r]; y=y0[r]+i//w[r]; X=(x+.5).astype(np.float32); Y=(y+.5).astype(np.float32); l1=((X-a[r,0])*(c_[r,1]-a[r,1])-(Y-a[r,1])*(c_[r,0]-a[r,0]))/den[r]; l2=((b_[r,0]-a[r,0])*(Y-a[r,1])-(b_[r,1]-a[r,1])*(X-a[r,0]))/den[r]; j=(l1>=-1e-6)&(l2>=-1e-6)&(l1+l2<=1+1e-6); r,x,y,l1,l2=(v[j] for v in(r,x,y,l1,l2)); z=a[r,2]*(1-l1-l2)+b_[r,2]*l1+c_[r,2]*l2; id_=y*W+x; up=np.nonzero(z>Z[id_])[0]; od=up[np.argsort(z[up])]; id_=id_[od]; Z[id_]=z[od]; F[id_]=r[od]; B[id_]=np.stack([1-l1[od]-l2[od],l1[od],l2[od]],1)     # o último de cada ponto é o mais perto
        return Z,F,B
    for y in yaws:
        a=np.radians(y); e=np.radians(pitch); M=np.array([[np.cos(a),0,-np.sin(a)],[0,1,0],[np.sin(a),0,np.cos(a)]]); M=np.array([[1,0,0],[0,np.cos(e),-np.sin(e)],[0,np.sin(e),np.cos(e)]])@M; q=(p-c)@M.T; q=np.stack([q[:,0]*k+s/2,s/2-q[:,1]*k,q[:,2]*k],1); Z,F,B=ras(q,s,s); hit=F>=0; f=T[F[hit]]; w=B[hit][:,:,None]; nn=((N@M.T)[f]*w).sum(1); nn/=np.maximum(np.linalg.norm(nn,axis=1,keepdims=True),1e-9); nn*=np.where(nn[:,2:]<-.05,-1,1); col=(C[f]*w).sum(1); P=(q[f]*w).sum(1); L=np.array([-.5,.62,.6]); L/=np.linalg.norm(L)
        # sombra: a mesma malha vista da luz
        l=L*[1,-1,1]; X=np.cross([0,1,0],l); X/=np.linalg.norm(X); Y=np.cross(l,X); G=np.stack([X,Y,l]); qs=(q-[s/2,s/2,0])@G.T; ps=(P-[s/2,s/2,0])@G.T; mm=qs[u].min(0); sc=700/np.ptp(qs[u][:,:2],0).max(); r=lambda v:np.stack([(v[:,0]-mm[0])*sc,(v[:,1]-mm[1])*sc,v[:,2]*sc],1); Zs,_,_=ras(r(qs),702,702); pp=r(ps); sh=np.zeros(len(pp))
        for dx in(-1.5,0,1.5):
            for dy in(-1.5,0,1.5): sh+=pp[:,2]>=Zs[(pp[:,1]+dy).astype(int).clip(0,701)*702+(pp[:,0]+dx).astype(int).clip(0,701)]-7
        d=np.clip(nn@L,0,1)*sh/9; sp=np.clip(nn@((L+[0,0,1])/np.linalg.norm(L+[0,0,1])),0,1)**22*.10*(d>0); v=col*(.27*(.72+.34*nn[:,1:2])+1.0*d[:,None])+sp[:,None]; im=np.full((s*s,3),.30); im[hit]=v; im=(np.clip(im,0,1)**(1/2.2)*255).astype(np.uint8).reshape(s,s,3); o.append(Image.fromarray(im).resize((S,S),Image.BOX))
    return o
if __name__=='__main__':
    out,cols,S,yaws=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),[float(x) for x in sys.argv[4].split(',')]; l=[]
    try: F=ImageFont.truetype('arial.ttf',max(12,S//17))
    except OSError: F=None
    from concurrent.futures import ThreadPoolExecutor as Pool
    for f,r in zip(sys.argv[5:],Pool(3).map(lambda f:draw(f,yaws,S),sys.argv[5:])):
        for im in r: ImageDraw.Draw(im).text((5,4),os.path.basename(f)[3:-4],fill=(255,255,255),font=F); l.append(im)
    r=(len(l)+cols-1)//cols; o=Image.new('RGB',(cols*S,r*S)); [o.paste(x,(i%cols*S,i//cols*S)) for i,x in enumerate(l)]; o.save(out)
