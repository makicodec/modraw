"""Forma final dos músculos: tendões, volumes, metade espelhada, olhos e o arquivo do app. Terceiro passo, na ordem corpo, cabeca, mao. Usa o que campos.py deixou pronto."""
from base import *; from tab import *; import struct,zlib
from scipy.sparse import coo_matrix,diags
z=np.load(f'out/c_{MODE}.npz'); V,Nn,vi,vp,TT,U,F,S,D,H,HW,LEN,W,Wv,C,onb,mid,v,t,n=(z[k] for k in 'V Nn vi vp TT U F S D H HW LEN W Wv C onb mid v t n'.split()); MJ=E['MJ']; J=lambda k:MJ[BI[k]]; el,wr=J('lowerarm01.L'),J('wrist.L'); faw=(wr-el)/np.linalg.norm(wr-el); CUT=J('neck01')[1]-.012; CUTH=np.linalg.norm(wr-el)*.62
name=np.array(PART)[vp]; kind=np.array(KIND)[vp]; M=len(V); x,y,zc=V.T
is_=lambda *p:np.isin(name,p); st=lambda a,b,q:(lambda t:t*t*(3-2*t))(np.clip((q-a)/(b-a),0,1)); wb=lambda *k:W[:,[i for i,b in enumerate(BONES) if any(q in b for q in k)]].sum(1)
# tendão: quanto do começo e do fim de cada músculo é branco
TEN=dict(brr=(0,.42),ecrl=(.02,.5),ecrb=(.02,.5),extded=(.03,.38),ecu=(.05,.36),polegar=(0,.35),fcu=(.05,.28),palmar=(.05,.52),fcr=(.05,.48),fds=(.03,.4),pron=(.12,.1),bicL=(0,0),bicC=(0,.13),braquial=(0,0),coraco=(0,0),triL=(0,.3),triF=(0,.33),triM=(0,.12),anconeo=(.15,.05),deltF=(.05,.1),deltL=(.06,.1),deltT=(.09,.08),peitC=(.04,.03),peitE=(.05,.02),trapA=(.1,.05),trapB=(.12,.08),trapC=(.08,.1),dorsal=(.06,0),redmaior=(.05,0),redmenor=(.05,0),infra=(.06,0),serratil=(0,0),ser1=(0,0),ser2=(0,0),ser3=(0,0),ser4=(0,0),ser5=(0,0),obliquo=(0,.16),reto=(.03,.06),gmax=(.05,.06),gmed=(.06,.22),tfl=(.08,.18),sartorio=(.03,.07),retofem=(0,.15),vlat=(.02,.12),vmed=(.03,.09),pect=(.08,0),adlong=(.12,0),admag=(0,0),gracil=(.06,.22),bifem=(0,.17),semit=(0,.36),semim=(0,.12),gasM=(0,.1),gasL=(0,.1),soleo=(0,.22),tibant=(.03,.42),edl=(.03,.5),fibl=(.03,.42),fdl=(.03,.45),extcurto=(.1,.35),abdhal=(.12,.3),abdmin=(.12,.2),planta=(.3,.35),ecom=(.06,.14),hioide=(.06,.08),temporal=(.03,.22),masseter=(.15,.05),frontal=(.12,.05),zigomatico=(.1,.05),tenar=(0,.05),hipotenar=(.05,.1))
tau=np.zeros(M)
for k,(a,b) in TEN.items():
    m=is_(k); s=S[m]; L=np.maximum(LEN[m],1)
    # a passagem de carne para tendão é em dedos: as fibras do meio descem mais que as da borda
    jag=.035*np.sin(F[m]*.55)+.02*np.sin(F[m]*1.37+1.7)+.05*(.5-np.clip(H[m]/np.maximum(HW[m],1e-6),0,1)); 
    if a>0: tau[m]=np.maximum(tau[m],1-st(a*.55,a*1.15,s+jag*min(1,a*6)))
    if b>0: tau[m]=np.maximum(tau[m],st(1-b*1.12,1-b*.62,s+jag*min(1,b*6)))
