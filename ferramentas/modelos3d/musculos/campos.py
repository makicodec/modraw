"""Músculos do Modraw: põe o Écorché (CC BY-SA 4.0) na pele do corpo médio e esculpe cada músculo com volume, sulcos, fibras e tendões.
Segundo passo. Uso: campos.py corpo|cabeca|mao"""
from base import *
from tab import *
Y0=canon[:NB,1].min(); MJ=E['MJ']; J=lambda k:MJ[BI[k]]; el,wr,sh=J('lowerarm01.L'),J('wrist.L'),J('upperarm01.L'); faw=(wr-el)/np.linalg.norm(wr-el); CUT=J('neck01')[1]-.012; CUTH=np.linalg.norm(wr-el)*.62
P=[p for p in pickle.load(open('out/P.pkl','rb')) if p['side']!='right']
def Lf(v):
    if MODE=='cabeca': return np.full(len(v),.0033)
    if MODE=='mao': return np.full(len(v),.0026)
    h=v[:,1]-Y0; return np.where(h>1.47,.0066,np.where(((v-el)@faw>np.linalg.norm(wr-el)*.93)&(v[:,0]>.4),.005,np.where(h<.1,.0075,.0105)))
KEEP=dict(corpo=lambda v:v[:,0]>-1e-6,cabeca=lambda v:(v[:,0]>-1e-6)&(v[:,1]>CUT-.05),mao=lambda v:(v[:,0]>.3)&((v-el)@faw>CUTH-.02))[MODE]
P=[p for p in P if MODE=='corpo' or KEEP(p['v']).any()]
q=Q[(Q<NB).all(1)]; print('meio',(np.abs(canon[:NB,0])<1e-5).sum(), 'cruzam',((canon[q][:,:,0].min(1)<-1e-5)&(canon[q][:,:,0].max(1)>1e-5)).sum())
v,t,W=surface(Lf,KEEP); n=vnor(v,t); mid=np.abs(v[:,0])<1e-6; n[mid,0]=0; n=norm(n); v=relax(v,t,n,4); v[mid,0]=0; n=vnor(v,t); n[mid,0]=0; n=norm(n); say('meia pele',len(v),len(t))

for p in P:
    if MODE!='corpo': kk_=KEEP(p['v'])[p['t']].any(1); p['t']=p['t'][kk_]
X,I,F,G=sample(P,.0016 if MODE=='corpo' else .0008); PASS=1. if MODE=='corpo' else .5; say('amostras',len(X)); tr=cKDTree(X)
trunk=W[:,[i for i,b in enumerate(BONES) if b in('root','spine05','spine04','spine03','spine02','spine01','neck01')]].sum(1); hand=W[:,[i for i,b in enumerate(BONES) if 'finger' in b or 'wrist' in b or 'toe' in b]].sum(1)
st=np.where(trunk>.5,-.045,np.where(hand>.5,-.004,-.012)); lab=np.full(len(v),-1); dep=np.full(len(v),np.nan); src=np.full(len(v),0)
for h in np.arange(-.045,.075,.0012*PASS):
    k=np.nonzero((lab<0)&(st<=h)&((h<.04)|(trunk>.3)))[0]; d,j=tr.query(v[k]-n[k]*h,workers=-1,distance_upper_bound=.0014*PASS); m=np.isfinite(d); lab[k[m]]=I[j[m]]; dep[k[m]]=h; src[k[m]]=j[m]
say('achou',(lab>=0).mean()); C=np.array([(P[i]['c'][P[i]['t'][f]]*g[:,None]).sum(0) if i>=0 else [.5]*3 for i,f,g in zip(lab,F[src],G[src])])
NAMES=[p['name'] for p in P]

