# TestMCP

[![Baixar](https://img.shields.io/badge/Baixar-0.85.0%20(.jar)-2ea44f?style=for-the-badge&logo=github)](https://github.com/fhfelipefh/TestMCP/releases/download/v0.85.0/testmcp-0.85.0.jar)
[![CurseForge](https://img.shields.io/curseforge/dt/1904159?style=for-the-badge&logo=curseforge&label=CurseForge&color=f16436)](https://www.curseforge.com/minecraft/mc-mods/testmcp)
[![Releases](https://img.shields.io/badge/Releases-todas%20as%20vers%C3%B5es-blue?style=for-the-badge&logo=github)](https://github.com/fhfelipefh/TestMCP/releases)

[![CI](https://github.com/fhfelipefh/TestMCP/actions/workflows/ci.yml/badge.svg)](https://github.com/fhfelipefh/TestMCP/actions/workflows/ci.yml)
[![Minecraft](https://img.shields.io/badge/Minecraft-26.3%20Fabric-blue)](https://fabricmc.net/)
[![Licença](https://img.shields.io/badge/licen%C3%A7a-CC0--1.0-lightgrey)](LICENSE)

Um companheiro de IA para o **Minecraft 26.3** (Fabric, Java 25). Você pede em português, inglês ou espanhol, e ele joga junto como um segundo jogador. O mod é só do cliente e abre um servidor MCP local, ao qual você conecta o seu agente (Claude Code, por exemplo). Ele também serve para testar mods.

*English: a client-side Fabric mod that runs a local MCP server, so your AI agent can play alongside you as a second player and playtest mods.*

> Muitos servidores multiplayer proíbem automação. Confira as regras antes de usar.

<table>
<tr><td align="center"><img src="docs/gifs/build.gif" width="260" alt="Constrói"><br>Constrói</td><td align="center"><img src="docs/gifs/farm.gif" width="260" alt="Colhe e replanta"><br>Colhe e replanta</td><td align="center"><img src="docs/gifs/bow.gif" width="260" alt="Luta com arco"><br>Luta com arco</td></tr>
<tr><td align="center"><img src="docs/gifs/mine.gif" width="260" alt="Minera"><br>Minera</td><td align="center"><img src="docs/gifs/pen.gif" width="260" alt="Faz cercados"><br>Faz cercados</td><td align="center"><img src="docs/gifs/portal.gif" width="260" alt="Abre o portal do Nether"><br>Abre o portal do Nether</td></tr>
</table>

<details>
<summary><b>Ver mais 30 demonstrações</b></summary>

<table>
<tr><td align="center"><img src="docs/gifs/walk.gif" width="260" alt="Andar"><br>Andar</td><td align="center"><img src="docs/gifs/follow.gif" width="260" alt="Seguir"><br>Seguir</td><td align="center"><img src="docs/gifs/collect.gif" width="260" alt="Coletar"><br>Coletar</td></tr>
<tr><td align="center"><img src="docs/gifs/fell.gif" width="260" alt="Derrubar árvores"><br>Derrubar árvores</td><td align="center"><img src="docs/gifs/fly.gif" width="260" alt="Voar"><br>Voar</td><td align="center"><img src="docs/gifs/ride.gif" width="260" alt="Cavalgar"><br>Cavalgar</td></tr>
<tr><td align="center"><img src="docs/gifs/craft.gif" width="260" alt="Fabricar"><br>Fabricar</td><td align="center"><img src="docs/gifs/gear.gif" width="260" alt="Equipar-se"><br>Equipar-se</td><td align="center"><img src="docs/gifs/brew.gif" width="260" alt="Poções"><br>Poções</td></tr>
<tr><td align="center"><img src="docs/gifs/enchant.gif" width="260" alt="Encantar"><br>Encantar</td><td align="center"><img src="docs/gifs/repair.gif" width="260" alt="Consertar"><br>Consertar</td><td align="center"><img src="docs/gifs/store.gif" width="260" alt="Guardar"><br>Guardar</td></tr>
<tr><td align="center"><img src="docs/gifs/trade.gif" width="260" alt="Negociar"><br>Negociar</td><td align="center"><img src="docs/gifs/field.gif" width="260" alt="Preparar a roça"><br>Preparar a roça</td><td align="center"><img src="docs/gifs/herd.gif" width="260" alt="Levar animais"><br>Levar animais</td></tr>
<tr><td align="center"><img src="docs/gifs/breed.gif" width="260" alt="Reproduzir"><br>Reproduzir</td><td align="center"><img src="docs/gifs/fish.gif" width="260" alt="Pescar"><br>Pescar</td><td align="center"><img src="docs/gifs/banner.gif" width="260" alt="Estandarte"><br>Estandarte</td></tr>
<tr><td align="center"><img src="docs/gifs/level.gif" width="260" alt="Nivelar"><br>Nivelar</td><td align="center"><img src="docs/gifs/light.gif" width="260" alt="Iluminar"><br>Iluminar</td><td align="center"><img src="docs/gifs/sleep.gif" width="260" alt="Dormir"><br>Dormir</td></tr>
<tr><td align="center"><img src="docs/gifs/shelter.gif" width="260" alt="Abrigo"><br>Abrigo</td><td align="center"><img src="docs/gifs/shield.gif" width="260" alt="Escudo"><br>Escudo</td><td align="center"><img src="docs/gifs/bucket.gif" width="260" alt="Balde"><br>Balde</td></tr>
<tr><td align="center"><img src="docs/gifs/end.gif" width="260" alt="Portal do End"><br>Portal do End</td><td align="center"></td><td align="center"></td></tr>
<tr><td align="center"><img src="docs/gifs/shear.gif" width="260" alt="Tosquiar"><br>Tosquiar</td><td align="center"><img src="docs/gifs/milk.gif" width="260" alt="Ordenhar"><br>Ordenhar</td><td align="center"><img src="docs/gifs/tame.gif" width="260" alt="Domesticar"><br>Domesticar</td></tr>
<tr><td align="center"><img src="docs/gifs/horse.gif" width="260" alt="Domar cavalo"><br>Domar cavalo</td><td align="center"><img src="docs/gifs/night.gif" width="260" alt="Noite"><br>Noite</td><td></td></tr>
</table>

</details>

## Começar

1. Instale Fabric Loader 0.19+ e Fabric API para Minecraft 26.3, com Java 25.
2. Baixe pelo [CurseForge](https://www.curseforge.com/minecraft/mc-mods/testmcp) (app: busque **TestMCP**) ou pegue o `.jar` em [Releases](https://github.com/fhfelipefh/TestMCP/releases) e ponha em `mods`.
3. No jogo, aperte **F9**, ligue **Jogador IA** e use o botão que copia o comando do cliente MCP:

```bash
claude mcp add --transport http testmcp http://127.0.0.1:25599/mcp --header "Authorization: Bearer SEU_TOKEN"
```

4. Diga ao agente `fique atendendo meus pedidos no TestMCP` e, no jogo, digite `/ia faça uma casa`.

Outros clientes usam MCP Streamable HTTP na mesma URL e com o mesmo cabeçalho. Porta e permissões ficam em `config/testmcp/testmcp.json`.

## O que ele faz

| Pedido | O que acontece |
| --- | --- |
| `/ia fabrique uma picareta de ferro` | Busca em baús, corta, minera, funde e fabrica |
| `/ia construa casa` | Constrói um `.litematic`, `.schem` ou `.nbt`, buscando o material |
| `/ia gere um schematic da minha casa` | Copia a construção para refazer em outro lugar |
| `/ia guarde tudo` | Leva cada item ao baú que já o tem |
| `/ia vigie a base` | Patrulha os lugares salvos e luta contra monstros |
| `/ia aprender <nome>` ... `/ia pronto` | Aprende vendo você e repete sem gastar tokens |
| `/ia todo amanhecer colha a fazenda` | Roda a rotina no horário |

Rotinas e reflexos ("se aparecer um zumbi, mate e me traga a carne") rodam dentro do jogo, sem consultar o agente. `/ia salvar` transforma o último pedido em rotina, `/testmcp panel` as gerencia, `/testmcp tokens` mostra o consumo e `/testmcp export` as compartilha. Em sobrevivência ele usa só o que tem ou encontra.

## Instintos

Ele age sozinho, sem você pedir. `/testmcp instincts off` desliga todos; `/testmcp instincts <nome> off` desliga um só, e `/testmcp instincts list` mostra os nomes.

| Quando | O que faz |
| --- | --- |
| Perigo | foge quase morto, cercado ou de creeper; revida; escapa da lava |
| Fogo, água, blocos | apaga o fogo, sobe para respirar, sai de blocos e da neve fofa |
| Corpo | come, toma maçã dourada, bebe leite contra veneno, veste armadura e segura totem ou escudo |
| Você | ataca quem te bate e joga poção de cura |
| Parado | dorme ou se abriga à noite, agacha em beiradas, guarda o excesso, repõe ferramentas, busca comida e acende tochas |

<table>
<tr><td align="center"><img src="docs/gifs/fire.gif" width="260" alt="Apagando o fogo"><br>Apagando o fogo</td><td align="center"><img src="docs/gifs/outnumbered.gif" width="260" alt="Saindo do cerco"><br>Saindo do cerco</td><td align="center"><img src="docs/gifs/night.gif" width="260" alt="Abrigo à noite"><br>Abrigo à noite</td></tr>
</table>

## Segurança

- O servidor escuta somente em **127.0.0.1** e exige um **token** gerado localmente.
- **F8** pausa o agente. Seu teclado ou mouse também o interrompem.
- Chat, capturas, notas, modo ajuda e o jogador IA ficam desligados até você permitir. Há modo somente leitura.
- `op`, `deop` e `publish` são recusados, e jogadores nunca são alvo.
- O mod não baixa nem executa código. O que o agente lê vai para o cliente MCP que você escolheu.

## Testar mods

Cada cenário roda num mundo plano descartável (`testmcp-scratch-*`) e gera relatório HTML, JSON e JUnit. O seu mundo não é alterado.

```
/testmcp run vanilla-smoke
/testmcp recipetests <mod>
```

Cenários próprios vão em `config/testmcp/scenarios/*.json`:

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

<details>
<summary><b>Todas as ferramentas MCP</b></summary>

| Grupo | Ferramentas |
| --- | --- |
| Perceber | `get_state` `get_nearby_blocks` `get_entities` `get_inventory` `get_events` `get_screen` |
| Jogar como você | `move` `walk_to` `look` `stop` `mine` `attack` `use` `select_hotbar` `drop_item` `open_inventory` `click_slot` `respawn` |
| Telas, chat, captura | `gui_click` `gui_type` `gui_key` `close_screen` `send_chat` `run_command` `screenshot` |
| Memória | `remember` `recall` `forget` `show_message` |
| Companheiro: básico | `ai_spawn` `ai_despawn` `ai_status` `ai_look_around` `ai_goto` `ai_follow` `ai_stop` `ai_use` `ai_menu` `ai_sign` `ai_leave` `wait_for_request` `reply_request` |
| Companheiro: recursos | `ai_search` `ai_collect` `ai_break` `ai_fell` `ai_mine` `ai_make` `ai_craft` `ai_brew` `ai_enchant` `ai_repair` `ai_gear` `ai_container` `ai_store` `ai_give` `ai_sell` `ai_buy` `ai_fill_bucket` `ai_memory_find` |
| Fazenda e base | `ai_farm` `ai_field` `ai_breed` `ai_fish` `ai_shear` `ai_milk` `ai_tame` `ai_pen` `ai_herd` `ai_level` `ai_light` `ai_sleep` `ai_shelter` `ai_guard` `ai_attack` `ai_build` |
| Viagem | `ai_drive` `ai_fly` `ai_portal` `ai_portal_build` `ai_fortress` `ai_village` `ai_totem` `ai_stairs` `ai_end` `ai_place_set` `ai_place_list` |
| Construções | `ai_blueprint_list` `ai_blueprint_info` `ai_blueprint_build` `ai_blueprint_resume` `ai_blueprint_check` `ai_blueprint_export` `ai_blueprint_capture` `ai_blueprint_save` `ai_house_list` `ai_house_rename` `ai_house_delete` `get_reference_image` `ai_banner_design` |
| Rotinas | `ai_trigger_set` `ai_trigger_list` `ai_trigger_run` `ai_trigger_remove` `ai_trigger_export` `ai_trigger_import` `ai_book` `ai_command_block` |
| Mods e testes | `list_mods` `learn_mod` `ai_quests` `search_items` `item_info` `list_scenarios` `run_scenario` `get_scenario_status` `generate_recipe_tests` `compare_runs` `fuzz` `scan_localization` |

</details>

## Limites conhecidos

- Voo no Nether é arriscado; ele exige resistência ao fogo.
- `ai_end` acha a fortaleza, mas pode não conseguir cavar até o portal.
- Não funciona em servidor de terceiros.

Detalhes em [KNOWN_ISSUES.md](KNOWN_ISSUES.md), cobertura de testes em [TESTING.md](TESTING.md) e histórico em [CHANGELOG.md](CHANGELOG.md).

## Desenvolvimento

```bash
./gradlew test build
./gradlew runClient
```

Licença [CC0-1.0](LICENSE).
