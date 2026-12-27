"""Põe os corpos do MakeHuman nas proporções de gente de verdade.
Os comprimentos vêm das médias do ANSUR II (4082 homens e 1986 mulheres medidos em 2012, tabela pública). As voltas de cada extremo
(magro, gordo, forte...) foram escolhidas em torno delas, com o desvio da própria tabela. Tudo em metros, no corpo parado."""
import numpy as np
L=lambda k,s:10+k+29*s       # osso k do lado s, na ordem de Rig.kt
# comprimentos divididos pela altura: homem, mulher
LEN=dict(umero=(.164,.1645),antebraco=(.1445,.1425),mao=(.1115,.111),joelho=(.279,.2755),pe=(.1545,.1515),pe_larg=(.0585,.0572),ombros=(.221,.2055))
HEAD=((.232,.198,.153),(.2205,.189,.147)); REF=(1.756,1.63)       # altura, fundo e largura da cabeça na altura média
# voltas em mm na altura média: pescoço, peito, cintura, barriga, quadril, coxa, joelho, panturrilha, tornozelo, braço, antebraço, punho
KEYS=('pescoço','peito','cintura','barriga','quadril','coxa','joelho','panturrilha','tornozelo','braço','antebraço','punho')
GIRTH={ # (músculo, peso): -1, 0, 1
 0:{(-1,-1):(338,825,672,690,835,452,335,318,205,230,226,158),(-1,0):(378,985,888,925,990,562,382,366,224,298,262,168),(-1,1):(425,1205,1220,1285,1205,722,438,430,250,378,304,183),
    ( 0,-1):(356,885,712,732,885,506,350,346,212,266,250,163),( 0,0):(382,990,812,845,975,575,378,378,224,316,277,170),( 0,1):(418,1140,1060,1115,1120,664,425,420,242,368,306,180),
    ( 1,-1):(376,985,742,762,915,546,362,368,216,334,284,168),( 1,0):(410,1120,822,848,1002,620,390,402,227,390,311,175),( 1,1):(462,1310,958,995,1130,690,418,440,240,464,350,184)},
 1:{(-1,-1):(292,790,620,668,848,462,330,310,192,216,208,143),(-1,0):(318,905,765,868,1000,582,372,356,210,278,236,151),(-1,1):(366,1105,1040,1190,1250,748,438,428,240,372,284,167),
    ( 0,-1):(302,820,640,690,880,504,340,330,198,240,222,146),( 0,0):(320,895,715,805,972,574,366,358,211,277,241,152),( 0,1):(358,1065,935,1050,1165,698,416,412,232,346,276,164),
    ( 1,-1):(312,855,662,705,905,528,346,344,200,264,236,149),( 1,0):(327,915,712,785,970,584,367,369,211,295,253,154),( 1,1):(352,1025,825,915,1070,658,396,402,224,340,279,162)}}
# quanto o deltoide passa da junta do ombro, em mm (a largura entre os deltoides do ANSUR II é 510 e 450 mm), e a largura do quadril em parte da volta
DELT={0:{-1:(41,50,62),0:(45,53,62),1:(55,68,82)},1:{-1:(37,46,60),0:(39,47,58),1:(44,51,60)}}; WIDE=(.366,.374)
OLD=(0,10,45,60,5,-32,0,-14,0,-14,-8,0)       # aos 90 anos: menos músculo nos membros, mais barriga
def hull(p):
    if len(p)<3: return 0.
    p=p[np.lexsort((p[:,1],p[:,0]))].tolist()
    def h(q):
        o=[]
        for c in q:
            while len(o)>1 and (o[-1][0]-o[-2][0])*(c[1]-o[-2][1])-(o[-1][1]-o[-2][1])*(c[0]-o[-2][0])<=0: o.pop()
            o.append(c)
        return o[:-1]
    a=np.array(h(p)+h(p[::-1])); return float(np.linalg.norm(a-np.roll(a,-1,0),axis=1).sum())