tau[kind=='T']=1; tau[is_('interosseos')]=.15; tau[wb('finger')>.6]=1; tau[wb('toe')>.6]=np.maximum(tau[wb('toe')>.6],.9)
# losango branco da nuca e entradas dos gomos da barriga
c7=J('neck01')[1]; m=is_('trapA','trapB','trapC'); tau[m]=np.maximum(tau[m],1-st(.75,1.05,np.hypot(x[m]/.032,(y[m]-c7+.01)/.055)))
m=is_('reto'); notch=np.zeros(M)
if m.any(): top,bot=y[m].max(),y[m].min(); cuts=[top-(top-bot)*q for q in(.235,.385,.53)]
else: cuts=[]
for i,c in enumerate(cuts): yy=c+.010*np.cos(x/.075*np.pi*1.2)*(1 if i else 1.6)-.006; notch=np.maximum(notch,np.exp(-((y-yy)/.0052)**2)*m)
tau=np.maximum(tau,np.clip(notch*1.25-.15,0,1))
# altura
cap=np.full(M,5.5); flat=np.full(M,.27)
for k,(f,c) in dict(ser1=(.45,5.5),ser2=(.5,6),ser3=(.5,6),ser4=(.5,5.5),ser5=(.5,5),palma=(.04,.8),peitE=(.2,9.5),peitC=(.3,6),gmax=(.17,9),dorsal=(.1,5.5),obliquo=(.09,5),reto=(.2,6),trapA=(.18,6),trapB=(.13,4.5),trapC=(.11,5),deltF=(.3,7.5),deltL=(.3,7),deltT=(.3,7.5),bicC=(.3,8.5),bicL=(.3,7),triL=(.32,8.5),triF=(.36,8),triM=(.3,5),gasM=(.22,8.5),gasL=(.2,7.5),retofem=(.27,8.5),vlat=(.24,8),vmed=(.36,9.5),bifem=(.2,8),semit=(.3,8),semim=(.3,7),sartorio=(.28,6.5),frontal=(.05,1.2),temporal=(.06,1.5),orbolho=(.05,.8),orbboca=(.08,1),masseter=(.12,2.2),nasal=(.06,.6),levlabio=(.12,.9),zigomatico=(.16,1.6),abaixador=(.08,1.2),cranio=(0,0),orelha=(0,0),nariz=(0,0),mandibula=(.03,.5),maca=(.08,.8),ossosmao=(0,0),ossospe=(0,0),calcaneo=(0,0),planta=(.06,1.5),alba=(0,0),esterno=(0,0),lombar=(.04,2),itb=(.09,2.6),aquiles=(.5,5),patela=(.18,3.5),tibia=(.07,1.2),clavicula=(.4,2.5),cotovelo=(.25,3),fibula=(.3,3),hioide=(.14,2.5),pescoco=(.25,2.5),ecom=(.34,6.5),edl=(.4,4.5),extded=(.36,5),interosseos=(.12,1.2),tenar=(.2,3.2),hipotenar=(.18,2.8),abdmin=(.15,2.5),abdhal=(.2,3)).items(): flat[is_(k)]=f; cap[is_(k)]=c
for k,hc in(('wrist',2.4),('finger',.6),('foot',2.2),('toe',.6)): q=wb(k); cap=np.where(q>0,np.minimum(cap,cap*(1-q)+hc*q),cap)
top=cap*(1-np.exp(-flat*HW/np.maximum(cap,1e-6))); ht=top*np.clip(H/np.maximum(HW,1e-6),0,1); ht*=1-.42*tau*(kind=='M'); ht-=notch*4.2*np.clip(H/30,0,1)
trunk=wb('root','spine'); sink=1.2+1.6*np.clip(wb('leg','arm','shoulder','clav')+trunk,0,1); belly=st(.05,.0,abs(y-(J('spine04')[1]))*.45)*st(0.,.07,zc)*trunk; sink=sink+5*belly; sink*=1-.9*np.clip(wb('head','finger','toe'),0,1); sink[is_('orelha','nariz')]=0

if MODE!='corpo':       # nas versões de perto os músculos vêm cortados: o que é tendão vem do corpo inteiro
    g=np.load('out/f_corpo.npz')
    for p in np.unique(vp):
        a_=vp==p; b_=g['vp']==p
        if KIND[p]=='M' and b_.sum()>4: d_,j_=cKDTree(g['V'][b_]).query(V[a_],4); w_=1/(d_+.0005)**2; tau[a_]=(g['tau'][b_][j_]*w_).sum(1)/w_.sum(1)
