"""Gera corpo.mc (corpos adultos do MakeHuman, CC0) e corpo-musculos.mc (Écorché, CC BY-SA 4.0, preso ao mesmo esqueleto).
Uso: corpos.py pasta-makehuman ecorche.glb saida previa.png"""
import sys,os,struct,zlib; sys.path[:0]=[os.path.dirname(os.path.abspath(__file__)),os.path.dirname(os.path.abspath(__file__))+'/lib']
import numpy as np, fast_simplification as fs, glb
from mh import *; from previa import draw,sheet
m=MH(sys.argv[1]); out=sys.argv[3]; b=m.sk['bones']; K=44; pics=[]
# os ossos do app, na mesma ordem de Rig.kt; os ossos pequenos do MakeHuman entram no osso maior mais próximo
MID=['root','spine05','spine04','spine03','spine02','spine01','neck01','neck02','neck03','head']
SIDE=['clavicle','shoulder01','upperarm01','upperarm02','lowerarm01','lowerarm02','wrist']+[f'finger{f}-{j}' for f in range(1,6) for j in(1,2,3)]+['pelvis','upperleg01','upperleg02','lowerleg01','lowerleg02','foot','toes']
BONES=MID+[f'{n}.{s}' for s in 'LR' for n in SIDE]; BI={n:i for i,n in enumerate(BONES)}
def home(n):
    if n in BI: return n
    s=n[-2:] if n[-2:] in('.L','.R') else ''; k=n[:-2] if s else n
    if k.startswith('toe'): return 'toes'+s
    if k.startswith('metacarpal'): return 'wrist'+s
    if k.startswith('breast'): return 'spine01'
    p=b[n]['parent']; return home(p)
JX=[('head','tail')]+[(f'finger{f}-3.{s}','tail') for s in 'LR' for f in range(1,6)]+[(f'toe{t}.{s}','tail') for s in 'LR' for t in('1-2','5-3')]
def jm():
    o=np.zeros((len(BONES)+len(JX),len(m.v)))
    def put(i,n,e,w=1.):
        l=m.sk['joints'][b[n][e]]
        for k in l: o[i,k]+=w/len(l)
    for i,n in enumerate(BONES):
        if n.startswith('toes'): [put(i,f'toe{t}-1{n[-2:]}','head',.2) for t in range(1,6)]
        else: put(i,n,'head')
    for i,(n,e) in enumerate(JX): put(len(BONES)+i,n,e)
    return o
ey=sorted({i for k in('helper-l-eye','helper-r-eye') for q in m.groups[k] for i in q}); sel=np.r_[np.arange(13380),ey].astype(int); back={int(o):i for i,o in enumerate(sel)}; Q=np.array([[back[i] for i in q] for q in m.q+m.groups['helper-l-eye']+m.groups['helper-r-eye']]); JM=jm(); nv=len(sel); tri=np.vstack([Q[:,[0,1,2]],Q[:,[0,2,3]]])
# manequim: alisa a ponta do peito, com a mesma conta em todos os corpos
ref=(m.v+m.full('female','young','average','average'))[sel]; nb=[set() for _ in range(nv)]
for q in Q:
    for i in range(4): nb[q[i]].add(int(q[i-1])); nb[q[i-1]].add(int(q[i]))
soft=[]
for s in 'LR':
    t=m.sk['joints'][b['breast.'+s]['tail']]; c=(m.v+m.full('female','young','average','average'))[t].mean(0); near=np.linalg.norm(ref-c,axis=1)<.45; near[13380:]=False; tip=np.nonzero(near)[0]; tip=ref[tip[ref[tip,2].argmax()]]; soft+=[int(i) for i in np.nonzero(np.linalg.norm(ref-tip,axis=1)<.19)[0]]
S=np.array(soft); ix={v:i for i,v in enumerate(soft)}; L=np.eye(len(S)); Bn=np.zeros((len(S),nv))
for i,v in enumerate(soft):
    for n in nb[v]:
        if n in ix: L[i,ix[n]]-=1/len(nb[v])
        else: Bn[i,n]+=1/len(nb[v])
Bn=np.linalg.solve(L,Bn); print('pontos alisados',len(S))
def pack(D):
    v=D[sel].copy(); v[S]=Bn@v; return np.vstack([v,JM@D]).reshape(-1)*.1
