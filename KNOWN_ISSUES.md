# Erros conhecidos e itens não testados

Atualizado em 2026-12-31. Ordem de prioridade: orientação, sobrevivência, conteúdo, o resto.

## Orientação de blocos

Matriz de 292 estados orientáveis (redstone incluída) construída no jogo, no criativo: 292 certos; girada em 90 graus, 3076 de 3076 blocos, com uma porta aberta que agora é fechada no fim da obra.

- [x] A conferência só comparava 9 propriedades; agora todas as que o jogador define, com teste que falha se surgir uma nova.
- [x] Atraso do repetidor, modo do comparador, sensor de luz, bloco musical e alavanca ligada.
- [x] Velas, neve em camadas e similares com a quantidade certa.
- [x] Peça sem vizinho para apoiar (escada de cima solta, tronco deitado, funil, haste). A companheira clica no próprio espaço escolhendo a face, o que um jogador com cliente comum não faz.
- [x] Portão fechado, trilho e botão no teto.
- [ ] O `ai_end` acha a sala do portal seguindo os olhos (testado a 250 blocos). Com água no caminho ele tapa e continua descendo, mas no mundo testado a escavação ainda esgotou o limite de degraus antes de chegar à sala; nesse caso informa a posição. Ele entrou no End no teste com a sala acessível.
- [ ] Sem escudo, o companheiro morre contra três esqueletos, mesmo tentando recuar. O `ai_gear` não sai procurando minério longe: usa o que está no inventário, em baús e por perto.
- [ ] Sem obsidiana nem picareta de diamante, o portal é feito com dois baldes, água e uma fonte de lava a até 32 blocos.
- [ ] Caçar blazes é perigoso: contra 6 de uma vez o companheiro recua ferido sem a vara, e antes dessa proteção morreu contra 4. Creepers ainda explodem de vez em quando durante a caça. A caça só enxerga presas a até 32 blocos.
- [ ] A matriz não foi repetida em sobrevivência.
- [ ] Circuitos ligados durante a obra: pistões e outros podem se mexer antes do fim; nenhuma porta de pistão ou computador real foi testado.
- [ ] Para a água dentro de bloco o companheiro reabastece o balde em água próxima (até 32 blocos) com pelo menos 2 fontes vizinhas, a partir do miolo. Se essa água não se renovar, ficam buracos nela: no mundo de teste ela não se renovou.
- [x] Trepadeiras, líquen e sculk em várias faces, água e lava são copiados. Sculk e resina não foram testados no jogo. Trepadeiras podem crescer depois de colocadas.
- [ ] O texto do bloco de comando é copiado (criativo, dono com cheats), mas o companheiro não consegue colocar o bloco em si: o jogo só permite a operadores. Coloque-o antes e peça a obra.
- [ ] De placas só é copiado o texto puro: formatação dentro da linha e ações de clique ficam de fora.
- [ ] Padrões de estandarte precisam de um tear, mas são aplicados no estandarte já colocado, sem abrir o menu do tear; no máximo 6 camadas.

- [ ] Estandartes por desenho ou foto são aproximações: só existem os padrões do jogo, com 6 camadas na sobrevivência. Desenhos com detalhe fino podem sair bem diferentes; quando se sabe o padrão (caveira, por exemplo), pedir os padrões direto dá resultado melhor.
- [ ] A conversão de fotos compara formas de áreas de cor: serve para bandeiras, logotipos e desenhos chapados. Fotografias com muitos tons não foram testadas. Nos testes, cruz fora do centro (Suécia), folha (Canadá), faixas repetidas (Grécia) e diagonais sobrepostas (Reino Unido) saíram incompletas.
- [ ] Na sobrevivência, padrões como caveira e creeper exigem o item do padrão no inventário ou num baú conhecido.

- [ ] `ai_search` enxerga blocos dentro de um raio de 4 chunks mesmo enterrados e só minera até o soterrado com `dig`.
- [x] A busca voando passa pelos pontos sem pousar: 400 blocos gastaram 24 foguetes e 132 de durabilidade (antes 54 e 241).
- [ ] `ai_sleep`: a noite só passa se o dono também dormir; monstros por perto impedem. Não testado com o dono acordado.
- [ ] `ai_light` só considera a luz de blocos e uma faixa de 6 blocos acima e abaixo; testado em terreno plano.
- [ ] A busca de material (`ai_make` e obras) anda até 256 blocos só atrás de madeira e blocos. Animais, monstros e plantações maduras são usados apenas num raio de 24 a 32 blocos. Caça testada só com ovelhas.

## Sobrevivência

- [x] Porta de pistão pequena (alavanca, pó, repetidor, dois pistões aderentes) copiada e funcionando, em criativo e sobrevivência.
- [x] Pó de redstone em "ponto" era copiado como "cruz".
- [x] Circuito de 31x7 (63 blocos: repetidores, comparador, observador, tochas, pistões) copiado com estado idêntico, ligado e desligado.
- [ ] Portas de pistão grandes e computadores seguem sem teste.
- [ ] Ela não coloca bloco onde o jogador está parado, e o aviso diz só "no support or not placeable".
- [x] Topo de telhado alto: ela faz uma ponte de terra a partir do andaime (casa de 441 de 441 em sobrevivência).
- [x] Defende-se de monstros próximos enquanto constrói (testado com um zumbi; creeper não testado; ignora mobs neutros).
- [x] Recolhe a bancada que usou.
- [x] Não fica mais presa tentando consertar uma porta que só precisava de um clique.
- [x] Instinto: revida quem a ataca a até 8 blocos (nunca jogadores) e foge de creeper a até 9 (testado com zumbi e creeper). Sem arma, o revide é com a mão.
- [x] Sobe e desce escadas de mão.