nv0=len(v); cn=np.bincount(vi,minlength=nv0); ev=lambda q:(np.bincount(vi,q,nv0)/np.maximum(cn,1))[vi]      # os dois lados de um sulco ficam no mesmo lugar
rise=ev(ht)-ev(sink)
e=np.unique(np.sort(np.vstack([t[:,[0,1]],t[:,[1,2]],t[:,[0,2]]]),1),axis=0); l=np.linalg.norm(v[e[:,0]]-v[e[:,1]],axis=1); w=1/np.maximum(l,.0005); A=coo_matrix((np.r_[w,w],(np.r_[e[:,0],e[:,1]],np.r_[e[:,1],e[:,0]])),shape=(nv0,)*2).tocsr(); dd=np.asarray(A.sum(1)).ravel(); l2=(np.bincount(e[:,0],w*l*l,nv0)+np.bincount(e[:,1],w*l*l,nv0))/dd
def blur(X,sg): k=int(min(150,np.ceil(2*sg**2/(.8*np.median(l2))))); a=np.clip(2*sg**2/(k*l2),0,.9); Mx=(diags(1-a)+diags(a/dd)@A).tocsr(); [X:=Mx@X for _ in range(k)]; return X
one=np.zeros(nv0); one[vi]=rise; mass=blur(one,.011)[vi]; mass=np.where(np.isin(name,['orelha','nariz','olho']),rise,mass)      # só as massas: sem sulcos
col=np.zeros((M,3)); say('forma',M,len(TT))
# crânio e barriga lisa: a malha de origem é grossa atrás da cabeça
crn=np.zeros(nv0); crn[vi]=np.isin(name,['cranio']); crn=np.clip(blur(crn,.006)*2-1,0,1)[:,None]; vs_=blur(v,.011); v=v*(1-crn)+vs_*crn; V=v[vi]; nv_=vnor(v,t)[vi]; g_=crn[vi]; Nn=norm(Nn*(1-g_)+nv_*g_)
# feixes grossos: quanto cada músculo mostra
BUN=dict(peitE=1,peitC=.9,deltF=.8,deltL=1,deltT=.8,gmax=1,dorsal=.8,trapA=.6,trapB=.7,trapC=.7,obliquo=.75,temporal=.5,frontal=.4,infra=.6,gmed=.7,reto=.35,vlat=.5,vmed=.5,retofem=.5,orbolho=.2,orbboca=.25); bun=np.array([BUN.get(k,.4 if KIND[i]=='M' else .15 if KIND[i]=='T' else 0) for i,k in enumerate(PART)])[vp]
base=V+Nn*(mass*.001)[:,None]; base[mid,0]=0; Pf=V+Nn*(rise*.001)[:,None]; Pf[mid,0]=0
np.savez(f'out/f_{MODE}.npz',V=V,vp=vp,tau=tau,P=Pf,TT=TT,F=F,D=D,U=U)
LUT={}; 
for i,m_ in enumerate(MUS): LUT.setdefault(m_,len(LUT))
LUT['corte']=len(LUT)
mus=np.array([LUT[x_] for x_ in MUS])[vp]
if MODE=='mao': VV,PP,NN,TX=v,Pf,Nn,TT; ALL=dict(b=V,P=Pf,N=Nn,W=W,mus=mus,tau=tau,D=D,bun=bun,F=F,U=U,rise=rise,mass=mass); 
else:           # espelha; os pontos do meio são os mesmos dos dois lados
    keep=~mid; new=np.full(M,-1); new[mid]=np.nonzero(mid)[0]; new[keep]=M+np.arange(keep.sum()); fl=np.array([-1,1,1]); sw=[BI[b_[:-1]+('R' if b_[-1]=='L' else 'L')] if b_[-2:] in('.L','.R') else i for i,b_ in enumerate(BONES)]
    cat=lambda q:np.concatenate([q,q[keep]]); ALL=dict(b=np.vstack([V,V[keep]*fl]),P=np.vstack([Pf,Pf[keep]*fl]),N=np.vstack([Nn,Nn[keep]*fl]),W=np.vstack([W,W[keep][:,sw+[len(BONES)]]]),**{k:cat(q) for k,q in dict(mus=mus,tau=tau,D=D,bun=bun,F=F,U=U,rise=rise,mass=mass).items()}); TX=np.vstack([TT,new[TT][:,::-1]])
    # olhos
    qe=Q[(Q>=NB).all(1)]; Es,fs,te=split(np.unique(qe,return_inverse=True)[1].reshape(-1,4),nv-NB); ve=run(canon[NB:nv],np.unique(qe,return_inverse=True)[1].reshape(-1,4),Es,fs); ne_=vnor(ve,te); m=len(ve); iris=np.zeros(m)
    for sg in(1,-1): k=ve[:,0]*sg>0; c_=(ve[k].min(0)+ve[k].max(0))/2; f_=ve[k,2]-c_[2]; r_=np.ptp(ve[k],0).max()/2; o_=np.hypot(ve[k,0]-c_[0],ve[k,1]-c_[1])/r_; iris[k]=np.where(f_>0,np.where(o_<.2,1.,np.where(o_<.52,.5,0)),0)
    We=np.zeros((m,len(BONES)+1)); We[:,BI['head']]=1; o=len(ALL['P']); TX=np.vstack([TX,te+o]); z_=np.zeros(m); add=dict(b=ve,P=ve,N=ne_,W=We,mus=np.full(m,LUT['olho']),tau=z_,D=z_+20,bun=iris,F=z_,U=z_,rise=z_,mass=z_); ALL={k:np.concatenate([q,add[k]]) for k,q in ALL.items()}
