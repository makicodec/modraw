"""Lê os corpos adultos do MakeHuman (CC0) e soma as variações."""
import json,glob,os,numpy as np
class MH:
    def __init__(s,d):
        v=[];g=None;s.groups={};q=[]
        for l in open(d+'/x/base.obj'):
            if l.startswith('v '): v.append([float(x) for x in l.split()[1:4]])
            elif l.startswith('g '): g=l.split()[1]
            elif l.startswith('f '): f=[int(x.split('/')[0])-1 for x in l.split()[1:]]; s.groups.setdefault(g,[]).append(f)
        s.v=np.array(v); s.q=s.groups['body']; s.sk=json.load(open(d+'/x/default.mhskel')); s.w=json.load(open(d+'/x/default_weights.mhw'))['weights']; s.d=d; s.c={}
    def t(s,n):
        if n not in s.c:
            o=np.zeros_like(s.v); a=[l.split() for l in open(f'{s.d}/{n}.target') if l.strip() and l[0]!='#']
            if a: a=np.array(a,float); o[a[:,0].astype(int)]=a[:,1:]
            s.c[n]=o
        return s.c[n]
    def full(s,g,a,m,w,h=None):
        r=sum(s.t(f'{e}-{g}-{a}') for e in('caucasian','african','asian'))/3+s.t(f'universal-{g}-{a}-{m}muscle-{w}weight')
        return r if h is None else r+s.t(f'height/{g}-{a}-{m}muscle-{w}weight-{h}height')
G=('male','female');A=('young','old');M=('min','average','max')
