package app.nanquim.engine

/** Propostas para fazer no papel, com tempo sugerido. Valem para os módulos com exercícios e para os estudos com referência. */
object Guided {
    fun of(e: Ex): List<Idea> = when (e) {
        Ex.LIVRE -> listOf(
            Idea("Objeto da mesa", 15, "Escolha uma coisa simples perto de você. Desenhe primeiro a caixa em que ela cabe, depois a forma e só no fim os detalhes."),
            Idea("Um objeto, quatro lados", 20, "Divida a folha em quatro. Desenhe o mesmo objeto de frente, de lado, de cima e de canto."),
            Idea("Sem tirar a caneta", 5, "Desenhe a referência com uma linha só, sem levantar a caneta. Vai ficar torto, e tudo bem: o treino é olhar."),
            Idea("Olho no modelo", 5, "Desenhe olhando só para a referência, sem olhar para o papel. Siga a borda devagar, na velocidade do olho."),
            Idea("Trinta linhas", 10, "Desenhe a referência com no máximo trinta linhas. Escolha bem cada uma."),
            Idea("Menos é mais", 15, "Desenhe a referência três vezes: em dez minutos, em quatro e em um. Compare o que você manteve."),
            Idea("Textura em quadrinhos", 15, "Faça seis quadradinhos e encha cada um com uma textura da referência: pano, metal, cabelo, madeira, pedra, folha."),
            Idea("De cabeça para baixo", 20, "Vire a referência de cabeça para baixo e copie. Você para de desenhar o que sabe e passa a desenhar o que vê."))
        Ex.COMPARAR -> listOf(
            Idea("Só a silhueta", 10, "Desenhe só o contorno de fora, sem nada dentro. Depois compare: a silhueta errada estraga todo o resto."),
            Idea("Cinco pontos primeiro", 15, "Marque cinco pontos antes de qualquer linha: o mais alto, o mais baixo, os dois dos lados e o centro. Ligue depois."),
            Idea("Linhas retas", 15, "Use só linhas retas, mesmo nas curvas. Elas mostram melhor o ângulo de cada pedaço."),
            Idea("O espaço em volta", 15, "Desenhe os buracos e o fundo em volta da figura, não a figura. Ela aparece sozinha."),
            Idea("Uma medida só", 20, "Escolha uma parte pequena como régua. Antes de cada linha, conte quantas vezes ela cabe."),
            Idea("Corrija e repita", 20, "Desenhe, compare, leia o maior erro e faça outra vez, cuidando só dele."),
            Idea("Metade do tamanho", 15, "Desenhe a referência com metade do tamanho. Mudar de escala treina a proporção de verdade."))
        Ex.VALORES -> listOf(
            Idea("Três tons", 15, "Pinte com três cinzas: claro, médio e escuro. Aperte os olhos até a referência virar três manchas."),
            Idea("Preto e branco", 10, "Use só preto e branco. Cada área precisa ir para um lado: decida."),
            Idea("Miniaturas", 15, "Faça quatro miniaturas do tamanho de um selo. Em cada uma, mude o que fica claro e o que fica escuro."),
            Idea("Sem nenhuma linha", 20, "Pinte só com manchas de cinza. A borda aparece onde um tom encontra o outro."),
            Idea("Do escuro para o claro", 20, "Pinte a folha toda de cinza escuro e tire a luz com a borracha."),
            Idea("Luz trocada", 25, "Pinte a mesma cena duas vezes: com a luz da esquerda e com a luz da direita."),
            Idea("Cor com o cinza certo", 30, "Pinte em cores e ligue a visão em cinza a cada cinco minutos. O desenho precisa funcionar sem cor."))
        Ex.MEMORIA -> listOf(
            Idea("Conte uma história", 0, "Enquanto observa, descreva a imagem em voz baixa: onde começa, para onde inclina, o que é maior. A frase ajuda a lembrar."),
            Idea("Primeiro o gesto", 0, "Guarde só a linha principal do movimento e as três formas maiores. O detalhe vem depois, se sobrar."),
            Idea("Três tentativas", 0, "Faça três desenhos de memória da mesma imagem. Depois de cada um, anote o que esqueceu e observe só isso."),
            Idea("Mapa de tons", 0, "Observe só o claro e o escuro. Desenhe as manchas de sombra, sem nenhum rosto ou detalhe."),
            Idea("Outro ângulo", 0, "Depois de observar, desenhe a mesma coisa vista do outro lado. Você vai precisar entender a forma."),
            Idea("Metade do tempo", 0, "Refaça uma imagem que você já treinou com metade do tempo de observação."))
        Ex.MODELO -> listOf(
            Idea("Só caixas", 15, "Desenhe a cabeça, o peito e o quadril do modelo como caixas, cada uma virada para o seu lado."),
            Idea("Três quartos", 20, "Gire o modelo até ver bem um lado e só um pedaço do outro. Desenhe a linha do meio do rosto antes de tudo."),
            Idea("Luz de cima", 20, "Ponha a luz no alto. Marque a borda da sombra como uma linha e encha tudo com um tom só."),
            Idea("Visto de baixo", 20, "Abaixe a câmera. Repare como as linhas dos olhos e da boca viram arcos para cima."),
            Idea("Mão em três formas", 15, "Desenhe a mão como uma luva: palma, bloco dos dedos e polegar. Separe os dedos só no fim."),
            Idea("Músculo por baixo", 25, "Desenhe a pose duas vezes: uma com os músculos em cores e outra só com a pele."),
            Idea("Mesma pose, três corpos", 30, "Repita a pose trocando o tipo de corpo. O que muda na silhueta?"))
        Ex.POSES -> emptyList()
        Ex.PERSPECTIVA -> listOf(
            Idea("Vinte caixas soltas", 25, "Encha a folha com vinte caixas viradas para lados diferentes. Depois estique as linhas de cada uma e veja se elas se encontram."),
            Idea("Caixa com dois horizontes", 15, "Desenhe a mesma caixa com o horizonte alto e com o horizonte baixo. O que você passa a ver?"),
            Idea("Seu quarto", 40, "Sente num canto e desenhe o quarto com dois pontos de fuga. Marque o horizonte na altura dos seus olhos."),
            Idea("Corredor com portas", 25, "Um ponto de fuga. Ponha quatro portas de cada lado e use as diagonais para achar o espaço entre elas."),
            Idea("Mesa posta", 25, "Uma mesa em dois pontos com um prato, um copo e uma garrafa. Confira o eixo de cada elipse."),
            Idea("Escada da rua", 30, "Desenhe uma escada de lado e depois de frente. Use o ponto de fuga da rampa para alinhar os degraus."),
            Idea("Poste e sombra", 20, "Três postes no chão e o sol à esquerda. Ache a sombra de cada um com as duas linhas da lição Sombras."),
            Idea("Poça de água", 20, "Desenhe uma casa e o reflexo dela numa poça. Meça cada altura para baixo, a partir do chão."),
            Idea("Prédio de baixo", 30, "Três pontos de fuga. Comece com a caixa grande e só depois marque os andares."),
            Idea("Sala com gente", 35, "Desenhe uma sala e ponha seis pessoas nela, todas da mesma altura. O horizonte passa pela mesma parte do corpo de todas."),
            Idea("Cidade de caixas", 45, "Dez prédios como caixas, no mesmo chão e com o mesmo horizonte. Vire dois deles para outro lado."),
            Idea("Carro numa caixa", 40, "Desenhe a caixa em que o carro cabe, divida em duas partes na altura e ache as rodas com elipses."))
        Ex.TRACO -> listOf(
            Idea("Página de retas", 10, "Encha a página com retas de ponta a ponta. Mexa o braço inteiro, não só a mão."),
            Idea("Página de elipses", 10, "Faça tubos de elipses, encostando uma na outra. Passe duas vezes em cada uma, sem parar."),
            Idea("Fita no vento", 15, "Desenhe uma fita comprida que dobra três vezes. Cada borda em uma linha só."),
            Idea("Mais fina, mais grossa", 10, "Faça dez linhas que começam finas, engrossam no meio e afinam no fim."),
            Idea("Folhas de planta", 15, "Desenhe dez folhas, cada uma com três linhas: o meio e as duas bordas."),
            Idea("Caderno de tramas", 20, "Doze quadradinhos com hachuras diferentes: reta, cruzada, curva, curta, pontilhada."))
        Ex.MEDIDA -> listOf(
            Idea("Braço esticado", 20, "Segure a caneta com o braço esticado e feche um olho. Meça a cabeça e conte quantas vezes ela cabe no corpo."),
            Idea("Cadeira pelo vazio", 20, "Desenhe uma cadeira só pelos buracos entre as pernas e o encosto."),
            Idea("Três garrafas", 20, "Ponha três garrafas juntas. Compare altura com altura e largura com largura antes de desenhar."),
            Idea("Janela de papel", 15, "Corte uma janela num papel e olhe a cena por ela. A borda ajuda a ver a inclinação de tudo."),
            Idea("Ampliar com quadrados", 30, "Faça uma grade de quadrados na referência e outra maior no papel. Copie um quadrado de cada vez."))
        Ex.LUZ -> listOf(
            Idea("Ovo na janela", 25, "Ponha um ovo perto da janela. Ache a luz, a borda da sombra, a luz que volta do chão e a sombra no chão."),
            Idea("Papel amassado", 30, "Amasse um papel e pinte só com três tons. Cada dobra é um plano."),
            Idea("Lâmpada que anda", 20, "Pinte uma caneca com a lâmpada de lado. Mude a lâmpada para trás e pinte de novo."),
            Idea("Formas básicas", 30, "Bola, caixa, cilindro e cone na mesma mesa, com uma luz só. As sombras vão todas para o mesmo lado."),
            Idea("Rosto em planos", 30, "Desenhe um rosto feito de planos retos, como uma pedra cortada. Dê um tom para cada direção."))
        Ex.COR -> listOf(
            Idea("Só duas tintas", 25, "Pinte uma cena com um azul e um laranja, mais branco. Misture os dois para achar os cinzas."),
            Idea("Manhã e noite", 30, "Pinte a mesma casinha de manhã e à noite. Mude a cor da luz e a da sombra."),
            Idea("Paleta roubada", 15, "Olhe uma foto e tire cinco cores no olho, sem o conta-gotas. Depois confira com ele."),
            Idea("Uma cor manda", 25, "Pinte quase tudo com tons de uma cor só. Ponha a cor oposta num lugar pequeno."),
            Idea("Escala de vizinhas", 15, "Vá do amarelo ao azul em sete passos iguais, passando pelo verde."))
        Ex.FIGURA -> listOf(
            Idea("Vinte cabeças", 30, "Desenhe vinte cabeças pequenas, cada uma olhando para um lado. Só a bola, o queixo e as duas linhas."),
            Idea("Gesto em um minuto", 10, "Dez poses de um minuto. Uma linha para o movimento, depois ombros e quadril."),
            Idea("Folha de mãos", 25, "Desenhe a sua outra mão em seis posições."),
            Idea("Pessoa sentada", 25, "Desenhe alguém sentado. A coxa encurta: meça antes de acreditar."),
            Idea("Mesmo rosto, cinco emoções", 25, "Mude só as sobrancelhas, as pálpebras e a boca."),
            Idea("Roupa sobre o corpo", 30, "Desenhe o corpo primeiro, bem leve. Depois ponha a roupa e marque as dobras onde ela puxa."))
        Ex.COMPOSICAO -> listOf(
            Idea("Seis miniaturas", 15, "Seis quadrinhos da mesma cena. Mude o lugar do assunto, o horizonte e o tamanho."),
            Idea("Recorte de foto", 15, "Pegue uma foto e ache três recortes bons: um deitado, um em pé e um quadrado."),
            Idea("Perto, meio e longe", 25, "Uma paisagem em três camadas: escura na frente, média no meio, clara no fundo."),
            Idea("Muito vazio", 20, "Uma figura pequena num espaço enorme. Onde ela fica melhor?"),
            Idea("Caminho do olho", 20, "Faça uma cena em que uma estrada, um braço ou um olhar leve até o ponto principal."))
        Ex.ESTILO -> listOf(
            Idea("O mesmo gato, seis estilos", 60, "Divida a folha em seis. Desenhe o mesmo gato como mangá, cartoon, pixel art, aquarela, linha clara e desenho chapado."),
            Idea("Troca de estilo", 40, "Pegue um desenho seu e refaça num estilo que você nunca usou. Escreva três regras dele antes de começar."),
            Idea("Seu jeito", 40, "Escolha uma regra de linha de um estilo, uma de cor de outro e uma de rosto de um terceiro. Junte num personagem só."))
    }
}