from scipy.sparse import coo_matrix,diags,csr_matrix; from scipy.sparse.csgraph import connected_components; from scipy.sparse.linalg import spsolve
mp=np.array([who(x) for x in NAMES]+[-1]); lab=mp[lab]; N=len(v); K=len(PART)
def edges(t): return np.unique(np.sort(np.vstack([t[:,[0,1]],t[:,[1,2]],t[:,[0,2]]]),1),axis=0)
def lap(v,t):
    e=edges(t); l=np.linalg.norm(v[e[:,0]]-v[e[:,1]],axis=1); w=1/np.maximum(l,.0005); A=coo_matrix((np.r_[w,w],(np.r_[e[:,0],e[:,1]],np.r_[e[:,1],e[:,0]])),shape=(len(v),)*2).tocsr(); d=np.asarray(A.sum(1)).ravel(); l2=np.asarray(coo_matrix((np.r_[w*l*l]*2,(np.r_[e[:,0],e[:,1]],np.r_[e[:,1],e[:,0]])),shape=(len(v),)*2).sum(1)).ravel()/d if 0 else (np.bincount(e[:,0],w*l*l,len(v))+np.bincount(e[:,1],w*l*l,len(v)))/d; return A,d,l2,e
A,d,l2,e=lap(v,t); y=v[:,1]; x=v[:,0]; zc=v[:,2]
DEG=d; SQ=l2
def blur(X,sig):
    """sig: largura por ponto, em metros"""
    sig=np.broadcast_to(sig,(N,)); k=int(np.ceil((2*sig**2/(.8*l2)).max())); k=min(k,120); a=np.clip(2*sig**2/(k*l2),0,.9); X=X.astype(np.float32)
    M=(diags(1-a)+diags(a/d)@A).tocsr().astype(np.float32)
    for _ in range(k): X=M@X
    return X
P_=PI
# correções de anatomia, na mão
def zero(p,m): lab[(lab==P_[p])&m]=-1
trunk=W[:,[i for i,b in enumerate(BONES) if b in('root','spine05','spine04','spine03','spine02','spine01')]].sum(1)
zero('bacia',np.ones(N,bool)); zero('escapula',np.ones(N,bool)); zero('sacro',np.ones(N,bool)); zero('fibula',(y>.2)&(y<.42)); zero('cotovelo',zc>.0+v[:,2]*0+canon[13380:][:,2].mean()*0+.02) 
zero('nasal',np.abs(x)>.03); zero('hioide',zc<-.0)
# pedaços soltos pequenos viram vizinhos
def pieces(lab,mn):
    s=lab[e[:,0]]==lab[e[:,1]]; q=e[s]; c,g=connected_components(coo_matrix((np.ones(len(q)),(q[:,0],q[:,1])),shape=(N,N)),directed=False); k=np.bincount(g); big=np.zeros(c,bool)
    for p in range(K):
        h=np.unique(g[lab==p])
        if len(h): big[h]=(k[h]>=mn)&(k[h]>=.2*k[h].max()) if PART[p] not in('ossosmao','ossospe','extded','fds','edl','interosseos','planta') else k[h]>=12
    lab[~big[g]]=-1
pieces(lab,12)
sig=np.where(y>1.45,.003,.006); sig=np.where(W[:,[i for i,b in enumerate(BONES) if 'finger' in b or 'wrist' in b or 'toe' in b or 'foot' in b]].sum(1)>.5,.0022,sig)
X=np.zeros((N,K),np.float32); k=lab>=0; X[np.nonzero(k)[0],lab[k]]=1; Y=blur(X,sig); s=Y.sum(1)
for r in range(6):      # preenche os vãos a partir da borda
    f=s<.35
    if not f.any(): break
    Z=blur(np.where(f[:,None],0,Y/np.maximum(s,1e-9)[:,None]),.012); Y=np.where(f[:,None],Z,Y); s=Y.sum(1)
say('vazio',(s<.05).sum()); lab=Y.argmax(1); pieces(lab,40); X[:]=0; k=lab>=0; X[np.nonzero(k)[0],lab[k]]=1; Y=blur(X,sig*.8); Y/=np.maximum(Y.sum(1,keepdims=True),1e-9); lab=Y.argmax(1); say('rótulos')