# pesos: até 4 ossos por ponto
wt=np.zeros((len(m.v),len(BONES)))
for n,l in m.w.items():
    for i,w in l: wt[int(i),BI[home(n)]]+=w
wt[ey]=0; wt[ey,BI['head']]=1; wt=wt[sel]
# os extremos do MakeHuman, amaciados: o "forte e pesado" dele é um fisiculturista de braço de 50 cm, e o "forte de peso médio" quase não muda o braço
from proporcao import Fit
U=lambda g,a,x,w:m.v+m.full(g,a,x,w)
def corner(g,a,x,w):
    if x!='max': return U(g,a,x,w)
    top=U(g,a,'max','max'); return U(g,a,'average','average')*.38+top*.62 if w=='max' else U(g,a,'max',w)*(q:=.55 if w=='average' else .75)+top*(1-q)
fit=Fit(Q,wt,nv); VAL=lambda g,a,x,w:(G.index(g),A.index(a),M.index(x)-1,M.index(w)-1); ALL=[(g,a,x,w) for g in G for a in A for x in M for w in M]
fit.setchin(pack(U('male','young','average','average')).reshape(-1,3)); tall=lambda x:np.ptp(x.reshape(-1,3)[:13380,1])
def body(c,h=None):
    d=corner(*c)
    if h:       # os alvos de altura vão de 1,2 a 2,4 m; aqui param perto dos limites da barra do app
        L_=[m.t(f'height/{c[0]}-{A_}-{x}muscle-{w}weight-{h}height') for A_ in(c[1],'young') for x,w in((c[2],c[3]),('average',c[3]),('average','average'))]; e=next(q for q in L_ if np.abs(q).max()>.5)      # alguns alvos vêm vazios: usa o vizinho
        a=tall(pack(d)); z=tall(pack(d+e)); d=d+e*(((1.37 if h=='min' else 2.12)-a)/(z-a))
    return fit.fix(pack(d).reshape(-1,3),*VAL(*c)).reshape(-1)
Bs=np.stack([body(c) for c in ALL]); Hs=np.stack([body(c,h)-Bs[i] for h in('min','max') for i,c in enumerate(ALL)]); print('corpos ajustados',flush=True); mean=Bs.mean(0); X=np.vstack([Bs-mean,Hs]); U,Sg,W=np.linalg.svd(X,full_matrices=False); C=U[:,:K]*Sg[:K]; W=W[:K]; k=np.abs(C).max(0); C/=k; W=W*k[:,None]; e=np.linalg.norm((X-C@W).reshape(len(X),-1,3),axis=2)*1000; print('erro mm: máx',e.max().round(2),'99,9%',np.percentile(e,99.9).round(3))
def four(w):
    i=np.argsort(-w,1)[:,:4]; v=np.take_along_axis(w,i,1); v/=np.maximum(v.sum(1,keepdims=True),1e-9); q=np.floor(v*255+1e-6).astype(int); q[:,0]+=255-q.sum(1); i=np.where(q>0,i,0); return i,q
def zz(d): return np.where(d>=0,2*d,-2*d-1).astype(np.uint32)
def var(u):
    o=bytearray()
    for x in u.reshape(-1).tolist():
        while x>127: o.append(x&127|128); x>>=7
        o.append(x)
    return bytes(o)
