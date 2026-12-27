package app.nanquim.ui

/** Textos do Tutorial. Uma linha por botão: nome | para que serve | como usar. Com "Menu/Item" quando o nome se repete. */
object Help {
    class Tip(val name: String, val what: String, val how: String) { val opens get() = name in OPEN }
    private val OPEN = setOf("Menu", "Arquivo", "Editar", "Tela", "Camada", "Seleção", "Filtro", "Exibir", "Estudo", "Caneta (menu)", "Pincéis e propriedades", "Cores", "Camadas", "Estabilizador", "Simetria", "Pressão da caneta", "Botões da caneta", "Opções do pincel", "Mais opções de camada", "Modo", "Mesclagem", "Motor", "Paleta")
    private val map: Map<String, Tip> by lazy { (T1 + T2 + T3 + ToneHelp.T + T_PERSP + T_TRAIN).lines().mapNotNull { l -> val p = l.split('|'); if (p.size == 3) p[0].trim() to Tip(p[0].trim().substringAfter('/'), p[1].trim(), p[2].trim()) else null }.toMap() }
    fun find(raw0: String, ctx: String? = null): Tip? { val raw = raw0.removeSuffix(" (ligado)").trim(); val n = raw.trimEnd('…'); map["$ctx/$n"]?.let { return it }; map[n]?.let { return it }
        if (Regex("[a-z]\\) .*").matches(n)) krita[n.take(1)]?.let { return Tip(n, it, "Toque para ver os pincéis desta letra e escolha um.") }
        if (n.startsWith("Qualidade ") && n != "Qualidade do desenho") return map["Qualidade"]
        if (n.startsWith("Vista: ")) return map["Vista"]; if (n.startsWith("Editar ")) return map["Editar sessão"]
        if (n.startsWith("Pincel atual")) return map["Pincel atual"]; if (n.startsWith("Ocultar ") || n.startsWith("Mostrar ")) return map["Ocultar camada"]; if (n.startsWith("Bloquear ") || n.startsWith("Desbloquear ")) return map["Bloquear camada"]; if (n.startsWith("Gradiente ")) return map["Barra do gradiente"]; if (n.startsWith("Cor principal, secundária")) return map["Cores em uso"]; if (n.startsWith("Seletor de cor")) return map["Seletor de cor"]
        if (Regex("\\d+:\\d\\d(:\\d\\d)?|Tempo!").matches(n)) return map["Cronômetro"]
        if (Regex("\\d+ × \\d+ px").matches(n)) return map["Medida do corte"]; return null }

    val krita = mapOf("a" to "Apagam a camada: redonda, fina e macia.", "b" to "Os mais simples, para tudo. O número diz o que a pressão muda: opacidade, fluxo ou tamanho.", "c" to "Grafite de vários tipos, do duro ao macio, e o lápis deitado para sombrear.", "d" to "Canetas de traço limpo para a arte-final, da ponta fixa à pena e ao sumi-ê.", "e" to "Canetões de ponta redonda, chanfrada e seca.", "f" to "Cerdas que deixam falhas, como tinta quase sem água.", "g" to "Pincel seco com marca de papel amassado.", "h" to "Giz, pastel e carvão, com o grão do papel.", "i" to "Tinta fresca, que se mistura com a cor que já está na camada.", "j" to "Manchas de aquarela, com grão, respingos e bordas.", "k" to "Não põem tinta: borram, arrastam ou misturam o que já está na camada.", "l" to "Mudam a cor do que está embaixo: escurecem, clareiam ou tingem.", "t" to "Soltam formas ao acaso, boas para achar ideias de máquinas e silhuetas.", "u" to "Pixels exatos, sem suavização.", "v" to "Clonar, inchar, empurrar e encolher o desenho, e traços que se ligam sozinhos.", "w" to "Pinta mapa de relevo para jogos e 3D. A cor sai da inclinação da caneta.", "x" to "Desfocam ou dão nitidez só onde você passa.", "y" to "Texturas prontas: folhas, escamas, cabelo, madeira, esponja, estrelas e outras.", "z" to "Carimbos de folhagem, capim, corações, montanhas, brilhos e água.")

