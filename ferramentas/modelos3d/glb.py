import json,struct,numpy as np
def load(p):
    b=open(p,'rb').read(); n=struct.unpack('<I',b[12:16])[0]; j=json.loads(b[20:20+n]); d=b[28+n:]; T={5120:'i1',5121:'u1',5122:'<i2',5123:'<u2',5125:'<u4',5126:'<f4'}; C={'SCALAR':1,'VEC3':3,'VEC4':4}
    def acc(i):
        a=j['accessors'][i]; v=j['bufferViews'][a['bufferView']]; t=np.dtype(T[a['componentType']]); k=C[a['type']]; st=v.get('byteStride') or t.itemsize*k; o=v.get('byteOffset',0)+a.get('byteOffset',0); raw=np.lib.stride_tricks.as_strided(np.frombuffer(d,t,offset=o,count=((a['count']-1)*st)//t.itemsize+k),(a['count'],k),(st,t.itemsize)); return raw.copy()
    o=[]
    for x in j['nodes']:
        if 'mesh' not in x: continue
        p=j['meshes'][x['mesh']]['primitives'][0]; a=p['attributes']; e=x['extras']; o.append(dict(name=x['name'],layer=e['layer'],side=e['side'],tissue=e.get('tissue',''),v=acc(a['POSITION'])*1e-4,c=acc(a['COLOR_0'])[:,:3]/255.,t=acc(p['indices']).reshape(-1,3).astype(np.int64)))
    return o
