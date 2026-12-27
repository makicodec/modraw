"""Peças comuns dos geradores de músculos: a pele do corpo médio em malha fina e o Écorché levado para a mesma postura."""
import os,pickle,sys,re,time; sys.path.insert(0,os.path.join(os.path.dirname(os.path.abspath(__file__)),'..')); os.chdir(os.path.dirname(os.path.abspath(__file__))); import numpy as np
from scipy.spatial import cKDTree
from relevo import split,run
from olha import vnor,norm
t0=time.time(); say=lambda *a:print(f'{time.time()-t0:5.1f}s',*a,flush=True)
MODE=sys.argv[1] if len(sys.argv)>1 and sys.argv[1] in('corpo','cabeca','mao') else 'corpo'
E=pickle.load(open('out/estado.pkl','rb')); canon,Q,wt,nv,BONES,T,there,brk,al=(E[k] for k in('canon','Q','wt','nv','BONES','T','there','brk','al')); BI={n:i for i,n in enumerate(BONES)}
NB=13380
def refine(v,t,at,L,mx=8):
    """divide as arestas compridas até o tamanho L (por ponto); at: colunas extras interpoladas"""
    for _ in range(mx):
        e=np.sort(np.stack([t,np.roll(t,-1,1)],2).reshape(-1,2),1); u,inv=np.unique(e[:,0]*(1<<21)+e[:,1],return_inverse=True); a,b=u>>21,u&((1<<21)-1); l=np.linalg.norm(v[a]-v[b],axis=1); cut=l>(L[a]+L[b])/2
        if not cut.any(): break
        # quem tem a maior aresta cortada corta as outras de tamanho parecido, para os triângulos não ficarem finos
        inv=inv.reshape(-1,3); l3=l[inv]; more=(l3>.8*l3.max(1,keepdims=True))&cut[inv].any(1,keepdims=True); cut[inv[more]]=True; id=np.full(len(u),-1); id[cut]=len(v)+np.arange(cut.sum()); va,vb=a[cut],b[cut]; v=np.vstack([v,(v[va]+v[vb])/2]); at=np.vstack([at,(at[va]+at[vb])/2]); L=np.r_[L,(L[va]+L[vb])/2]
        m=id[inv]; k=(m>=0).sum(1); o=[t[k==0]]
        for r in range(3):
            A,B,C=t[:,r],t[:,(r+1)%3],t[:,(r+2)%3]; ab,bc,ca=m[:,r],m[:,(r+1)%3],m[:,(r+2)%3]
            s=(k==1)&(ab>=0); o+=[np.stack([A[s],ab[s],C[s]],1),np.stack([ab[s],B[s],C[s]],1)]
            s=(k==2)&(ca<0); o+=[np.stack([ab[s],B[s],bc[s]],1)]; w=np.linalg.norm(v[A]-v[np.maximum(bc,0)],axis=1)<np.linalg.norm(v[C]-v[np.maximum(ab,0)],axis=1); z=s&w; o+=[np.stack([A[z],ab[z],bc[z]],1),np.stack([A[z],bc[z],C[z]],1)]; z=s&~w; o+=[np.stack([A[z],ab[z],C[z]],1),np.stack([ab[z],bc[z],C[z]],1)]
        s=k==3; A,B,C=t[s].T; ab,bc,ca=m[s].T; o+=[np.stack(x,1) for x in((A,ab,ca),(ab,B,bc),(ca,bc,C),(ab,bc,ca))]; t=np.vstack(o)
    return v,t,at,L
def relax(v,t,n,k=8):
    """espalha os pontos por igual sem sair da superfície"""
    e=np.unique(np.sort(np.vstack([t[:,[0,1]],t[:,[1,2]],t[:,[0,2]]]),1),axis=0); c=np.bincount(e.reshape(-1),minlength=len(v))[:,None]
    for _ in range(k):
        z=np.stack([np.bincount(e[:,0],v[e[:,1],i],len(v))+np.bincount(e[:,1],v[e[:,0],i],len(v)) for i in range(3)],1)/c-v; v=v+.5*(z-(z*n).sum(1,keepdims=True)*n)
    return v
def surface(Lf,keep=None):
    """a pele do corpo médio, lisa e em malha fina. Lf(v) dá o tamanho das arestas"""
    q=Q[(Q<NB).all(1)]; Es,fs,t=split(q,NB); v=run(canon[:NB],q,Es,fs); W=run(np.c_[wt[:NB],brk],q,Es,fs); use=np.zeros(len(v),bool); use[t.reshape(-1)]=1
    if keep is not None: t=t[keep(v)[t].all(1)]
    ix=np.unique(t); mp=np.full(len(v),-1); mp[ix]=np.arange(len(ix)); v,W,t=v[ix],W[ix],mp[t]; v,t,W,_=refine(v,t,W,Lf(v)); return v,t,W
