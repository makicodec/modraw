# Créditos dos modelos 3D

Os arquivos ficam em `app/src/main/assets/modelos`. Todos vêm de trabalhos que permitem uso comercial e redistribuição.

| Arquivos | Origem | Autoria | Licença |
|---|---|---|---|
| `cabeca.m3d`, `cabeca-planos.m3d`, `mao.m3d`, `mao-planos.m3d`, `corpo.m3d`, `corpo-planos.m3d` | [Human Base Meshes v1.4.1](https://www.blender.org/download/demo-files/) | Blender Studio e comunidade Blender | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) (domínio público) |
| `cabeca-musculos.m3d`, `mao-musculos.m3d`, `corpo-musculos.m3d` | [Écorché](https://github.com/Charleeh/ecorche), versão `320805e` | Charleeh | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) |

O Écorché foi feito a partir de:

- [BodyParts3D](https://dbarchive.biosciencedbc.jp/en/bodyparts3d/), © The Database Center for Life Science licensed under CC Attribution 4.0 International.
- [Z-Anatomy](https://www.z-anatomy.com/), de Gauthier Kervyn, CC BY-SA 4.0.

## O que foi mudado
- Superfície: malha subdividida com o relevo original e depois reduzida.
- Planos: na mão e no corpo, a malha foi reduzida até sobrarem poucas faces. A cabeça usa o modelo de planos do próprio pacote.
- Músculos: partes escondidas foram tiradas, a malha foi reduzida, e a cabeça e a mão foram cortadas do corpo inteiro.
- Todos foram convertidos para o formato `.m3d` do app.

Os três arquivos de músculos do Modraw são distribuídos sob a mesma licença, CC BY-SA 4.0. O restante do app segue a GPL-3.0 (arquivo `LICENSE`).

## Como refazer
Com Python 3.14, `numpy`, `pillow` e `fast-simplification`:

`python ferramentas/modelos3d/gera.py human_base_meshes_bundle.blend ecorche.glb app/src/main/assets/modelos previa.png`