## Interações

- [x] Testados no jogo: ver TESTING.md.
- [x] Voo desvia de morros, muros e árvores e pousa em chão seco; montarias contornam muros, água e lava.
- [ ] Voo pode pousar a até uns 60 blocos do alvo quando não acha lugar seguro mais perto.
- [ ] Voo testado em uma semente de mundo; sem tempestade.
- [x] Cavalo e camelo atravessam água a nado (0.37.1).
- [ ] Porco não nada e para na margem.
- [ ] Montaria sem saída desce até 8 blocos e pode levar um pouco de dano.
- [ ] Montarias não pulam vãos.
- [ ] Carrinho de mina segue os trilhos e não desvia.
- [ ] Barco e happy ghast são movidos pelo companheiro a velocidade fixa.
- [ ] Lhama não pode ser guiada (regra do jogo).
- [x] Desde a 0.71.0 o voo no Nether exige resistência ao fogo (efeito ou poção no inventário). Sem ela é recusado, a menos que se peça `risky`; os riscos abaixo valem para esse caso e para quando o efeito acaba no ar.
- [ ] **Voo no Nether ainda pode matar o companheiro**: em 16 rotas, 1 morte antes e 0 depois do retorno sobre lava (0.60.0), com menos pousos perto do alvo (11 contra 13). 16 rotas são poucas para garantir que acabou. Leve um totem da imortalidade e não use com itens que não pode perder.
- [ ] Ao rodar em círculos para pousar, o companheiro ainda gasta a reserva de foguetes e pode ficar sem nenhum sobre a lava.
- [ ] Na lava sem foguetes, o companheiro morre se a margem estiver a mais de poucos blocos.
- [ ] Sob teto, o voo não decola com 12 foguetes ou menos (reserva para pousar e sair da lava).
- [x] Cama e âncora de renascimento que explodiriam são recusadas. Poção de resistência ao fogo é bebida na lava e voando no Nether, mas ela precisa ter a poção; o voo no Nether não foi testado.

## Não testado no jogo

- [x] Retomar a obra depois de fechar o jogo normalmente (inventário preservado). Se o jogo cair, vale o último salvamento do Minecraft.
- [x] Casa de 441 blocos em sobrevivência: 437 colocados.
- [ ] Casa grande e variada em sobrevivência.
- [ ] Construir no portal do Nether e em lugar salvo.
- [ ] Arquivo `.nbt` real e `.litematic` feito pela Litematica.
- [ ] Construção por foto com um agente externo.
- [ ] Vaso com flor em sobrevivência.
- [ ] `/ia aprender` e painel com mouse e teclado reais.

## Falta implementar

- [x] Conteúdo de baús e barris, quadros e suportes de armadura na cópia. Em sobrevivência só usa o que o companheiro carrega; itens encantados ou usados perdem a identidade (copia pelo tipo).
- [ ] Animais e pinturas não são copiados (não dá para escolher a pintura nem criar o animal jogando).
- [ ] Cópia de paredes de terra, pedra ou areia sem informar a área.
- [ ] Outros blocos sem item (portais, fogo, neve em pó) não são copiados. Lava em sobrevivência precisa de um balde por bloco, no inventário ou em baú.
- [ ] `.mcstructure` (Bedrock) é convertido só nos nomes comuns e nas propriedades de orientação; conteúdo de baús e placas fica de fora, e não foi testado com arquivo exportado pelo Bedrock. `.schematic` antigo testado no jogo com um arquivo feito para o teste.
- [x] Cortador de pedra, mesa de ferraria e poções (`ai_brew`, até 3 por vez). Acabamentos de armadura na ferraria não são feitos, e os ingredientes das poções vêm do inventário, de baús conhecidos ou de receitas.
- [x] Guardar em baú que ainda não tem o item (`ai_store` usa o baú conhecido mais próximo para itens empilháveis; tochas, flechas, baldes e afins ficam com ele).
- [ ] Cercado (`ai_pen`): só de madeira, até 16x16, testado 5x5 em terreno plano e num degrau de 2 blocos (podem sobrar buracos sem preencher). Encostas grandes não testadas. Condução (`ai_herd`) testada até uns 35 blocos; um animal distante pode ficar para uma segunda chamada.
- [x] Plantação testada no jogo (`crops.py`): todas as culturas do `ai_field`, replantio, enxada, baús de sementes, pão e papel. Abóbora cresceu e foi colhida com crescimento acelerado.
- Instincts: crouching at a ledge does not stop a strong knockback, healing the owner needs a splash potion, and a failed idle chore is only retried after 5 minutes.
- Nether stems are not replanted after felling.
- `ai_totem` is not reliable in a real woodland mansion: the companion often dies there or backs off without the totem. It can break blocks, climb on placed blocks and take fall damage on the way, and gives up after 8 minutes of hunting. After two deaths in a row it stops going back for its items.
- `ai_totem` with an ominous bottle starts a raid and fights it; it brought the totem back in one of the last two full raids and needs normal or hard difficulty.
- `ai_stairs` needs a pickaxe and blocks; it plugs water and lava with blocks.
- `ai_quests` reads quest texts and advancements but the companion cannot claim quest rewards or operate mod machines screens.
- `ai_build` often cannot place a block next to the companion on uneven sand.
- `ai_village` looks for a bell within 1024 blocks.