# ---- músculos inteiros levados à postura do corpo médio
dom=wt[:NB].argmax(1); nbn=len(BONES)
SHOULDER=('deltoid','pectoralis','latissimus','trapezius','serratus anterior','teres','subscapularis','subclavius','coracobrachialis','infraspinatus','supraspinatus'); isshoulder=lambda n:any(k in n.lower() for k in SHOULDER) and 'pronator' not in n.lower()
far=np.array([any(k in b for k in('upperarm02','lowerarm','wrist','finger')) for b in BONES]); isarm=np.array([far[i] or 'upperarm' in BONES[i] or 'shoulder' in BONES[i] for i in range(nbn)]); armv=np.nonzero(isarm[dom])[0]; body=np.nonzero(~far[dom])[0]; upper=np.nonzero(~np.array([any(k in b for k in('lowerarm','wrist','finger','leg','foot','toes')) for b in BONES])[dom])[0]; core=np.nonzero(~isarm[dom]&~np.array(['leg' in b for b in BONES])[dom])[0]; TR={}
def smooth(v,name=''):
    x=(v.min(0)+v.max(0))/2; pn='core' if any(k in name.lower() for k in('rib','costal','sacrum','lumbar','lumborum','abdom','oblique','spin','vertebra','disk','sternum','manubrium')) and not any(k in name.lower() for k in('deltoid','hallucis','pollicis')) else 'upper' if any(k in name.lower() for k in('deltoid','coracobrachialis')) else 'body' if isshoulder(name) else 'armv' if abs(x[0])>.165 and .7<x[1]<1.45 else 'body'; pick=globals()[pn]
    if pn not in TR: TR[pn]=cKDTree(there[pick])
    D,I=TR[pn].query(v,12,workers=-1); I=pick[I]; h=np.maximum(D.min(1,keepdims=True)*.6,.012); g=np.exp(-(D-D.min(1,keepdims=True))**2/(2*h*h)); g/=g.sum(1,keepdims=True); return (wt[:NB][I]*g[:,:,None]).sum(1)
def carry():
    P=[]
    for p in al:
        used,inv=np.unique(p['t'],return_inverse=True)
        if len(used)<4: continue
        v,c,t=p['v'][used],p['c'][used],inv.reshape(-1,3); w=smooth(v,p['name']); e=np.unique(np.sort(np.vstack([t[:,[0,1]],t[:,[1,2]],t[:,[0,2]]]),1),axis=0); c0=np.bincount(e.reshape(-1),minlength=len(v)).astype(float)
        for _ in range(14): z=np.zeros_like(w); np.add.at(z,e[:,0],w[e[:,1]]); np.add.at(z,e[:,1],w[e[:,0]]); w=np.where(c0[:,None]>0,.5*w+.5*z/np.maximum(c0,1)[:,None],w)
        M=np.einsum('vb,bij->vij',w,T); P.append(dict(name=p['name'],layer=p['layer'],side=p['side'],v=np.einsum('vij,vj->vi',M,np.c_[v,np.ones(len(v))])[:,:3],o=v,t=t,c=c))
    return P
def sample(P,d):
    """pontos espalhados por cima de cada peça"""
    X=[];I=[];F=[];G=[]
    for i,p in enumerate(P):
        a=p['v'][p['t']]; e=np.max([np.linalg.norm(a[:,0]-a[:,1],axis=1),np.linalg.norm(a[:,1]-a[:,2],axis=1),np.linalg.norm(a[:,0]-a[:,2],axis=1)],0); n=np.clip(np.ceil(e/d).astype(int),1,40)
        for s in np.unique(n): g=np.array([(x+1/3,y+1/3) for x in range(s) for y in range(s-x)]+[(x+2/3,y+2/3) for x in range(s-1) for y in range(s-1-x)])/s; g=np.c_[g,1-g.sum(1)]; f=np.nonzero(n==s)[0]; X.append(np.einsum('gk,fkd->fgd',g,a[f]).reshape(-1,3)); I.append(np.full(len(f)*len(g),i)); F.append(np.repeat(f,len(g))); G.append(np.tile(g,(len(f),1)))
    return np.vstack(X),np.concatenate(I),np.concatenate(F),np.vstack(G)