x,y,zc=v.T
def put(p,m): Y[m]=0; Y[m,PI[p]]=1
# acertos de anatomia: lâmina lombar em losango, trato iliotibial mais estreito, ponta do cotovelo, maléolos
y5,y10=J('root')[1]+.035,J('spine02')[1]-.03; h=np.clip((y-y5)/(y10-y5),0,1); wide=.062*np.clip(np.minimum(h/.22+.35,(1-h)/.78),0,1); put('lombar',(zc<0)&(x<wide)&(y>y5-.03)&(y<y10)&(n[:,2]<-.2))
kn,hp=J('lowerleg01.L'),J('upperleg01.L'); r=np.clip((y-kn[1])/(hp[1]-kn[1]),-.1,1.2); zm=kn[2]*(1-r)+hp[2]*r; put('vlat',(lab==PI['itb'])&(zc>zm-.006+.012*r)&(y<hp[1]-.03)); 
el=J('lowerarm01.L'); wr=J('wrist.L'); sh=J('upperarm01.L'); bk=-( (wr-el)/np.linalg.norm(wr-el)-(el-sh)/np.linalg.norm(el-sh)); bk/=np.linalg.norm(bk); d=(v-el)-0; put('cotovelo',(np.linalg.norm(v-(el+bk*.045),axis=1)<.021)&(n@bk>.55))
ft=J('foot.L'); o=v-ft; put('fibula',(np.hypot(y-ft[1]-.012,zc-ft[2]+.006)<.017)&(n[:,0]>.6)&(np.linalg.norm(o,axis=1)<.07)); put('tibia',(np.hypot(y-ft[1]-.018,zc-ft[2]-.004)<.018)&(n[:,0]<-.6)&(np.linalg.norm(o,axis=1)<.07))
Y0=y.min(); wb=lambda *k:W[:,[i for i,b_ in enumerate(BONES) if any(q in b_ for q in k)]].sum(1)
# dentes do serrátil, um em cada costela, encaixados no oblíquo
side=np.isin(lab,[PI['serratil'],PI['obliquo']])&(wb('arm','wrist','finger','shoulder')<.45)&(n[:,0]>.2); hy=y-Y0; put('obliquo',side&(lab==PI['serratil'])); put('ser1',side&(hy>1.262)&(lab==PI['serratil']))
for i,(yb,zt,yt) in enumerate([(1.277,.082,1.250),(1.246,.080,1.217),(1.214,.070,1.184),(1.182,.057,1.151),(1.150,.040,1.120)]):
    a=np.array([-.028,yb]); b_=np.array([zt,yt]); q=np.stack([zc,hy],1)-a; l=np.linalg.norm(b_-a); u_=(b_-a)/l; s_=q@u_/l; o_=np.abs(q@np.array([-u_[1],u_[0]])); put(f'ser{i+1}',side&(s_<1)&(o_<.0163*(1-np.clip(s_,0,1)**2.2)))
# o bíceps afina até o tendão na dobra do cotovelo; dos lados aparece o braquial
ar=(el-sh); al_=np.linalg.norm(ar); ar=ar/al_; q=v-sh; r=q@ar/al_; bic=np.isin(lab,[PI['bicC'],PI['bicL']])&(r>.7); fr=-bk-ar*(-bk@ar); fr/=np.linalg.norm(fr); sd=np.cross(ar,fr); a_=q-np.outer(q@ar,ar); o_=np.abs(a_@sd-.002); lim=.034-.027*np.clip((r-.72)/.24,0,1)**.8; put('braquial',bic&(o_>lim)); put('bicC',np.isin(lab,[PI['braquial'],PI['pron'],PI['brr'],PI['fcr']])&(r>.9)&(r<1.05)&(a_@fr>.0)&(o_<.0065)&(n@fr>.5))
# mão: cada dedo é uma peça só; nas costas, um tendão por dedo e os interósseos entre eles; na palma, a lâmina do centro
fing=sum(W[:,BI[f'finger{f}-{j}.L']] for f in range(1,6) for j in(1,2,3) if (f,j)!=(1,1)); put('ossosmao',fing>.5); hand=(W[:,BI['wrist.L']]+W[:,BI['finger1-1.L']]>.5)&(fing<=.5); K_=[J(f'finger{f}-1.L') for f in(2,3,4,5)]; w3=(K_[1]-wr)/np.linalg.norm(K_[1]-wr); ac=K_[0]-K_[3]; dn=np.cross(ac,w3); dn/=np.linalg.norm(dn); q1,q2,q3=(J(f'finger3-{j}.L') for j in(1,2,3)); cv=norm((q3-q2)[None])[0]-norm((q2-q1)[None])[0]; print('dorso',dn,cv); dn=dn if dn@cv<0 else -dn
back=n@dn; ta=(v-wr)@w3/np.linalg.norm(K_[1]-wr); hd=hand&(ta>.12)
ten=np.full(N,9.)
for f,k in enumerate(K_):
    a0=wr+(k-wr)*.12+dn*.0; d_=k-a0; h_=np.clip((v-a0)@d_/(d_@d_),0,1.2); o_=v-a0-np.outer(h_,d_); o_-=np.outer(o_@dn,dn); ten=np.minimum(ten,np.linalg.norm(o_,axis=1))
