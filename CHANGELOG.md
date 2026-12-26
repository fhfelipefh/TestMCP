# Changelog - TestMCP

## [0.4.0] - 2026-12-25

- Jogador próprio da IA (`IA_TestMCP`) em mundo single player ou LAN, com consentimento na tela F9.
- Ferramentas `ai_*` para andar, seguir, quebrar, coletar, craftar, construir, usar blocos e containers.
- Pedidos no jogo com `/ia <pedido>`, lidos por `wait_for_request`.
- Aprendizado de mods com `list_mods`, `learn_mod`, `search_items` e `item_info`.
- Pathfinding A* também no `walk_to`.

## [0.3.0] - 2026-12-25

- Notas marcadas no mundo com partículas próprias do TestMCP e texto ao chegar perto.
- Nova ferramenta `forget`; `recall` devolve id, dimensão, data e autor.
- Comandos `/testmcp note`, `/testmcp notes` e `/testmcp forget`.
- O jogo avisa quando um cliente MCP conecta, e a tela F9 mostra qual e há quanto tempo foi o último pedido.

## [0.2.0] - 2026-12-25

- Interface em espanhol (es_es), além de inglês e pt-BR; o idioma segue o configurado no Minecraft.
- `scan_localization` também informa chaves faltando em es_es.
- Testes de arquitetura exigem pelo menos 3 idiomas, com as mesmas chaves e marcadores.
- Ícone novo.

## [0.1.0] - 2026-12-25

- Primeira versão: servidor MCP local com token, 34 ferramentas, consentimentos, pausa F8 e tela de instalação F9.
- Cenários em mundo descartável, relatórios, comparação visual, baseline de performance, fuzzing e varredura de localização.
- Pack de cenários do SandStorm. Interface em inglês e pt-BR.
