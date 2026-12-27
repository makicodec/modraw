"""Junta os textos de estudo com uma cor para cada músculo: vizinhos nunca têm cores parecidas."""
import os; from tab import *; import numpy as np; os.chdir(os.path.dirname(os.path.abspath(__file__)))
z=np.load('out/x_corpo.npz'); T,mus,P=z['T'],z['mus'],z['P']; L=[l.rstrip('\n').split('|') for l in open('textos.txt',encoding='utf-8')]; ids=[l[0] for l in L]; assert [i.strip() for i in open('out/ordem.txt',encoding='utf-8').read().split()]==ids; n=len(ids); kd={}
for p,m,k in zip(PART,MUS,KIND): kd.setdefault(m,k)
kd['corte']='B'; u,iv=np.unique(np.round(P/3e-3).astype(int),axis=0,return_inverse=True); iv=iv.ravel(); A=np.zeros((n,n)); o=np.argsort(iv,kind='stable'); a=iv[o]; m=mus[o]
for s in range(1,14): q=a[s:]==a[:-s]; np.add.at(A,(m[s:][q],m[:-s][q]),1)
A=(A+A.T>12); np.fill_diagonal(A,0)
PAL=['d9534a','f2a65a','f4d35e','7fb069','3d9a8b','5fb3d9','4a6fb5','8e6bbf','d977b0','b5654a','c9c04a','a3d9b1','f2918c','8fa3e0','b08b5a']
rgb=np.array([[int(p[i:i+2],16)/255 for i in(0,2,4)] for p in PAL]); df=np.linalg.norm((rgb[:,None]-rgb[None])*[.8,1.1,.7],axis=2); pick={}; use=np.zeros(len(PAL))
for i in np.argsort(-A.sum(1),kind='stable'):
    if kd[ids[i]]!='M': continue
    nb=[pick[j] for j in np.nonzero(A[i])[0] if j in pick]; two=[pick[j] for j in np.nonzero(A[np.nonzero(A[i])[0]].any(0))[0] if j in pick]
    sc=np.array([min([df[c,k] for k in nb]+[.55])+.35*min([df[c,k] for k in two]+[.5])-.035*use[c] for c in range(len(PAL))]); pick[i]=int(sc.argmax()); use[pick[i]]+=1
out=['# id|tipo (M músculo, T tendão, B osso, C pele e cartilagem)|cor|nome|latim|o que faz|como desenhar']
for i,l in enumerate(L): k=kd[l[0]]; out.append('|'.join([l[0],k,PAL[pick[i]] if k=='M' else dict(T='ece4d2',B='d8d0bc',C='dcae96')[k]]+l[1:]))
open('out/musculos.txt','w',encoding='utf-8',newline='\n').write('\n'.join(out)+'\n'); print(len(out)-1,'nomes; pares iguais lado a lado:',sum(A[i,j] and pick[i]==pick[j] for i in pick for j in pick)//2)