ths=(v-K_[0])@(-ac/np.linalg.norm(ac)); inner=ths>-.004
thumbw=W[:,BI['finger1-1.L']]
put('interosseos',hd&(back>.15)&(ta>.3)); put('extded',hd&(back>.15)&((ten<.0036)|(ta<=.3))&(thumbw<.5)); m1=J('finger1-1.L'); m2=J('finger1-2.L'); d_=m2-m1; h_=np.clip((v-m1)@d_/(d_@d_),0,1); o_=v-m1-np.outer(h_,d_); put('polegar',hand&(np.linalg.norm(o_-np.outer(o_@dn,dn),axis=1)<.005)&(back>.35)&(thumbw>.4))
put('palma',hd&(back<-.1)&~np.isin(lab,[PI['tenar'],PI['hipotenar']]))
toe=W[:,BI['toes.L']]; put('ossospe',(toe>.62)&(n[:,1]>-.35))
put('alba',(x<.0045)&(lab==PI['reto'])); lab=Y.argmax(1)
# parte de dentro da coxa: os adutores são uma massa só, com divisas suaves
adu=[PI[k] for k in('adlong','admag')]; Y[:,adu[0]]+=Y[:,adu[1]]; Y[:,adu[1]]=0; lab=Y.argmax(1); ins=np.isin(lab,[PI['adlong'],PI['gracil'],PI['pect'],PI['semim'],PI['semit']]); d=DEG; l2=SQ; soft_=blur(Y,np.full(N,.013)); Y=np.where(ins[:,None],soft_/np.maximum(soft_.sum(1,keepdims=True),1e-9),Y); lab=Y.argmax(1)
TL=Y[t].sum(1).argmax(1)
# limpa pontas e ilhas de poucos triângulos
def nbt(t):
    k=np.sort(np.stack([t,np.roll(t,-1,1)],2).reshape(-1,2),1); c=k[:,0]*(1<<21)+k[:,1]; o=np.argsort(c,kind='stable'); f=np.repeat(np.arange(len(t)),3)[o]; c=c[o]; s=np.nonzero(c[1:]==c[:-1])[0]; return f[s],f[s+1]
f0,f1=nbt(t); pass
for _ in range(4):
    cnt=np.zeros((len(t),3),int)-1; deg=np.zeros(len(t),int)
    for a,b in((f0,f1),(f1,f0)):
        for i in range(1): pass
    M=coo_matrix((np.ones(2*len(f0),np.int8),(np.r_[f0,f1],TL[np.r_[f1,f0]])),shape=(len(t),K)).tocsr(); mx=np.asarray(M.max(1).todense()).ravel(); am=np.asarray(M.argmax(1)).ravel(); TL=np.where((mx>=2)&(am!=TL),am,TL)
s=TL[f0]==TL[f1]; c,g=connected_components(coo_matrix((np.ones(s.sum()),(f0[s],f1[s])),shape=(len(t),)*2),directed=False); kb=np.bincount(g)
tw=(wb('wrist','finger','foot','toe')[t].mean(1)>.5); 
for _ in range(12):
    minp=np.where(tw,60,26); small=kb[g]<minp
    if not small.any(): break
    M=coo_matrix((np.ones(2*len(f0)),(np.r_[f0,f1],TL[np.r_[f1,f0]])),shape=(len(t),K)).tocsr(); M=M.multiply(1).tolil() if 0 else M; q=np.r_[f0,f1]; w=np.r_[f1,f0]; ok=small[q]&~small[w]; TL[q[ok]]=TL[w[ok]]; small[q[ok]]=False; s=TL[f0]==TL[f1]; c,g=connected_components(coo_matrix((np.ones(s.sum()),(f0[s],f1[s])),shape=(len(t),)*2),directed=False); kb=np.bincount(g)
