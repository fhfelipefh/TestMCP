# TestMCP

An AI companion for **Minecraft 26.3** (Fabric, Java 25). Ask in English, Portuguese or Spanish and it plays alongside you as a second player. The mod is client-side and runs a local MCP server that you connect your own AI agent to (Claude Code, for example). It also playtests mods.

> Many multiplayer servers forbid automation. Check their rules before using it. / Muitos servidores proíbem automação.

**Builds**

![Builds](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/gifs/build.gif)

**Harvests and replants**

![Harvests and replants](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/gifs/farm.gif)

**Fights with a bow**

![Fights with a bow](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/gifs/bow.gif)

**Mines**

![Mines](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/gifs/mine.gif)

**Builds animal pens**

![Builds animal pens](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/gifs/pen.gif)

**Opens a nether portal**

![Opens a nether portal](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/gifs/portal.gif)

[More demos on GitHub](https://github.com/fhfelipefh/TestMCP#readme)

## Getting started

1. Install Fabric Loader 0.19+ and Fabric API for Minecraft 26.3, with Java 25.
2. Install TestMCP.
3. In game press **F9**, turn on **AI player** and copy the command for your MCP client.
4. Tell your agent `keep serving my requests in TestMCP`, then type `/ia build me a house` in game.

## What it does

- Fetches, mines, smelts and crafts whatever you ask for.
- Builds `.litematic`, `.schem` and `.nbt` files, and copies your own buildings.
- Farms, raises animals, stores items, trades, brews, enchants and repairs.
- Fights hostile mobs, guards your base and travels by foot, mount or elytra.
- Learns routines by watching you and runs them in game without spending AI tokens.

It puts itself out when on fire, comes up for air, digs out of blocks drinks milk against poison, leaves powder snow, protects and heals you, retreats when outnumbered and, when idle, crouches at ledges, stores overflow, replaces worn tools, fetches food and places torches. Each instinct can be turned off on its own. When idle at night it sleeps or builds a shelter, and it replants the trees it fells. In survival it only uses what it carries or finds.

## Security and privacy

- Listens only on **127.0.0.1** and requires a locally generated **token**.
- **F8** pauses the agent; your own keyboard or mouse input also interrupts it.
- Chat, screenshots, notes, help mode and the AI player are off until you allow them. There is a read-only mode.
- `op`, `deop` and `publish` are refused, and players are never targeted.
- It downloads and runs no code. What the agent reads goes to the MCP client you chose.

## Known limits

- Nether flight is risky and needs fire resistance.
- `ai_end` finds the stronghold but may fail to dig to the portal.
- It does not work on third-party servers.

## MCP tools

- **Perception:** `get_state`, `get_nearby_blocks`, `get_entities`, `get_inventory`, `get_events`, `get_screen`
- **Player actions:** `move`, `walk_to`, `look`, `stop`, `mine`, `attack`, `use`, `select_hotbar`, `drop_item`, `open_inventory`, `click_slot`, `respawn`
- **Screens, chat, capture:** `gui_click`, `gui_type`, `gui_key`, `close_screen`, `send_chat`, `run_command`, `screenshot`
- **Memory:** `remember`, `recall`, `forget`, `show_message`
- **Companion basics:** `ai_spawn`, `ai_despawn`, `ai_status`, `ai_look_around`, `ai_goto`, `ai_follow`, `ai_stop`, `ai_use`, `ai_menu`, `ai_sign`, `ai_leave`, `wait_for_request`, `reply_request`
- **Companion resources:** `ai_search`, `ai_collect`, `ai_break`, `ai_fell`, `ai_mine`, `ai_make`, `ai_craft`, `ai_brew`, `ai_enchant`, `ai_repair`, `ai_gear`, `ai_container`, `ai_store`, `ai_give`, `ai_sell`, `ai_buy`, `ai_fill_bucket`, `ai_memory_find`
- **Farm and base:** `ai_farm`, `ai_field`, `ai_breed`, `ai_fish`, `ai_shear`, `ai_milk`, `ai_tame`, `ai_pen`, `ai_herd`, `ai_level`, `ai_light`, `ai_sleep`, `ai_shelter`, `ai_guard`, `ai_attack`, `ai_build`
- **Travel:** `ai_drive`, `ai_fly`, `ai_portal`, `ai_portal_build`, `ai_fortress`, `ai_village`, `ai_totem`, `ai_stairs`, `ai_end`, `ai_place_set`, `ai_place_list`
- **Buildings:** `ai_blueprint_list`, `ai_blueprint_info`, `ai_blueprint_build`, `ai_blueprint_resume`, `ai_blueprint_check`, `ai_blueprint_export`, `ai_blueprint_capture`, `ai_blueprint_save`, `ai_house_list`, `ai_house_rename`, `ai_house_delete`, `get_reference_image`, `ai_banner_design`
- **Routines:** `ai_trigger_set`, `ai_trigger_list`, `ai_trigger_run`, `ai_trigger_remove`, `ai_trigger_export`, `ai_trigger_import`, `ai_book`, `ai_command_block`
- **Mods and testing:** `list_mods`, `learn_mod`, `ai_quests`, `search_items`, `item_info`, `list_scenarios`, `run_scenario`, `get_scenario_status`, `generate_recipe_tests`, `compare_runs`, `fuzz`, `scan_localization`

## Links

[Source code](https://github.com/fhfelipefh/TestMCP) · [Issues](https://github.com/fhfelipefh/TestMCP/issues) · CC0-1.0
