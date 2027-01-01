# TestMCP

[![Baixar](https://img.shields.io/badge/Baixar-0.71.0%20(.jar)-2ea44f?style=for-the-badge&logo=github)](https://github.com/fhfelipefh/TestMCP/releases/download/v0.71.0/testmcp-0.71.0.jar)
[![CurseForge](https://img.shields.io/curseforge/dt/1904159?style=for-the-badge&logo=curseforge&label=CurseForge&color=f16436)](https://www.curseforge.com/minecraft/mc-mods/testmcp)
[![Releases](https://img.shields.io/badge/Releases-todas%20as%20vers%C3%B5es-blue?style=for-the-badge&logo=github)](https://github.com/fhfelipefh/TestMCP/releases)

[![CI](https://github.com/fhfelipefh/TestMCP/actions/workflows/ci.yml/badge.svg)](https://github.com/fhfelipefh/TestMCP/actions/workflows/ci.yml)
[![Minecraft](https://img.shields.io/badge/Minecraft-26.3%20Fabric-blue)](https://fabricmc.net/)
[![Licença](https://img.shields.io/badge/licen%C3%A7a-CC0--1.0-lightgrey)](LICENSE)

Mod para **Minecraft 26.3 (Fabric / Java 25)**, somente cliente, que abre um servidor MCP local dentro do jogo: um agente de IA percebe o mundo e joga como um jogador normal, ganha um jogador próprio no seu mundo para atender pedidos como "faça uma casa", aprende os mods instalados e testa mods com cenários declarativos.

*English: client-side Fabric mod exposing a local, token-protected MCP server so AI agents can play as a normal player, control their own companion player, learn installed mods and run declarative playtest scenarios. In-game UI ships in English, pt-BR and Spanish, following the Minecraft language.*

> Muitos servidores multiplayer proíbem automação. Confira as regras antes de usar.

O mod não traz uma IA embutida: você conecta o agente que quiser (por exemplo, o Claude Code), e ele precisa ficar aberto enquanto joga.

## Peça e a IA faz

1. Entre em um mundo single player, aperte **F9** e ligue **Jogador IA**.
2. Conecte o cliente MCP (veja abaixo).
3. No agente, diga: `fique atendendo meus pedidos no TestMCP`.
4. No jogo, digite `/ia faça uma casa`.

## Veja funcionando / See it working

Gravado no jogo por `scripts/ingame/gifs.py`, num mundo de teste plano. / Recorded in game in a flat test world.

### Andar, coletar e minerar

| Andar desviando | Seguir você |
| :---: | :---: |
| ![Andar desviando](docs/gifs/walk.gif) | ![Seguir você](docs/gifs/follow.gif) |

| Coletar blocos | Derrubar árvores |
| :---: | :---: |
| ![Coletar blocos](docs/gifs/collect.gif) | ![Derrubar árvores](docs/gifs/fell.gif) |

| Minerar | Voar com élitros |
| :---: | :---: |
| ![Minerar](docs/gifs/mine.gif) | ![Voar com élitros](docs/gifs/fly.gif) |

| Cavalgar |
| :---: |
| ![Cavalgar](docs/gifs/ride.gif) |

### Fabricar e equipar

| Fabricar | Equipar-se |
| :---: | :---: |
| ![Fabricar](docs/gifs/craft.gif) | ![Equipar-se](docs/gifs/gear.gif) |

| Fazer poções | Encantar |
| :---: | :---: |
| ![Fazer poções](docs/gifs/brew.gif) | ![Encantar](docs/gifs/enchant.gif) |

| Consertar na bigorna | Guardar no baú |
| :---: | :---: |
| ![Consertar na bigorna](docs/gifs/repair.gif) | ![Guardar no baú](docs/gifs/store.gif) |

| Negociar com aldeão |
| :---: |
| ![Negociar com aldeão](docs/gifs/trade.gif) |

### Fazenda e animais

| Preparar a roça | Colher e replantar |
| :---: | :---: |
| ![Preparar a roça](docs/gifs/field.gif) | ![Colher e replantar](docs/gifs/farm.gif) |

| Fazer cercado | Levar animais |
| :---: | :---: |
| ![Fazer cercado](docs/gifs/pen.gif) | ![Levar animais](docs/gifs/herd.gif) |

| Reproduzir | Pescar |
| :---: | :---: |
| ![Reproduzir](docs/gifs/breed.gif) | ![Pescar](docs/gifs/fish.gif) |

### Construir e cuidar da base

| Construir | Desenhar estandarte |
| :---: | :---: |
| ![Construir](docs/gifs/build.gif) | ![Desenhar estandarte](docs/gifs/banner.gif) |

| Nivelar o terreno | Iluminar |
| :---: | :---: |
| ![Nivelar o terreno](docs/gifs/level.gif) | ![Iluminar](docs/gifs/light.gif) |

| Dormir | Abrigar-se |
| :---: | :---: |
| ![Dormir](docs/gifs/sleep.gif) | ![Abrigar-se](docs/gifs/shelter.gif) |

### Combate e dimensões

| Arco | Espada e escudo |
| :---: | :---: |
| ![Arco](docs/gifs/bow.gif) | ![Espada e escudo](docs/gifs/shield.gif) |

| Encher o balde | Portal do Nether |
| :---: | :---: |
| ![Encher o balde](docs/gifs/bucket.gif) | ![Portal do Nether](docs/gifs/portal.gif) |

| Portal do End |
| :---: |
| ![Portal do End](docs/gifs/end.gif) |

## Instalação

### Baixar / Download

- **CurseForge:** [curseforge.com/minecraft/mc-mods/testmcp](https://www.curseforge.com/minecraft/mc-mods/testmcp). No app do CurseForge, abra o seu perfil Fabric 26.3, procure por **TestMCP** e instale. / In the CurseForge app, open your Fabric 26.3 profile, search for **TestMCP** and install it.
- **GitHub:** o `.jar` de cada versão está em [Releases](https://github.com/fhfelipefh/TestMCP/releases).

### Instalar / Install

1. Fabric Loader 0.19+ e Fabric API para Minecraft 26.3, com Java 25.
2. Se baixou o `.jar` manualmente, coloque-o na pasta `mods`.
3. No jogo, aperte **F9** (ou `/testmcp setup`), copie a configuração e use **Testar conexão**.

## Cliente MCP

Claude Code (o botão da tela copia o comando já com o token):

```bash
claude mcp add --transport http testmcp http://127.0.0.1:25599/mcp --header "Authorization: Bearer SEU_TOKEN"
```

Cliente genérico (MCP Streamable HTTP):

```json
{"mcpServers": {"testmcp": {"type": "http", "url": "http://127.0.0.1:25599/mcp", "headers": {"Authorization": "Bearer SEU_TOKEN"}}}}
```

A porta e as permissões ficam em `config/testmcp/testmcp.json`.

## Segurança

- O servidor escuta **somente em 127.0.0.1** e exige um **token** gerado localmente (`config/testmcp/token`).
- **F8** pausa e retoma o controle do agente. **F9** abre a tela de instalação e permissões.
- Teclado, clique ou rolagem do jogador interrompem a ação do agente e bloqueiam novas por 5 s.
- Modo somente leitura.
- Chat, capturas de tela, notas e modo ajuda ficam **desligados** até o jogador permitir na tela. O agente não consegue operar essa tela, o chat, links, nem as opções de LAN e de regras do mundo.
- Comandos usam a permissão real do jogador. `op`, `deop`, `publish` e os comandos do próprio mod são recusados.
- Só enxerga o que o cliente recebeu: nenhum chunk não carregado é revelado.
- Não baixa código, não executa código arbitrário, não tem código ofuscado e não envia dados para lugar nenhum. O que o agente lê vai para o cliente MCP que **você** escolheu, e esse cliente pode enviar a um provedor de IA.

## Ferramentas

### Percepção / Perception (leitura)
`get_state`, `get_nearby_blocks`, `get_entities`, `get_inventory`, `get_events`, `get_screen`

### Ação como jogador / Player actions
`move`, `walk_to`, `look`, `stop`, `mine`, `attack`, `use` (usar/colocar item, interagir), `select_hotbar`, `drop_item`, `open_inventory`, `click_slot`, `respawn`

### GUI (inclusive de mods)
`gui_click`, `gui_type`, `gui_key`, `close_screen`

### Chat, comandos, captura / Chat, commands, capture
`send_chat` (consentimento CHAT), `run_command`, `screenshot` (consentimento SCREENSHOT)

### Memória e ajuda / Memory and help
`remember`, `recall`, `forget` (consentimento MEMORY), `show_message` (consentimento ASSIST)

As notas ficam em `testmcp/notes.json`, persistem entre sessões e aparecem no mundo como partículas, com o texto ao chegar perto. Você também pode usar `/testmcp note <texto>`, `/testmcp notes` e `/testmcp forget <id>`.

![Nota marcada no mundo](docs/screenshots/note-marker.png)

### Jogador próprio da IA / AI companion (consentimento COMPANION)
A IA entra no seu mundo (single player ou LAN aberta por você) como um segundo jogador, `IA_TestMCP`, com corpo e inventário próprios.
`ai_spawn`, `ai_despawn`, `ai_status`, `ai_look_around`, `ai_goto`, `ai_follow`, `ai_stop`, `ai_break`, `ai_collect`, `ai_build`, `ai_craft`, `ai_give`, `ai_use`, `ai_menu`, `ai_sign`, `ai_leave`, `ai_drive`, `ai_fly`, `ai_book`, `ai_command_block`, `ai_container`, `ai_attack`, `ai_fell`, `ai_mine`, `ai_portal`, `ai_portal_build`, `ai_gear`, `ai_shelter`, `ai_enchant`, `ai_repair`, `ai_sell`, `ai_buy`, `ai_fortress`, `ai_end`, `ai_fill_bucket`, `wait_for_request`, `reply_request`

Para pedir coisas: libere **Jogador IA** na tela F9, diga ao seu agente `fique atendendo meus pedidos no TestMCP` e, no jogo, digite `/ia faça uma casa`.

![Casa construída pela IA a partir de um pedido no jogo](docs/screenshots/ai-house.png)

No modo sobrevivência ela usa só o que tem no inventário; no criativo os blocos são repostos. Ela não recebe dano de queda e não funciona em servidor de terceiros.

### Gatilhos / Triggers (consentimento COMPANION)
`ai_trigger_set`, `ai_trigger_list`, `ai_trigger_remove`, `ai_trigger_run`

#### Gastar menos tokens / Spend fewer tokens
- **Rotinas por frase:** `"when": {"type": "command", "phrases": ["pegue {n} madeiras"]}` faz `/ia pegue 14 madeiras` rodar no próprio jogo, sem acordar a IA. `{n}` preenche passos com `"count": "{n}"`.
- **Vários passos:** `do` aceita `fell`, `mine`, `collect`, `craft`, `portal`, `fill_bucket`, `deposit` e os demais, até 10 passos.
- **Um toque só:** `ai_trigger_run` executa uma rotina salva com uma chamada.
- **Respostas curtas:** `wait_for_request` já traz vida, fome, posições e rotinas; `ai_trigger_list` usa uma linha por rotina.
- **Menos ferramentas:** conecte em `http://127.0.0.1:<porta>/mcp/companion` para carregar só as ferramentas de companhia.
- **Medidor:** `/testmcp tokens` mostra o consumo estimado e quantas rotinas rodaram sem IA.

Reagir pela IA é lento e gasta tokens. Com um gatilho ela pensa uma vez e o mod executa sozinho, mesmo com o agente desconectado. Peça, por exemplo: `/ia se aparecer um zumbi, mate com a espada de ferro, pegue a carne e me entregue`.

```json
{
  "name": "cacador",
  "when": {"type": "entity_visible", "target": "minecraft:zombie", "radius": 16},
  "do": [
    {"action": "equip", "item": "minecraft:iron_sword"},
    {"action": "attack"},
    {"action": "collect_drops", "item": "minecraft:rotten_flesh"},
    {"action": "give_owner", "item": "minecraft:rotten_flesh"}
  ]
}
```

- Condições: `entity_visible`, `health_below`, `food_below`, `item_below`, `inventory_full`, `night`, `owner_far`, `owner_health_below`, `owner_hurt`.
- Ações: `equip`, `attack`, `collect_drops`, `give_owner`, `eat`, `flee`, `goto_owner`, `goto`, `deposit`, `say`, `heal_owner` (precisa de poção de cura arremessável).
- Para proteger você: `"when": {"type": "entity_visible", "target": "hostile", "around": "owner"}` com `"cooldown_seconds": 0`.
- O gatilho pausa a tarefa atual e ela continua depois. `priority` decide qual interrompe qual e `cooldown_seconds` evita repetição.
- São apenas dados: nenhum código é executado. F8, somente leitura e retirar a permissão param tudo, e jogadores nunca são alvo.
- No jogo: `/testmcp triggers` lista e `/testmcp untrigger <nome>` apaga.

Exemplos de pedidos já testados em jogo: `/ia se eu perder vida, jogue uma poção de cura em mim`, `/ia mate os inimigos ao meu redor enquanto eu minero`, `/ia pegue 14 madeiras e me entregue`, `/ia minere um ferro`, `/ia traga um balde de lava do nether e ponha na fornalha`. Mods podem trocar receitas (o SandStorm, por exemplo, exige um Núcleo de Dados Antigo para as picaretas).

#### Ensinar sem gastar (0.8.0)
- Depois de a IA atender um pedido, digite `/ia salvar`: vira rotina, e o número vira `{n}`.
- Sinônimos funcionam ("me arruma 10 madeiras"). Se houver dúvida, o jogo pergunta; responda `/ia sim` ou `/ia nao`.
- Se uma rotina falhar, a IA recebe só o passo que falhou.

#### Sobrevivência (0.9.0)
- Ela come, usa maçã dourada quando ferida, foge quando está quase morrendo e veste a melhor armadura que tiver.
- Se morrer, volta ao seu lado e vai buscar os itens. Desligue com `/testmcp instincts off`.

#### Parâmetros, lugares e condições (0.10.0)
- `/testmcp place bau` olhando para o baú salva o lugar; `ai_place_set` e `ai_place_list` fazem o mesmo pela IA.
- Frases: `guarde {n} {item} no {place}`; o item pode ser dito pelo nome do jogo.
- Passos com `"if"` (só se) e `"while"` (repita enquanto).

#### Memória e painel (0.11.0)
- Ela lembra o que há nos baús que você ou ela abriram: `/ia onde tem ferro` responde sem IA (`ai_memory_find`).
- `/testmcp panel` abre a tela de rotinas: testar, apagar e ligar instintos.

#### Fazenda, pesca e animais (0.12.0)
- `ai_farm` colhe o que está maduro e replanta; `ai_breed` alimenta casais; `ai_fish` pesca. Também são passos de rotina (`farm`, `breed`, `fish`).

#### Validação do SandStorm (0.13.0)
- `/testmcp run sandstorm-recipes` confere, sem IA, as receitas que usam o Núcleo de Dados Antigo e se o núcleo quebrado solta loot.
- A asserção `{"type": "recipe", "item": ..., "ingredients": [...]}` serve para qualquer mod.

#### Menos limitações (0.14.0)
- A fazenda ara terra perto de água quando a IA tem enxada e sementes.
- Depois de morrer no Nether, ela busca os itens pelo portal mais próximo.
- A gravação guarda quebrar e usar blocos; frases com `{item}` e `{place}` aceitam sinônimos.

### Testes de receita / Recipe tests

- `/testmcp recipetests <mod>` (ou a ferramenta `generate_recipe_tests`) cria um cenário com todas as receitas atuais do mod. Depois de mexer no mod, `/testmcp run <mod>-recipes-all` mostra o que quebrou.
- `/testmcp recipetests <mod>` (or `generate_recipe_tests`) writes a scenario with every current recipe of the mod. After changing the mod, `/testmcp run <mod>-recipes-all` shows what broke.

### Compartilhar rotinas / Sharing routines

- `/testmcp export <arquivo>` grava as rotinas em `config/testmcp/routines`; `/testmcp import <arquivo>` carrega em outro mundo. Ferramentas: `ai_trigger_export`, `ai_trigger_import`.
- `/testmcp export <file>` writes the routines to `config/testmcp/routines`; `/testmcp import <file>` loads them in another world. Tools: `ai_trigger_export`, `ai_trigger_import`.

### Fabricar buscando o que falta / Make anything

- `/ia fabrique uma picareta de ferro`: a IA pega nos baús, corta árvores, minera, funde e fabrica o que faltar. Ferramenta: `ai_make`; nas rotinas, a ação `make`.
- `/ia craft iron_pickaxe`: the AI takes from chests, chops, mines, smelts and crafts whatever is missing. Tool: `ai_make`; in routines, the `make` action.

### Gravação completa / Full recording

- `/ia salvar` agora guarda também construir (relativo a onde você está), atacar (vira `hunt`) e seguir.
- `/ia save` now also keeps building (relative to where you stand), attacking (as `hunt`) and following.

### Aprender vendo você / Learn by watching

- `/ia aprender <nome>`, faça a tarefa, `/ia pronto`. Cortar, minerar, colher, colocar blocos, baús, alavancas, portas, mobs mortos e itens fabricados viram uma rotina, sem IA. `/ia cancelar` desiste.
- `/ia learn <name>`, play the task, `/ia done`. Your actions become a routine, with no AI. `/ia cancel` gives up.

### Guardar tudo / Store everything

- `/ia guarde tudo`: cada item vai para o baú que já tem aquele item. Ferramentas, armaduras e comida ficam. Ferramenta: `ai_store`; nas rotinas, `store`.
- `/ia store everything`: each item goes to the chest that already holds it. Tools, armor and food stay. Tool: `ai_store`; routine action `store`.

### Rotinas com horário / Schedules

- `/ia todo amanhecer colha a fazenda`, `/ia toda noite ...`, `/ia a cada 10 minutos guarde tudo`. Usa uma rotina já salva ou o "guarde tudo". Condições `at_time` e `every_minutes`.
- `/ia every morning <routine>`, `/ia every 10 minutes store everything`. Conditions `at_time` and `every_minutes`.

### Vigia da base / Base guard

- Marque pontos com `/testmcp place porta` e diga `/ia vigie a base`: a IA patrulha, avisa e luta contra mobs hostis. `/ia pare` encerra. Ferramenta: `ai_guard`; nas rotinas, `guard`.
- Mark spots with `/testmcp place door` and say `/ia guard the base`: it patrols, warns and fights hostiles. `/ia stop` ends it. Tool: `ai_guard`; routine action `guard`.

### Construções / Blueprints

- Coloque arquivos `.litematic`, `.schem` ou `.nbt` em `config/testmcp/blueprints` e diga `/ia materiais casa`: a IA lista o material e o que falta. Ferramentas: `ai_blueprint_list`, `ai_blueprint_info`.
- Put `.litematic`, `.schem` or `.nbt` files in `config/testmcp/blueprints` and say `/ia materials house`: it lists the materials and what is missing.

- `/ia construa casa` (onde você está), `/ia construa casa 10 blocos na minha frente`, `... no portal do nether`, `... em 10 64 -20`. Com `planifique o solo e construa casa`, mostra o contorno e espera `/ia sim`. Ferramenta: `ai_blueprint_build`.
- `/ia build house`, `/ia flatten the ground and build house 20 blocks north`.

- A obra busca o material nos baús e fabrica o que der, sobe em um andaime de terra, avisa o progresso e pausa quando falta algo. `/ia continuar` retoma, mesmo depois de fechar o jogo (`ai_blueprint_resume`).
- The build fetches its own materials, climbs a dirt scaffold, reports progress, pauses when something is missing and resumes with `/ia continue`.

- `/ia confira casa` diz o que falta, está errado, sobra ou está virado. `/ia exporte minha_casa x1 y1 z1 x2 y2 z2` salva a área como `.litematic`. Ferramentas: `ai_blueprint_check`, `ai_blueprint_export`.
- `/ia check house` reports missing, wrong, extra and turned blocks. `/ia export my_house x1 y1 z1 x2 y2 z2` saves the area as a `.litematic`.

- Construção a partir de foto: coloque a imagem em `config/testmcp/references` e diga `/ia construa a imagem casa.png`, ou anexe a foto no chat do agente. A I.A. desenha o projeto (`get_reference_image`, `ai_blueprint_save`) e constrói. É uma estimativa: a foto não mostra fundos nem interior.
- Build from a picture: put it in `config/testmcp/references` or attach it in your agent's chat.
- Estandarte a partir de desenho ou foto: peça `um estandarte preto com uma caveira branca` ou coloque a imagem em `config/testmcp/references`. A I.A. usa `ai_banner_design`, mostra a prévia e constrói. O estandarte só aceita os padrões do jogo (6 camadas na sobrevivência), então fotos saem aproximadas. Fotos são convertidas sem gastar tokens: a imagem é dividida em áreas de cor e o formato de cada área é comparado com os padrões. Funciona melhor com logotipos, bandeiras e desenhos de poucas cores.
- Banner from a drawing or picture (`ai_banner_design`): the agent previews the closest banner Minecraft allows, then builds it.
- Os arquivos da pasta `schematics` do Litematica também são lidos. / Files in the Litematica `schematics` folder are read too.

- Copiar uma construção: fique ao lado da sua casa e diga `/ia gere um schematic da minha casa e reconstrua igual nas coordenadas 100,-60,200`. As coordenadas são o centro da camada mais baixa. Blocos de terreno (terra, pedra, areia) e árvores não são copiados.
- Copy a building (`ai_blueprint_capture`): stand next to your house and type `/ia make a schematic of my house and rebuild the same at 100,-60,200`. Terrain and trees are not copied.

- Várias casas com nome: `/ia salve esta casa como praia`, `/ia minhas casas`, `/ia construa a casa praia em 100,-60,200`. Sem nome, elas são numeradas.
- Named houses (`ai_blueprint_capture`, `ai_house_list`): `/ia save this house as lake`, `/ia list my houses`, `/ia build casa lake at 100,-60,200`.

- Apagar e renomear casas: `/ia apague a casa praia`, `/ia renomeie a casa praia para lago`. A casa apagada fica guardada em `config/testmcp/blueprints/apagadas`.
- Delete and rename (`ai_house_delete`, `ai_house_rename`): `/ia delete house beach`, `/ia rename house beach to lake`.

- Orientação de blocos: repetidores, comparadores, pistões, observadores, funis, trilhos, placas e outros saem na mesma posição do projeto. Ver `KNOWN_ISSUES.md`.
- Registro dos testes automatizados e no jogo, ferramenta por ferramenta: ver `TESTING.md`.
- Block orientation now matches the blueprint, redstone components included.

- Portas e repetidores voltam à posição do projeto também quando a obra pausa.
- Doors and repeaters are restored when a build pauses too.

- Pó de redstone em "ponto" é copiado como ponto, não como cruz.
- A redstone dust dot stays a dot when copied.

- Alcança o topo de telhados altos, se defende enquanto constrói, recolhe a bancada e não trava mais em portas.
- Reaches high roofs, fights back while building, picks up its table and no longer hangs on doors.

- Sobe e desce escadas e interage com itens, entidades e menus (`ai_use`, `ai_menu`, `ai_sign`, `ai_leave`).
- Climbs ladders and works items, entities and screens (`ai_use`, `ai_menu`, `ai_sign`, `ai_leave`).

- Dirige barco, cavalo e carrinho, voa com élitros, escreve livros, usa sinalizador e blocos de comando (`ai_drive`, `ai_fly`, `ai_book`, `ai_command_block`). Testes em `TESTING.md`.
- Drives boats, horses and minecarts, flies with elytra, writes books, sets beacons and command blocks (`ai_drive`, `ai_fly`, `ai_book`, `ai_command_block`). Tests in `TESTING.md`.

### Voo e montarias / Flight and mounts

`ai_fly` e `ai_drive` recebem só o destino. A pilotagem roda dentro do jogo, a cada tick, sem voltar ao agente e sem gastar tokens.

- Voo: mede o terreno à frente, ganha altitude antes de morros, sonda um leque de direções para contornar obstáculos, procura chão seco e plano perto do alvo e pousa nele. Na água, nada até a margem antes de decolar.
- Montarias: planejam a rota em volta de muros, barrancos, água e lava (refeita a cada segundo), com a altura livre de cada animal. Barco segue só pela água; happy ghast sobe acima do que há à frente.
- Carrinho de mina segue os trilhos e não desvia.

`ai_fly` and `ai_drive` only take the destination; steering runs in game every tick, with no round trip to the agent.

- Voo e montarias desviam de obstáculos sozinhos, dentro do jogo, sem consultar o agente. Testado em mundo normal (ver `TESTING.md`).
- Flight and mounts avoid obstacles by themselves, in game, without asking the agent. Tested in a normal world (see `TESTING.md`).

- Cavalos e camelos agora nadam quando contornar é longe demais. / Horses and camels now swim when going around is too long.

- Nether e End: strider anda sobre lava e o voo volta se o destino é vazio. No Nether o voo ainda é perigoso: o companheiro pode morrer. / Nether and End: strider walks over lava and flights turn back from the void. Nether flight is still dangerous: the companion can die.

- Voo no Nether bem mais confiável: rota 3D pelas cavernas. / Much more reliable Nether flight with a 3D route through the caverns.

- Abre espaço para decolar quebrando só blocos naturais. / Breaks only natural blocks to make room to take off.

- Voo no Nether com menos mortes (4 em 80 rotas de teste; antes 5 em 40): guarda foguetes, sai da lava e pousa antes de a elytra quebrar. / Fewer Nether flight deaths (4 in 80 test routes, down from 5 in 40): keeps spare rockets, climbs out of lava and lands before the elytra breaks.

- Na 0.42.0 o foguete só dispara com 12 blocos livres à frente. / In 0.42.0 a rocket only fires with 12 clear blocks ahead.

- Na 0.43.0 o voo no Nether que não se aproxima do destino desiste em 40 s e gasta menos foguetes. / In 0.43.0 a Nether flight that stops closing in gives up after 40 s and uses fewer rockets.

- A cópia de construções mantém texto de placas, padrões de estandarte e água dentro de blocos; na sobrevivência gasta corantes, tinta, favo e um balde de água por bloco. / Copies keep sign text, banner patterns and waterlogged blocks; survival spends dyes, glow ink, honeycomb and one water bucket per block.

- Na 0.45.0 um balde vazio basta para a água (ele reabastece em água próxima), os estandartes exigem um tear e obras pausadas também são decoradas. / In 0.45.0 one empty bucket is enough, banners need a loom and paused buildings are decorated too.

- Na 0.46.0 a I.A. cria estandartes a partir de um pedido, desenho ou foto (`ai_banner_design`) e o companheiro monta. / In 0.46.0 the agent designs banners from a request, drawing or picture and the companion builds them.

- Desde a 0.46.1 a I.A. olha a foto e escolhe os padrões do estandarte. / Since 0.46.1 the agent looks at the picture and picks the banner patterns.

- Na 0.47.0 fotos viram estandarte só com matemática, comparando o formato de cada área de cor com os padrões. / In 0.47.0 pictures become banners with maths alone, by matching the shape of each colour area.

- `ai_search`: o companheiro sai andando em espiral (até 1024 blocos) até achar um bloco ou criatura e vai até lá, sem gastar tokens. / The companion walks a growing spiral until it finds a block or creature, spending no tokens.

- `ai_sleep` dorme na cama próxima ou na que leva; `ai_light` espalha tochas; `ai_make` procura madeira ou minério longe; `ai_search` usa montaria ou elytra e lembra onde achou. / Sleeping, lighting, crafting that goes looking for materials, and a search that rides, flies and remembers.

**0.50.0**: a obra busca sozinha o material que falta e volta; `ai_search` com `dig` cava até o bloco enterrado; voar gasta menos da metade dos foguetes. / Buildings fetch missing materials, `ai_search` can dig to buried blocks, flying searches use fewer than half the rockets.

**0.51.0**: a cópia leva trepadeiras, líquen, água, lava e o texto de blocos de comando. / Copies now carry vines, lichen, water, lava and command block text.

**0.52.0**: a cópia leva o conteúdo de baús e barris, quadros e suportes de armadura. Em sobrevivência, só com itens que o companheiro carrega. / Copies keep container contents, item frames and armor stands.

**0.53.0**: lê também `.schematic` antigo e `.mcstructure` (Bedrock, cobertura parcial). / Also reads old `.schematic` and Bedrock `.mcstructure` files.

**0.54.0**: `ai_brew` prepara poções; `ai_make` usa cortador de pedra e mesa de ferraria. / Potion brewing, stonecutter and smithing table.

`ai_brew`

**0.55.0**: o bot se defende, foge de creeper, recusa cama que explode e usa poção de resistência ao fogo. / Self defence, creeper escape, no exploding beds, fire resistance potions.

**0.56.0**: o bot caça para conseguir couro, lã, penas, carne, linha e ossos, e colhe flores, cogumelos, cacto e abóbora. / Hunts for materials and gathers plants.

**0.57.0**: fazenda completa: `ai_farm` colhe, replanta e guarda sementes; `ai_level` aplana; `ai_pen` faz cercado; `ai_herd` leva animais. / Full farm: harvest, seed chest, pens and herding.

**0.58.0**: `ai_field` cria plantações do zero, e o nivelamento em terreno irregular não trava mais. / New fields from scratch, and levelling no longer hangs on rough ground.

**0.59.0**: `ai_make` colhe a plantação para fazer pão e papel; fungo do Nether no `ai_field`; baú de sementes extra. / Bread and paper from the farm.

**0.59.1**: o bot fabrica quantos baús de sementes precisar. / As many seed chests as needed.

**0.60.0**: segura o totem da imortalidade; volta para terra firme quando os foguetes acabam sobre a lava. / Holds a totem; turns back over lava.

**0.60.1**: ao chegar de porco, o bot desce e fica no lugar. / Gets off the pig on arrival.

**0.61.0**: constrói e acende o portal do Nether. / Builds and lights a nether portal.

**0.62.0**: caça blaze, enderman e creeper, peneira pederneira e faz o portal com água e lava. / Hunts for brewing and End materials; casts portals.

**0.63.0**: `ai_gear` monta espada, picareta, escudo e armadura; luta com escudo. / Gears up and fights with a shield.

**0.64.0**: o companheiro luta com arco. / Fights with a bow.

**0.65.0**: novo ai_shelter para passar a noite. / A shelter for the night.

**0.66.0**: novos ai_enchant e ai_repair. / Enchant and repair.

**0.67.0**: novos ai_sell e ai_buy com aldeões. / Villager trading.

**0.68.0**: novo ai_fortress. / Finds a nether fortress.

**0.69.0**: novo ai_end para chegar ao End. / Goes to the End.

**0.70.0**: GIFs de cada funcionalidade. / A GIF of each feature.

**0.71.0**: voo no Nether exige resistência ao fogo; versões estáveis. / Nether flight needs fire resistance; stable releases.

### Aprender mods / Learning mods
`list_mods`, `learn_mod`, `search_items`, `item_info`

### Teste / Testing
`list_scenarios`, `run_scenario`, `get_scenario_status`, `compare_runs`, `fuzz`, `scan_localization`

## Cenários

Cada cenário roda em um **mundo plano descartável novo** (`testmcp-scratch-*`, apagado no cenário seguinte). Seu mundo não é alterado; se você estiver em um mundo single player ele é salvo e fechado antes. Em multiplayer o cenário é recusado.

Rodar: `/testmcp run vanilla-smoke`, ou pela ferramenta `run_scenario` (id ou definição inline). Seus cenários vão em `config/testmcp/scenarios/*.json`.

```json
{
  "id": "meu-teste",
  "description": "Ouro colocado e macieira no inventário",
  "requires_mods": [],
  "seed": 1,
  "steps": [
    {"command": "setblock 0 -60 4 minecraft:gold_block"},
    {"wait_for": {"type": "block", "x": 0, "y": -60, "z": 4, "id": "minecraft:gold_block"}, "timeout_ticks": 100},
    {"action": "walk_to", "args": {"x": 0.5, "z": 2.5}},
    {"wait_ticks": 20},
    {"assert": {"type": "entity", "id": "minecraft:zombie", "max": 0}},
    {"screenshot": "final"}
  ]
}
```

Tipos de asserção: `block`, `entity` (`min`, `max`, `x`, `y`, `z`, `radius`), `inventory`, `chat` (`contains`), `event` (`event`: `screen` ou `chat`, `contains`), `screen` (`name`), `player_alive`. Todas aceitam `"negate": true`. Um passo `command` ou `action` que falha reprova o cenário, a menos que tenha `"allow_failure": true`.

Biblioteca incluída: `vanilla-smoke`, `vanilla-walk`, `sandstorm-exclusion-beacon`, `sandstorm-mob-parade`.

### Relatórios, comparação, performance, fuzzing, localização

- `testmcp/reports/<execução>/`: `report.html`, `report.json`, `junit.xml`, capturas e trecho do log na falha.
- Comparar versões: rode o mesmo cenário (mesma seed e câmera) nas duas e use `/testmcp compare <execucaoA> <execucaoB>`.
- Performance: FPS, tempo de tick e duração são comparados com `testmcp/baselines/<cenario>-<hash>.json` (um por versão dos passos, criado na primeira execução que passa; a primeira execução depois de abrir o jogo pode ter ruído de aquecimento); queda acima de 20% vira alerta.
- `fuzz` (`block`, `entity`, `gui`) é semeado: a mesma seed repete o caso.
- `scan_localization`: chaves faltando (atual, en_us, pt_br, es_es) e chaves cruas na tela aberta.

## Estado e próximos passos

As ações da IA são testadas no jogo por scripts em `scripts/ingame`; `TESTING.md` diz a cobertura de cada ferramenta e `KNOWN_ISSUES.md` o que ainda falha ou não foi testado. / In-game scripts test the companion; see `TESTING.md` and `KNOWN_ISSUES.md`.

Pendências principais / Main open points:

- Voo no Nether continua arriscado. / Nether flight is still risky.
- `ai_end` segue os olhos do Ender até a fortaleza, mas pode não conseguir cavar até a sala do portal. / May fail to dig down to the portal room.
- Casa grande em sobrevivência, construção por foto e arquivo feito pela Litematica ainda sem teste no jogo. / Big survival builds, picture builds and real Litematica files are untested.

## Divergências em relação ao SandStorm

- **Versão:** segue o SandStorm atual (26.3, só Fabric). NeoForge e 1.21.1 não são suportados.
- **Somente cliente:** o SandStorm roda nos dois lados; o TestMCP age como jogador e não registra conteúdo nem rede.
- **Sem Horizon/Rust** nem JEI.
- **Mixins:** `defaultRequire: 1` e sem refmap. Aqui uma injeção que falha deixaria a interrupção pelo jogador sem efeito, então é melhor o jogo acusar o erro.
- **Publicação:** o workflow de release é manual (`workflow_dispatch`); o do SandStorm publica a cada push em `main`.

## Desenvolvimento

```bash
./gradlew test
./gradlew build
./gradlew runClient
```

Licença CC0-1.0.

## Em jogo

![Tela de instalação](docs/screenshots/setup-pt-br.png)

![Cenário do farol do SandStorm](docs/screenshots/sandstorm-beacon-scenario.png)