def cap_(TX,ALL,ax,at):
    """corta reto no plano e fecha com uma tampa lisa"""
    h=ALL['P']@ax-at; o=len(h); s=h>0; T3=TX[s[TX].all(1)]; Tc=TX[s[TX].any(1)&~s[TX].all(1)]; new={}; A=[]; B=[]; X_=[]
    def cut(a,b):
        k=(min(a,b),max(a,b))
        if k not in new: new[k]=o+len(A); A.append(k[0]); B.append(k[1]); X_.append(h[k[0]]/(h[k[0]]-h[k[1]]))
        return new[k]
    out=[]
    for tr in Tc.tolist():
        q=[]
        for i in range(3):
            a,b=tr[i],tr[(i+1)%3]
            if s[a]: q.append(a)
            if s[a]!=s[b]: q.append(cut(a,b))
        out+=[(q[0],q[i],q[i+1]) for i in range(1,len(q)-1)]
    A,B=np.array(A),np.array(B); g=np.array(X_); mix=lambda q:q[A]*(1-g.reshape(-1,*[1]*(q.ndim-1)))+q[B]*g.reshape(-1,*[1]*(q.ndim-1)); ALL={k:np.concatenate([q,q[A] if k=='mus' else mix(q)]) for k,q in ALL.items()}; TX=np.vstack([T3,np.array(out)])
    P_=ALL['P']; u,iv=np.unique(np.round(P_/2e-6).astype(np.int64),axis=0,return_inverse=True); iv=iv.ravel(); ed=np.vstack([TX[:,[0,1]],TX[:,[1,2]],TX[:,[2,0]]]); a=iv[ed[:,0]].astype(np.int64)*(1<<22)+iv[ed[:,1]]; b=iv[ed[:,1]].astype(np.int64)*(1<<22)+iv[ed[:,0]]; op=ed[~np.isin(a,b)&(iv[ed[:,0]]!=iv[ed[:,1]])]; op=op[np.abs(P_[op]@ax-at).max(1)<1e-4]
    c_=P_[op].mean((0,1)); m=len(op); o=len(P_); s_=lambda q:np.concatenate([q[op[:,0]],q[op[:,1]],q[op[:,0]]]); add={k:s_(q) for k,q in ALL.items()}; add['P'][2*m:]=c_; add['b'][2*m:]=c_; add['N']=np.repeat(-ax[None],3*m,0); add['mus'][:]=LUT['corte']; add['tau'][:]=1; add['D'][:]=20; print('tampa',m)
    for k in('F','U','bun','rise','mass'): add[k]=np.zeros(3*m)
    add['b']=add['P'].copy()
    return np.vstack([TX,np.stack([o+m+np.arange(m),o+np.arange(m),o+2*m+np.arange(m)],1)]),{k:np.concatenate([q,add[k]]) for k,q in ALL.items()}
if MODE=='cabeca': a_=np.radians(20); ax=np.array([0,np.cos(a_),np.sin(a_)]); TX,ALL=cap_(TX,ALL,ax,(J('neck01')+[0,.02,0])@ax)
if MODE=='mao': TX,ALL=cap_(TX,ALL,faw,el@faw+CUTH)
# guarda na ordem de quem está perto, para comprimir bem
q=((ALL['P'][TX].mean(1)-ALL['P'].min(0))*400).astype(np.int64); mo=np.zeros(len(TX),np.int64)
for b_ in range(10):
    for k in range(3): mo|=((q[:,k]>>b_)&1)<<(3*b_+k)
