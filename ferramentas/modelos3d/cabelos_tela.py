"""Desenha os penteados com o sombreador do próprio app, no Chrome sem janela (WebGL 2).
Uso: cabelos_tela.py saida.png|.jpg pasta largura altura colunas chrome [rotulo 0/1] [lado final]
A pasta vem de HairViewKt. Miniaturas do app: pedidos "*|MULHER|70|-28|5|0|CASTANHO||t.168", 264 264 7, rotulo 0, lado final 132."""
import sys,os,base64,subprocess,math,shutil
out,D,w,h,c,chrome=sys.argv[1],os.path.abspath(sys.argv[2]),*map(int,sys.argv[3:6]),sys.argv[6]; tag=sys.argv[7] if len(sys.argv)>7 else '1'; side=int(sys.argv[8]) if len(sys.argv)>8 else 0; n=0
while os.path.exists(f'{D}/m{n}.bin'):
    with open(f'{D}/m{n}.bin','rb') as f, open(f'{D}/m{n}.js','w') as g: g.write('window.BIN="'+base64.b64encode(f.read()).decode()+'"')
    n+=1
shutil.copy(os.path.join(os.path.dirname(os.path.abspath(__file__)),'cabelos_tela.html'),D); png=f'{D}/tela.png'
subprocess.run([chrome,'--headless=new','--user-data-dir='+D+'-perfil','--allow-file-access-from-files','--hide-scrollbars','--enable-unsafe-swiftshader','--no-first-run',f'--window-size={w*c},{h*math.ceil(n/c)}','--virtual-time-budget=600000',f'--screenshot={png}','file:///'+D.replace(os.sep,'/')+f'/cabelos_tela.html?w={w}&h={h}&c={c}&l={tag}'],capture_output=True,timeout=400,check=True)
from PIL import Image
im=Image.open(png).convert('RGB'); im=im.resize((c*side,math.ceil(n/c)*side),Image.LANCZOS) if side else im; im.save(out,quality=88,optimize=True); print(n,'quadros',im.size)
