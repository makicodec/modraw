"""O relevo dos músculos por baixo da pele, desenhado por regras (criação própria). Cada músculo é uma almofada lisa posta em coordenadas do
corpo: nos membros, quanto do osso já passou e o ângulo em volta dele; no tronco, a distância pela pele a partir do meio e a altura.
Saem dois campos em mm: larga (as massas) e fina (os vãos entre elas), mais a máscara do peito feminino."""
import numpy as np
# membros: (nome, altura mm, vão mm, [(quanto do osso, ângulo, meia largura mm)...]). Ângulo: 0 = frente (dobra), 90 = fora, 180 = atrás, -90 = dentro
THIGH=[('reto da coxa',3.8,1.5,[(.06,14,16),(.3,8,35),(.58,4,34),(.84,0,13)]),('vasto de fora',3.2,1.2,[(.14,72,22),(.4,58,40),(.7,48,36),(.92,36,13)]),('vasto de dentro',5.,1.6,[(.46,-44,13),(.7,-43,28),(.86,-38,29),(.98,-32,11)]),('adutores',1.8,.5,[(.04,-62,26),(.26,-84,36),(.52,-96,18)]),
 ('bíceps da coxa',3.,1.1,[(.2,164,22),(.48,152,31),(.78,132,22),(1.02,112,8)]),('semis',3.,1.1,[(.2,-164,22),(.48,-158,31),(.78,-140,22),(1.02,-126,8)]),('patela',2.2,.9,[(.955,0,21),(1.0,0,21)])]
CALF=[('gêmeo de dentro',4.4,1.5,[(-.03,-160,13),(.17,-143,30),(.34,-137,32),(.47,-142,13)]),('gêmeo de fora',3.8,1.4,[(-.03,160,12),(.15,144,28),(.3,141,28),(.42,146,12)]),('sóleo de dentro',1.6,.5,[(.3,-104,10),(.5,-114,16),(.68,-132,9)]),('sóleo de fora',1.6,.6,[(.26,106,10),(.48,114,16),(.68,134,9)]),
 ('tibial',2.4,.9,[(.07,32,10),(.24,30,17),(.5,24,14),(.74,8,6)]),('fibulares',1.6,.8,[(.08,76,9),(.3,76,13),(.62,84,8)]),('tendão',1.4,.8,[(.7,180,11),(.93,180,9)])]
UPPER=[('bíceps',4.6,1.6,[(.24,-6,13),(.48,-4,25),(.7,-2,24),(.9,2,9)]),('braquial',1.6,.7,[(.56,64,8),(.76,54,12),(.92,42,8)]),('deltoide da frente',3.6,1.,[(-.16,34,14),(.1,46,26),(.36,76,9)]),('deltoide do lado',3.8,.8,[(-.18,92,16),(.1,90,26),(.4,88,10)]),('deltoide de trás',3.4,1.,[(-.14,146,14),(.1,132,25),(.36,102,9)]),
 ('tríceps longo',3.6,1.3,[(.14,-158,12),(.38,-160,24),(.64,-170,13)]),('tríceps de fora',3.8,1.4,[(.2,136,10),(.42,138,22),(.64,148,12)]),('tríceps de dentro',1.2,.4,[(.68,-128,9),(.9,-128,9)])]
