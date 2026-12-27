# Leitor mínimo de .blend (sem Blender): blocos, DNA e malhas.
import struct,sys
from compression import zstd
class Blend:
    def __init__(s,path):
        raw=open(path,'rb').read()
        if raw[:4]==b'\x28\xb5\x2f\xfd' or raw[:4][1:]==b'\x2a\x4d\x18': raw=zstd.decompress(raw)
        s.d=raw; assert raw[:7]==b'BLENDER',raw[:16]; s.head=raw[:12]
        s.blocks=[]; s.by={}; p=12
        while True:
            code=raw[p:p+4]; size,old,sdna,nr=struct.unpack_from('<iQii',raw,p+4); q=p+24
            if code==b'ENDB': break
            b=(code.rstrip(b'\0').decode(),size,old,sdna,nr,q); s.blocks.append(b); s.by[old]=b
            if code==b'DNA1': s._dna(q)
            p=q+size
    def _dna(s,p):
        d=s.d; assert d[p:p+8]==b'SDNANAME'; n,=struct.unpack_from('<i',d,p+8); q=p+12; base=p
        def strs(q,n):
            o=[]
            for _ in range(n): e=d.index(b'\0',q); o.append(d[q:e].decode()); q=e+1
            return o,q
        al=lambda q: base+((q-base+3)&~3)
        s.names,q=strs(q,n); q=al(q); assert d[q:q+4]==b'TYPE'; n,=struct.unpack_from('<i',d,q+4); s.types,q=strs(q+8,n); q=al(q); assert d[q:q+4]==b'TLEN'; s.tlen=struct.unpack_from('<%dh'%n,d,q+4); s.tlen=[x&0xffff for x in s.tlen]; q=al(q+4+2*n); assert d[q:q+4]==b'STRC'; n,=struct.unpack_from('<i',d,q+4); q+=8; s.structs=[]
        for _ in range(n):
            t,k=struct.unpack_from('<HH',d,q); q+=4; f=[]
            off=0
            for _ in range(k):
                ty,nm=struct.unpack_from('<HH',d,q); q+=4; name=s.names[nm]; cnt=1; base_n=name
                while base_n.endswith(']'): i=base_n.rindex('['); cnt*=int(base_n[i+1:-1]); base_n=base_n[:i]
                ptr=base_n.startswith('*') or base_n.startswith('(*'); sz=(8 if ptr else s.tlen[ty])*cnt; f.append((base_n.strip('*()'),s.types[ty],ptr,cnt,off,sz)); off+=sz
            s.structs.append((s.types[t],{x[0]:x for x in f}))
        s.sidx={st[0]:i for i,st in enumerate(s.structs)}
    def get(s,st,off,name):
        n,ty,ptr,cnt,o,sz=s.structs[s.sidx[st]][1][name]; p=off+o
        if ptr: v=struct.unpack_from('<%dQ'%cnt,s.d,p)
        elif ty in('float','int','short','char','uchar','ushort','double','int64_t','uint64_t','int8_t'):
            c={'float':'f','int':'i','short':'h','char':'b','uchar':'B','ushort':'H','double':'d','int64_t':'q','uint64_t':'Q','int8_t':'b'}[ty]
            if ty=='char' and cnt>1: return s.d[p:p+cnt].split(b'\0')[0].decode('utf8','replace')
            v=struct.unpack_from('<%d%s'%(cnt,c),s.d,p)
        else: return p
        return v[0] if cnt==1 else v
    def of(s,code): return [b for b in s.blocks if b[0]==code]
    def listb(s,st,off,field):
        p=s.get(st,off,field); first,=struct.unpack_from('<Q',s.d,p); o=[]
        while first and first in s.by: b=s.by[first]; o.append(b); first,=struct.unpack_from('<Q',s.d,b[5])
        return o
