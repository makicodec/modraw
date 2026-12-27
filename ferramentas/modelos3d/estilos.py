"""Os penteados de cabelos.mc. OS = forma tirada de um casco do OverScore Proxy (CC0); sem nome de fonte = criado aqui por parâmetros."""
CURTO,MEDIO,LONGO,ONDA,CRESPO,TRANCA,PRESO,RASPADO='Curto','Chanel e médio','Longo','Ondulado e cacheado','Crespo e afro','Tranças e dreads','Preso','Raspado e moicano'
def make(G):
    globals().update({k:v for k,v in G.items() if not k.startswith('__')}); import numpy as np
    globals()['np']=np
    front=lambda w=.045,z=.075:(lambda p:(np.abs(p[:,0])<w)&(p[:,2]>z)); cst=lambda *v:(lambda p:np.tile(np.array(v,float),(len(p),1))); top=lambda p:.35+smo(.66,.77,p[:,1])
    def fall(h,s,D,n,w,t=.0032,L=.7,c=(0,.775,.02),deep=.009,dens=top,sel=None,seed=1,tone=13,over=(.0,.016),out=.001,**k):
        """cabelo solto: raiz mais perto da risca fica por cima"""
        ck={x:k.pop(x) for x in('rise','hold','ramp','clear','wob','stop') if x in k}; r=roots(n,sel,dens,seed); c0,m0,_=skin.near(r); d0=D(r); d0=nrm(d0-(d0*m0).sum(1,keepdims=True)*m0); c0,m0,_=skin.near(r-d0*k.pop('early',.007)); r=c0+m0*.002; q=np.linalg.norm((r-A3(*c))*[1.,.8,.8],axis=1); q=(q/q.max())**.8; o=q.argsort(); r=r[o]; q=q[o]; LL=L(r) if callable(L) else L
        lay(h,comb(s,r,D,LL,out-q*deep+R.uniform(-.0012,.0012,len(r)),over=R.uniform(*over,len(r)),**ck),w,t,tone,q,**k); return h
    scalp=lambda v,rough=0:curtain(tab([0,20,38,52,60,66,72,80,90,102,112,125,180],[.734,.735,.728,.700,.672,.648,.645,.668,.676,.668,.642,.618,.604]),v)
    U=lambda a,b:(lambda r:R.uniform(a,b,len(r))); Y=lambda y0,y1,a,b,j=.18:(lambda r:mix(a,b,smo(y0,y1,r[:,1]))*R.uniform(1-j,1+j,len(r)))      # Y: comprimento por altura da raiz
    # ---- curto
    h=Hair(CURTO,'Pixie','Pixie Cut'); s=shell('Pixie Cut',.010); fall(h,s,fringe(radial((.01,.775,-.01),.45,.25),front(.06,.07),cst(-.75,-.35,.6)),340,.0072,L=Y(.65,.75,.045,.08),over=(.0,.010),rise=.002,dens=None,deep=.005)
    h=Hair(CURTO,'Repicado','Feathered Short Cut'); s=shell('Feathered Short Cut',.011); fall(h,s,fringe(radial((0,.775,.0),.5,.1),front(.05,.07),lambda p:np.stack([p[:,0]*9,-.5+0*p[:,0],.8+0*p[:,0]],1)),300,.0085,L=U(.08,.21),rise=.004,over=(0,.018))
    h=Hair(CURTO,'Risca de lado'); s=scalp(lambda a,y:.005+.018*smo(.712,.762,y)+.006*smo(.73,.76,y)*smo(80,20,abs(a))); fall(h,s,fringe(parted(.032,.6,.5,.09,.0),lambda p:(p[:,2]>.05)&(p[:,0]<.034)&(p[:,1]>.722),cst(-1,-.1,-.5)),420,.0062,t=.0028,L=Y(.69,.745,.022,.072),c=(.032,.77,.05),out=.002,deep=.003,over=(0,.003),dens=None)
    h=Hair(CURTO,'Topete'); s=scalp(lambda a,y:.004+.016*smo(.708,.755,y)+.020*smo(.725,.752,y)*smo(75,20,abs(a))); fall(h,s,lambda p:np.stack([p[:,0]*1.,np.where(p[:,1]>.725,.05,-.55),-1+0*p[:,0]],1),420,.0062,t=.0028,L=Y(.69,.745,.022,.085),c=(0,.735,.13),out=.002,deep=.004,rise=.001,over=(0,.003),dens=None)
    h=Hair(CURTO,'Arrepiado'); s=scalp(lambda a,y:.010+.012*smo(.70,.765,y)); fall(h,s,radial((0,.775,.0),.2,.12),330,.0080,t=.0042,L=lambda r:np.where(r[:,2]>.09,.052,.072)*R.uniform(.75,1.25,len(r)),rise=.036,ramp=.018,hold=.8,over=(.02,.035),out=.003,deep=.004,taper=5,dens=None)
    h=Hair(CURTO,'Mullet','Mullet'); s=shell('Mullet',.010); fall(h,s,fringe(radial((0,.775,.0),.5,.05),front(.05,.08),lambda p:np.stack([p[:,0]*6-.25,-.5+0*p[:,0],.8+0*p[:,0]],1)),310,.0078,L=lambda r:mix(.06,.17,smo(.05,-.01,r[:,2]))*R.uniform(.8,1.2,len(r)),rise=.003,over=(0,.022))
    # ---- chanel e médio
    h=Hair(MEDIO,'Chanel reto','Blunt Bob'); fall(h,shell('Blunt Bob',.012),parted(.0,.35,.6),240,.0105,over=(.002,.008),c=(0,.775,.05))
    h=Hair(MEDIO,'Chanel de bico','A-Line Bob'); fall(h,shell('A-Line Bob',.012),fringe(radial((0,.78,.01),.5,.1),front(.05,.05),cst(0,-.3,1)),250,.0105,over=(.002,.008))
    h=Hair(MEDIO,'Pontas viradas','Malt Shop Bob'); fall(h,shell('Malt Shop Bob',.012),radial((0,.78,.01),.5,.05),250,.0098,over=(.002,.012))
    h=Hair(MEDIO,'Franja cortina','Curtain Bangs'); fall(h,shell('Curtain Bangs',.012),parted(0,.25,.55,.07,.35),250,.0105,over=(.002,.014))
    h=Hair(MEDIO,'Franja nos olhos','Bangs over Eyes'); fall(h,shell('Bangs over Eyes',.012),fringe(radial((0,.78,.0),.5,.05),front(.055,.04),lambda p:np.stack([p[:,0]*22,-.3+0*p[:,0],1+0*p[:,0]],1)),270,.0098,over=(0,.012))
    h=Hair(MEDIO,'Franja de lado','Peek-a-Boo Bangs'); fall(h,shell('Peek-a-Boo Bangs',.012),parted(-.02,.3,.5,.07,.3),260,.0100,over=(0,.012))
    # ---- longo
    h=Hair(LONGO,'Repicado longo','Layered Straight Hair'); fall(h,shell('Layered Straight Hair',.012),parted(0,.3,.6),260,.0105,over=(0,.02))
    h=Hair(LONGO,'Volumoso','Pouf'); fall(h,shell('Pouf',.012),fringe(radial((0,.785,.02),.45,-.1),front(.05,.07),lambda p:np.stack([p[:,0]*8-.3,-.2+0*p[:,0],-.9+0*p[:,0]],1)),260,.0105,over=(0,.02),stop=lambda p:(p[:,1]<.50+.02*np.sin(p[:,0]*200))&(p[:,2]>.05))
    h=Hair(LONGO,'Liso no meio'); s=curtain(tab([0,33,38,68,80,108,122,180],[.733,.725,.43,.42,.54,.54,.34,.32]),lambda a,y:.011+.004*smo(.73,.76,y),.10); fall(h,s,parted(0,.3,.6),260,.0110,over=(0,.02),c=(0,.775,.05))
    h=Hair(LONGO,'Franja reta'); s=curtain(tab([0,30,36,40,46,62,76,108,122,180],[.680,.676,.670,.60,.592,.585,.535,.53,.33,.32]),lambda a,y:.012+.004*smo(.73,.76,y),.08); fall(h,s,fringe(radial((0,.78,.01),.5,.05),front(.050,.045),lambda p:np.stack([p[:,0]*3,-.3+0*p[:,0],1+0*p[:,0]],1)),290,.0105,over=(0,.006),stop=lambda p:(p[:,1]<.684+.003*np.sin(p[:,0]*300))&(p[:,2]>.09)&(np.abs(p[:,0])<.050))
    h=Hair(LONGO,'De um lado só'); s=curtain(lambda a:np.interp(a,[-180,-150,-118,-100,-60,-44,-38,0,33,38,70,85,110,125,180],[.45,.55,.56,.57,.62,.68,.728,.733,.725,.40,.36,.50,.50,.36,.40]),lambda a,y:.012+.008*smo(.72,.76,y),.09); fall(h,s,parted(-.03,.3,.5,.07,.1),260,.0110,over=(0,.02),c=(-.03,.775,.05))
    # ---- ondulado e cacheado
    wave=dict(amp=lambda:-R.uniform(.004,.007),per=rnd(.055,.075),ph=rnd(0,1))
    h=Hair(ONDA,'Ondulado longo','Long Wavy Hair'); fall(h,shell('Long Wavy Hair',.013),parted(0,.45,.6),230,.0110,over=(0,.02),**wave)
    h=Hair(ONDA,'Ondas em camadas','Layered Wavy Hair'); fall(h,shell('Layered Wavy Hair',.013),parted(.02,.5,.6),240,.0110,over=(0,.02),stop=lambda p:p[:,1]<.445+.03*np.sin(p[:,0]*140),**wave)
    curl=lambda a,p,**k:dict(dict(amp=rnd(a*.75,a*1.25),per=rnd(p*.8,p*1.25),ph=rnd(0,1)),**k)
    h=Hair(ONDA,'Cacheado longo','Long Curly Hair'); fall(h,shell('Long Curly Hair',.014),radial((0,.78,.02),.5,.0),150,.0062,t=.0034,over=(0,.02),out=.004,deep=.012,**curl(.0085,.034))
    h=Hair(ONDA,'Cachos curtos','Short Curls'); fall(h,shell('Short Curls',.014),radial((0,.78,.02),.5,.1),190,.0056,t=.0034,L=U(.05,.13),over=(0,.016),out=.004,deep=.012,**curl(.0085,.030))
    h=Hair(ONDA,'Cachos de época','Powdered Wig'); fall(h,shell('Powdered Wig',.015),parted(0,.4,.6),105,.0100,t=.0045,over=(0,.012),out=.004,deep=.008,**curl(.0105,.046))
    # ---- crespo
    def afro(h,vol,n,w=.0044,a=.0062,p=.017,l=(.035,.05),sel=None,cap_=None):
        """volume de molinhas que saem da cabeça"""
        r=roots(n,sel,lambda p:np.array([1+vol(x)/np.linalg.norm(x-C) for x in p]),11); c,m,_=skin.near(r,5); d=nrm(m*.7+nrm(r-C)*.3); u=np.array([vol(x) for x in r]); q=R.uniform(.0,1.,len(r))**.5
        for i in range(len(r)):
            L=R.uniform(*l); e=r[i]+d[i]*u[i]; g=nrm(R.normal(0,1,3)); g=nrm(g-(g@d[i])*d[i]); x=np.linspace(0,1,8)[:,None]; b=max(.002,u[i]-L*.8); h.add(r[i]+d[i]*(b+(u[i]-b)*x)+g*L*.35*x**2,np.tile(g,(8,1)),w,w*.62,R.normal(2,12),taper=1,amp=a*R.uniform(.8,1.2),per=p*R.uniform(.85,1.2),ph=R.uniform())
        h.cap=rim(np.array([max(.003,vol(x)-.012) for x in CV])*smo(-.001,.022,H)*R.uniform(.88,1.08,len(H))+.001); h.shade=R.uniform(-59,-44,len(H))
    s0=shell('Afro',.012); 
    def vs(p): c,_,_=s0.near(p[None]+nrm(p-C)[None]*.02); return float(np.clip(np.linalg.norm(c[0]-p),.012,.04))
    h=Hair(CRESPO,'Afro curto','Afro'); afro(h,lambda p:vs(p)*.8,560)
    h=Hair(CRESPO,'Afro redondo'); ball0=A3(0,.715,.030)
    def rd(r,c=ball0,lo=.014): 
        def f(p): d=nrm(p-C)*.7+nrm(p-c)*.3; d=nrm(d); o=p-c; b=o@d; k=b*b-(o@o-r*r); return float(max(lo,-b+k**.5)) if k>0 else lo
        return f
    afro(h,rd(.122),640,.0056,.0078,.021)
    h=Hair(CRESPO,'Black power grande'); afro(h,rd(.160,A3(0,.735,.022),.02),680,.0072,.010,.027,(.045,.065))
    h=Hair(CRESPO,'Corte quadrado'); 
    def ft(p):
        if p[1]<.715: return .009
        d=nrm(nrm(p-C)*.7+nrm(p-C)*.3); lim=[(.822-p[1])/max(d[1],.05),(.077-abs(p[0]))/max(abs(d[0]),.05),((.140-p[2])/max(d[2],.05) if d[2]>0 else (p[2]+.052)/max(-d[2],.05))]; return float(np.clip(min(lim),.009,.08))
    afro(h,ft,620,.0044,.0056,.016,(.022,.032))
    # ---- presos
    def tight(h,s,T,n=230,w=.0066,t=.0026,near_=.012,sel=None,g=.0,deep=.004,tone=12,side=None,**k):
        """cabelo puxado até o ponto T"""
        T=A3(*T); e=lambda p:1+2.2*smo(.03,.004,hairline(p)); r=roots(n,sel,e,2); q=np.clip(hairline(r)/.08,0,1); D=lambda p:nrm(T-p)+A3(0,-g,0)+A3(0,1.6,0)*(smo(.005,.035,p[:,2])*smo(.715,.685,p[:,1])*smo(.04,.055,np.abs(p[:,0]))*(T[1]<.70))[:,None]; c0,m0,_=skin.near(r); d0=D(r); d0=nrm(d0-(d0*m0).sum(1,keepdims=True)*m0); hl=hairline(r)[:,None]; c0,m0,_=skin.near(r-d0*.007*smo(.008,.02,hl)); r=c0+m0*.001; onear=lambda p:bool(((np.abs(p[:,0])>.0715)&(p[:,1]<.676)&(p[:,1]>.615)&(p[:,2]>.02)&(p[:,2]<.066)).any()); lay(h,[x for x in comb(s,r,D,.33,.002-q*deep,stop=lambda p:np.linalg.norm(p-T,axis=1)<near_,over=.05,clear=.003,hold=.45) if not onear(x[0])],w,t,tone,q*.6,taper=1,**k)
    thin=scalp(lambda a,y:.007); 
    def src_scalp(n,m=.007,z=-.052,y=.60,most=.013):
        s=shell(n,m,lambda v:(v[:,2]>z)&(v[:,1]>y)&(v[:,1]<.79)&(np.abs(v[:,0])<.09)); c,k,_=skin.near(s.v); d=((s.v-c)*k).sum(1); s.v=s.v-k*np.maximum(0,d-most)[:,None]; s.n=vnor(s.v,s.q); s.out(); return s
    def on(T,ax=None):
        """ponto T trazido para a pele: preso, elástico e eixo"""
        c,n,_=skin.near(A3(*T)[None]); a=n[0] if ax is None else nrm(A3(*ax)); return c[0]+a*.007,c[0]+a*.015,a
    h=Hair(PRESO,'Rabo baixo','Low Ponytail'); T,k,a=on((0,.648,-.052),(0,-.15,-1)); tight(h,src_scalp('Low Ponytail'),T); ring(h,k,a,.012,.0035); tail(h,[(*T,.009),(*(k+a*.004),.012),(0,.610,-.074,.020),(0,.555,-.088,.022),(0,.50,-.104,.012)],80,.0068)
    h=Hair(PRESO,'Rabo alto','High Ponytail'); T,k,a=on((0,.765,-.030)); tight(h,src_scalp('High Ponytail',z=-.06),T); ring(h,k,a,.013,.0036); tail(h,[(*T,.009),(*(k+a*.006),.013),(0,k[1]+.018,k[2]-.040,.021),(0,.72,-.105,.027),(0,.64,-.112,.026),(0,.55,-.108,.012)],95,.0072)
    h=Hair(PRESO,'Rabo longo','Long Mid Ponytail'); T,k,a=on((0,.710,-.056)); tight(h,src_scalp('Long Mid Ponytail',most=.010),T); ring(h,k,a,.013,.0035); tail(h,[(*T,.009),(*(k+a*.006),.013),(0,.690,-.090,.021),(0,.60,-.108,.026),(0,.50,-.120,.026),(0,.40,-.130,.013)],90,.0074)
    h=Hair(PRESO,'Maria-chiquinha','Pigtails')
    for g in(1,-1): tight(h,src_scalp('Pigtails'),(g*.074,.735,.022),130,sel=lambda p,g=g:p[:,0]*g>-.0005); ring(h,(g*.084,.740,.020),(g,.45,0),.012,.0034); tail(h,[(g*.070,.733,.022,.009),(g*.092,.744,.019,.013),(g*.118,.735,.016,.019),(g*.140,.67,.012,.026),(g*.150,.60,.010,.028),(g*.152,.545,.010,.014)],62,.0072)
    h=Hair(PRESO,'Coque alto','Tight Bun'); T,k,a=on((0,.770,-.020)); tight(h,src_scalp('Tight Bun',z=-.05),T); ring(h,k,a,.017,.004); ball(h,k+a*.020,a,.030)
    h=Hair(PRESO,'Coque baixo','Sleek Bun'); T,k,a=on((0,.668,-.052),(0,-.1,-1)); tight(h,src_scalp('Sleek Bun'),T); ball(h,k+a*.009,a,.030,flat=.75)
    h=Hair(PRESO,'Dois coques','Double Buns')
    for g in(1,-1): T,k,a=on((g*.050,.764,.018)); tight(h,src_scalp('Double Buns'),T,135,sel=lambda p,g=g:p[:,0]*g>-.0005); ring(h,k,a,.015,.0036); ball(h,k+a*.017,a,.0265,38,seed=5+g)
    h=Hair(PRESO,'Meio preso','Half Top Knot'); T,k,a=on((0,.785,.0)); s=shell('Half Top Knot',.010,lambda v:v[:,1]<.80); fall(h,s,radial((0,.79,.0),.4,-.1),190,.0100,sel=lambda p:(p[:,1]<np.interp(az(p),[0,60,100,180],[.70,.715,.725,.725])),dens=None,over=(0,.018)); tight(h,thin,T,170,sel=lambda p:(p[:,1]>np.interp(az(p),[0,60,100,180],[.70,.705,.715,.715]))); ring(h,k,a,.014,.0036); ball(h,k+a*.017,a,.026,40)
    # ---- crespo preso (usa as mesmas funções)
    def puff(h,c,r,n,sel=None):
        c=A3(*c); g=np.random.default_rng(4); i=np.arange(n)+.5; f=np.arccos(1-2*i/n); a=i*2.39996; o=np.stack([np.cos(a)*np.sin(f),np.cos(f),np.sin(a)*np.sin(f)],1)
        for x in o:
            e=nrm(g.normal(0,1,3)); e=nrm(e-(e@x)*x); t=np.linspace(0,1,8)[:,None]; L=g.uniform(.03,.045); h.add(c+x*(r-L*.75)+x*L*.75*t+e*L*.35*t**2,np.tile(e,(8,1)),.0050,.0031,g.normal(2,12),taper=1,amp=.0070*g.uniform(.8,1.2),per=.019*g.uniform(.85,1.2),ph=g.uniform())
        for x in o[::7]: y=nrm(np.cross(x,A3(.3,.5,.8))); h.add(c+np.linspace(-1,1,6)[:,None]*y*r*.72,np.tile(x,(6,1)),r*.62,r*.62,-46,TUBE,1)
    h=Hair(CRESPO,'Puff alto','High Puff'); T,k,a=on((0,.772,.0)); tight(h,src_scalp('High Puff',z=-.06),T,amp=lambda:-R.uniform(.001,.002),per=rnd(.012,.018)); ring(h,k,a,.022,.0042); puff(h,k+a*.044,.062,330)
    h=Hair(CRESPO,'Dois puffs')
    for g in(1,-1): T,k,a=on((g*.052,.760,.012)); tight(h,thin,T,130,sel=lambda p,g=g:p[:,0]*g>-.0005,amp=lambda:-R.uniform(.001,.002),per=rnd(.012,.018)); ring(h,k,a,.018,.0038); puff(h,k+a*.032,.046,220)
    # ---- tranças
    h=Hair(TRANCA,'Trança única','Braid'); T=on((0,.655,-.052),(0,-.1,-1))[0]; tight(h,src_scalp('Braid'),T); h.add(*(lambda c:(push(c[:,:3],.012),np.tile(A3(0,.3,-1),(len(c),1))))(curve([(*T,1),(0,.630,-.066,1),(0,.58,-.090,1),(0,.50,-.108,1),(0,.40,-.128,1)],50)),.021,.017,0,BRAID,4,per=.050); ring(h,(0,.402,-.128),(0,-1,-.2),.0075,.003); tail(h,[(0,.402,-.128,.006),(0,.385,-.131,.011),(0,.350,-.136,.006)],20,.0045)
    h=Hair(TRANCA,'Duas tranças')
    for g in(1,-1): tight(h,thin,(g*.050,.640,-.012),125,sel=lambda p,g=g:p[:,0]*g>-.0005); c=curve([(g*.046,.655,-.018,1),(g*.062,.615,-.006,1),(g*.074,.565,.018,1),(g*.080,.51,.045,1),(g*.082,.44,.075,1),(g*.080,.36,.085,1)],50); c=push(c[:,:3],.015); h.add(c,skin.near(c)[1],.0165,.0135,0,BRAID,4,per=.040); e=c[-1]; ring(h,e,(0,-1,.1),.006,.0026); tail(h,[(*e,.005),(e[0],e[1]-.02,e[2]+.002,.009),(e[0],e[1]-.05,e[2]+.004,.004)],16,.0042)
    h=Hair(TRANCA,'Nagô','Cornrows'); v,f=raw('Cornrows'); 
    def comps(v,f):
        p=list(range(len(v)))
        def fd(i):
            while p[i]!=i: i=p[i]
            return i
        for q in f:
            for a in q[1:]: p[fd(a)]=fd(q[0])
        r=np.array([fd(i) for i in range(len(v))]); return [np.nonzero(r==c)[0] for c in np.unique(r) if (r==c).sum()>8]
    def strip(v,f,ix):
        """linha do meio de uma fita de quadrados"""
        s=set(ix.tolist()); F=[q for q in f if q[0] in s]; m=np.array([v[q].mean(0) for q in F]); ad=[[j for j in range(len(F)) if j!=i and len(set(F[i])&set(F[j]))==2] for i in range(len(F))]; i=min((i for i in range(len(F)) if len(ad[i])<2),key=lambda i:-m[i,2]); o=[i]
        while True:
            nx=[j for j in ad[o[-1]] if j not in o]
            if not nx: return m[o]
            o.append(nx[0])
    for ix in comps(v,f):
        c=strip(v,f,ix); c=curve(np.c_[c,np.ones(len(c))],70)[:,:3]; d,m,_=skin.near(c); hd2=(c[:,1]>.62)[:,None]; c=np.where(hd2,d+m*.0035,c); c=push(c,.0035); h.add(c,skin.near(c)[1],.0050,.0044,R.normal(0,9),TWIST,4,per=.0105)
    h.cap=rim(.0006); h.shade[:]=-100
    h=Hair(TRANCA,'Nagô com dois rabos','Cornrows with Ponytail'); T=(0,.786,-.004)
    def rowsto(h,T,n,w=.0052,near_=.016,s=None):
        r=roots(900,lambda p:np.abs(hairline(p)-.004)<.004,None,3); a=saz(r)+360*(saz(r)<0); o=[]
        for g in np.arange(n)*360/n: o.append(int(np.abs((a-g+180)%360-180).argmin()))
        r=r[sorted(set(o))]; T=A3(*T); D=lambda p:nrm(T-p)
        for p,m in comb(s or scalp(lambda a,y:.0035),r,D,.3,0.,stop=lambda p:np.linalg.norm(p-T,axis=1)<near_,over=.05,clear=.002,ramp=.006): h.add(p,m,w,.0046,R.normal(0,9),TWIST,1,per=.0105)
        h.cap=rim(.0006); h.shade[:]=-100
    rowsto(h,(0,.772,-.004),26); ring(h,*on((0,.772,-.004))[1:],.017,.004)
    for g in(1,-1): tail(h,[(g*.004,.770,-.006,.010),(g*.014,.805,-.014,.013),(g*.050,.812,-.030,.016),(g*.095,.755,-.040,.021),(g*.115,.66,-.042,.024),(g*.125,.56,-.040,.024),(g*.150,.49,-.030,.012)],40,.0062,amp=lambda:-R.uniform(.002,.004),per=rnd(.04,.06),ph=rnd(0,1))
    dread=lambda s,D,h,n,w,L,kind,per,deep=.012,out=.003,**k:fall(h,s,D,n,w,t=w*.94,L=L,kind=kind,taper=k.pop('taper',4),per=per,deep=deep,out=out,tone=9,**k)
    h=Hair(TRANCA,'Box braids'); s=curtain(tab([0,33,38,68,80,108,122,180],[.733,.725,.42,.40,.52,.52,.33,.31]),lambda a,y:.014,.10); dread(s,parted(0,.35,.6),h,95,.0063,.75,TWIST,.018,over=(0,.03),dens=lambda p:.7+.5*smo(.66,.77,p[:,1]),c=(0,.775,.05)); h.shade[:]=-48
    h=Hair(TRANCA,'Dreads longos'); s=curtain(tab([0,33,38,68,80,108,122,180],[.733,.725,.46,.44,.53,.53,.40,.39]),lambda a,y:.017,.12); dread(s,parted(.015,.5,.55),h,100,.0076,.7,TUBE,.028,over=(0,.05),c=(0,.775,.05),dens=lambda p:.7+.5*smo(.66,.77,p[:,1]),amp=lambda:-R.uniform(.0005,.0016),ph=rnd(0,1)); h.shade[:]=-48
    h=Hair(TRANCA,'Dreads curtos'); s=scalp(lambda a,y:.016+.012*smo(.72,.76,y)); dread(s,radial((0,.775,.01),.4,.15),h,170,.0062,U(.05,.085),TUBE,.022,over=(.01,.03),rise=.010,dens=None,amp=lambda:-R.uniform(.0003,.0014),ph=rnd(0,1)); h.shade[:]=-48
    # ---- raspado
    sh=scalp(lambda a,y:.0035)
    def buzz(h,f): h.cap=rim(np.maximum(.0006,f(CV))); h.shade[:]=-8
    def stub(h,n,L,w=.0021,rise=.003,sel=None,shade=0,D=None): fall(h,sh,D or radial((0,.775,-.01),.5,.12),n,w,t=.0011,L=L,out=.0015,deep=.0,rise=rise,ramp=.004,over=(.0,.004),dens=None,sel=sel,hold=.3,tone=10,clear=0)
    h=Hair(RASPADO,'Máquina','Buzz Cut'); buzz(h,lambda p:.0032*smo(-.001,.01,H)); stub(h,1500,Y(.63,.70,.005,.012),rise=.0015)
    h=Hair(RASPADO,'Degradê'); up_=lambda p:smo(.690,.735,p[:,1]); buzz(h,lambda p:.0008+.004*up_(p)*smo(-.001,.01,H)); h.shade=mix(np.full(len(cap),-127.),np.full(len(cap),-14.),smo(.665,.725,CV[:,1])*smo(-.002,.012,H)*.9+.1); fall(h,scalp(lambda a,y:.006+.016*smo(.722,.762,y)),fringe(radial((0,.775,-.01),.4,.2),lambda p:(p[:,1]>.735),cst(-.5,0,.9)),300,.0062,L=U(.03,.05),sel=lambda p:p[:,1]>.722,rise=.004,out=.002,dens=None,over=(0,.01))
    h=Hair(RASPADO,'Undercut'); buzz(h,lambda p:.0014+0*p[:,0]); h.shade[:]=-70; topc=lambda p:(p[:,1]>.735)&(np.abs(p[:,0])<.041); fall(h,scalp(lambda a,y:.008+.018*smo(.705,.765,y)),lambda p:np.stack([-.9+0*p[:,0],-.1+0*p[:,0],-.55+0*p[:,0]],1),260,.0080,L=U(.06,.105),sel=topc,rise=.004,out=.003,c=(.03,.75,.12),dens=None,over=(.0,.012),ramp=.015)
    def crest(h,w,Lf,n,hw=.0085,lean=.35,t=.0045,tip=0):
        r=roots(n,lambda p:(np.abs(p[:,0])<w)&(hairline(p)>.004),None,6); c,m,_=skin.near(r)
        for i in range(len(r)):
            L=Lf(r[i])*R.uniform(.88,1.08); d=nrm(m[i]*[.25,1,1]); b=A3(-r[i,0]*4,.0,-lean); x=np.linspace(0,1,9)[:,None]; p=r[i]+d*L*x+b*L*.45*x**2; h.add(p,np.tile(A3(np.sign(r[i,0]+1e-6),0,0)+nrm(R.normal(0,.35,3)),(9,1)),hw*R.uniform(.8,1.2),t,R.normal(0,13),taper=tip)
        h.shade=np.where(np.abs(CV[:,0])<w+.004,-30.,-84.)
    h=Hair(RASPADO,'Moicano'); buzz(h,lambda p:.0008+0*p[:,0]); crest(h,.011,lambda p:np.interp(az(p[None])[0]*(p[1]<.74)+(p[1]>=.74)*20,[0,30,120,180],[.075,.095,.075,.045]),190)
    h=Hair(RASPADO,'Moicano curto'); buzz(h,lambda p:.0012+0*p[:,0]); crest(h,.026,lambda p:.032 if p[1]>.70 else .02,330,.0062,.15,.0036)
    h=Hair(RASPADO,'Lateral raspada'); buzz(h,lambda p:.0014+0*p[:,0]); h.shade[:]=np.where(CV[:,0]>.03,-70,-26); s=curtain(lambda a:np.interp(a,[-180,-120,-105,-80,-66,-40,-34,0,33,38,60,100,140,180],[.50,.48,.53,.53,.47,.50,.728,.733,.725,.70,.69,.68,.62,.52]),lambda a,y:.012+.008*smo(.72,.76,y),.09); fall(h,s,parted(.075,.35,.5,.07,.1),240,.0110,sel=lambda p:p[:,0]<.034,over=(0,.02),c=(.034,.77,.05))