say('peças',c)
# triângulo de canto, com dois lados na linha, ficaria achatado ao alisar: passa para o músculo que está do outro lado desses dois lados
for i in range(4):
    q=np.r_[f0,f1]; w=np.r_[f1,f0]; df=TL[q]!=TL[w]; cj=coo_matrix((np.ones(df.sum()),(q[df],TL[w[df]])),shape=(len(t),len(PART))).tocsr(); mx=np.asarray(cj.max(1).todense()).ravel(); to_=np.asarray(cj.argmax(1)).ravel(); can=mx>=2
    r=np.where(can,np.arange(len(t))*2654435761%1000003,-1); top=np.full(len(t),-1); np.maximum.at(top,q,r[w]); go=can&(r>top)
    if not go.any(): break
    TL[go]=to_[go]
# alisa a linha entre dois músculos, andando só na superfície
b=TL[f0]!=TL[f1]; kk=np.sort(np.stack([t,np.roll(t,-1,1)],2).reshape(-1,2),1)
def shared(a,b_):
    A=t[a];B=t[b_]; m=(A[:,:,None]==B[:,None,:]).any(2); i=np.argsort(~m,1,kind='stable')[:,:2]; return np.take_along_axis(A,i,1)
be=shared(f0[b],f1[b]); cnt=np.bincount(be.reshape(-1),minlength=N); fix=(cnt!=2)&(cnt>0); mid=np.abs(x)<1e-6; line=cnt==2
for _ in range(14):
    zz=np.stack([np.bincount(be[:,0],v[be[:,1],i],N)+np.bincount(be[:,1],v[be[:,0],i],N) for i in range(3)],1)/np.maximum(cnt,1)[:,None]-v; zz-= (zz*n).sum(1,keepdims=True)*n; v=v+np.where((line&~mid)[:,None],.5*zz,0)
E0=np.unique(kk,axis=0); dg=np.bincount(E0.reshape(-1),minlength=N)[:,None]; free=~(cnt>0)&~mid
for _ in range(6):
    zz=np.stack([np.bincount(E0[:,0],v[E0[:,1],i],N)+np.bincount(E0[:,1],v[E0[:,0],i],N) for i in range(3)],1)/dg-v; zz-=(zz*n).sum(1,keepdims=True)*n; v=v+np.where(free[:,None],.5*zz,0)
# corda: aresta de dentro que liga duas bordas deixaria o meio da faixa escuro. Ganha um ponto no meio
def corda():
    global v,t,TL,n,W,C,cnt,mid
    e=np.sort(np.stack([t,np.roll(t,-1,1)],2).reshape(-1,2),1); u,inv=np.unique(e[:,0]*(1<<21)+e[:,1],return_inverse=True); inv=inv.reshape(-1,3); a,b=u>>21,u&((1<<21)-1); lo=np.full(len(u),1<<30); hi=np.full(len(u),-1); L3=np.repeat(TL,3); np.minimum.at(lo,inv.reshape(-1),L3); np.maximum.at(hi,inv.reshape(-1),L3); num=np.bincount(inv.reshape(-1),minlength=len(u)); cut=(lo==hi)&(num==2)&(cnt[a]>0)&(cnt[b]>0)
    id=np.full(len(u),-1); id[cut]=len(v)+np.arange(cut.sum()); va,vb=a[cut],b[cut]; av=lambda q:np.concatenate([q,(q[va]+q[vb])/2]); v=av(v); n=norm(av(n)); W=av(W); C=av(C); cnt=np.r_[cnt,np.zeros(cut.sum(),cnt.dtype)]; mid=np.abs(v[:,0])<1e-6
    m=id[inv]; k=(m>=0).sum(1); o=[t[k==0]]; p=[TL[k==0]]
    def add(s,*c): [ (o.append(np.stack(x,1)),p.append(TL[s])) for x in c ]
    for r in range(3):
        A,B,c=t[:,r],t[:,(r+1)%3],t[:,(r+2)%3]; ab,bc,ca=m[:,r],m[:,(r+1)%3],m[:,(r+2)%3]; s=(k==1)&(ab>=0); add(s,(A[s],ab[s],c[s]),(ab[s],B[s],c[s])); s=(k==2)&(ca<0); add(s,(ab[s],B[s],bc[s]),(A[s],ab[s],bc[s]),(A[s],bc[s],c[s]))
    s=k==3; A,B,c=t[s].T; ab,bc,ca=m[s].T; add(s,(A,ab,ca),(ab,B,bc),(ca,bc,c),(ab,bc,ca)); t=np.vstack(o); TL=np.concatenate(p); say('cordas',cut.sum())
