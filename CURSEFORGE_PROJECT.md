# TestMCP

**TestMCP** é um mod de cliente para **Minecraft 26.3** (Fabric / Java 25) que abre um servidor MCP (Model Context Protocol) local, para um agente de IA jogar como um jogador normal e testar mods. O objetivo é ser uma boa camada de teste dentro de um mod MCP de jogador.

*TestMCP is a client-side Fabric mod for Minecraft 26.3 that runs a local MCP server so an AI agent can play as a normal player and playtest mods with declarative scenarios, pass/fail reports, screenshots, performance baselines and seeded fuzzing.*

> **Aviso:** muitos servidores multiplayer proíbem automação nas regras deles. Você é responsável por respeitá-las.

![Instalação no jogo](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/screenshots/setup-pt-br.png)

![Cenário com o SandStorm](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/screenshots/sandstorm-beacon-scenario.png)

## Tudo o que o mod faz

### Percepção / Perception (leitura)
`get_state`, `get_nearby_blocks`, `get_entities`, `get_inventory`, `get_events`, `get_screen`

### Ação como jogador / Player actions
`move`, `walk_to`, `look`, `stop`, `mine`, `attack`, `use` (usar/colocar item, interagir), `select_hotbar`, `drop_item`, `open_inventory`, `click_slot`, `respawn`

### GUI (inclusive de mods)
`gui_click`, `gui_type`, `gui_key`, `close_screen`

### Chat, comandos, captura / Chat, commands, capture
`send_chat` (consentimento CHAT), `run_command`, `screenshot` (consentimento SCREENSHOT)

### Memória e ajuda / Memory and help
`remember`, `recall`, `forget` (consentimento MEMORY), `show_message` (consentimento ASSIST). As notas ficam só no seu computador, persistem entre sessões e aparecem marcadas no mundo com partículas.

### Jogador próprio da IA / AI companion (consentimento COMPANION)
A IA entra no seu mundo (single player ou LAN aberta por você) como um segundo jogador, `IA_TestMCP`, com corpo e inventário próprios.
`ai_spawn`, `ai_despawn`, `ai_status`, `ai_look_around`, `ai_goto`, `ai_follow`, `ai_stop`, `ai_break`, `ai_collect`, `ai_build`, `ai_craft`, `ai_give`, `ai_use`, `ai_container`, `ai_attack`, `wait_for_request`, `reply_request`

Para pedir coisas: libere **Jogador IA** na tela F9, diga ao seu agente `fique atendendo meus pedidos no TestMCP` e, no jogo, digite `/ia faça uma casa`.

No modo sobrevivência ela usa só o que tem no inventário; no criativo os blocos são repostos. Ela não dá dano de queda, não usa fornalha sozinha e não funciona em servidor de terceiros.

### Aprender mods / Learning mods
`list_mods`, `learn_mod`, `search_items`, `item_info`

### Teste / Testing
`list_scenarios`, `run_scenario`, `get_scenario_status`, `compare_runs`, `fuzz`, `scan_localization`

Também: comandos `/testmcp setup|pause|note|notes|forget|scenarios|run|compare`, teclas F8 e F9, criação e exclusão de mundos descartáveis `testmcp-scratch-*`, fechamento do mundo single player atual para rodar um cenário, relatórios HTML/JSON/JUnit em `testmcp/reports`, leitura do fim de `logs/latest.log` em falhas.

## Segurança e privacidade

- O **jogador IA** fica desligado até você liberar na tela F9. F8 para as ações dele. Ele só existe em mundos hospedados pelo seu próprio jogo, e os pedidos `/ia` são enviados ao cliente MCP que você escolheu.
- O servidor escuta **somente em 127.0.0.1** e exige um **token** gerado localmente (`config/testmcp/token`).
- **F8** pausa e retoma o controle do agente. **F9** abre a tela de instalação e permissões.
- Teclado, clique ou rolagem do jogador interrompem a ação do agente e bloqueiam novas por 5 s.
- Modo somente leitura.
- Chat, capturas de tela, notas e modo ajuda ficam **desligados** até o jogador permitir na tela. O agente não consegue operar essa tela, o chat, links, nem as opções de LAN e de regras do mundo.
- Comandos usam a permissão real do jogador. `op`, `deop`, `publish` e os comandos do próprio mod são recusados.
- Só enxerga o que o cliente recebeu: nenhum chunk não carregado é revelado.
- Não baixa código, não executa código arbitrário, não tem código ofuscado e não envia dados para lugar nenhum. O que o agente lê vai para o cliente MCP que **você** escolheu, e esse cliente pode enviar a um provedor de IA.

## Idiomas / Languages
English (en_us), Português do Brasil (pt_br) e Español (es_es). A interface segue o idioma configurado no Minecraft; outros idiomas usam inglês.

## Requisitos
Fabric Loader 0.19+, Fabric API, Minecraft 26.3, Java 25. Não é compatível com versões legadas como Minecraft 1.21.4.

## Links
Código e bugs: https://github.com/fhfelipefh/TestMCP

---

## Notas de publicação (não colar na página)
- Categorias sugeridas: Utility & QoL, Miscellaneous. Ambiente: Client. Loader: Fabric. Versão: 26.3. Java 25. Licença: CC0.
- Imagem: capturas em `docs/screenshots/`.
- Changelog por versão: `CHANGELOG.md`.
- Projeto criado no CurseForge (ID 1904159), 0.1.0 enviado pela página. Próximas versões saem pelo workflow **Publish**.
