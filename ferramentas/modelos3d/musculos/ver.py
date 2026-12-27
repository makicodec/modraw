import sys; import numpy as np; from olha import *; from PIL import Image
def go(mode,views,W,H,out,cols):
    z=np.load(f'out/x_{mode}.npz'); T,P,tau,F,D,mus,bun=(z[k] for k in('T','P','tau','F','D','mus','bun')); P=P@np.load('out/R_mao.npy').T if mode=='mao' else P; LU=open('out/ordem.txt',encoding='utf-8').read().split('\n'); LU={k:i for i,k in enumerate(LU)}; bone=np.isin(mus,[LU[k] for k in('maca_rosto','mandibula','cranio','ossos_mao','clavicula','esterno','cotovelo','patela','tibia','fibula','calcaneo','ossos_pe','corte')]); sk=np.isin(mus,[LU['orelha'],LU['nariz']]); red=np.array([.66,.17,.13]); wht=np.array([.90,.84,.73]); col=red*(1-tau[:,None])+wht*tau[:,None]; col[bone]=[.88,.84,.74]; col[sk]=[.8,.62,.52]; ol=mus==LU['olho']; col[ol]=np.where(bun[ol][:,None]>.7,.03,np.where(bun[ol][:,None]>.2,[.35,.22,.12],.93))
    fl=~(bone|sk|ol)
    def extra(c,f,b):
        t=T[f]; g=lambda q:(q[t]*b).sum(1); fv,d,ta=g(F),g(D),g(tau); m_=fl[t[:,0]]; s=.5+.5*np.sin(fv*2*np.pi/1.7+1.3*np.sin(fv*.9)); m=1-m_*.16*s*(1-.55*ta); seam=np.exp(-(d/1.)**2)*.5+np.exp(-(d/4.)**2)*.15; return c*(m*(1-seam*np.where(sk[t[:,0]]|ol[t[:,0]],.2,1)))[:,None]
    r=[shot(P,T,col,yw,pt,c=(None if c is None else c),h=h,W=W,H=H,extra=extra,light=(-.65,.6,.45)) for c,h,yw,pt in views]; Image.fromarray(np.vstack([np.hstack(r[i:i+cols]) for i in range(0,len(r),cols)])).save(out)
if sys.argv[1]=='corpo': go('corpo',[(None,1.85,y,0) for y in(0,45,100,180,225)],420,900,'v1.png',5)
if sys.argv[1]=='cabeca': go('cabeca',[(None,.34,y,0) for y in(0,40,90,150)],560,640,'v2.png',4)
if sys.argv[1]=='mao': z=np.load('out/x_mao.npz')['P']@np.load('out/R_mao.npy').T; c=(z.min(0)+z.max(0))/2; go('mao',[(c,.3,y,p) for y,p in((0,0),(180,0),(90,0),(-90,0))],560,560,'v3.png',4)