BE=v[be[:,0]][None]+(v[be[:,1]]-v[be[:,0]])[None]*np.linspace(0,1,7)[:,None,None]; BE=BE.reshape(-1,3); corda(); N=len(v)
# separa os pontos por peça
key=TL[:,None]*N+t; u,inv=np.unique(key,return_inverse=True); vi=u%N; vp=u//N; TT=inv.reshape(-1,3); onb=(cnt>0)[vi]; say('pontos separados',len(u))

onb=onb; mid=mid[vi]; Wv=W; W=Wv[vi]; C=C[vi]; name=None

V=v[vi]; Nn=n[vi]; M=len(V)
# vizinhos: a que outras peças cada ponto da borda encosta
adjm=coo_matrix((np.ones(M,bool),(vi,vp)),shape=(len(v),len(PART))).tocsr()
U=np.zeros(M);F=np.zeros(M);S=np.zeros(M);D=np.zeros(M);H=np.zeros(M);R=np.zeros(M);LEN=np.zeros(M);HW=np.zeros(M)
# de onde sai e aonde chega cada músculo: a = partes vizinhas; e = ponta numa direção (x fora, y cima, z frente) e que fatia dela
a_=lambda *p:('a',p); e_=lambda d,f:('e',np.array(d,float)/np.linalg.norm(d),f); m_=('m',)
SE=([e_((0,-.25,1),.05)],[e_((0,.25,-1),.05)]); ENDS={'ser1':SE,'ser2':SE,'ser3':SE,'ser4':SE,'ser5':SE,'peitE':([m_,a_('esterno','alba')],[e_((1,.25,-.2),.035)]),'peitC':([a_('clavicula')],[e_((1,-.35,0),.05)]),'trapA':([m_,a_('cranio')],[a_('clavicula'),e_((1,-.2,.2),.08)]),'trapB':([m_],[e_((1,.1,0),.09)]),'trapC':([m_],[e_((.75,1,0),.07)]),'dorsal':([a_('lombar','bacia'),m_,e_((-.5,-1,0),.07)],[e_((1,1.6,.1),.06)]),
 'gmax':([m_,a_('lombar'),e_((-1,.9,0),.12)],[e_((1,-.7,0),.12)]),'gmed':([e_((0,1,0),.2)],[e_((0,-1,-.3),.06)]),'obliquo':([a_('ser1','ser2','ser3','ser4','ser5','serratil','dorsal'),a_('peitE')],[a_('reto','alba'),e_((0,-1,.6),.1)]),'serratil':([a_('obliquo')],[a_('dorsal','redmaior'),e_((0,.6,-1),.08)]),'temporal':([a_('cranio','frontal')],[e_((0,-1,0),.06)]),
 'frontal':([e_((0,1,0),.15)],[e_((0,-1,0),.15)]),'infra':([e_((-1,-.2,0),.2)],[e_((1,.3,0),.06)]),'redmenor':([e_((-1,-.6,0),.1)],[e_((1,.5,0),.1)]),'deltF':([a_('clavicula','trapA')],[e_((.8,-1,0),.05)]),'deltL':([e_((-.6,1,0),.12)],[e_((.8,-1,0),.05)]),'deltT':([a_('trapB','trapC','trapA')],[e_((.8,-1,0),.05)]),
 'reto':([e_((0,1,0),.05)],[e_((0,-1,0),.04)]),'masseter':([e_((0,1,.4),.1)],[e_((0,-1,-.4),.12)]),'ecom':([e_((0,1,-.4),.07)],[e_((-.4,-1,.4),.06)]),'levlabio':([e_((0,1,0),.12)],[e_((0,-1,0),.12)]),'nasal':([e_((0,1,0),.1)],[e_((0,-1,0),.1)]),'pect':([e_((-.6,1,0),.12)],[e_((.6,-1,0),.12)]),'vmed':([e_((0,1,0),.06)],[e_((0,-1,0),.1)]),'tenar':([e_(el-wr,.12)],[e_(wr-el,.1)])}