    private const val T1 = """
Tela de pintura|É aqui que o desenho acontece.|Desenhe com a caneta. Com dois dedos você move, aproxima e gira a tela. Toque com dois dedos desfaz, com três refaz e com quatro enquadra. Segurar um dedo parado pega a cor daquele ponto.
Atualizar|Procura uma versão nova do Modraw e instala por cima da atual.|Toque e siga a janela. Os desenhos continuam salvos.
Atualizar o aplicativo|Procura uma versão nova do Modraw e instala por cima da atual. Os desenhos continuam salvos.|Toque, leia o que mudou e confirme em Atualizar. Precisa de internet. Na primeira vez o Android pede uma permissão.
Voltar para a galeria|Salva e volta para a lista de desenhos.|Toque uma vez. Não precisa salvar antes.
Menu|Reúne todos os menus do app.|Toque e escolha uma das listas.
Tutorial|Explica qualquer botão sem acionar nada.|Toque em Tutorial e depois no botão que você quer entender.
Arquivo|Salvar, importar e exportar o desenho.|Toque para abrir a lista.
Editar|Desfazer, copiar, colar e transformar.|Toque para abrir a lista.
Tela|Tamanho, corte, giro e cor do papel. Vale para o desenho inteiro.|Toque para abrir a lista.
Camada|Criar, juntar e ajustar camadas.|Toque para abrir a lista.
Seleção|Ajustar a área selecionada.|Primeiro selecione algo com a ferramenta Seleção, depois use a lista.
Filtro|Efeitos aplicados na camada atual: desfoque, cores, distorções e outros.|Escolha a categoria e o filtro. A prévia aparece na tela antes de você aplicar.
Exibir|Zoom, giro, grade, simetria e tema. Não altera o desenho.|Toque para abrir a lista.
Estudo|Referência ao lado, cronômetro e histórico dos seus estudos.|Toque para abrir a lista. Nada daqui altera as camadas nem aparece na imagem exportada.
Painel de referência|Mostra uma imagem ao lado do desenho.|Toque para abrir ou fechar. Dentro dela, um dedo arrasta e dois dedos aproximam e giram. Dois toques enquadram.
Abrir imagem de referência|Escolhe uma imagem do aparelho para usar como referência.|Toque e escolha. O app guarda uma cópia; a original não muda.
Imagem de referência|A imagem que você está estudando.|Arraste para mover. Com dois dedos, aproxime e gire. Dois toques seguidos enquadram. No mouse, use a roda; com Ctrl, ela gira.
Mover a janela da referência|Muda a janela da referência de lugar.|Arraste pelo nome da imagem.
Tamanho da referência|Aumenta ou diminui a janela da referência.|Arraste a alça.
Fixar referência ao lado|Prende a referência ao lado do desenho, sem cobrir nada.|Toque no alfinete. Toque de novo para soltar.
Soltar referência|Deixa a referência numa janela solta sobre a tela.|Toque no alfinete e arraste a janela pelo nome.
Fechar referência|Esconde a referência. Ela volta pelo menu Estudo.|Toque uma vez.
Aproximar referência|Aumenta a imagem de referência.|Toque uma ou mais vezes.
Afastar referência|Diminui a imagem de referência.|Toque uma ou mais vezes.
Girar referência para a esquerda|Gira só a referência, 15 graus por toque.|Toque para girar 15°. Segure para girar 90°.
Girar referência para a direita|Gira só a referência, 15 graus por toque.|Toque para girar 15°. Segure para girar 90°.
Espelhar referência|Inverte a referência na horizontal. O desenho não muda.|Toque para ligar e toque de novo para voltar.
Enquadrar referência|Mostra a referência inteira e reta.|Toque uma vez.
Cronômetro|Conta o tempo do estudo, livre ou em blocos.|Escolha o tempo e quantos blocos, e toque em Começar. Ele para sozinho quando você sai do app.
Pausar cronômetro|Para o tempo sem perder a conta.|Toque para pausar e toque de novo para continuar.
Continuar cronômetro|Volta a contar o tempo.|Toque uma vez.
Pular bloco|Vai para o próximo bloco de tempo. No último, encerra.|Toque uma vez.
Som do cronômetro|Avisa quando faltam 10 segundos e quando o bloco acaba.|Toque para ligar ou desligar. O volume é o de mídia do aparelho.
Fechar cronômetro|Tira o cronômetro da tela.|Toque uma vez. O desenho continua aberto.
Terminei|Guarda o estudo com o desenho, o tempo e a referência.|Toque quando acabar. O resultado aparece em seguida.
Ver em cinza|Divide a tela: de um lado as cores, do outro só luz e sombra em cinza, com pontos de luz. As cores continuam guardadas.|Toque para ligar e desligar, ou use a tecla V. Segure para escolher os tons. Dá para continuar desenhando.
Checagem de valores|Mostra luz e sombra em cinza, com todos os tons ou só 3, 4 ou 5.|Escolha os tons e arraste os limites entre eles. O desenho e o arquivo não mudam.
Tons|Quantos tons de cinza aparecem.|Use 3 tons para ver as massas de luz e sombra. Use todos para conferir as passagens.
Limites iguais|Volta os limites entre os tons ao padrão.|Toque uma vez.
Aplicar também à referência|Mostra a referência com o mesmo cinza, para comparar lado a lado.|Toque para ligar ou desligar.
Comparar com a referência|Abre o desenho e a referência juntos, para conferir proporção e ângulo.|Só aparece depois que você termina. O desenho guardado não muda.
Sobrepor|Mostra a referência transparente por cima do desenho.|Ajuste a opacidade e encaixe a referência com os dedos.
Alternar|Troca rápido entre o desenho e a referência, para o olho achar as diferenças.|Toque na imagem para trocar, ou ligue Alternar sozinho.
Divisória|Mostra o desenho de um lado da linha e a referência do outro.|Arraste a linha.
Medir|Compara distâncias e ângulos entre pontos que você marca.|Toque num lugar do desenho e no mesmo lugar da referência. Faça isso com dois pontos ou mais.
Mover com os dedos|Faz os dedos moverem a referência em vez da vista.|Um dedo move. Dois dedos giram e mudam o tamanho, sempre em proporção.
Encaixar pelos pontos|Gira, move e ajusta o tamanho da referência para os pontos ficarem o mais perto possível.|Marque pelo menos dois pontos. A referência nunca é deformada.
Voltar ao encaixe inicial|Desfaz os ajustes de posição, giro, tamanho e espelho da referência.|Toque uma vez.
Apagar pontos|Tira todos os pontos marcados nas duas imagens.|Toque e confirme.
Ver dica|Mostra a referência de novo por 5 segundos.|São até três por desenho, e cada uma fica registrada. O desenho trava enquanto ela aparece.
Começar a desenhar|Esconde a referência antes do fim do tempo e libera o desenho.|Toque quando já tiver observado o bastante.
Esconder|Fecha a dica antes dos 5 segundos.|Toque uma vez.
Tentar de novo|Começa outro desenho de memória com a mesma imagem.|As tentativas aparecem lado a lado no resultado.
Tempo para observar|Por quanto tempo a imagem fica visível antes de sumir.|Escolha um tempo pronto ou escreva os segundos.
Permitir dicas de 5 s, até 3|Deixa rever a imagem por pouco tempo durante o desenho.|Desligue para um treino mais difícil.
Ir para a próxima pose|Guarda este desenho agora e passa para a pose seguinte.|Toque uma vez.
Próxima agora|Encerra a pausa e abre a próxima pose.|Toque uma vez.
Encerrar sessão|Guarda o desenho atual e termina a sessão aqui.|Os desenhos feitos ficam na galeria da sessão.
Escolher pasta|Escolhe a pasta com as suas imagens de pose. As subpastas entram junto.|O app só lê as imagens. Nada é copiado para fora do aparelho.
Trocar pasta|Usa outra pasta de imagens.|As etiquetas da pasta anterior continuam guardadas.
Etiquetas|Marca as imagens como gesto, mãos, pés, rosto, corpo inteiro ou drapeado.|Escolha a etiqueta e toque nas imagens. Toque de novo para desmarcar.
Gesto|Imagens com a etiqueta gesto.|Toque para usar só estas imagens, ou para marcar imagens na tela Etiquetas.
Mãos|Imagens com a etiqueta mãos.|Toque para usar só estas imagens, ou para marcar imagens na tela Etiquetas.
Pés|Imagens com a etiqueta pés.|Toque para usar só estas imagens, ou para marcar imagens na tela Etiquetas.
Rosto|Imagens com a etiqueta rosto.|Toque para usar só estas imagens, ou para marcar imagens na tela Etiquetas.
Corpo inteiro|Imagens com a etiqueta corpo inteiro.|Toque para usar só estas imagens, ou para marcar imagens na tela Etiquetas.
Drapeado|Imagens com a etiqueta drapeado.|Toque para usar só estas imagens, ou para marcar imagens na tela Etiquetas.
Nova sessão|Cria uma sessão sua, com quantas poses quiser de cada tempo.|Arraste os controles e salve.
Voltar ao original|Desfaz as mudanças de uma sessão que veio com o app.|Toque uma vez.
Espelhar ao acaso|Vira algumas poses como num espelho, para variar.|Na comparação, a referência aparece virada do mesmo jeito.
Pausa entre as poses|Um respiro entre uma pose e outra. O desenho fica travado.|Escolha o tempo, ou sem pausa.
Começar sessão|Abre a primeira pose. As outras vêm sozinhas quando o tempo acaba.|Desenhe. Não é preciso tocar em nada entre as poses.
Continuar sessão|Volta para a pose em que você parou, com o tempo que faltava.|Toque uma vez.
Excluir sessão inteira|Apaga todos os desenhos da sessão e as cópias das referências.|As imagens da sua pasta continuam.
Terminar e guardar estudo|Guarda uma cópia do desenho no histórico, com o tempo e a referência.|Toque quando acabar. O seu desenho na galeria continua igual.
Voltar|Volta para a tela anterior.|Toque uma vez. O que você fez fica guardado.
Estudo livre|Desenho com referência ao lado, cronômetro e registro.|Toque, escolha a imagem e o tempo, e comece.
Comparação com a referência|Desenhe olhando a imagem. No fim, o app mede proporção e ângulo.|Toque, escolha a imagem e comece. A comparação abre quando você toca em Terminei.
Sessão de poses|Várias imagens em sequência, com tempo contado.|Escolha a pasta com as fotos e um conjunto de tempos.
Desenho de memória|A imagem aparece por um tempo e some. Você desenha o que lembrar.|Escolha a imagem e o tempo de observação. Há até 3 dicas de 5 segundos.
Escolher imagem|Abre as imagens do aparelho.|Toque e escolha. O app guarda uma cópia.
Começar|Abre a tela de desenho e inicia o estudo.|Toque quando estiver pronto.
Continuar desenho|Volta para um estudo que ficou aberto.|O tempo já contado continua valendo.
Copiar para a galeria|Põe uma cópia do desenho junto dos seus projetos.|Toque uma vez. O estudo continua no histórico.
Excluir|Apaga o estudo com o desenho e a cópia da referência.|Toque e confirme. A imagem original no aparelho continua.
Mostrar mais|Mostra estudos mais antigos.|Toque uma vez.
Estudo/Tentar de novo|Começa outra tentativa com a mesma imagem e o mesmo tempo.|As tentativas aparecem lado a lado no resultado.
Estudo/Dureza|Luz dura faz sombra de borda nítida; luz macia faz sombra difusa.|0% é como um dia nublado e 100% como o sol.
Editar sessão|Muda as poses e os tempos deste conjunto.|Toque e ajuste quantas poses há de cada tempo.
Desenho e referência|O seu desenho e a referência na mesma tela.|Dois dedos aproximam a vista. O modo escolhido em cima diz como as imagens aparecem.
Girar 0,5° para a esquerda|Gira a referência um pouco, para encaixar no desenho.|Toque várias vezes até alinhar.
Girar 0,5° para a direita|Gira a referência um pouco, para encaixar no desenho.|Toque várias vezes até alinhar.
Diminuir 1%|Diminui a referência em proporção.|Toque várias vezes até encaixar.
Aumentar 1%|Aumenta a referência em proporção.|Toque várias vezes até encaixar.
Espelhar a referência|Inverte a referência na horizontal, só nesta comparação.|Toque de novo para voltar.
Vendo o desenho|Diz qual imagem está na tela.|Toque para ver a referência.
Vendo a referência|Diz qual imagem está na tela.|Toque para ver o desenho.
Alternar sozinho|Troca as imagens sem você tocar.|Ligue e ajuste o tempo de cada imagem.
Modelo 3D|Cabeça, mão e um corpo que se mexe, com luz ajustável, para usar como referência.|Escolha o corpo, faça a pose, acerte o ângulo e a luz e toque em Usar como referência.
Usar como referência|Tira uma imagem do modelo como está na tela e leva para o painel de referência.|Acerte o ângulo e a luz antes. A imagem não entra nas camadas do desenho.
Modelo 3D na tela|O modelo que você está vendo.|Arraste para girar. No corpo, arraste um ponto para mudar a pose. Com dois dedos, desloque e aproxime. No mouse, a roda aproxima e o botão direito desloca.
Girar o modelo|Arrastar passa a girar o modelo.|Toque e arraste sobre o modelo.
Deslocar o modelo|Arrastar passa a mover o modelo na tela.|Útil para quem usa só a caneta. Com os dedos, use dois.
Afastar o modelo|Mostra o modelo menor.|Toque uma ou mais vezes.
Aproximar o modelo|Mostra o modelo maior, até 60 vezes, sem perder nitidez.|Toque uma ou mais vezes. Com dois dedos ele aproxima onde os dedos estão.
Enquadrar o modelo|Mostra o modelo inteiro e centralizado. O ângulo não muda.|Toque uma vez.
Cabeça|Mostra a cabeça com o pescoço.|Toque uma vez.
Mão|Mostra a mão direita com o punho.|Toque uma vez.
Corpo|O corpo inteiro, que se mexe pelos pontos.|Escolha o tipo de corpo e depois a pose.
Superfície|O modelo com a pele lisa.|Bom para estudar luz e volume.
Planos|O modelo dividido em faces simples.|Bom para entender onde a luz muda.
Músculos|O modelo sem a pele, com cada músculo, tendão e osso no lugar.|Toque num músculo para ler o nome, o que ele faz e como desenhar. No Corpo eles acompanham a pose, e alguns incham quando trabalham.
Cabelo|Penteados para o corpo 3D, em 8 tipos.|Escolha o tipo e toque na miniatura.
Realismo do cabelo|Leva o cabelo do anime ao real: muda o tamanho das mechas, os fios soltos e o brilho.|Arraste a barra: 0 é anime, 100 é real. Vale para todos os penteados, para Virar desenho e para o .stl.
Cores prontas do cabelo|Doze cores, das naturais às fantasia.|Toque numa cor.
Outra cor de cabelo|Abre o seletor para qualquer cor.|Arraste no seletor e toque em Pronto.
Levar o cabelo|O arquivo .stl leva o cabelo junto do corpo.|Desligue para salvar só o corpo.
Riscar|Desenhar direto na pele do corpo 3D.|Toque na aba e depois em Desenhar no corpo.
Mostrar o corpo com pele|Troca para o corpo que aceita riscos.|Toque uma vez.
Pose|Faz o corpo se mexer: pontos de arrastar, poses prontas e ajuste fino.|Toque na aba e depois num ponto do corpo.
Luz|As luzes que iluminam o modelo.|Escolha uma luz pronta ou acerte cada controle.
Câmera|A lente e as vistas prontas.|Toque na aba para ver as opções.
Tipo de corpo|Corpos prontos: magro, forte, gordo, baixo, alto, idoso e outros.|Escolha um e ajuste os controles de baixo como quiser. A pose continua a mesma.
Forma feminina|Mistura as formas de homem e de mulher.|0% é um corpo de homem e 100% um corpo de mulher.
Força|Quanto o corpo é musculoso.|Arraste para a direita para um corpo mais forte. Vai até um atleta de verdade, sem exagero.
Peso|Do muito magro ao gordo.|50% é o peso médio.
Idade|Muda a postura e a forma conforme a idade.|De 25 a 90 anos.
Altura do corpo|A altura da pessoa.|As proporções mudam junto, como nas pessoas de verdade.
Definição muscular|Quanto os músculos aparecem por baixo da pele.|0 é a pele lisa, 50 um corpo em forma e 100 um atleta. Em corpos com mais gordura o efeito é menor, como na vida real.
Detalhe muscular|Quantos músculos aparecem separados.|0 junta tudo em massas grandes, bom para começar. 100 mostra cada músculo, com fibras e tendões.
Natural|Pinta os músculos de vermelho e os tendões de claro, como num atlas.|Bom para ver volume, luz e sentido das fibras.
Uma cor por músculo|Cada músculo ganha uma cor, e os vizinhos nunca têm a mesma.|Bom para ver onde um termina e o outro começa.
Nomes dos músculos|Escreve na tela o nome dos músculos que aparecem na vista.|Ligue e gire o modelo. Toque num nome para abrir o cartão. De perto aparecem mais nomes. Eles não saem na imagem de referência.
Linhas de contorno|Risca linhas que dão a volta em cada músculo.|Mostram como a forma vira. Tente copiar essas linhas no papel.
Achar um músculo|Lista de todos os músculos pelo nome.|Escolha um e o modelo vira para mostrar.
Fechar o cartão do músculo|Fecha o cartão e tira o destaque.|Tocar de novo no músculo também fecha.
Salvar em .stl…|Grava o modelo num arquivo para impressora 3D ou outro programa 3D.|O arquivo leva o corpo e a pose que estão na tela.
Altura da peça|O tamanho que a peça terá na impressora.|Arraste para escolher, em centímetros.
Escolher onde salvar|Abre as pastas do aparelho para guardar o arquivo.|Escolha a pasta e confirme.
Usar o corpo que se mexe|Troca para o corpo com pontos de arrastar.|Toque uma vez.
Pontos do corpo|Mostra ou esconde os pontos de arrastar.|Os pontos nunca saem na imagem de referência.
Desfazer pose|Volta a pose ou o tipo de corpo anterior.|Toque uma vez por passo.
Refazer pose|Traz de volta a pose que você desfez.|Toque uma vez por passo.
Espelhar pose|Troca o lado esquerdo com o direito.|Toque uma vez.
Pés presos no chão|Ao arrastar o quadril, os pés ficam parados e os joelhos dobram.|Desligue para mover o corpo inteiro.
Apoiar no chão|Desce ou sobe o corpo até encostar no chão.|Bom depois de mexer nas pernas.
Pose: em pé|Corpo parado, com os braços soltos.|Bom ponto de partida para outras poses.
Pose: apoio numa perna|O peso fica numa perna e o quadril inclina.|É a pose clássica das esculturas.
Pose: andando|Um passo no meio do caminho.|Toque uma vez.
Pose: correndo|Corrida com os braços dobrados.|Toque uma vez.
Pose: sentado|Sentado, com as mãos nas coxas.|O banco não aparece. Desenhe o que quiser embaixo.
Pose: agachado|Agachado, com o tronco para a frente.|Toque uma vez.
Pose: um joelho no chão|Apoiado num joelho e no outro pé.|Toque uma vez.
Pose: braços para cima|Em pé, com os dois braços erguidos.|Toque uma vez.
Pose: soco|Um golpe com o braço direito.|Bom para estudar o braço vindo na sua direção.
Pose: dança|Um passo de dança numa perna só.|Toque uma vez.
Pose: pulo|O corpo no ar.|Use Apoiar no chão se quiser descer.
Pose: deitado|Deitado de costas.|Olhe de cima para ver melhor.
Abaixar a cabeça|Leva o queixo ao peito ou olha para cima.|Pare onde ficar natural. O pescoço não passa do limite.
Inclinar a cabeça|Leva a orelha na direção do ombro.|Arraste para um lado ou para o outro.
Virar a cabeça|Olha para um lado ou para o outro.|Arraste para um lado ou para o outro.
Curvar as costas|Dobra a coluna para a frente ou para trás.|Arraste devagar. A curva se espalha pela coluna.
Inclinar o tronco|Dobra a coluna para o lado.|Arraste para um lado ou para o outro.
Torcer o tronco|Gira os ombros sem girar o quadril.|Dá movimento à pose.
Virar o corpo|Gira o corpo inteiro no lugar.|A luz e a câmera continuam onde estão.
Deitar o corpo|Inclina o corpo inteiro para a frente ou para trás.|Depois use Apoiar no chão.
Inclinar o quadril|Sobe um lado do quadril e desce o outro.|Bom para o apoio numa perna.
Levantar o braço|Abre o braço para o lado, até em cima.|O ombro sobe junto, como no corpo de verdade.
Braço para a frente|Leva o braço para a frente ou para trás.|Arraste para um lado ou para o outro.
Girar o braço|Gira o braço no próprio eixo.|O cotovelo aponta para outro lado.
Dobrar o cotovelo|Fecha ou estica o braço.|O cotovelo não dobra para trás.
Girar o antebraço|Vira a palma da mão para cima ou para baixo.|Arraste para um lado ou para o outro.
Fechar a mão|Da mão aberta ao punho fechado.|Arraste para a direita para fechar.
Dobrar o punho|Leva a mão para a palma ou para as costas dela.|Arraste para um lado ou para o outro.
Inclinar a mão|Leva a mão para o lado do polegar ou do mindinho.|Arraste para um lado ou para o outro.
Dobrar o joelho|Dobra ou estica a perna.|O joelho não dobra para a frente.
Levantar a coxa|Leva a perna para a frente ou para trás.|Arraste para um lado ou para o outro.
Abrir a perna|Afasta a perna para o lado.|Arraste para um lado ou para o outro.
Girar a perna|Gira a perna no próprio eixo.|O pé aponta para dentro ou para fora.
Levantar o pé|Sobe a ponta do pé ou estica como bailarina.|Arraste para um lado ou para o outro.
Inclinar o pé|Vira a sola para dentro ou para fora.|Arraste para um lado ou para o outro.
Dobrar os dedos do pé|Dobra os dedos do pé para cima ou para baixo.|Bom para o pé de trás de quem anda.
Luz frontal|Luz vinda da frente.|Mostra a forma com poucas sombras.
Luz 45°|Luz do alto, à esquerda.|É a luz clássica de estudo.
Luz lateral|Luz vinda do lado esquerdo.|Divide a forma em claro e escuro.
Luz contraluz|Luz vinda de trás.|Destaca a silhueta com um fio de luz.
Luz de baixo|Luz vinda de baixo.|Inverte as sombras. Bom para clima dramático.
Direção|De que lado vem a luz principal.|0° é de frente, −90° é da esquerda, 90° da direita e 180° de trás.
Altura|Se a luz vem do alto ou de baixo.|90° é bem de cima e −90° bem de baixo.
Intensidade|A força da luz principal.|Arraste. Segure para digitar o número.
Luz ambiente|Clareia as sombras por igual.|Use pouco para ter contraste.
Distância focal|A lente da câmera. Número baixo exagera a perspectiva.|O modelo continua do mesmo tamanho. Use 24 para perspectiva forte e 85 para retrato.
Vista|Leva a câmera para um ângulo pronto.|Toque. Depois ajuste arrastando.
Desenhar no corpo|Risca roupa, músculos, marcas ou tatuagens direto no corpo 3D.|Toque para ligar. A caneta risca e os dedos giram. O desenho acompanha a pose e o tipo de corpo.
Risco: lápis|Traço de grafite com grão.|Bom para esboço. Pressione de leve para um traço mais claro.
Risco: nanquim|Traço firme, que engrossa com a força.|Bom para contorno, costura e tatuagem.
Risco: macio|Mancha de borda suave.|Bom para sombra, cor de pele e maquiagem.
Risco: marcador|Cor por igual, que deixa ver o que está embaixo.|Bom para marcar grupos de músculos.
Risco: borracha|Apaga os riscos do corpo.|Passe por cima. O lado da borracha da caneta também apaga.
Tamanho do risco|Grossura do traço, medida sobre o corpo.|Arraste para os lados. O tamanho é o mesmo de longe e de perto.
Opacidade do risco|Quanto o risco cobre a pele.|Arraste para a esquerda para deixar mais transparente.
Cor do risco|Abre a roda de cores e as paletas.|Toque, escolha e volte a desenhar.
Cores recentes do risco|As últimas cores usadas no corpo.|Toque numa cor para usar de novo.
Desfazer o risco|Volta o último risco do corpo.|Toque uma vez por passo.
Refazer o risco|Traz de volta o risco desfeito.|Toque uma vez por passo.
Esconder ou mostrar o desenho do corpo|Mostra o corpo com ou sem os riscos.|Toque para trocar. Nada é apagado.
Limpar o desenho do corpo|Tira todos os riscos do corpo.|Toque e confirme. Dá para voltar com Desfazer.
Guardar o desenho do corpo|Guarda os riscos com um nome, para usar depois.|Toque e escreva o nome.
Abrir um desenho do corpo|Põe no corpo um desenho guardado.|Toque e escolha na lista.
Desenhar nos dois lados|Repete cada risco no outro lado do corpo.|Ligue antes de riscar. Funciona em qualquer pose.
Riscar com um dedo|Deixa um dedo riscar, para quem está sem caneta.|Com a chave ligada, use dois dedos para deslocar e aproximar.
Créditos dos modelos|Quem fez os modelos 3D e com qual licença.|Toque para ler.
Virar desenho|Transforma a vista do modelo em desenho: linhas, sombras, profundidade e perspectiva.|Acerte a pose e o ângulo da câmera antes. Na tela seguinte você escolhe o estilo.
Prévia do desenho|O desenho como vai ficar.|Arraste para mover. Com dois dedos, aproxime. Dois toques seguidos enquadram.
Afastar a prévia|Mostra o desenho menor.|Toque uma ou mais vezes.
Aproximar a prévia|Mostra o desenho maior.|Toque uma ou mais vezes.
Enquadrar a prévia|Mostra o desenho inteiro.|Toque uma vez.
Rascunho a lápis|Linha dupla e solta, com sombra riscada a lápis.|Toque e depois acerte os ajustes.
Estudo/Nanquim|Linha preta que engrossa na sombra, com riscos e massas de preto.|Toque e depois acerte os ajustes.
Anime (tons chapados)|Linha limpa e sombra em manchas de uma cor só.|Toque e escolha quantos tons.
Sombreado suave|Linha fina e sombra que passa aos poucos.|Toque e depois acerte a força da sombra.
Só linhas|Só o contorno e as linhas de dentro.|Toque e depois escolha o detalhe.
Detalhe das linhas|Quantas linhas aparecem dentro do contorno.|0 deixa só o essencial. 100 mostra músculos, dobras e quinas pequenas.
Sombra: suave|A sombra passa aos poucos do claro ao escuro.|Toque uma vez.
Sombra: 2 tons|Luz e sombra, cada uma de uma cor só.|Bom para começar a colorir.
Sombra: 3 tons|Luz, meio-tom e sombra.|Bom para mostrar volume.
Sombra: 4 tons|Luz, dois meios-tons e sombra.|Bom para estudar onde a forma vira.
Força da sombra|Quanto a sombra escurece.|0% tira a sombra.
Clarear o que está longe|O que está mais longe fica mais claro e azulado, como no ar livre.|Aumente para separar a frente do fundo.
Horizonte e pontos de fuga|A linha dos olhos e os pontos onde as linhas paralelas se encontram.|Eles saem da câmera que você escolheu. Se um ponto cai fora da imagem, só as linhas até ele aparecem.
Grade do chão|Quadrados no chão, em perspectiva.|Use para colocar outros objetos no mesmo espaço.
Caixa em volta|A caixa onde o corpo cabe.|Vermelho é a largura, verde a altura e azul a profundidade.
Seções do corpo|Fatias em volta dos braços, das pernas e do tronco.|A curva de cada fatia mostra se a parte vem para você ou vai para longe.
Criar desenho novo com estas camadas|Salva um desenho novo na galeria, com cada parte numa camada, e abre no editor.|Uma camada vazia fica por cima, pronta para você desenhar. As camadas escondidas vão junto, desligadas.
Só copiar como imagem de referência|Leva a imagem para o painel de referência, sem criar desenho.|A imagem não entra nas camadas.
Exercícios e histórico|Salva o desenho e abre a tela Estudo.|Toque para começar um exercício ou rever os estudos guardados.
menu/Caneta (menu)|Pressão, estabilizador, botões da caneta e desenho com o dedo.|Toque para abrir a lista.
Caneta|Traço firme para contorno e arte-final.|Escolha o pincel no submenu e desenhe. Mais força deixa o traço mais grosso.
Zoom e rotação; toque para enquadrar|Mostra o zoom e o giro da tela.|Toque para ver o desenho inteiro de novo.
Desfazer|Volta a última ação.|Toque uma vez por passo, ou toque na tela com dois dedos.
Refazer|Traz de volta o que você desfez.|Toque uma vez por passo, ou toque na tela com três dedos.
Pressão da caneta|Ajusta como o traço responde à força da mão.|Toque em “Calibrar com a minha mão” e faça riscos leves e fortes. A linha reta é a resposta exata.
Paleta pop-up|Pincéis favoritos, cores recentes e a roda de cor num círculo só.|Toque para abrir, escolha e continue desenhando. Toque fora para fechar.
Pincéis e propriedades|Abre a lista de pincéis e todos os ajustes do pincel atual.|Toque para abrir. Toque no nome de um grupo para ver mais ajustes.
Cores|Abre o painel de cores.|O círculo da frente é a cor principal e o de trás é a secundária.
Camadas|Abre a lista de camadas.|Toque numa camada para desenhar nela. Segure e arraste para mudar a ordem.
Fixar painel na lateral|Deixa o painel sempre aberto ao lado.|Toque no alfinete. Toque de novo para soltar.
Soltar painel|Volta o painel a ser um pop-up.|Toque no alfinete.
Pincel atual|Mostra o traço do pincel em uso.|Toque para ver os outros pincéis e os ajustes.
Tamanho|Grossura do pincel, em pixels.|Arraste para os lados. Segure parado para digitar o número.
Opacidade|Quanto a cor cobre o que está embaixo.|Arraste para a esquerda para deixar mais transparente.
Estabilizador|Deixa o traço firme quando a mão treme.|“Amostras” é quantos pontos entram na média. “Atraso” é a distância entre a caneta e o traço. Quanto mais alto, mais lisa a linha.
Pintar com transparência (apagar)|Apaga usando o próprio pincel atual, com a mesma ponta e textura.|Ligue, passe por cima do que quer apagar e desligue para voltar a pintar.
Simetria|Repete o traço espelhado ou em círculo.|Escolha o tipo e desenhe de um lado: o outro aparece junto.
Régua ligada|Faz o traço seguir a régua.|Crie uma régua na ferramenta Réguas. Aqui você só liga e desliga.
Espelhar visão|Vira a tela como num espelho, para achar erros de proporção.|Toque para virar e toque de novo para voltar. O desenho não muda.
Enquadrar|Mostra o desenho inteiro na tela.|Toque uma vez, ou toque na tela com quatro dedos.
Pincel|Tintas: aquarela, óleo, guache e outras.|Escolha a tinta no submenu e pinte. A força da mão muda a quantidade de tinta.
Lápis|Traço de grafite, carvão e giz, com textura de papel.|Bom para esboço. Pressione de leve para um cinza mais claro.
Aerógrafo|Tinta em névoa, para sombra e brilho suaves.|Passe várias vezes para escurecer aos poucos.
Decoração|Carimba formas ao longo do traço: folhas, estrelas, neve e outras.|Escolha a forma e risque. O tamanho muda o desenho das peças.
Pincéis do Krita|Os 113 pincéis originais do Krita, separados pelas mesmas letras: a) borrachas, b) básicos, c) lápis e assim por diante.|Toque de novo no botão para abrir as categorias, escolha uma letra e depois o pincel. O tamanho original já vem ajustado.
Pincéis importados|Os pincéis que você trouxe do Clip Studio Paint.|Toque de novo no botão para ver a lista e escolha um. Para trazer mais, toque em Importar pincéis.
Importar pincéis (.sut)|Traz pincéis do Clip Studio Paint com ponta, textura e ajustes.|Escolha um ou mais arquivos .sut, ou um .zip com vários.
Categoria|Troca o grupo de pincéis do Krita mostrado na lista.|Toque, escolha a letra e depois o pincel.
Borracha|Apaga a camada atual.|Passe por cima. Um clique no botão de baixo da caneta também liga e desliga a borracha.
Misturar|Junta e desfoca as cores que já estão na tela.|Escolha o tipo e passe por cima da divisa entre duas cores.
Liquefazer|Deforma o desenho como massinha.|Escolha Empurrar, Inflar ou Contrair, aumente o tamanho do pincel e arraste devagar.
Mover e transformar|Move, aumenta, gira e deforma a camada ou a seleção.|Escolha o modo no submenu, arraste as alças e toque em Aplicar.
Cortar|Muda as bordas do desenho e descarta o que sobra.|Arraste as bolinhas das bordas e toque em Cortar.
Medida do corte|Tamanho que o desenho terá depois do corte.|Arraste as bolinhas para mudar.
Cancelar|Sai sem mudar nada.|Toque uma vez.
Seleção automática|Seleciona sozinha a área de uma cor.|Toque dentro da área. Aumente a tolerância se ela pegar de menos.
Preencher|Pinta uma área fechada de uma vez.|Toque dentro do contorno. “Fechar vãos” evita que a tinta vaze.
Gradiente|Pinta uma passagem suave entre cores.|Risque do ponto onde começa até onde termina. As cores você monta neste painel.
Figura|Faz linhas, retângulos, elipses e estrelas perfeitas.|Escolha a figura e arraste na tela.
Réguas|Guias que prendem o traço: retas, círculos e perspectiva.|Escolha o tipo, arraste os pontos roxos para o lugar e desenhe com qualquer pincel.
Texto|Escreve no desenho.|Toque onde o texto deve ficar, digite e escolha fonte e tamanho.
Balão|Balões de fala para quadrinhos.|Escolha o formato e arraste na tela. Dá para incluir o rabicho.
Quadros de mangá|Divide a página em quadros.|Arraste para criar um quadro ou use “Dividir a página”.
Editar vetor|Muda traços feitos numa camada vetorial.|Escolha a ação e toque em cima de um traço.
Conta-gotas|Pega uma cor que já está no desenho.|Toque na cor. Com qualquer pincel, segurar um dedo parado faz o mesmo.
Navegar|Move, gira e aproxima a tela sem desenhar.|Escolha o modo e arraste.
"""
    private const val T2 = """
Nova camada|Cria uma folha transparente por cima da atual.|Toque uma vez. Use uma camada para o esboço, outra para o traço e outra para a cor.
Nova camada vetorial|Guarda os traços como linhas que dá para corrigir depois.|Desenhe normalmente e use a ferramenta Editar vetor para mudar grossura ou apagar até o cruzamento.
Nova pasta|Agrupa camadas.|Crie a pasta e arraste camadas para dentro dela.
Mais opções de camada|Abre o menu Camada completo.|Toque para ver a lista.
Modo|Como a camada se mistura com as de baixo.|“Multiplicar” serve para sombra, “Adicionar” para brilho. Normal só cobre.
Recortar na camada de baixo|A pintura só aparece onde a camada de baixo tem tinta.|Ligue na camada de sombra, logo acima da camada de cor.
Travar pixels transparentes|Impede pintar fora do que já está pintado.|Ligue e mude a cor de um traço sem sair dele.
Bloquear camada|Impede desenhar, apagar ou excluir a camada. Uma pasta bloqueada protege tudo que está dentro.|Toque no cadeado para bloquear e toque de novo para liberar.
Camada de referência|O balde e a seleção automática passam a usar o contorno desta camada.|Ligue na camada do traço e pinte em outra.
Rascunho (não exporta)|A camada aparece aqui, mas não sai na imagem exportada.|Ligue na camada do esboço.
Criar máscara|Esconde partes da camada sem apagar.|Crie, toque na máscara e pinte com a borracha para esconder. Pintar de novo mostra.
Subir camada|Passa a camada para cima da próxima.|Toque uma vez por posição.
Descer camada|Passa a camada para baixo da anterior.|Toque uma vez por posição.
Duplicar|Faz uma cópia da camada atual.|Toque uma vez. A cópia fica logo acima.
Mesclar com a de baixo|Junta esta camada com a de baixo numa só.|Toque uma vez. Dá para desfazer.
Propriedades e efeitos|Cor da camada, contorno, retícula e ajustes.|Toque e mude os valores. O resultado aparece na hora.
Excluir camada|Apaga a camada atual.|Toque uma vez. Dá para desfazer.
Ocultar camada|Mostra ou esconde a camada.|Toque no olho.
Seletor|Escolha a cor num desenho: roda, triângulo, retângulo ou círculo.|Toque no formato que preferir e arraste a bolinha.
Barras|Ajuste a cor por números.|Arraste cada barra, ou segure para digitar.
Paletas|Coleções de cores prontas e as suas.|Escolha a coleção em “Paleta” e toque numa cor.
Paleta|Troca a coleção de cores mostrada.|Toque e escolha. “Minhas cores” guarda as que você adicionou.
Roda com quadrado|Seletor com o matiz em volta e o tom no quadrado.|Gire a bolinha do anel e depois ajuste no quadrado.
Roda com triângulo|Seletor com o matiz em volta e o tom no triângulo.|As pontas são a cor pura, o branco e o preto.
Seletor de cor|Escolhe a cor principal.|Arraste a bolinha até a cor desejada.
Cores em uso|Cor principal, cor secundária e transparente. Ao lado, sugestões que combinam.|Toque na secundária para trocar as duas de lugar.
Amostras de cor|Cores para usar com um toque.|Toque para usar. Em “Minhas cores”, segure para remover.
Guardar cor|Põe a cor atual em “Minhas cores”.|Toque uma vez.
Código hexadecimal da cor|Digite o código de qualquer cor.|Escreva seis letras ou números, como 557C1E, e toque em Adicionar.
Adicionar|Usa a cor do código e guarda em “Minhas cores”.|Digite o código ao lado antes de tocar.
Matiz|A cor em si: vermelho, amarelo, verde e assim por diante.|Arraste para os lados.
Saturação|Quanto a cor é viva.|Para a esquerda ela fica cinza.
Brilho|Quanto a cor é clara.|Para a esquerda ela escurece.
Vermelho|Quantidade de luz vermelha na cor, de 0 a 255.|Arraste, ou segure para digitar.
Verde|Quantidade de luz verde na cor, de 0 a 255.|Arraste, ou segure para digitar.
Azul|Quantidade de luz azul na cor, de 0 a 255.|Arraste, ou segure para digitar.
Opções do pincel|Duplicar, renomear, excluir ou restaurar o pincel.|Toque e escolha. Duplicar antes de mexer preserva o original.
Básico|Mesclagem, motor, tamanho, opacidade e fluxo.|Toque para abrir ou fechar o grupo.
Mesclagem|Como a tinta deste pincel se mistura com a camada.|Toque e escolha um modo.
Motor|O tipo de pincel: pintar, misturar, arrastar, clonar ou deformar.|Toque e escolha. Em geral não precisa mudar.
Fluxo|Quanta tinta sai a cada passo do pincel.|Baixo deixa a cor crescer aos poucos.
Suavização|Alisa o traço de leve, quase sem atraso.|Arraste para aumentar.
Amostras|Quantos pontos da caneta entram na média do traço.|Comece com 20 para arte-final. 1 desliga.
Atraso (corda)|O traço segue a caneta como se puxado por uma corda.|Aumente para curvas longas e firmes. 0 desliga.
Suavizar pressão|Evita mudanças bruscas de grossura.|Aumente se o traço engrossa e afina aos pulos.
Afinamento|Deixa as pontas do traço finas.|Abra o grupo e ajuste a entrada e a saída.
Entrada afinada|Comprimento da ponta fina no começo do traço.|Arraste para aumentar.
Saída afinada|Comprimento da ponta fina no fim do traço.|Arraste para aumentar.
Ponta|Forma, dureza e ângulo da ponta.|Abra o grupo e escolha a forma.
Dureza|Quanto a borda do traço é nítida.|Baixo deixa a borda macia.
Achatamento|Deixa a ponta ovalada, como caneta de caligrafia.|Arraste e combine com o ângulo.
Ângulo|Inclinação da ponta.|Arraste para girar.
Espaçamento|Distância entre os carimbos que formam o traço.|Baixo deixa contínuo, alto separa.
Pressão|O que a força da mão controla neste pincel.|Abra o grupo e ajuste tamanho, opacidade e fluxo.
Dinâmica|O que a força, a velocidade e a inclinação mudam no traço.|Abra o grupo e ajuste.
Pressão → tamanho|Quanto a força engrossa o traço.|100% vai do fio até o tamanho total. 0 mantém fixo.
Pressão → opacidade|Quanto a força deixa a cor mais cheia.|Arraste para aumentar.
Pressão → fluxo|Quanto a força aumenta a tinta.|Arraste para aumentar.
Curva de pressão|Deixa este pincel mais sensível ou mais firme.|O ajuste geral da caneta fica em Pressão da caneta.
Velocidade → tamanho|Traço rápido fica mais fino ou mais grosso.|Arraste a partir do zero.
Inclinação → clareza|Deitar a caneta deixa o traço mais claro, como a lateral do grafite.|Aumente para sombrear de leve com a caneta deitada.
Inclinação a partir de|Ângulo em que a inclinação começa a valer.|Com 35°, a posição normal de escrever não muda o traço.
Inclinação → tamanho|Deitar a caneta engrossa o traço.|Arraste para aumentar, se a caneta informar inclinação.
Dispersão|Espalha e varia os carimbos do pincel.|Abra o grupo e ajuste.
Variação de tamanho|Cada carimbo sai com um tamanho.|Arraste para variar mais.
Variação de ângulo|Cada carimbo sai girado.|Arraste para variar mais.
Variação de opacidade|Cada carimbo sai mais ou menos forte.|Arraste para variar mais.
Espalhamento|Joga os carimbos para longe da linha.|Arraste para espalhar mais.
Partículas por passo|Quantos carimbos saem por vez.|Arraste para aumentar.
Cor|Muda a cor sozinha ao longo do traço.|Abra o grupo e ajuste as variações.
Variação de matiz|Cada carimbo sai com uma cor vizinha.|Arraste para variar mais.
Variação de saturação|Cada carimbo sai mais vivo ou mais apagado.|Arraste para variar mais.
Variação de brilho|Cada carimbo sai mais claro ou mais escuro.|Arraste para variar mais.
Mistura com a cor secundária|Junta a cor de trás no traço.|Arraste para usar mais da secundária.
Mistura|Como o pincel mistura a tinta com a tela.|Abra o grupo e ajuste tinta e arraste.
Quantidade de tinta|Quanto da sua cor entra na mistura.|0 só mistura o que já existe.
Arraste da cor|Por quanto tempo a cor é puxada.|Arraste para puxar mais longe.
Textura|Grão de papel ou tela no traço.|Abra o grupo, escolha a textura e ajuste a força.
Força da textura|Quanto o grão aparece.|Arraste para aumentar.
Escala da textura|Tamanho do grão.|Arraste para aumentar.
Borda de aquarela|Escurece a borda da pincelada, como tinta molhada.|Arraste para aumentar.
Quadro anterior|Vai para o quadro anterior da animação.|Toque uma vez.
Próximo quadro|Vai para o próximo quadro da animação.|Toque uma vez.
Novo quadro|Cria um quadro vazio na animação.|Toque uma vez.
Duplicar quadro|Copia o quadro atual.|Toque e mude só o que se mexe.
Papel cebola|Mostra os quadros vizinhos apagados, para guiar o movimento.|Toque para ligar e desligar.
"""
    private const val T3 = """
Caneta G|Bico clássico de mangá, com muita variação de grossura.|Pressione mais nas curvas e solte no fim.
Caneta Maru|Bico fino para detalhes, cabelo e cílios.|Use de leve.
Nanquim técnico|Linha de grossura fixa.|Bom para cenário e objetos.
Caligrafia|Ponta chata inclinada.|A grossura muda com a direção.
Entrada e saída|Traço que afina sozinho nas pontas.|Risque rápido.
Pena áspera|Traço seco e irregular.|Bom para contorno com textura.
Pixel (sem suavização)|Traço sem borda macia, para pixel art.|Use 1 px e aproxime bastante.
Marcador|Caneta marca-texto que não acumula no mesmo traço.|Pinte áreas de uma vez só.
Lápis HB|Lápis comum, para esboço.|Incline a mão e pressione de leve.
Lápis 6B|Lápis macio e escuro.|Bom para sombra.
Lápis 4H|Grafite bem duro, fino e claro.|Bom para as primeiras linhas, que somem depois.
Lápis 2H|Grafite duro, limpo e claro.|Bom para construção e detalhes leves.
Lápis 2B|Grafite um pouco macio, para uso geral.|Bom para esboço e contorno. Deite a caneta para sombrear.
Lápis 4B|Grafite macio e escuro.|Bom para sombra e traço solto.
Lápis 8B|Grafite muito macio, quase preto.|Bom para os tons mais fortes.
Lápis real|Imita o lápis no papel: a força muda grossura e tom.|Varie a força da mão no mesmo traço.
Lápis de rascunho|Traço largo e áspero.|Bom para achar a forma sem se prender a detalhes.
Lápis afinado|Traço que começa e termina fino.|Risque rápido. Bom para cabelo e cílios.
Lápis de design|Linha limpa e firme, com pouco grão.|Bom para objetos, roupas e linha final a lápis.
Lapiseira 0,3|A linha mais fina, quase sem variação.|Bom para detalhes pequenos.
Lápis deitado|Mancha larga e clara, como a lateral do grafite.|Bom para sombrear áreas grandes. Passe em camadas.
Grafite em barra|Bastão de grafite, com ponta chata.|A grossura muda com a direção do traço.
Lápis de cor|Cor com o grão do papel aparecendo.|Escolha a cor e passe em camadas.
Lápis de cor macio|Cor cheia e cremosa, com menos grão.|Pressione para cobrir o papel.
Lápis aquarelável|Cor transparente que escurece nas bordas.|Pinte por cima de outra cor para misturar.
Lápis carvão|Preto fosco e muito granulado.|Bom para sombra dramática e retrato.
Lápis dermatográfico|Traço grosso e ceroso.|Bom para marcar e fazer esboços fortes.
Lapiseira|Traço fino e uniforme.|Bom para esboço limpo.
Carvão|Traço largo e granulado.|Bom para manchas de sombra.
Giz pastel|Pó colorido sobre papel.|Passe em camadas.
Giz de cera|Cera com falhas do papel.|Pressione para cobrir mais.
Aquarela com borda|Aguada com a borda mais escura.|Pinte cada área num traço só.
Aquarela úmida|Mancha macia que se espalha.|Passe de novo para escurecer.
Óleo|Tinta com marcas de cerdas que puxa a cor de baixo.|Dê pinceladas curtas.
Guache|Tinta opaca e lisa.|Bom para cor chapada.
Pintura opaca|Pincel para pintar e misturar ao mesmo tempo.|Mais força, mais tinta.
Pincel seco|Cerdas com falhas.|Bom para madeira e tecido.
Sumi-ê|Pincel japonês de tinta.|Varie a força no mesmo gesto.
Macio|Névoa bem suave.|Bom para sombra e luz.
Forte|Névoa que cobre mais rápido.|Bom para fundo.
Spray|Pontinhos de tinta.|Segure para juntar mais.
Respingos|Gotas espalhadas.|Toque ou risque rápido.
Brilho (adicionar)|Clareia como luz.|Use cor viva sobre fundo escuro.
Retícula|Pontos de quadrinhos.|Risque a área de sombra.
Folhas|Carimba folhas com variação de cor.|Risque em volta dos galhos.
Capim|Carimba tufos de capim.|Risque na linha do chão.
Pétalas|Carimba pétalas soltas.|Risque pelo ar da cena.
Neve|Carimba flocos.|Risque sobre fundo escuro.
Nuvens|Carimba nuvem macia.|Risque em círculos.
Estrelas|Carimba estrelas.|Risque no céu.
Corações|Carimba corações.|Risque onde quiser.
Cintilar|Carimba brilhos.|Toque nos pontos de luz.
Corrente|Desenha elos ao longo do traço.|Risque devagar.
Renda|Desenha renda ao longo do traço.|Risque na barra da roupa.
Hachura|Linhas paralelas de sombra.|Pinte a área da sombra.
Hachura cruzada|Linhas cruzadas de sombra.|Pinte a área mais escura.
Esboço em teia|Liga traços próximos com fios.|Risque várias vezes no mesmo lugar.
Dura|Borracha de borda nítida.|Passe por cima.
Macia|Borracha de borda suave.|Bom para clarear aos poucos.
Amassável|Clareia sem apagar tudo, como limpa-tipos.|Passe de leve sobre o lápis.
Desfocar cor|Mistura as cores vizinhas.|Passe na divisa entre duas cores.
Dedo|Arrasta a tinta como um dedo.|Puxe na direção desejada.
Espátula|Arrasta tinta com marcas.|Puxe em gestos curtos.
Desfoque|Tira o foco da área.|Passe mais vezes para desfocar mais.
Nitidez|Deixa a área mais definida.|Passe poucas vezes.
Clarear|Clareia o que já está pintado.|Passe onde a luz bate.
Escurecer|Escurece o que já está pintado.|Passe onde há sombra.
Saturar|Deixa a cor mais viva.|Passe por cima.
Clonar|Copia um pedaço do desenho para outro lugar.|Segure um dedo parado na origem e depois pinte no destino.
Empurrar|Puxa o desenho junto com a caneta.|Use pincel grande e arraste curto.
Inflar|Aumenta o que está sob o pincel.|Deixe a caneta parada em cima.
Contrair|Diminui o que está sob o pincel.|Deixe a caneta parada em cima.
Girar ↺|Torce para a esquerda.|Deixe a caneta parada em cima.
Girar ↻|Torce para a direita.|Deixe a caneta parada em cima.
Mover camada|Muda a camada de lugar.|Arraste.
Escala e rotação|Aumenta, diminui e gira.|Arraste os cantos para o tamanho e a alça de cima para girar.
Distorcer (perspectiva)|Puxa cada canto separado.|Arraste os quatro cantos.
Malha|Deforma por uma grade de pontos.|Arraste cada ponto da grade.
Retângulo|Forma de quatro lados. No painel de cores, é o seletor retangular.|Arraste de um canto ao outro.
Elipse|Forma oval ou redonda.|Arraste de um canto ao outro.
Círculo|Seletor de cor em círculo, com barra de brilho.|Arraste a bolinha.
Laço|Contorno livre.|Contorne a área com a caneta. Ela fecha sozinha.
Polígono|Contorno de linhas retas.|Toque em cada canto e termine tocando no primeiro.
Tirar seleção|Volta a valer o desenho inteiro.|Toque uma vez.
Difusão da borda|Suaviza a borda da seleção.|Arraste para aumentar.
Área contígua|Pega só a região encostada no toque.|Toque dentro da área.
Cor em toda a tela|Pega a cor em todo o desenho.|Toque na cor.
Tolerância|Quanto a cor pode variar e ainda ser incluída.|Aumente se ficar faltando borda.
Fechar vãos|Ignora buraquinhos no contorno.|Aumente se a tinta vazar.
Expandir|Aumenta a área em alguns pixels.|Arraste. Valor negativo encolhe.
Expandir sob a linha|A tinta entra um pouco embaixo do contorno, sem falha branca.|1 ou 2 px costuma bastar.
Referência|Quais camadas o app olha para achar o contorno.|Escolha “Camadas de referência” se o traço está em outra camada.
Balde|Preenche a área tocada.|Toque dentro do contorno.
Envolver e preencher|Preenche todas as áreas fechadas de uma região.|Contorne várias áreas de uma vez.
Desenhar|Só contorno, só preenchimento ou os dois.|Toque e escolha.
Proporção|Mantém a figura regular, como quadrado e círculo.|Toque e escolha.
Lados / pontas|Quantos lados ou pontas a figura tem.|Arraste.
Canto|Quanto o canto é arredondado.|Arraste.
Linha|Linha reta.|Arraste do começo ao fim.
Curva|Linha curva.|Arraste a linha e depois puxe o meio.
Retângulo arredondado|Retângulo com cantos redondos.|Arraste de um canto ao outro.
Polígono regular|Triângulo, pentágono, hexágono e outros.|Escolha os lados e arraste.
Estrela|Estrela com quantas pontas quiser.|Escolha as pontas e arraste.
Polilinha|Várias retas ligadas.|Toque em cada canto e conclua no aviso da tela.
Linear|As cores passam em linha reta.|Risque do começo ao fim.
Radial|As cores saem do centro em círculo.|Risque do centro para fora.
Cônico|As cores giram em volta do centro.|Risque a partir do centro.
Refletido|Vai e volta, igual dos dois lados.|Risque do meio para fora.
Espiral|As cores giram em espiral.|Risque a partir do centro.
Quadrado|As cores saem do centro em quadrado.|Risque do centro para fora.
Repetir|Repete as cores depois do fim do risco.|Ligue e faça um risco curto.
Criar gradiente|Começa um gradiente seu.|Toque e depois mude as cores na barra.
Barra do gradiente|As cores do gradiente em ordem.|Toque na barra para criar uma cor, arraste a bolinha para mover.
Gradiente pronto|Um gradiente salvo.|Toque para usar e editar.
Opacidade do ponto|Transparência da cor escolhida na barra.|Escolha uma bolinha e arraste.
Escolher a cor do ponto|Muda a cor da bolinha escolhida.|Toque e use o seletor ou o código.
Usar a cor principal|Põe a cor principal na bolinha escolhida.|Toque uma vez.
Inverter|Troca a ordem das cores.|Toque uma vez.
Remover ponto|Tira a cor escolhida do gradiente.|Escolha a bolinha antes.
Excluir gradiente|Apaga este gradiente da lista.|Toque uma vez.
Dividir a página|Cria os quadros da página de uma vez.|Escolha linhas e colunas.
Quadro retangular|Quadro reto.|Arraste de um canto ao outro.
Quadro livre|Quadro com cantos onde você quiser.|Toque em cada canto.
Espessura|Grossura da linha.|Arraste.
Rabicho|A pontinha que aponta para quem fala.|Escolha com ou sem.
Arredondado|Balão retangular de canto redondo.|Arraste na tela.
Pensamento|Balão em nuvem.|Arraste na tela.
Grito|Balão pontudo.|Arraste na tela.
Reta|Régua de uma linha.|Arraste os dois pontos e desenhe perto.
Linhas paralelas|Todos os traços saem na mesma direção.|Ajuste a direção pelos dois pontos.
Linhas radiais|Todos os traços vão para um ponto.|Arraste o ponto de fuga.
Círculos concêntricos|Traços em círculo em volta de um ponto.|Arraste o centro.
Perspectiva 1 ponto|Guia de perspectiva de frente.|Arraste o ponto para o horizonte.
Perspectiva 2 pontos|Guia de perspectiva de canto.|Arraste os dois pontos para o horizonte.
Perspectiva 3 pontos|Perspectiva vista de cima ou de baixo.|Arraste os três pontos.
Atrair o traço|Liga ou desliga a força da régua.|Toque para mudar.
Remover régua|Tira a régua do desenho.|Toque uma vez.
Apagar até o cruzamento|Apaga a sobra da linha até onde ela cruza outra.|Toque na sobra.
Apagar traço inteiro|Apaga a linha toda.|Toque nela.
Engrossar traço|Deixa a linha mais grossa.|Toque nela, mais de uma vez se precisar.
Afinar traço|Deixa a linha mais fina.|Toque nela, mais de uma vez se precisar.
Recolorir traço|Passa a linha para a cor principal.|Escolha a cor e toque na linha.
Simplificar traço|Alisa a linha.|Toque nela.
Raio de toque|Distância para o toque achar a linha.|Aumente se estiver difícil acertar.
Cor visível|Pega a cor como aparece na tela.|Toque na cor.
Camada atual|Pega a cor só da camada em uso.|Toque na cor.
Mover tela|Arrasta a tela.|Arraste com a caneta ou o dedo.
Girar tela|Gira a tela.|Arraste em círculo.
Lupa|Aproxima e afasta.|Arraste para cima ou para baixo.
Salvar|Grava o desenho agora.|O app também salva sozinho.
Renomear|Muda o nome.|Digite e confirme.
Importar pincéis|Traz pincéis do Clip Studio Paint com ponta, textura e ajustes.|Escolha um ou mais arquivos .sut, ou um .zip com vários. Eles ficam em Pincéis importados.
Importar imagem|Põe uma foto ou imagem do tablet numa camada nova.|Escolha o arquivo, arraste as alças para ajustar o tamanho e toque em Aplicar.
Exportar|Gera PNG, JPG, WebP, PSD, ORA ou GIF.|Escolha o formato e onde salvar.
Recortar|Tira a seleção e guarda para colar.|Selecione antes.
Copiar|Guarda uma cópia da seleção ou da camada.|Selecione antes.
Colar|Põe a cópia numa camada nova.|Toque uma vez.
Limpar camada ou seleção|Apaga tudo da camada ou só a seleção.|Dá para desfazer.
Preencher com a cor principal|Pinta a camada ou a seleção inteira.|Escolha a cor antes.
Deformar por malha|Deforma por uma grade de pontos.|Arraste os pontos e toque em Aplicar.
Tamanho da imagem|Aumenta ou diminui o desenho todo.|Digite a nova medida.
Tamanho da tela|Dá mais ou menos espaço em volta, sem mudar o desenho.|Digite a nova medida.
Cortar pela seleção|Deixa só a área selecionada.|Selecione antes.
Girar 90° à direita|Gira o desenho todo.|Toque uma vez.
Girar 90° à esquerda|Gira o desenho todo.|Toque uma vez.
Espelhar na horizontal|Inverte o desenho da esquerda para a direita.|Isso muda o desenho. Só para conferir, use Espelhar visão.
Espelhar na vertical|Vira o desenho de cabeça para baixo.|Isso muda o desenho.
Cor do papel|Cor de fundo do desenho.|Escolha Transparente para exportar sem fundo.
Dividir em quadros de mangá|Cria os quadros da página de uma vez.|Escolha linhas e colunas.
Nova camada de pintura|Cria uma folha transparente.|Toque uma vez.
Nova camada de cor sólida|Uma camada toda de uma cor.|Mude a cor em Propriedades.
Nova camada de ajuste|Muda as cores do que está embaixo sem estragar o original.|Escolha o ajuste e mova os valores.
Nova pasta de animação|Cada camada dentro dela vira um quadro.|Crie e desenhe quadro a quadro.
Mesclar visíveis|Junta todas as camadas que aparecem.|Dá para desfazer.
Achatar tudo|Junta o desenho numa camada só.|Dá para desfazer.
Copiar visível para nova camada|Faz uma camada com tudo que aparece.|As outras continuam iguais.
Rasterizar|Transforma vetor, máscara e efeitos em pintura comum.|Dá para desfazer.
Selecionar tudo|Seleciona o desenho inteiro.|Toque uma vez.
Seleção/Inverter|Troca o que está selecionado pelo que não está.|Toque uma vez.
Expandir ou contrair|Aumenta ou diminui a seleção.|Digite os pixels. Negativo diminui.
Suavizar borda|Deixa a borda da seleção gradual.|Digite os pixels.
Só o contorno|Seleciona só uma faixa na borda.|Digite a largura.
Selecionar o conteúdo da camada|Seleciona tudo que está pintado na camada.|Toque uma vez.
Criar máscara da seleção|Mostra só o que está selecionado, sem apagar o resto.|Selecione antes.
Tamanho real (100%)|Cada ponto do desenho vira um ponto da tela.|Toque uma vez.
Aproximar|Dobra o zoom da tela.|Toque uma ou mais vezes. Com dois dedos você aproxima no lugar que quiser.
Zoom liso|De perto, mistura os pontos vizinhos em vez de mostrar quadradinhos. Não altera o desenho.|Toque para ligar ou desligar. Desligue para fazer pixel art ou ver cada ponto.
Qualidade do desenho|Escolhe quantos pontos o desenho tem. Com mais pontos, o traço feito de longe continua nítido quando você aproxima.|Toque e escolha. Mais qualidade usa mais memória e deixa o arquivo maior.
Qualidade|Troca a quantidade de pontos do desenho. Os pincéis continuam do mesmo tamanho.|Toque para aplicar. O que já foi desenhado é ampliado e os traços novos nascem nítidos. Dá para desfazer.
Pontos do desenho|Qualidade dos desenhos novos: quanto maior, mais nítido fica de perto.|Toque e escolha. Alta serve para quase tudo. Máxima pesa mais no tablet.
PNG menor|Salva a imagem no tamanho escolhido ao criar o desenho.|Use para mandar por mensagem ou pôr na internet.
Zerar rotação|Endireita a tela.|Toque uma vez.
Girar visão 15°|Gira a tela um pouco.|Toque quantas vezes quiser. O desenho não muda.
Grade|Linhas de apoio sobre o desenho.|Escolha a distância. A grade não é exportada.
Tema de cores|Muda as cores do app.|Escolha um dos temas.
Pressão e calibração|Ajusta a caneta para a força da sua mão.|Toque em “Calibrar com a minha mão”.
Desenhar com o dedo|Define se o dedo desenha ou só move a tela.|No automático, o dedo para de desenhar quando a caneta é usada.
Firmeza do sensor|Tira o tremor da tela em traços lentos, sem atrasar os rápidos.|Comece com a leve. Use a forte se a linha lenta sair ondulada.
Sem firmeza|O traço puro da caneta, sem nenhum ajuste.|Toque uma vez. Dá para voltar quando quiser.
Firmeza leve|Tira só o tremor miúdo do sensor.|É a escolha de quem quer precisão.
Firmeza média|Firma mais os traços lentos.|Boa para contorno feito com calma.
Firmeza forte|Firma bastante os traços lentos.|Boa se a linha lenta sai ondulada.
Proteção ligada|A mão apoiada não atrapalha o desenho.|Toque uma vez.
Proteção desligada|Todo toque vale, mesmo com a caneta perto.|Toque uma vez.
Proteção contra a palma|Evita que a mão apoiada mova a tela, pegue cores ou desfaça.|Deixe ligada para desenhar com a mão na tela. Desligue se algum toque de dedo não for aceito.
Botões da caneta|Escolhe o que cada botão da caneta faz.|Toque na função e escolha outra. O padrão é borracha embaixo e conta-gotas em cima.
Fechar|Fecha esta janela.|Toque uma vez. Os ajustes já feitos ficam valendo.
Aplicar|Confirma a mudança que está na prévia.|Toque quando gostar do resultado.
Forma da ponta|O desenho do carimbo que forma o traço.|Toque e escolha uma ponta da lista.
Textura do papel|O grão que aparece dentro do traço.|Toque e escolha. Depois ajuste a força.
Seguir a direção do traço|A ponta gira junto com o movimento.|Ligue para pontas chatas, folhas e correntes.
Suavizar serrilhado|Deixa a borda do traço lisa.|Desligue só para pixel art.
Ajustes da ferramenta|Abre os ajustes da ferramenta em uso.|Toque uma vez.
Completar a linha ao soltar|O traço alcança a caneta quando você levanta a mão.|Desligue se a ponta final sair com um risco a mais.
Sem|Desliga o estabilizador.|Toque uma vez.
Leve|Tira só o tremor pequeno.|Bom para esboço.
Lineart|Linha firme com pouco atraso.|Bom para contorno.
Corda|A linha segue a caneta de longe.|Bom para curvas longas.
Máximo|Linha muito lisa e com atraso.|Desenhe devagar.
Camadas da lista|Uma camada do desenho.|Toque para desenhar nela. Segure e arraste para mudar a ordem.
Pincel do menu|Um pincel desta ferramenta.|Toque para usar. Segure para duplicar, renomear ou excluir.
Ajustes|Muda brilho, contraste, matiz e outras cores.|Escolha o filtro, mova as barras e aplique.
"""
}