FORE=[('braquiorradial',3.2,1.1,[(-.12,64,9),(.12,50,20),(.36,38,17),(.6,30,7)]),('flexores',2.6,.7,[(.0,-74,12),(.2,-62,26),(.44,-50,20),(.66,-34,8)]),('extensores',2.4,.8,[(.04,112,9),(.24,110,18),(.48,106,14),(.68,100,7)]),('ulnar',1.6,.7,[(.07,168,8),(.32,166,13),(.6,160,7)])]
# tronco: (nome, altura mm, vão mm, borda mm, frente?, contorno [(distância do meio pela pele, altura a partir do mamilo)...] em mm num corpo de 1,75 m)
CORE=[('peitoral',6.,2.2,34,1,[(9,92),(40,112),(96,112),(150,96),(196,66),(192,34),(160,-12),(118,-40),(70,-50),(30,-46),(9,-34)]),('trapézio',2.2,.9,26,0,[(5,210),(34,196),(60,150),(120,128),(168,122),(140,104),(86,74),(40,10),(5,-70)]),
 ('escápula',2.8,1.1,20,0,[(80,84),(140,92),(186,74),(196,40),(150,4),(104,-10),(84,20)]),('grande dorsal',3.4,1.2,30,0,[(208,6),(160,-8),(100,-24),(62,-52),(48,-120),(66,-176),(120,-150),(176,-90),(206,-40)]),('glúteo',2.4,.8,32,0,[(14,-326),(56,-306),(120,-316),(172,-356),(178,-420),(130,-468),(60,-474),(18,-450),(8,-390)]),('glúteo médio',2.2,.7,22,0,[(120,-268),(176,-256),(226,-276),(226,-330),(186,-342),(132,-304)])]
def split(q,nv):
    """a mesma ordem de Smooth em engine/Rig.kt: pontos, arestas, faces"""
    e=np.sort(np.stack([q,np.roll(q,-1,1)],2).reshape(-1,2),1); u,inv=np.unique(e[:,0]*(1<<20)+e[:,1],return_inverse=True); E=np.stack([u>>20,u&((1<<20)-1)],1); inv=inv.reshape(-1,4); fs=np.full((len(E),2),-1); f=np.repeat(np.arange(len(q)),4); k=inv.reshape(-1); o=np.argsort(k,kind='stable'); st=np.r_[True,k[o][1:]!=k[o][:-1]]; fs[k[o][st],0]=f[o][st]; fs[:,1]=fs[:,0]; en=np.r_[k[o][1:]!=k[o][:-1],True]; fs[k[o][en],1]=f[o][en]; ne=len(E)
    t=[]
    for i in range(4): a=q[:,i];b=nv+inv[:,i];m=nv+ne+np.arange(len(q));d=nv+inv[:,(i+3)%4]; t+=[np.stack([a,b,m],1),np.stack([a,m,d],1)]
    return E,fs,np.vstack(t)
def run(v,q,E,fs):
    nv=len(v); F=v[q].mean(1); M=(v[E[:,0]]+v[E[:,1]]+F[fs[:,0]]+F[fs[:,1]])/4; n=np.bincount(E.reshape(-1),minlength=nv)[:,None].astype(float); A=np.zeros_like(v)
    for i in range(4): np.add.at(A,q[:,i],F)
    np.add.at(A,E[:,0],v[E].sum(1)); np.add.at(A,E[:,1],v[E].sum(1)); return np.vstack([(A/n+(n-3)*v)/n,M,F])
def normals(v,t):
    n=np.zeros_like(v); c=np.cross(v[t[:,1]]-v[t[:,0]],v[t[:,2]]-v[t[:,0]])
    for i in range(3): np.add.at(n,t[:,i],c)
    return n/np.maximum(np.linalg.norm(n,axis=1,keepdims=True),1e-12)
class Net:
    def __init__(s,t,n,v): e=np.unique(np.sort(np.vstack([t[:,[0,1]],t[:,[1,2]],t[:,[0,2]]]),1),axis=0); s.e=e; l=np.linalg.norm(v[e[:,0]]-v[e[:,1]],axis=1); s.w=1/np.maximum(l,.0015); s.c=np.bincount(e[:,0],s.w,n)+np.bincount(e[:,1],s.w,n); s.n=n; s.l2=(np.bincount(e[:,0],s.w*l*l,n)+np.bincount(e[:,1],s.w*l*l,n))/s.c
    def blur(s,x,sigma,w=None):
        """alisa até a largura sigma em metros, igual em malha fina ou grossa; w: confiança de cada ponto"""
        w=np.ones(s.n) if w is None else w; x=x*w; k=int(np.ceil(sigma**2/(.5*np.percentile(s.l2,97))*2))+1; a=np.clip(sigma**2*2/(k*s.l2),0,.9); d=w.copy()
        for _ in range(k):
            for y in(x,d): z=np.bincount(s.e[:,0],s.w*y[s.e[:,1]],s.n)+np.bincount(s.e[:,1],s.w*y[s.e[:,0]],s.n); y+=a*(z/s.c-y)
        return x/np.maximum(d,1e-6)
