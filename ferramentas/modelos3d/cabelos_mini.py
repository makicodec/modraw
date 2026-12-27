"""ANTIGO: não mostra o brilho nem os fios novos; as miniaturas do app agora saem de cabelos_tela.py. Miniaturas dos penteados para a tela do app, todas com a cabeça do mesmo tamanho. Uso: cabelos_mini.py saida.jpg pasta (as malhas vêm de HairTestKt previa, com os nomes dos tipos no fim para saírem todas na mesma cor)"""
import sys,os; sys.path[:0]=[os.path.dirname(os.path.abspath(__file__))]
import numpy as np; from PIL import Image
from cabelos_ver import draw
S,COLS,SPAN=132,7,.36    # lado em px, colunas, metros mostrados
def one(f):
    b=open(f,'rb').read(); n=int(np.frombuffer(b,'<i4',1)[0]); t=int(np.frombuffer(b,'<i4',2)[1]); y=np.frombuffer(b,'<f4',n*3,12).reshape(-1,3)[np.unique(np.frombuffer(b,'<i4',t*3,12+n*28)),1]; h=float(y.max()-y.min()); s=round(S/SPAN*h/.95)
    im=draw(f,[28],s)[0]; o=Image.new('RGB',(S,S),im.getpixel((0,0))); o.paste(im,((S-s)//2,4-round(s*.025))); return o
if __name__=='__main__':
    fs=[os.path.join(sys.argv[2],f) for f in sorted(os.listdir(sys.argv[2])) if f.endswith('.bin')]
    from concurrent.futures import ThreadPoolExecutor as P
    r=list(P(4).map(one,fs)); o=Image.new('RGB',(COLS*S,-(-len(r)//COLS)*S)); [o.paste(x,(i%COLS*S,i//COLS*S)) for i,x in enumerate(r)]; o.save(sys.argv[1],quality=88,optimize=True)