PEN={'retofem':('v',24),'vmed':('f',38),'vlat':('f',-17),'gasM':('f',14),'gasL':('f',-14),'tibant':('v',10),'soleo':('v',22),'deltL':('v',16)}      # inclinação das fibras em relação ao eixo
Tn=norm(np.cross(V[TT[:,1]]-V[TT[:,0]],V[TT[:,2]]-V[TT[:,0]]))
def grad(P,T):
    a,b,c=P[T[:,0]],P[T[:,1]],P[T[:,2]]; nn=np.cross(b-a,c-a); A2=np.maximum(np.linalg.norm(nn,axis=1),1e-12); nn=nn/A2[:,None]; g=np.stack([np.cross(nn,c-b),np.cross(nn,a-c),np.cross(nn,b-a)],1)/A2[:,None,None]; m=len(T); r=np.repeat(np.arange(m),3)
    G=[csr_matrix((g[:,:,k].reshape(-1),(r,T.reshape(-1))),shape=(m,len(P))) for k in range(3)]; return G,A2/2,nn
BT=cKDTree(BE); BOCA=(.7300,.0235); info=[]; se=TT[:,[0,1,1,2]].reshape(-1,2); c,g=connected_components(coo_matrix((np.ones(len(se)),(se[:,0],se[:,1])),shape=(M,M)),directed=False); of=g[TT[:,0]]; order=np.argsort(of,kind='stable'); st=np.r_[0,np.cumsum(np.bincount(of,minlength=c))]
for q in range(c):
    f=order[st[q]:st[q+1]]
    if not len(f): continue
    ix,T=np.unique(TT[f],return_inverse=True); T=T.reshape(-1,3); P=V[ix]; p=vp[ix[0]]; nm=PART[p]; kd=KIND[p]; m=len(ix); B=onb[ix]; G,A,nn=grad(P,T); L=sum(g_.T@diags(A)@g_ for g_ in G); Ma=np.bincount(T.reshape(-1),np.repeat(A/3,3),m)
    bd=np.nonzero(B&~(mid[ix]&~B))[0]
    if len(bd)<3: bd=np.nonzero(mid[ix])[0]
    # almofada: raiz da solução de Poisson dá um corte arredondado, que encosta na borda
    fr=np.setdiff1d(np.arange(m),bd); h=np.zeros(m)
    if len(fr): h[fr]=spsolve(L[fr][:,fr].tocsc(),2*Ma[fr])
    H[ix]=np.sqrt(np.maximum(h,0)); D[ix]=BT.query(P)[0]; hw=np.sqrt(max(h.max(),0)); HW[ix]=hw
    C0=P-P.mean(0); ax=np.linalg.svd(C0*np.sqrt(Ma)[:,None],full_matrices=False)[2][0]; ax=ax if (abs(ax[1])<.25 and ax[0]>0) or (abs(ax[1])>=.25 and ax[1]<0) else -ax; pr=C0@ax
    if kd!='M' or m<40: U[ix]=(pr-pr.min()); LEN[ix]=np.ptp(pr); S[ix]=(pr-pr.min())/max(np.ptp(pr),1e-6); continue
    rim=np.zeros(m,bool); rim[bd]=1; rim|=mid[ix]
    if nm in('orbolho','orbboca'):
        cen=np.average(P,axis=0,weights=Ma)
        if nm=='orbboca': cen[0]=0
        if nm=='orbolho': cen=canon[13380:nv][canon[13380:nv,0]>0].mean(0)
        if nm=='orbboca':      # anéis em volta da linha da boca, de um canto ao outro
            q=np.nonzero(mid[ix])[0]; q=q[np.argsort(P[q,1])]; yb=BOCA[0]; hx=BOCA[1]; px=np.clip(P[:,0],0,hx); o=np.stack([P[:,0]-px,P[:,1]-yb],1); rr=np.hypot(o[:,0],o[:,1]*1.1); F[ix]=rr*1000; U[ix]=(px*np.sign(o[:,1]+1e-9)*-1+np.arctan2(o[:,1],o[:,0]+1e-6)*np.minimum(rr,.02)+hx*2); S[ix]=.5; LEN[ix]=.1; continue
        o=P-cen; rr=np.hypot(o[:,0],o[:,1]*1.15); F[ix]=rr*1000; U[ix]=np.arctan2(o[:,1],o[:,0])*.02; S[ix]=.5; LEN[ix]=.1; continue
    def pick(l,sgn):
        o=np.zeros(m,bool)
        for s in l:
            if s[0]=='a': o|=np.asarray(adjm[vi[ix]][:,[PI[k] for k in s[1]]].sum(1)).ravel()>0
            elif s[0]=='m': o|=mid[ix]
            else: k=P@s[1]; o|=k>k.max()-s[2]*np.ptp(k)
        return o&rim
    if nm in ENDS: O,I=pick(ENDS[nm][0],0),pick(ENDS[nm][1],1); O&=~I
    else: O=rim&(pr<pr.min()+.05*np.ptp(pr)); I=rim&(pr>pr.max()-.05*np.ptp(pr))
    if not O.any() or not I.any(): print('sem ponta',nm,O.sum(),I.sum()); O=pr<pr.min()+.05*np.ptp(pr); I=pr>pr.max()-.05*np.ptp(pr)
    u=np.zeros(m); u[I]=1; fx=O|I; fr=np.nonzero(~fx)[0]; u[fr]=spsolve(L[fr][:,fr].tocsc(),-(L[fr][:,np.nonzero(fx)[0]]@u[fx])); gu=np.stack([g_@u for g_ in G],1); rot=np.cross(nn,gu); rhs=sum(G[k].T@(A*rot[:,k]) for k in range(3)); w=np.zeros(m); w[1:]=spsolve(L[1:][:,1:].tocsc(),rhs[1:])
    gm=np.linalg.norm(gu,axis=1); um=u[T].mean(1); bins=np.linspace(0,1,41); k=np.clip(np.digitize(um,bins)-1,0,39); num=np.bincount(k,A,40); den=np.bincount(k,A*gm,40); stp=np.where(den>0,num/np.maximum(den,1e-12),0)/40; md_=np.median(stp[stp>0]); stp=np.minimum(stp,md_*6); ln=np.r_[0,np.cumsum(stp)]; tot=ln[-1]; s=np.interp(u,bins,ln)/tot
    med=np.sum(A*gm)/A.sum(); q90=np.quantile(gm,.5); w=(w-np.average(w,weights=Ma))/q90; U[ix]=s*tot; S[ix]=s; LEN[ix]=tot
    # v cresce para fora do corpo; as fibras penadas cruzam o eixo em ângulo
    gw=np.stack([g_@w for g_ in G],1); 
    if (A*(gw[:,0])).sum()<0: w=-w
    if nm=='obliquo':
        zc_=np.median(P[:,2])-.01; arc=np.arctan2(P[:,0],P[:,2]-zc_)*.15; an=np.radians(24+22*np.clip((J('spine03')[1]-P[:,1])/.18,-.4,1)); an0=np.radians(36); w=(P[:,1]*np.cos(an0)-arc*np.sin(an0)); F[ix]=w*1000; U[ix]=-(arc*np.cos(an0)+P[:,1]*np.sin(an0)); info.append((nm,m,0,0)); continue
    if nm in PEN:
        kd_,an=PEN[nm]; an=np.radians(an); w=(np.abs(w-np.median(w)) if kd_=='v' else w)*np.cos(an)-np.where(s<.72,s,.72+.10*(1-np.exp(-(s-.72)/.10)))*tot*np.sin(an)
    F[ix]=w*1000; info.append((nm,m,round(tot*1000),round(hw*1000)))

U=U*1000;D=D*1000;H=H*1000;HW=HW*1000;LEN=LEN*1000;S=S;F=F; say('campos',np.isnan(F).sum(),np.isnan(U).sum(),len(info))

KEYS='V Nn vi vp TT U F S D H HW LEN W Wv C onb mid v t n mp_'.split(); mp_=0; np.savez(f'out/c_{MODE}.npz',**{k:globals()[k] for k in KEYS})
