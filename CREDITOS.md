# Créditos dos modelos 3D

Os arquivos ficam em `app/src/main/assets/modelos`. Todos vêm de trabalhos que permitem uso comercial e redistribuição.

| Arquivos | Origem | Autoria | Licença |
|---|---|---|---|
| `cabeca.m3d`, `cabeca-planos.m3d`, `mao.m3d`, `mao-planos.m3d`, `corpo.m3d`, `corpo-planos.m3d` | [Human Base Meshes v1.4.1](https://www.blender.org/download/demo-files/) | Blender Studio e comunidade Blender | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) (domínio público) |
| `corpo.mc` | [MakeHuman](https://github.com/makehumancommunity/makehuman), versão `a8bc2d5` | Data Collection AB, Joel Palmius e Jonas Hauquier | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) (domínio público) |
| `cabeca-musculos.mc`, `mao-musculos.mc`, `corpo-musculos.mc` | [Écorché](https://github.com/Charleeh/ecorche), versão `320805e` | Charleeh | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |
| `cabelos.mc` | [OverScore Proxy 1.5](https://opengameart.org/content/overscore-proxy-modular-low-poly-female-character-creation-set) (30 penteados) e Modraw (19 penteados) | OverScore Media; Modraw | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) a parte do OverScore Proxy |

O Écorché foi feito a partir de:

- [BodyParts3D](https://dbarchive.biosciencedbc.jp/en/bodyparts3d/), © The Database Center for Life Science licensed under CC Attribution 4.0 International.
- [Z-Anatomy](https://www.z-anatomy.com/), de Gauthier Kervyn, CC BY-SA 4.0.

## O que foi mudado
- Superfície: malha subdividida com o relevo original e depois reduzida.
- Planos: na mão e no corpo, a malha foi reduzida até sobrarem poucas faces. A cabeça usa o modelo de planos do próprio pacote.
- Músculos: refeitos na versão 0.10. O Écorché diz onde fica cada músculo; a forma final é uma pele só, esculpida em `ferramentas/modelos3d/musculos`, com o volume de cada músculo, os sulcos, os tendões e o sentido das fibras em cada ponto. A cabeça e a mão são versões mais finas do mesmo trabalho. As fibras são desenhadas pelo app (`ui/Stage3.kt`), sem foto nem textura.
- Imagens de atlas e de estudos de anatomia serviram só para conferir a forma. Nada delas foi copiado para o modelo.
- Os textos sobre cada músculo (`musculos.txt`) foram escritos para o Modraw.
- `corpo.mc` junta as variações de adultos (sexo, idade, músculos, peso e altura) num arquivo só, com o esqueleto. A ponta do peito foi alisada, como num manequim.
- As proporções dos corpos foram refeitas em `proporcao.py`: comprimento de braço, antebraço, mão, coxa, canela, pé e cabeça seguem as médias do [ANSUR II](https://www.openlab.psu.edu/ansur2/) (medidas públicas de 4082 homens e 1986 mulheres), e as voltas de pescoço, tronco e membros de cada tipo foram escolhidas em torno delas.
- O relevo dos músculos na pele (barra Definição muscular) foi esculpido para o Modraw em `relevo.py`, por regras. Nenhuma foto entrou nos modelos.
- `corpo-musculos.mc` acompanha a postura, o esqueleto e os tipos de corpo do MakeHuman.
- Cabelos: o OverScore Proxy tem cascos simples, de poucas faces. O Modraw usa a forma ou as medidas de cada casco, ajustadas à cabeça dos corpos do app, e desenha por cima as mechas, os cachos, as tranças, os coques e a touca do couro cabeludo.
- Realismo do cabelo: a barra que leva do anime ao real, as fitas finas, os fios soltos e o brilho dos fios são código do Modraw (`engine/Hair.kt` e `ui/Stage3.kt`). Nenhuma foto ou textura de cabelo foi usada.
- Cabelos criados aqui, por parâmetros (comprimento, volume, franja, risca, cacho), porque a fonte não tinha 4 variações desses tipos: Risca de lado, Topete, Arrepiado, Liso no meio, Franja reta, De um lado só, Afro redondo, Black power grande, Corte quadrado, Dois puffs, Duas tranças, Box braids, Dreads longos, Dreads curtos, Degradê, Undercut, Moicano, Moicano curto, Lateral raspada.
- Todos foram convertidos para os formatos `.m3d` e `.mc` do app.

Os arquivos de músculos do Modraw são distribuídos sob a mesma licença, CC BY-SA 4.0. O restante do app segue a GPL-3.0 (arquivo `LICENSE`).

## Como refazer
Com Python 3.14, `numpy`, `scipy`, `pillow` e `fast-simplification`:

`python ferramentas/modelos3d/gera.py human_base_meshes_bundle.blend ecorche.glb app/src/main/assets/modelos previa.png`

`python ferramentas/modelos3d/corpos.py pasta-do-makehuman ecorche.glb app/src/main/assets/modelos previa.png`

Os músculos vêm depois de `corpos.py`, nesta ordem, e saem em `ferramentas/modelos3d/musculos/out`:

`python ferramentas/modelos3d/musculos/inteiros.py`

`python ferramentas/modelos3d/musculos/campos.py corpo` e `python ferramentas/modelos3d/musculos/forma.py corpo`, e o mesmo para `cabeca` e `mao`

`python ferramentas/modelos3d/musculos/nomes.py`

`python ferramentas/modelos3d/cabelos.py proxy_1.5.blend app/src/main/assets/modelos/corpo.mc app/src/main/assets/modelos/cabelos.mc`