def diff(q): return b''.join(var(zz(np.diff(q[:,i],prepend=0))) for i in range(q.shape[1]))
def pts(v): lo=v.min(0); k=np.ptp(v,0).max()/65535; return struct.pack('<4f',*lo,k)+diff(np.round((v-lo)/k).astype(np.int64))
def raw(a): return a.astype(np.uint8).T.tobytes()
def save(n,s): open(f'{out}/{n}','wb').write(s); print(n,len(s)//1024,'KB, comprimido',len(zlib.compress(s,9))//1024,'KB',flush=True)
def dec(v,t,n,agg=3):
    c=v.mean(0); k=1/np.ptp(v,0).max(); a,f=fs.simplify(((v-c)*k).astype(np.float32),t.astype(np.int32),target_count=int(n),agg=agg); return a/k+c,f.astype(np.int64)
def knn(a,v,n):
    I=np.zeros((len(a),n),int); D=np.zeros((len(a),n))
    for i in range(0,len(a),300): d=((a[i:i+300,None]-v[None])**2).sum(2); j=np.argpartition(d,n,1)[:,:n]; I[i:i+300]=j; D[i:i+300]=np.take_along_axis(d,j,1)
    return I,D**.5
canon=Bs[M.index('average')*3+M.index('average')].reshape(-1,3)     # homem jovem, músculos e peso médios
a,f=dec(canon[:13380],tri[(tri<13380).all(1)],1900); I,_=knn(a,canon[:13380],1); I=I[:,0]; pt=I[f]; pt=pt[(pt[:,0]!=pt[:,1])&(pt[:,1]!=pt[:,2])&(pt[:,0]!=pt[:,2])]
bi,bw=four(wt); s=b'MC03'+struct.pack('<7i',nv,len(Q),len(BONES),len(JX),K,len(pt),len(Bs))+pts(mean.reshape(-1,3))+C.astype('<f4').tobytes()
for i in range(K): p=W[i].reshape(-1,3); q=np.round(p/5e-5).astype(np.int64); s+=diff(q)
s+=raw(bi)+raw(bw)+diff(Q)+diff(pt); from relevo import field
re_=field(canon,Q,nv,wt,sum(np.bincount([int(i) for i,_ in m.w['breast.'+z]],[x for _,x in m.w['breast.'+z]],len(m.v)) for z in 'LR')[sel][:13380]); i8=lambda x:(np.round(x/.04).clip(-127,127).astype(np.int64)%256).astype(np.uint8).tobytes()
corpo=s+struct.pack('<i',len(re_[0])-nv-len(Q))+i8(re_[3])+i8(re_[4])+(re_[5]*255).round().astype(np.uint8).tobytes(); save('corpo.mc',corpo)
if os.environ.get('SO_CORPO'): sys.exit()
# ---- músculos: leva o Écorché para a postura do corpo médio, osso por osso
P=glb.load(sys.argv[2]); N={p['name']:p for p in P}; nbn=len(BONES); MJ=canon[nv:nv+nbn]; tips={j:canon[nv+nbn+i] for i,j in enumerate(JX)}
def end(n,ax,hi,f=.06): v=N[n]['v']; k=v[:,ax]; r=np.ptp(k)*f; return v[k>k.max()-r].mean(0) if hi else v[k<k.min()+r].mean(0)
def mid(n): v=N[n]['v']; return (v.min(0)+v.max(0))/2
EJ={}; disc=lambda n:mid('Intervertebral disk of '+n)
EJ['root']=mid('Sacrum')*[0,1,0]+[0,-.02,-.04]; EJ['spine05']=disc('fifth lumbar vertebra'); EJ['spine04']=disc('third lumbar vertebra'); EJ['spine03']=disc('first lumbar vertebra'); EJ['spine02']=disc('eleventh thoracic vertebra'); EJ['spine01']=disc('seventh thoracic vertebra'); EJ['neck01']=disc('seventh cervical vertebra'); EJ['neck02']=disc('fifth cervical vertebra'); EJ['neck03']=disc('axis')
EJ['head']=mid('Atlas')+[0,.006,.018]; htop=max(N['Left parietal bone']['v'][:,1]); ET={'head':np.array([0,htop+.008,.0])}
for s,w in(('L','left'),('R','right')):
    sg=1 if s=='L' else -1; Wd=w.capitalize(); c=N[f'{Wd} clavicle']['v']; x=c[:,0]*sg; EJ['clavicle.'+s]=c[x<x.min()+.012].mean(0); ac=c[x>x.max()-.012].mean(0); h=N[f'{Wd} humerus']['v']; hh=h[h[:,1]>h[:,1].max()-.045]; med=hh[(hh[:,0]*sg)<np.median(hh[:,0]*sg)]; sh=med.mean(0)*.6+hh.mean(0)*.4; cm,sm,um=(MJ[BI[k+'.'+s]] for k in('clavicle','shoulder01','upperarm01')); q=np.linalg.norm(sm-cm)/(np.linalg.norm(sm-cm)+np.linalg.norm(um-sm)); up_=np.linalg.norm(np.cross(sm-cm,um-cm))/np.linalg.norm(um-cm); EJ['shoulder01.'+s]=EJ['clavicle.'+s]*(1-q)+sh*q+[0,up_,0]; EJ['upperarm01.'+s]=sh
    el=h[h[:,1]<h[:,1].min()+.022].mean(0); EJ['lowerarm01.'+s]=el; wr=(end(f'{Wd} radius',1,False)+end(f'{Wd} ulna',1,False))/2; EJ['wrist.'+s]=wr
    for f,n in enumerate(('thumb','index finger','middle finger','ring finger','little finger')):
        pr=N[f'Proximal phalanx of {w} {n}']['v']; k=pr[:,1]; EJ[f'finger{f+1}-1.{s}']=end(f'{Wd} first metacarpal bone',1,True,.12) if f==0 else pr[k>k.max()-.006].mean(0); EJ[f'finger{f+1}-2.{s}']=pr[k>k.max()-.005].mean(0) if f==0 else pr[k<k.min()+.005].mean(0); d=N[f'Distal phalanx of {w} {n}']['v']; k=d[:,1]; EJ[f'finger{f+1}-3.{s}']=d[k>k.max()-.004].mean(0); ET[f'finger{f+1}-3.{s}']=d[k<k.min()+.003].mean(0)-[0,.004,0]
    fe=N[f'{Wd} femur']['v']; t=fe[fe[:,1]>fe[:,1].max()-.05]; hp=t[(t[:,0]*sg)<(t[:,0]*sg).min()+.045].mean(0); EJ['pelvis.'+s]=EJ['root'].copy(); EJ['upperleg01.'+s]=hp; kn=fe[fe[:,1]<fe[:,1].min()+.045].mean(0); EJ['lowerleg01.'+s]=kn; EJ['foot.'+s]=(end(f'{Wd} tibia',1,False,.05)+mid(f'{Wd} talus'))/2; EJ['toes.'+s]=np.mean([N[f'Proximal phalanx of {w} {n}']['v'][N[f'Proximal phalanx of {w} {n}']['v'][:,2]<N[f'Proximal phalanx of {w} {n}']['v'][:,2].min()+.006].mean(0) for n in('big toe','second toe','third toe','fourth toe','little toe')],0); ET['toe1-2.'+s]=N[f'Distal phalanx of {w} big toe']['v'][:,:].max(0)*[0,0,1]+mid(f'Distal phalanx of {w} big toe')*[1,1,0]
    for a,c2,e in(('upperarm01','upperarm02','lowerarm01'),('lowerarm01','lowerarm02','wrist'),('upperleg01','upperleg02','lowerleg01'),('lowerleg01','lowerleg02','foot')):
        i,j,l=(MJ[BI[f'{n}.{s}']] for n in(a,c2,e)); r=np.linalg.norm(j-i)/np.linalg.norm(l-i); EJ[f'{c2}.{s}']=EJ[f'{a}.{s}']*(1-r)+EJ[f'{e}.{s}']*r
E_=np.array([EJ[n] for n in BONES])
def frame(d,u):
    d=d/np.linalg.norm(d); x=np.cross(u,d); x/=np.linalg.norm(x); return np.stack([x,np.cross(d,x),d],1)
def axes(J,T,n):
    """direção do osso e um lado de apoio, medidos nas juntas"""
    s=n[-2:]; g=lambda k:J[BI[k]]
    if n in MID: i=MID.index(n); d=(g(MID[i+1]) if i<9 else T['head'])-g(n); return d,np.array([0,0,1.])
    k=n[:-2]; F=lambda a,e:g(a+s) if a+s in BI else T[a]
    if k in('clavicle','shoulder01'): return g(('shoulder01' if k=='clavicle' else 'upperarm01')+s)-g(n),np.array([0,1.,0])
    if k.startswith('upperarm') or k.startswith('lowerarm'):
        el=g('lowerarm01'+s); u=el-g('upperarm01'+s); f=g('wrist'+s)-el; ax=np.cross(u,f); hand=g('finger2-1'+s)-g('finger5-1'+s); return (u,ax) if k[0]=='u' or k=='lowerarm01' and False else (f,ax if k=='lowerarm01' else hand)
    if k=='wrist': return g('finger3-1'+s)-g(n),g('finger2-1'+s)-g('finger5-1'+s)
    if k.startswith('finger'): f,j=int(k[6]),int(k[8]); d=(g(f'finger{f}-{j+1}'+s) if j<3 else T[f'finger{f}-3'+s])-g(n); return d,g('finger2-1'+s)-g('finger5-1'+s) if f>1 else np.cross(g('finger3-1'+s)-g('wrist'+s),g('finger2-1'+s)-g('finger5-1'+s))
    if k=='pelvis': return g('upperleg01'+s)-g(n),np.array([0,1.,0])
    if k.startswith('upperleg'): return g('lowerleg01'+s)-g('upperleg01'+s),np.array([0,0,1.])
    if k.startswith('lowerleg'): return g('foot'+s)-g('lowerleg01'+s),np.array([0,0,1.])
    if k=='foot': return g('toes'+s)-g(n),np.array([0,1.,0])
    return T['toe1-2'+s]-g(n),np.array([0,1.,0])
MT={'head':tips[JX[0]]}; MT.update({n:tips[(n,e)] for n,e in JX[1:]})
T=np.zeros((nbn,4,4)); up=np.linalg.norm(MJ[BI['head']]-MJ[BI['root']])/np.linalg.norm(E_[BI['head']]-E_[BI['root']]); print('escala do tronco',up)
for i,n in enumerate(BONES):
    dm,um=axes(MJ,MT,n); de,ue=axes(E_,ET,n); A=frame(dm,um); Bf=frame(de,ue); l=np.linalg.norm(dm)/np.linalg.norm(de); wd=(l*up)**.5 if n not in MID else up; T[i,:3,:3]=A@np.diag([wd,wd,l])@Bf.T; T[i,:3,3]=MJ[i]-T[i,:3,:3]@E_[i]; T[i,3,3]=1; print(n,round(l,2),end=' ')
print(); Ti=np.linalg.inv(T)
sk=canon[:13380]; h=np.c_[sk,np.ones(len(sk))]; there=np.einsum('vb,bij,vj->vi',wt[:13380],Ti,h)[:,:3]      # a pele do corpo médio na postura do Écorché
RIG={'femur':'upperleg02','patella':'lowerleg01','tibia':'lowerleg02','fibula':'lowerleg02','humerus':'upperarm02','ulna':'lowerarm01','radius':'lowerarm02'}
def rigid(p):
    n=p['name'].lower(); s='.L' if p['side']=='left' else '.R'
    if p['layer']!='skeleton': return None
    if p['side'] in('left','right'):
        for k,o in RIG.items():
            if k in n: return BI[o+s]
        for f,k in enumerate(('thumb','index finger','middle finger','ring finger','little finger')):
            for j,q in enumerate(('proximal','middle','distal') if f else ('proximal','distal')):
                if k in n and q in n: return BI[f'finger{f+1}-{j+1+(f==0)}{s}']
        if 'first metacarpal' in n: return BI['finger1-1'+s]
        if any(k in n for k in('metacarpal','capitate','hamate','lunate','pisiform','scaphoid','trapezi','trapezoid','triquetr')): return BI['wrist'+s]
        if 'toe' in n and 'phalanx' in n: return BI['toes'+s]
        if any(k in n for k in('metatarsal','calcaneus','cuboid','talus','cuneiform','navicular')): return BI['foot'+s]
        if 'clavicle' in n: return BI['clavicle'+s]
        if 'scapula' in n: return BI['shoulder01'+s]
        if 'hip bone' in n: return BI['root']
        if any(k in n for k in('cornea','sclera','maxilla','nasal','zygomatic','temporal','parietal','palatine','lacrimal','concha','cartilage','ear')) and 'rib' not in n and 'costal' not in n: return BI['head']
    if any(k in n for k in('mandible','occipital','sphenoid','frontal','ethmoid','vomer','septal','ear','tooth')): return BI['head']
    if 'sacrum' in n: return BI['root']
    return -1
from muscles import visible,near
# músculos pequenos e fundos do quadril e a parte de baixo da bacia nunca aparecem, e ao dobrar a perna furariam a pele
DEEP=('piriformis','gemellus','obturator','quadratus femoris','levator ani','coccygeus')
# a lâmina clara do oblíquo cobre o reto do abdome: sem ela, os gomos da barriga aparecem
RECT=np.vstack([p['v'] for p in P if 'rectus abdominis' in p['name']]); YB=np.arange(RECT[:,1].min(),RECT[:,1].max()+.02,.02); EDGE=np.array([abs(RECT[(abs(RECT[:,1]-y)<.02)][:,0]).max(initial=0) for y in YB])      # meia largura do reto em cada altura
def belly(p):
    if 'internal oblique' in p['name'] or 'transversus abdominis' in p['name']: x=p['v'][p['t']]; return dict(p,t=p['t'][~((abs(x[:,:,0]).max(1)<np.interp(x[:,:,1].mean(1),YB,EDGE,0,0)-.006)&(x[:,:,2].mean(1)>0))])   # atrás do reto nunca aparece, e ao dobrar o corpo furaria
    if 'external oblique' not in p['name'] or 'ntercostal' in p['name']: return p
    c=p['c'][p['t']].mean(1); x=p['v'][p['t']].mean(1); return dict(p,t=p['t'][~((c[:,1]>.42*c[:,0])&(x[:,2]>0)&(x[:,1]<1.3))])
# os músculos do ombro ficam inteiros: o que está escondido com o braço baixo aparece quando ele sobe
SHOULDER=('deltoid','pectoralis','latissimus','trapezius','serratus anterior','teres','subscapularis','subclavius','coracobrachialis','infraspinatus','supraspinatus')
isshoulder=lambda n:any(k in n.lower() for k in SHOULDER) and 'pronator' not in n.lower()
def low(p):
    if 'hip bone' not in p['name'] and p['name']!='Sacrum': return p
    y=EJ['upperleg01.L'][1]+.012; return dict(p,t=p['t'][(p['v'][p['t']][:,:,1]>y).all(1)])
al=[low(belly(p)) for p in P if ('nterior' not in p['name'] or p['layer']!='skeleton') and not any(k in p['name'].lower() for k in DEEP)]; full={p['name']:p for p in al}; ps=[full[p['name']] if isshoulder(p['name']) else p for p in visible(al,eps=.008)]; tot=sum(len(p['t']) for p in ps); r=min(1,76000/tot); print('músculos visíveis',len(ps),tot); V=[];TT=[];CC=[];WW=[];GG=[];NM=[];n=0
brk=sum(np.array([w for w in np.bincount([int(i) for i,_ in m.w['breast.'+s]],[x for _,x in m.w['breast.'+s]],len(m.v))]) for s in 'LR')[sel][:13380]; good=np.nonzero(brk<.02)[0]
dom=wt[:13380].argmax(1); far=np.array([any(k in BONES[i] for k in('upperarm02','lowerarm','wrist','finger')) for i in range(nbn)]); isarm=np.array([far[i] or 'upperarm' in BONES[i] or 'shoulder' in BONES[i] for i in range(nbn)]); armv=np.nonzero(isarm[dom])[0]; body=np.nonzero(~far[dom])[0]; upper=np.nonzero(~np.array([any(k in b for k in('lowerarm','wrist','finger','leg','foot','toes')) for b in BONES])[dom])[0]; core=np.nonzero(~isarm[dom]&~np.array(['leg' in BONES[i] for i in range(nbn)])[dom])[0]
def smooth(v,name=''):
    x=(v.min(0)+v.max(0))/2; pick=core if any(k in name.lower() for k in('rib','costal','sacrum','lumbar','lumborum','abdom','oblique','spin','vertebra','disk','sternum','manubrium')) and not any(k in name.lower() for k in('deltoid','hallucis','pollicis')) else upper if any(k in name.lower() for k in('deltoid','coracobrachialis')) else body if isshoulder(name) else armv if abs(x[0])>.165 and .7<x[1]<1.45 else body; I,D=knn(v,there[pick],12); I=pick[I]; h=np.maximum(D.min(1,keepdims=True)*.6,.012); g=np.exp(-(D-D.min(1,keepdims=True))**2/(2*h*h)); g/=g.sum(1,keepdims=True); return (wt[:13380][I]*g[:,:,None]).sum(1)
for p in ps:
    used,inv=np.unique(p['t'],return_inverse=True); v=p['v'][used]; c=p['c'][used]; t=inv.reshape(-1,3); keep=36
    if len(t)*r>keep: a,f=dec(v,t,max(keep,len(t)*r)); c=near(a,v,c)
    else: a,f=v,t
    k=rigid(p)
    # g leva o ponto para a nova postura; w é o que ele segue depois. Os ossos do tronco vão junto com o músculo em volta, mas depois ficam rígidos
    g=None
    if k is None:
        w=smooth(a,p['name']); e=np.unique(np.sort(np.vstack([f[:,[0,1]],f[:,[1,2]],f[:,[0,2]]]),1),axis=0); c0=np.zeros(len(a)); np.add.at(c0,e.reshape(-1),1)
        for _ in range(14): z=np.zeros_like(w); np.add.at(z,e[:,0],w[e[:,1]]); np.add.at(z,e[:,1],w[e[:,0]]); w=np.where(c0[:,None]>0,.5*w+.5*z/np.maximum(c0,1)[:,None],w)
    elif k>=0: w=np.zeros((len(a),nbn)); w[:,k]=1; g=smooth(a,p['name']) if BONES[k]=='root' or 'shoulder' in BONES[k] or 'clavicle' in BONES[k] else None
    else: w=np.repeat(smooth((v.min(0)+v.max(0))[None]/2,p['name']),len(a),0); g=smooth(a,p['name'])
    NM.append((p['name'],p['layer'],n,len(a),len(f)));V.append(a);TT.append(f+n);CC.append(c);WW.append(w);GG.append(w if g is None else g);n+=len(a)
V=np.vstack(V);TT=np.vstack(TT);CC=np.vstack(CC);WW=np.vstack(WW); M4=np.einsum('vb,bij->vij',np.vstack(GG),T); V2=np.einsum('vij,vj->vi',M4,np.c_[V,np.ones(len(V))])[:,:3]
el=lambda v:np.linalg.norm(v[TT[:,[0,1,2]]]-v[TT[:,[1,2,0]]],axis=2); st=(el(V2)/np.maximum(el(V),1e-4)).max(1); fo=np.repeat(np.arange(len(NM)),[x[4] for x in NM]); lon=el(V2).max(1)
print('mais esticados',[(NM[i][0],round(float(st[fo==i].max()),1),int((st[fo==i]>2.6).sum()),np.round(V[NM[i][2]:NM[i][2]+NM[i][3]].mean(0),2).tolist()) for i in np.argsort([-((st[fo==i]>2.6)&(lon[fo==i]>.012)).sum() for i in range(len(NM))])[:22]])
if os.environ.get('GUARDA'): np.savez(os.environ['GUARDA'],V2=V2,TT=TT,canon=canon,Q=Q,wt=wt,nv=nv,fo=fo,nomes=np.array([x[0] for x in NM]),camada=np.array([x[1] for x in NM]),breast=brk,Bs=Bs)
# ordena os pontos pela ordem de uso, para comprimir melhor
_,first=np.unique(TT.reshape(-1),return_index=True); o=TT.reshape(-1)[np.sort(first)]; mp=np.full(len(V2),-1); mp[o]=np.arange(len(o)); V2=V2[o];TT=mp[TT];CC=CC[o];WW=WW[o]
# cada ponto do músculo acompanha 4 pontos da pele quando o tipo de corpo muda; o peito fica de fora, para a gordura dele não inchar o músculo
I,D=knn(V2,sk[good],4); g=1/(D+.01)**2; g/=g.sum(1,keepdims=True); gq=np.floor(g*255+1e-6).astype(int); j=gq.argmax(1); gq[np.arange(len(gq)),j]+=255-gq.sum(1); I=good[I]
wi,ww=four(WW); srgb=np.where(CC<=.0031308,CC*12.92,1.055*np.maximum(CC,1e-9)**(1/2.4)-.055); u=(srgb*255).round().clip(0,255).astype(int)
save('corpo-musculos.mc',b'MM02'+struct.pack('<2i',len(V2),len(TT))+pts(V2)+b''.join((np.diff(u[:,i],prepend=0)%256).astype(np.uint8).tobytes() for i in range(3))+raw(wi)+raw(ww)+diff(I)+raw(gq)+diff(TT)); print(len(V2),'pontos',len(TT),'triângulos')
Zz=lambda v:np.stack([v[:,0],-v[:,2],v[:,1]],1); col=((CC[TT].mean(1))**(1/2.2)*255*1.25).clip(0,255)
for y in(20,160): pics+=[draw(Zz(canon[:nv]),tri,y,size=700),draw(Zz(V2),TT,y,size=700,col=col),draw(Zz(canon[:nv]),pt,y,size=700,flat=True)]
pics.append(draw(Zz(there),tri[(tri<13380).all(1)],20,size=700)); pics.append(draw(Zz(V),np.vstack([mp.argsort()[:0].reshape(0,3).astype(int)]+[TT*0+o[TT]]),20,size=700,col=col)); sheet(pics,sys.argv[4],3)