class Fit:
    """quads: faces; w: peso de cada ponto em cada osso; nv: pontos de pele e olhos. Os ossos vêm depois deles em cada corpo."""
    def __init__(s,quads,w,nv,skin=13380):
        w=w/np.maximum(w.sum(1,keepdims=True),1e-9)      # no MakeHuman a soma dos pesos nem sempre dá 1
        s.nv,s.skin=nv,skin; q=quads; s.E=np.unique(np.sort(np.vstack([q[:,[0,1]],q[:,[1,2]],q[:,[2,3]],q[:,[3,0]]]),1),axis=0); s.E=s.E[(s.E<skin).all(1)]; s.w=w; s.nb=w.shape[1]; g=lambda ks,z:w[:,[L(k,z) for k in ks]].sum(1); s.arm=[g(range(1,7),z)+g(range(7,22),z) for z in(0,1)]; s.leg=[g(range(23,29),z) for z in(0,1)]; s.dom=w.argmax(1)
        s.head=w[:,9]; s.neck=w[:,6:9].sum(1); s.noarm=np.clip(1-sum(g(range(2,22),z) for z in(0,1)),0,1)
    def cut(s,v,o,n,ok):
        n=n/np.linalg.norm(n); e=s.E[ok[s.E].all(1)]; d=(v-o)@n; a,b=d[e[:,0]],d[e[:,1]]; k=(a*b)<0; e=e[k]; t=(a[k]/(a[k]-b[k]))[:,None]; p=v[e[:,0]]*(1-t)+v[e[:,1]]*t; u=np.cross(n,[1,0,0] if abs(n[0])<.7 else [0,0,1]); u/=np.linalg.norm(u); return np.stack([p@u,p@np.cross(n,u)],1)
    def marks(s,v,j):
        """alturas que servem de estação no tronco"""
        k=v[:s.skin]; mid=(np.abs(k[:,0])<.005)&(s.dom[:s.skin]!=9); y0,H=k[:,1].min(),np.ptp(k[:,1]); cr=k[mid&(k[:,1]<j[0,1])&(k[:,1]>y0+.38*H)][:,1].min(); ax=j[L(2,0),1]; return dict(y0=y0,H=H,cr=cr,peito=ax-.062*H,cintura=cr+.175*H,barriga=y0+.6015*H,quadril=cr+.035*H,ax=ax)
    xdir=np.array([0,1.])       # em cut, para um corte deitado, o eixo x sai na segunda coluna
    def cap(s,v,j,z):
        """o deltoide: a junta, para onde ele cresce e os pontos dele"""
        sg=1-2*z; A,B=j[L(2,z)],j[L(4,z)]; d=(B-A)/np.linalg.norm(B-A); u=np.array([sg,.35,0.]); u-=d*(u@d); u/=np.linalg.norm(u); t=(v[:s.nv]-A)@d/np.linalg.norm(B-A); return A,u,(np.isin(s.dom,[L(q,z) for q in(1,2,3)]))&(t>.02)&(t<.4)
    def unfold(s,v):
        """desmancha a dobra reta que o corpo pesado do MakeHuman tem nas costas"""
        v=v.copy(); p=v[:s.nv].copy(); m=s.marks(p,v[s.nv:]); H=m['H']; y=(p[:,1]-m['barriga'])/H; c=np.clip((p[:,2]*-1+.03)/.05,0,1); w=np.clip(np.minimum((y+.05)/.04,(.17-y)/.05),0,1)*c*s.noarm; e=s.E; n=np.maximum(np.bincount(e.reshape(-1),minlength=s.nv),1)[:,None]
        for _ in range(45): z=np.zeros_like(p); np.add.at(z,e[:,0],p[e[:,1]]); np.add.at(z,e[:,1],p[e[:,0]]); p+=(z/n-p)*(w*.7)[:,None]
        v[:s.nv]=p; return v
    def ears(s,v,close=.72):
        """aproxima as orelhas da cabeça e arredonda o contorno delas visto de frente"""
        v=v.copy(); k=v[:s.skin]; c=v[s.nv+9]; h=np.ptp(k[:,1])/1.7; hd=s.head[:s.skin]>.8
        for sg in(1,-1):
            y=(k[:,1]-c[1]-.0175*h)/(.0365*h); z=(k[:,2]-c[2]+.0105*h)/(.0275*h); r=np.hypot(y,z); near=hd&(k[:,0]*sg>.045*h); ring=near&(r>1.2)&(r<1.9); B=lambda i:np.stack([np.ones(len(i)),y[i],z[i],y[i]**2,z[i]**2,y[i]*z[i]],1); a=np.nonzero(ring)[0]; q=np.linalg.lstsq(B(a),k[a,0]*sg,rcond=None)[0]; i=np.nonzero(near&(r<1.45))[0]; e=np.maximum(k[i,0]*sg-B(i)@q,0); e=e*np.clip((1.45-r[i])/.2,0,1); yy=y[i]; top=np.where(yy>0,yy/1.12,yy/1.08); f=close*np.sqrt(np.clip(1-np.abs(top)**2.6,.05,1)); k[i,0]-=sg*e*(1-f)
        v[:s.skin]=k; return v
    def girth(s,v,j):
        v=v[:s.nv]; m=s.marks(v,j); H=m['H']; torso=(s.noarm>.5)&(s.dom!=9); up=np.array([0,1.,0]); at=lambda y,ok:hull(s.cut(v,np.array([0,y,0]),up,ok)); r={}
        r['ombro']=max(((v[k]-o)@u).max() for o,u,k in[s.cap(v,j,0)])
        r['pescoço']=min(hull(s.cut(v,j[6]*(1-t)+j[9]*t,j[9]-j[6],(s.dom>=5)&(s.dom<=9)|np.isin(s.dom,[L(0,0),L(0,1)]))) for t in np.linspace(.35,.8,7))
        r['peito']=max(at(m['peito']+d*H,torso) for d in(-.015,0,.015)); r['cintura']=min(at(m['cintura']+d*H,torso) for d in np.linspace(-.035,.035,8)); r['barriga']=at(m['barriga'],torso); qs=np.linspace(-.02,.03,6); r['quadril']=max(at(m['quadril']+d*H,torso) for d in qs); r['largura']=max(np.ptp(s.cut(v,np.array([0,m['quadril']+d*H,0]),up,torso)@s.xdir) for d in qs)
        for n,a,c,ks,ts,f in(('coxa',23,25,(23,24,25),(.17,.2,.24,.28),max),('joelho',23,25,(23,24,25,26),(.985,1.),min),('panturrilha',25,27,(25,26,27),np.linspace(.2,.42,6),max),('tornozelo',25,27,(25,26,27),np.linspace(.78,.95,6),min),('braço',2,4,(1,2,3,4),np.linspace(.42,.66,5),max),('antebraço',4,6,(3,4,5),np.linspace(.1,.35,5),max),('punho',4,6,(4,5,6),np.linspace(.86,1.,5),min)):
            o,e=j[L(a,0)],j[L(c,0)]; k=np.isin(s.dom,[L(q,0) for q in ks])|((s.dom==0)|(s.dom==L(22,0)))&(n=='coxa'); k=k&(v[:,0]>-.002); r[n]=f(hull(s.cut(v,o*(1-t)+e*t,e-o,k)) for t in ts)
        return r
    def lengths(s,v,sex,h0):
        """alonga ou encurta cada osso; a pele vai junto pelos pesos"""
        v=v.copy(); j=v[s.nv:]; k=v[:s.skin]; y0,H=k[:,1].min(),np.ptp(k[:,1]); J=j.copy(); A=np.repeat(np.eye(3)[None],s.nb,0); g=lambda n:LEN[n][0]*(1-sex)+LEN[n][1]*sex
        def seg(a,b,na,nb_):
            d=b-a; return np.eye(3)+np.outer(nb_-na-d,d)/(d@d)
        nt=s.nb       # pontas: cabeça, 5 dedos de cada lado, 2 dedos do pé de cada lado
        wide=s.broad*g('ombros')*H/2/abs(j[L(2,0),0])
        for z in(0,1):
            i=lambda q:L(q,z); sh,el,wr=j[i(2)],j[i(4)],j[i(6)]; dx=(sh[0]*(wide-1))*np.array([1.,0,0]); cl=j[i(0)]; q=j[i(1)]; f=abs((q-cl)[0])/max(1e-6,abs((sh-cl)[0])); J[i(1)]=q+dx*min(1,f); nsh=sh+dx; nel=nsh+(el-sh)*g('umero')*H/np.linalg.norm(el-sh); nwr=nel+(wr-el)*g('antebraco')*H/np.linalg.norm(wr-el)
            J[i(2)]=nsh; J[i(4)]=nel; J[i(6)]=nwr; J[i(3)]=nsh+(nel-nsh)*np.linalg.norm(j[i(3)]-sh)/np.linalg.norm(el-sh); J[i(5)]=nel+(nwr-nel)*np.linalg.norm(j[i(5)]-el)/np.linalg.norm(wr-el)
            A[i(0)]=seg(cl,q,cl,J[i(1)]); A[i(1)]=seg(q,sh,J[i(1)],nsh)
            for a,b in((2,3),(3,4),(4,5),(5,6)): A[i(a)]=seg(j[i(a)],j[i(b)],J[i(a)],J[i(b)])
            tip=j[nt+1+z*5+2]; m=g('mao')*H/np.linalg.norm(tip-wr); A[i(6)]=np.eye(3)*m
            for b in range(7,22): J[i(b)]=nwr+(j[i(b)]-wr)*m; A[i(b)]=np.eye(3)*m
            J[nt+1+z*5:nt+6+z*5]=nwr+(j[nt+1+z*5:nt+6+z*5]-wr)*m
            hp,kn,an=j[i(23)],j[i(25)],j[i(27)]; t=(hp[1]-(y0+g('joelho')*H))/(hp[1]-kn[1]); nkn=hp+(kn-hp)*t; nkn[0]=kn[0]; nkn[2]=kn[2]; J[i(25)]=nkn; J[i(24)]=hp+(nkn-hp)*np.linalg.norm(j[i(24)]-hp)/np.linalg.norm(kn-hp); J[i(26)]=nkn+(an-nkn)*np.linalg.norm(j[i(26)]-kn)/np.linalg.norm(an-kn)
            for a,b in((23,24),(24,25),(25,26),(26,27)): A[i(a)]=seg(j[i(a)],j[i(b)],J[i(a)],J[i(b)])
            ft=k[(s.w[:s.skin,i(27)]+s.w[:s.skin,i(28)])>.5]; low=ft[ft[:,1]<y0+.05*H]; fz=g('pe')*H/np.ptp(low[:,2]); fx=g('pe_larg')*H/np.ptp(low[low[:,2]>an[2]+.03][:,0]); F=np.diag([fx,1,fz]); A[i(27)]=A[i(28)]=F; J[i(28)]=an+(j[i(28)]-an)@F; J[nt+11+z*2:nt+13+z*2]=an+(j[nt+11+z*2:nt+13+z*2]-an)@F
        # cabeça: cresce pouco com a altura (gente alta tem mais cabeças de altura)
        hd=k[s.head[:s.skin]>.9]; c=j[9]; al=(h0/(REF[0]*(1-sex)+REF[1]*sex))**.33; T=[HEAD[0][q]*(1-sex)+HEAD[1][q]*sex for q in range(3)]; ch=k[s.chins,1]; up=hd[hd[:,1]>c[1]+.072*H/1.75]; lx=np.ptp(up[:,0]); lz=np.ptp(up[:,2]); fy=T[0]*al/(k[:,1].max()-ch); D=np.diag([T[2]*al/lx,fy,min(1.06,T[1]*al/lz)]); A[9]=D; J[nt]=c+(j[nt]-c)@D
        n=np.zeros((s.nv,3)); p=v[:s.nv]; ci=s.chins; want=T[0]*al
        for _ in range(3):
            q=lambda i:sum(s.w[i,b]*(J[b]+A[b]@(p[i]-j[b])) for b in np.nonzero(s.w[i])[0])[1]; A[9]=A[9]*np.array([[1],[want/(q(int(k[:,1].argmax()))-q(ci))],[1]])
        J[nt]=c+A[9]@(j[nt]-c)
        for b in range(s.nb):
            i=np.nonzero(s.w[:,b]>0)[0]
            if len(i): n[i]+=s.w[i,b][:,None]*(J[b]+(p[i]-j[b])@A[b].T)
        return np.vstack([n,J])
    def setchin(s,v): i=np.nonzero((np.abs(v[:s.skin,0])<.004)&(s.head[:s.skin]>.5)&(v[:s.skin,2]>v[s.nv+9,2]+.05))[0]; s.chins=int(i[v[i,1].argmin()])
    def radial(s,v,f):
        """engorda ou afina em volta de cada eixo, por estação, sempre de leve entre uma e outra"""
        v=v.copy(); j=v[s.nv:].copy(); p=v[:s.nv].copy(); m=s.marks(p,j); H=m['H']; y=p[:,1]; o=p.copy()
        ys=[m['cr']-.055*H,m['cr']-.01*H,m['quadril'],m['barriga'],m['cintura'],m['peito'],m['ax'],m['ax']+.05*H]; fs=[1,f['quadril'],f['quadril'],f['cintura']*.62+f['quadril']*.38,f['cintura'],f['peito'],1+(f['peito']-1)*.45,1]
        def soft(x,xs,q):       # interpolação suave entre estações
            x=np.clip(x,xs[0],xs[-1]); i=np.clip(np.searchsorted(xs,x)-1,0,len(xs)-2); xs=np.array(xs);q=np.array(q); t=(x-xs[i])/(xs[i+1]-xs[i]); t=t*t*(3-2*t); return q[i]*(1-t)+q[i+1]*t
        order=np.argsort(ys); ys=[ys[i] for i in order]; fs=[fs[i] for i in order]; k=soft(y,ys,fs)-1
        yy=np.linspace(ys[0],ys[-1],40); tor=(s.noarm>.6)&(s.dom!=9); zc=np.array([(lambda z:(z.min()+z.max())/2 if len(z) else 0)(p[tor&(np.abs(y-a)<.02)][:,2]) for a in yy]); zc=np.convolve(np.pad(zc,4,'edge'),np.ones(9)/9,'valid'); c=np.interp(y,yy,zc); wt=s.noarm*(1-s.head)
        # a mudança de volta do tronco é espalhada em altura, para nunca criar degrau
        yg=np.linspace(ys[0]-.1*H,ys[-1]+.1*H,240); kg=np.interp(yg,ys,fs)-1; q=np.exp(-.5*((yg[:,None]-yg[None])/(.03*H))**2); kg=(q@kg)/q.sum(1); k=np.interp(y,yg,kg)*np.clip((y-(m['cr']-.07*H))/(.06*H),0,1)
        o[:,0]+=p[:,0]*k*wt; o[:,2]+=(p[:,2]-c)*k*wt
        for z in(0,1):
            sg=1-2*z
            for a,b,e,ks,xs,q,own in((2,4,6,(4,5,6),[-.25,.0,.52,1.,1.22,1.55,1.93,2.12],[1,1+(f['braço']-1)*.6,f['braço'],(f['braço']*f['antebraço'])**.5,f['antebraço'],(f['antebraço']*f['punho'])**.5,f['punho'],1],s.arm[z]),(23,25,27,(25,26,27),[.0,.12,.3,.65,1.,1.3,1.62,1.88,2.02],[1,1+(f['coxa']-1)*.6,f['coxa'],(f['coxa']*f['joelho'])**.5,f['joelho'],f['panturrilha'],(f['panturrilha']*f['tornozelo'])**.5,f['tornozelo'],1],s.leg[z])):
                A,B,C=j[L(a,z)],j[L(b,z)],j[L(e,z)]; tu=(p-A)@(B-A)/((B-A)@(B-A)); tl=(p-B)@(C-B)/((C-B)@(C-B)); lo=tu>=1; lo=lo|(tl>0)&(tu>.97); t=np.where(lo,1+np.clip(tl,0,1.6),np.minimum(tu,1)); cu=A+(B-A)*np.clip(tu,0,1)[:,None]; cl=B+(C-B)*np.clip(tl,0,1)[:,None]; ce=np.where(lo[:,None],cl,cu); r=soft(t,xs,q)-1; ow=own if a==2 else own*np.clip((m['cr']+.03*H-y)/(.05*H),0,1); o+=(p-ce)*(r*ow)[:,None]
            A,B=j[L(23,z)],j[L(25,z)]; tu=(p-A)@(B-A)/((B-A)@(B-A)); inn=np.clip((A[0]*sg+(B-A)[0]*sg*tu-p[:,0]*sg)/(.055*H/1.75),0,1); o[:,0]-=sg*np.clip((s.leg[z]-.1)/.6,0,1)*inn**1.5*np.exp(-.5*((tu-.17)/np.where(tu<.17,.1,.15))**2)*.0165*H/1.75*(p[:,0]*sg>0)
            leg=(s.leg[z]>.5)&(p[:,0]*sg>0)&(p[:,1]<m['cr']-.005); o[leg,0]=sg*np.maximum(o[leg,0]*sg,np.minimum(p[leg,0]*sg,.004))
        for z in(0,1):      # deltoide: só o lado de fora cresce
            A,u,_=s.cap(p,j,z); d=j[L(4,z)]-A; t=(p-A)@d/(d@d); h=(p-A)@u; o+=u*(np.maximum(h,0)*(f['ombro']-1)*np.exp(-.5*((t-.16)/np.where(t<.16,.2,.26))**2)*np.clip(s.arm[z]*1.4,0,1))[:,None]
        bx=(f['largura']-1)*np.exp(-.5*((y-m['quadril'])/(.05*H))**2); lat=np.clip((np.abs(p[:,0])/(H/1.75)-.02)/.09,0,1); o[:,0]+=p[:,0]*bx*lat*s.noarm*np.clip(1-(m['cr']-.02*H-y)/(.13*H),0,1)
        A,B=j[6],j[9]; t=(p-A)@(B-A)/((B-A)@(B-A)); ce=A+(B-A)*np.clip(t,0,1)[:,None]; r=soft(t,[-.55,.35,.8,1.25],[1,f['pescoço'],f['pescoço'],1])-1; o+=(p-ce)*(r*np.clip(s.neck+s.head*np.clip((1.25-t)/.4,0,1),0,1)*(1-s.head*.4))[:,None]; o[s.skin:]=p[s.skin:]
        v[:s.nv]=o; return v
    def fix(s,v,sex,age,mu,we,h0=None,show=False):
        """v: pontos + ossos de um extremo. Devolve o mesmo corpo com as proporções de verdade."""
        H=np.ptp(v[:s.skin,1]); h0=h0 or H; s.broad=1+(.07 if we==1 else .025)*(mu==1); v=s.lengths(v,sex,H); v=s.ears(s.unfold(v) if we==1 else v); k=(H/REF[sex])**.55; T={n:(g+o*age)*k/1000 for n,g,o in zip(KEYS,GIRTH[sex][(mu,we)],OLD)}; T['ombro']=(DELT[sex][mu][we+1]-5*age)*k/1000; T['largura']=T['quadril']*WIDE[sex]; KS=KEYS+('ombro','largura'); tot={n:1. for n in KS}; b=v
        lim=lambda n:(.8,1.42) if n in KEYS[1:6] else (.82,1.1) if n=='largura' else (.75,1.8)
        for _ in range(8):
            g=s.girth(v,v[s.nv:]); f={n:(T[n]/max(g[n],1e-3)) if n!='barriga' else 1. for n in KS}; tot={n:np.clip(tot[n]*f[n]**.9,*lim(n)) for n in KS}; v=s.radial(b,tot)
        g=s.girth(v,v[s.nv:]); err=max(abs(g[n]/T[n]-1) for n in KS if n!='barriga')
        if show or err>.05: print('  ',sex,age,mu,we,'altura',round(H,2),'erro %.1f%%'%(err*100),{n:(round(g[n]*1000),round(T[n]*1000),round(float(tot[n]),2)) for n in KS if show or n!='barriga' and abs(g[n]/T[n]-1)>.05})
        return v