TX=TX[np.argsort(mo,kind='stable')]; _,first=np.unique(TX.reshape(-1),return_index=True); od=TX.reshape(-1)[np.sort(first)]; mp=np.full(len(ALL['P']),-1); mp[od]=np.arange(len(od)); TX=mp[TX]; ALL={k:q[od] for k,q in ALL.items()}
np.savez(f'out/x_{MODE}.npz',T=TX,**ALL); say('pronto',len(ALL['P']),len(TX))
def var(u):
    u=u.reshape(-1).astype(np.uint64); o=np.zeros((len(u),5),np.uint8); n_=np.ones(len(u),int)
    for i in range(5): o[:,i]=(u>>np.uint64(7*i))&np.uint64(127); n_=np.where(o[:,i]>0,i+1,n_)
    ix=np.arange(5)[None]; o=np.where(ix<n_[:,None]-1,o|128,o); return o[ix<n_[:,None]].tobytes()
zz=lambda d:np.where(d>=0,2*d,-2*d-1); diff=lambda q:b''.join(var(zz(np.diff(q[:,i],prepend=0))) for i in range(q.shape[1]))
def pts(v): lo=v.min(0); k=np.ptp(v,0).max()/65535; return struct.pack('<4f',*lo,k)+diff(np.round((v-lo)/k).astype(np.int64))
raw=lambda a:a.astype(np.uint8).T.tobytes(); by=lambda q:np.clip(np.round(q),0,255).astype(np.uint8).tobytes()
def four(w):
    i=np.argsort(-w,1)[:,:4]; v=np.take_along_axis(w,i,1); v/=np.maximum(v.sum(1,keepdims=True),1e-9); q=np.floor(v*255+1e-6).astype(int); q[:,0]+=255-q.sum(1); return np.where(q>0,i,0),q
B0=ALL['b']+ALL['N']*(ALL['mass']*.001)[:,None]; dh=ALL['rise']-ALL['mass']; 
if MODE=='mao':         # em pé, dedos para cima, costas da mão para quem olha
    k3=J('finger3-1.L')-wr; k3/=np.linalg.norm(k3); ac=J('finger2-1.L')-J('finger5-1.L'); zf=np.cross(ac,k3); zf/=np.linalg.norm(zf); 
    if zf@np.array([0,1,0])<0: zf=-zf
    R=np.stack([np.cross(k3,zf),k3,zf]); B0=(B0-wr)@R.T; NM=ALL['N']@R.T; np.save('out/R_mao.npy',R)
elif MODE=='cabeca': B0=B0-[0,(B0[:,1].min()+B0[:,1].max())/2,0]; NM=ALL['N']
s=struct.pack('<4i',len(B0),len(TX),0 if MODE!='corpo' else len(BONES),0)+pts(B0)+by(np.round(dh/.05)+128)+by(ALL['mus'])+by(ALL['tau']*255)+by(ALL['D']*20)+by(ALL['bun']*255)+diff(np.stack([np.round(ALL['F']/.04),np.round(ALL['U']/.04)],1).astype(np.int64))+diff(TX)
if MODE=='corpo':
    Es,fs,ts=split(Q,nv); vs=run(canon[:nv],Q,Es,fs); ct=vs[ts].mean(1); _,I=cKDTree(ct).query(ALL['b'],14,workers=-1); a,b,c=(vs[ts[I]][:,:,i] for i in range(3)); p=ALL['b'][:,None]; e0,e1,e2=b-a,c-a,p-a; d00,d01,d11,d20,d21=((x_*y_).sum(2) for x_,y_ in((e0,e0),(e0,e1),(e1,e1),(e2,e0),(e2,e1))); dn=np.maximum(d00*d11-d01**2,1e-18); y1=(d11*d20-d01*d21)/dn; z1=(d00*d21-d01*d20)/dn; bc=np.clip(np.stack([1-y1-z1,y1,z1],2),0,1); bc/=bc.sum(2,keepdims=True); ds=np.linalg.norm((np.stack([a,b,c],2)*bc[...,None]).sum(2)-p,axis=2); j=ds.argmin(1); r_=np.arange(len(j)); I=ts[I[r_,j]]; bc=bc[r_,j]; print('longe da pele mm',(ds[r_,j].max()*1000).round(2)); gq=np.round(bc*255).astype(int); gq[r_,gq.argmax(1)]+=255-gq.sum(1)
    wi,ww=four(ALL['W'][:,:-1]); br=np.nonzero(brk>.01)[0]; s+=raw(wi)+raw(ww)+diff(I)+raw(gq)+struct.pack('<i',len(br))+diff(br[:,None])
f=dict(corpo='corpo-musculos.mc',cabeca='cabeca-musculos.mc',mao='mao-musculos.mc')[MODE]; open('out/'+f,'wb').write(b'MM03'+s); say(f,len(s)//1024,'KB; comprimido',len(zlib.compress(s,9))//1024)
open('out/ordem.txt','w',encoding='utf-8').write('\n'.join(LUT))
