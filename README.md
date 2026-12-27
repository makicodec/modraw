# Modraw

<img src="docs/logo.png" alt="Logo do Modraw: um gato preto e uma gata tricolor formando a letra M" width="320">

App de desenho para Android (8.0 ou mais novo), feito para caneta. Junta a organização do Clip Studio Paint com a do Krita.

- `app/src/main/java/app/nanquim/engine`: motor de pintura em Kotlin puro, sem Android.
- `app/src/main/java/app/nanquim/ui`: telas, caneta e gestos.
- `docs/FUNCOES.md`: funções do Clip Studio e do Krita e o que já existe aqui.

## Instalar
Baixe `Modraw.apk` na página de versões (Releases), abra no tablet e permita "instalar apps desconhecidos". Depois disso, use o botão **Atualizar** dentro do app. Atualizações mantêm os desenhos.

## Montar
Precisa de JDK 17 ou 21 e do Android SDK 34 (o Android Studio traz os dois).

- `./gradlew assembleDebug`: monta para testar.
- `./gradlew publicar`: deixa em `dist/` o `Modraw.apk` e o `versao.json` de uma versão nova. Precisa da pasta `chave/`, que não fica no repositório, e de `github.dono` no `gradle.properties`.

No Windows, troque `./gradlew` por `gradlew.bat`.

## Testes
- `app/src/test/java/KritaTest.kt`: refaz o traço de referência com os 113 pincéis do Krita.
- `app/src/test/java/SutTest.kt`: importa pincéis `.sut` e desenha com cada um.
- `app/src/test/java/EngineTest.kt`: motor (estabilizador, pressão, camadas, arquivos, filtros).
- `app/src/test/java/PenKeysTest.kt`: botões da caneta.
- `app/src/test/java/SensorTest.kt`: firmeza do sensor (tremor e atraso), proteção contra a palma e lápis.
- `app/src/test/java/StudyTest.kt`: cronômetro e registro do menu Estudo.
- `app/src/test/java/TrainTest.kt`: sorteia cada exercício de estudo muitas vezes e confere resposta certa, errada e bordas. As lições e os exercícios estão em `engine/Train*.kt`.
- `app/src/test/java/ValuesTest.kt`, `CompareTest.kt`, `PosesTest.kt`: valores em cinza, medidas da comparação e sessões de poses.
- `app/src/test/java/LightMapTest.kt`: guia de luz (pontos, direção e esfera de referência).
- `app/src/test/java/PerspectiveTest.kt`: pontos de fuga, câmera, linhas da guia, traço preso e correção dos exercícios.
- `app/src/test/java/ModelTest.kt`: arquivos dos modelos 3D, câmera, luz e sombra.
- `app/src/test/java/BodyTest.kt`: tipos de corpo, poses, limites das articulações, músculos e arquivo .stl.
- `app/src/test/java/ArtTest.kt`: vista do modelo 3D virando desenho (linhas, sombras, pontos de fuga, camadas). Com uma pasta e cenas, grava imagens.
- `app/src/test/java/HairTest.kt`: cabelos 3D (encaixe na cabeça, pose, união com o corpo). As miniaturas saem de `ferramentas/modelos3d/cabelos_mini.py`.
- `app/src/test/java/PaintTest.kt`: desenho sobre o corpo 3D (ponto tocado, emendas, desfazer, tempos). Com uma pasta como argumento, grava imagens. O motor está em `engine/Paint3.kt` e a folha `corpo-uv.mc` sai de `ferramentas/modelos3d/pele.py`.
- `app/src/test/robo/Shots.kt`: roda o app num Android simulado (Robolectric), desenha com caneta simulada e tira fotos.

## Créditos
- Os modelos 3D são de MakeHuman (CC0), Human Base Meshes (Blender, CC0), OverScore Proxy (cabelos, CC0) e Écorché (CC BY-SA 4.0, feito de BodyParts3D e Z-Anatomy). Detalhes em [CREDITOS.md](CREDITOS.md).
- Pontas, texturas e ajustes em `app/src/main/resources/krita` são os pincéis padrão do Krita, de David Revoy, Ramon Miranda e outros, em domínio público (CC-0). O motor desses pincéis (`engine/Krita.kt`) foi escrito em Kotlin seguindo as fórmulas do código-fonte do Krita, que é GPL-3.0; por isso o Modraw também é distribuído sob a GPL-3.0 (arquivo `LICENSE`).
- A leitura dos arquivos `.sut` segue o que os projetos abertos brush-bridge e Brush-Ferry descobriram sobre o formato.
- Modraw não tem ligação com o Krita nem com o Clip Studio Paint (CELSYS).