step=lambda x:(lambda t:t*t*(3-2*t))(np.clip(x,0,1))
def inside(p,poly):
    """distância até a borda de um contorno; positiva dentro"""
    q=np.array(poly,float); r=np.roll(q,-1,0); d=np.full(len(p),1e9); c=np.zeros(len(p),bool)
    for a,b in zip(q,r):
        e=b-a; w=p-a; h=np.clip(w@e/(e@e),0,1); d=np.minimum(d,np.hypot(*(w-h[:,None]*e).T)); k=(a[1]>p[:,1])!=(b[1]>p[:,1]); c^=k&(p[:,0]<e[0]*(p[:,1]-a[1])/(e[1] if e[1] else 1e-9)+a[0])
    return np.where(c,d,-d)
def field(canon,Q,nv,wt,breast):
    """canon: homem jovem médio. Devolve (malha alisada, faces, direções, larga, fina, peito)"""
    E,fs,t=split(Q,nv); v=run(canon[:nv],Q,E,fs); n=normals(v,t); net=Net(t,len(v),v); W=run(wt,Q,E,fs); J=canon[nv:]; y0,H=v[:,1].min(),np.ptp(v[:13380,1]); mm=1000*1.75/H; L=lambda k,z:10+k+29*z; N=len(v)
    wide=np.zeros(N); fine=np.zeros(N); lab=np.full(N,-1); best=np.zeros(N); num=[0]
    def put(h,g,own):       # soma sem empilhar: fica a almofada mais alta e o vão mais fundo
        nonlocal wide,fine; h=h*own; k=h>best; lab[k]=num[0]; best[k]=h[k]; num[0]+=1; wide=np.maximum(wide,h); fine=np.minimum(fine,-g*own)
    def limb(A,B,front,out,tab,own):
        d=B-A; l=np.linalg.norm(d); d=d/l; f=front-d*(front@d); f/=np.linalg.norm(f); o=np.cross(d,f); o=o if o@out>0 else -o; p=v-A; u=p@d/l; x,y=p@f,p@o; ph=np.arctan2(y,x); r=np.hypot(x,y)*mm
        for nm,hi,gv,c in tab:
            c=np.array(c,float); tt=np.interp(u,c[:,0],c[:,0]); a=np.radians(np.interp(tt,c[:,0],c[:,1])); w=np.interp(tt,c[:,0],c[:,2]); da=np.angle(np.exp(1j*(ph-a))); s=np.hypot((u-tt)*l*mm*1.1,da*r)/w; h=hi*np.clip(1-s**2,0,1)**.8; end=np.clip(np.minimum(u-c[0,0],c[-1,0]-u)/.06+.6,0,1); g=gv*np.exp(-(((s-1.04)*w)/6.)**2)*end; put(h,g,own)
    for z in(0,1):
        out=np.array([1.-2*z,0,0]); j=lambda k:J[L(k,z)]; sg=1-2*z; same=(v[:,0]*sg>0)*1.; leg=W[:,[L(k,z) for k in range(23,29)]].sum(1); arm=W[:,[L(k,z) for k in range(1,22)]].sum(1); fz=np.array([0,0,1.])
        limb(j(23),j(25),fz,out,THIGH,np.clip(leg*1.5-.3,0,1)*same); limb(j(25),j(27),fz,out,CALF,np.clip(leg*2-1,0,1)*same)
        e=j(6)-j(4); up=j(4)-j(2); bend=e/np.linalg.norm(e)-up/np.linalg.norm(up); limb(j(2),j(4),bend,np.array([sg,1.,0]),UPPER,np.clip(arm*2-.5,0,1)*same); limb(j(4),j(6),bend,np.array([sg,1.,0]),FORE,np.clip(arm*2-1,0,1)*same)
        A,B=j(0)+[0,.012,.02],j(1)+[0,.018,.012]; d=B-A; h=np.clip((v-A)@d/(d@d),0,1); s=np.linalg.norm(v-A-h[:,None]*d,axis=1)*mm; put(1.3*np.exp(-(np.maximum(s-12,0)/9)**2)*(s<40),0*s,same*(n[:,1]>-.2)*np.clip(1-arm,0,1))
        ear=J[9]+[.058*sg,.035,-.012]; b=j(0)+[-.004*sg,.012,.014]; d=b-ear; h=np.clip((v-ear)@d/(d@d),0,1); s=np.linalg.norm((v-ear-h[:,None]*d),axis=1)*mm; put(2.*np.exp(-(np.maximum(s-14,0)/8)**2)*step(h*4)*step((1-h)*6),.5*np.exp(-((s-30)/7)**2)*step(h*4)*step((1-h)*6),same)
    # tronco desenrolado: a distância pela pele a partir do meio da frente ou das costas
    tor=np.clip(1-sum(W[:,[L(k,z) for k in range(2,22)]].sum(1) for z in(0,1)),0,1)*np.clip(1-(W[:,8]+W[:,9]),0,1); core=(tor>.75); ys=np.linspace(v[core,1].min(),v[core,1].max(),60); a=[];bb=[];zc=[]
    for y in ys: k=v[core&(np.abs(v[:,1]-y)<.014)]; a.append(np.abs(k[:,0]).max()); bb.append(np.ptp(k[:,2])/2); zc.append((k[:,2].max()+k[:,2].min())/2)
    sm=lambda x:np.convolve(np.pad(x,3,'edge'),np.ones(7)/7,'valid'); a,bb,zc=(np.interp(v[:,1],ys,sm(np.array(q))) for q in(a,bb,zc)); th=np.arctan2(np.abs(v[:,0])/a,(v[:,2]-zc)/bb); q=np.linspace(0,np.pi,160); 
    seg=np.sqrt((a[:,None]*np.cos(q))**2+(bb[:,None]*np.sin(q))**2)*(q[1]-q[0]); cu=np.cumsum(seg,1)-seg/2; i=np.clip((th/np.pi*159).astype(int),0,159); fr=cu[np.arange(N),i]+(th-q[i])/(q[1]-q[0])*seg[np.arange(N),i]; P=cu[:,-1]; u=np.stack([fr,P-fr],1)*mm; ny=J[4,1] if 0 else v[(W[:,5]>.0)&(np.abs(np.abs(v[:,0])-.1)<.02),1].mean() if 0 else nipple(v,W,breast,Q,E,fs,nv); Y=(v[:,1]-ny)*mm; print('mamilo em',round((ny-y0)/H,3),'da altura')
    own=step((tor-.15)/.5)
    for nm,hi,gv,ed,ft,c in CORE: p=np.stack([u[:,0 if ft else 1],Y],1); d=inside(p,c); fc=step((n[:,2]*(1 if ft else -1)+.45)/.4); put(hi*np.sqrt(np.clip(1-(1-np.clip(d/ed,0,1))**2,0,1)),gv*np.exp(-((d+1)/6.5)**2),own*fc if nm!='glúteo' else fc*step((v[:,1]-(y0+.40*H))/(.03*H)))
    nav=(y0+.6015*H-ny)*mm; xi=-52.; x=u[:,0]; w=np.interp(Y,[nav-150,nav-40,nav+60,xi],[34,58,64,66]); cut=[xi]+[nav+(xi-nav)*k for k in(.69,.36,.04)]+[nav-150]; yy=Y+.10*x; F=own*step((n[:,2]+.1)/.4)       # gomos do reto do abdome
    for i in range(4):
        hi,lo=cut[i],cut[i+1]; d=np.minimum(np.minimum(hi-yy,yy-lo),np.minimum(x-3,w-x)); r=17. if i<3 else 24.; put([3.,3.,2.8,1.8][i]*np.sqrt(np.clip(1-(1-np.clip(d/r,0,1))**2,0,1)),[1.7,1.7,1.6,.7][i]*np.exp(-((d+1)/6)**2),F)
    d=inside(np.stack([x,Y],1),[(74,-78),(120,-96),(170,-100),(215,-130),(232,nav+30),(215,nav-18),(150,nav-34),(92,nav-60),(70,nav+10)]); put(1.9*np.sqrt(np.clip(1-(1-np.clip(d/26,0,1))**2,0,1)),1.1*np.exp(-((d+1)/7)**2),own)       # oblíquo
    for k in range(4): c=np.array([176+k*2.,-22.-k*25]); e=np.array([.86,.5]); p=np.stack([x,Y],1)-c; s=np.hypot((p@e)/26,(p@np.array([-.5,.86]))/11); put(1.9*np.clip(1-s**2,0,1),.7*np.exp(-(((s-1.05)*11)/5)**2)*(np.abs(p@e)<26),own)       # serrátil
    s=np.hypot((x*0+u[:,1]-34)/19,np.maximum(np.abs(Y+165)-95,0)/30); put(2.6*np.clip(1-s**2,0,1)**.8,0*s,own*step((-n[:,2]+.2)/.4))       # lombar
    fine=np.minimum(fine,-1.9*np.exp(-(u[:,1]/8)**2)*own*(n[:,2]<0)*step((Y+280)/40)*step((90-Y)/50)); fine=np.minimum(fine,-1.2*np.exp(-(x/6)**2)*own*(n[:,2]>0)*step((Y-nav-10)/30)*step((85-Y)/30))
    wide=net.blur(wide,.0065); wide-=net.blur(wide,.05)*.6; hand=W[:,[L(k,z) for z in(0,1) for k in range(6,22)]+[L(k,z) for z in(0,1) for k in(27,28)]].sum(1); hd=W[:,9]+W[:,8]*.35; m=np.clip(1-hand*1.3,0,1)*np.clip(1-hd*1.3,0,1); m[13380:nv]=0; m=net.blur(m,.012); fine=net.blur(fine,.004); b=np.clip(run(np.r_[breast,np.zeros(nv-len(breast))][:,None],Q,E,fs)[:,0],0,1)
    return v,t,n,wide*m,fine*m,net.blur(b,.01),lab
def nipple(v,W,breast,Q,E,fs,nv):
    b=run(np.r_[breast,np.zeros(nv-len(breast))][:,None],Q,E,fs)[:,0]; k=np.argsort(-b)[:60]; return float(np.average(v[k,1]))
if __name__=='__main__':
    import sys; from previa import draw,sheet
    z=np.load(sys.argv[1]); v,t,n,w,f,b,lab=field(z['canon'],z['Q'],int(z['nv']),z['wt'],z['breast']); print('larga mm',np.percentile(w,[1,5,50,95,99]).round(2),'fina',np.percentile(f,[1,5,50,95,99]).round(2)); np.savez(sys.argv[2],w=w,f=f,b=b)
    Z=lambda v:np.stack([v[:,0],-v[:,2],v[:,1]],1); P=[]; g=np.random.default_rng(5); pal=g.integers(60,255,(90,3)).astype(float); pal[-1]=170; col=pal[lab[t[:,0]]]
    for a,c in((None,0),(.5,.35),(1,1)):
        x=v if a is None else v+n*((w*a+f*c)/1000)[:,None]
        for y in(0,90,180): P.append(draw(Z(x),t,y,size=1300,col=col if a is None else None))
    sheet(P,sys.argv[3],3)
