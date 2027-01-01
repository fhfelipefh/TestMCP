# TestMCP

**TestMCP** is a client-side Fabric mod for **Minecraft 26.3** (Java 25) that runs a local MCP (Model Context Protocol) server, so an AI agent can play as a normal player, control its own companion player in your world, learn your installed mods and playtest them.

The mod has no built-in AI: you connect the agent you choose (for example Claude Code), and it must stay open while you play.

> **Warning:** many multiplayer servers forbid automation in their rules. You are responsible for following them.

![In-game setup](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/screenshots/setup-pt-br.png)

![House built by the AI from an in-game request](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/screenshots/ai-house.png)

![SandStorm scenario](https://raw.githubusercontent.com/fhfelipefh/TestMCP/main/docs/screenshots/sandstorm-beacon-scenario.png)

## Ask and the AI does it

1. Join a single player world, press **F9** and turn on **AI player**.
2. Connect your MCP client using the command copied from the same screen.
3. Tell your agent: `keep serving my requests in TestMCP`.
4. In game, type `/ia build me a house`.

## Everything the mod does

**Perception:** `get_state`, `get_nearby_blocks`, `get_entities`, `get_inventory`, `get_events`, `get_screen`

**Player actions:** `move`, `walk_to`, `look`, `stop`, `mine`, `attack`, `use`, `select_hotbar`, `drop_item`, `open_inventory`, `click_slot`, `respawn`

**GUI (including modded):** `gui_click`, `gui_type`, `gui_key`, `close_screen`

**Chat, commands, capture:** `send_chat` (needs consent), `run_command`, `screenshot` (needs consent)

**Memory and help:** `remember`, `recall`, `forget` (need consent), `show_message` (needs consent). Notes stay on your computer and are marked in the world with particles.

**AI companion (needs consent):** the AI joins a single player world, or a LAN world you host, as a second player named `IA_TestMCP`, with its own body and inventory: `ai_spawn`, `ai_despawn`, `ai_status`, `ai_look_around`, `ai_goto`, `ai_follow`, `ai_stop`, `ai_break`, `ai_collect`, `ai_build`, `ai_craft`, `ai_give`, `ai_use`, `ai_menu`, `ai_sign`, `ai_leave`, `ai_drive`, `ai_fly`, `ai_book`, `ai_command_block`, `ai_container`, `ai_attack`, `ai_fell` (whole trees), `ai_mine` (ores), `ai_portal` (nether portal), `ai_portal_build` (builds and lights one), `ai_gear` (arms and armors itself), `ai_shelter` (a hut for the night), `ai_enchant`, `ai_repair`, `ai_sell`, `ai_buy` (villager trade), `ai_fortress` (finds a nether fortress), `ai_end` (goes to the End), `ai_fill_bucket` (lava or water), `wait_for_request`, `reply_request`. In survival it only uses what it carries; in creative its blocks are replenished. It takes no fall damage and does not work on third-party servers.

**Triggers (same consent):** instead of reacting through the model every time, the AI defines a reflex once and the mod runs it by itself, for example "when a zombie is in sight, fight it with the iron sword, pick up the rotten flesh and bring it to me": `ai_trigger_set`, `ai_trigger_list`, `ai_trigger_remove`, `ai_trigger_run`. A routine can also be bound to a phrase (`/ia bring me {n} logs`), so the game runs it with no model call at all; a lighter tool list is served at `/mcp/companion`, and `/testmcp tokens` shows the estimated usage. Triggers are plain data from a fixed list of conditions and actions, never code. They pause the current task and resume it, stop with F8, never target players, and you can list or delete them with `/testmcp triggers` and `/testmcp untrigger <name>`.

**Learning mods:** `list_mods`, `learn_mod`, `search_items`, `item_info`

**Testing:** `list_scenarios`, `run_scenario`, `get_scenario_status`, `compare_runs`, `fuzz`, `scan_localization`

Also: the `/testmcp setup|pause|note|notes|forget|scenarios|run|compare` commands and `/ia`; F8 and F9 keys; creation and deletion of disposable `testmcp-scratch-*` worlds; closing the current single player world to run a scenario; HTML, JSON and JUnit reports in `testmcp/reports`; reading the end of `logs/latest.log` on failures.

**Teach once:** after the AI handles a request, `/ia save` turns it into a routine. Synonyms are understood, and a failing routine hands only the failed step back to the AI.

**Survival instincts:** eating, healing, fleeing and armor without any setup, plus respawn and item recovery after death.

**Parameters and places:** `/ia store 3 oak planks in chest`, named places (`ai_place_set`, `ai_place_list`) and steps with `if` and `while`.

**Memory and panel:** `/ia where is iron` answers from remembered chests (`ai_memory_find`), and `/testmcp panel` manages routines.

**Farming, breeding and fishing:** `ai_farm`, `ai_breed` and `ai_fish`, also usable as routine steps.

**Recipe checks:** scenarios can assert recipes, and `sandstorm-recipes` validates the SandStorm progression with no AI calls.

**Fewer limits:** farming tills dirt near water, item recovery can cross a nether portal, and recorded routines keep breaking and using blocks.

## Recipe tests for any mod

`/testmcp recipetests <mod>` or the `generate_recipe_tests` tool writes a scenario asserting every current crafting, cooking and stonecutting recipe of that mod. Run it after each change to catch recipe regressions.

## Share routines

`/testmcp export <file>` and `/testmcp import <file>` (tools `ai_trigger_export`, `ai_trigger_import`) move routines between worlds and players. The panel and `/testmcp tokens` show an estimate of the tokens they saved.

## Make anything

`/ia craft iron_pickaxe` or the `ai_make` tool gets an item however possible: inventory, chests, chopping, mining, smelting and crafting. No AI planning and no tokens.

## Full routine recording

Saved routines also keep building (relative to where you stand), hunting a kind of mob and following you.

## Learn by watching

`/ia learn <name>`, play the task yourself, `/ia done`. What you chopped, mined, placed, stored, pulled, killed and crafted becomes a routine your companion repeats. No AI, no tokens.

## Store everything

`/ia store everything` or `ai_store` sorts what your companion carries into the chests that already hold each item, using what it has seen in chests.

## Schedules

Run a saved routine at a time of the game day or on an interval: `/ia every morning <routine>`, `/ia every 10 minutes store everything`.

## Base guard

`/ia guard the base` patrols your saved places, warns you and fights hostile mobs (tool `ai_guard`). `/ia stop` ends it. Never attacks players.

## Flight and mounts

Give the companion a destination and it pilots by itself, every tick, without asking the AI agent: elytra flight climbs over hills, goes around obstacles and lands on dry ground; horses, camels, pigs and boats plan their way around walls, cliffs, water and lava; happy ghasts fly over what is ahead.

## Blueprints
Read `.litematic`, `.schem` and `.nbt` files and list materials and what is missing: `ai_blueprint_list`, `ai_blueprint_info`.

Build one with `ai_blueprint_build` or `/ia build <name>`: choose the spot, rotation and ground leveling (confirmed by the player).

Building fetches materials, scaffolds high parts and can be resumed: `ai_blueprint_resume`.

Check a building against its blueprint and export areas as `.litematic`: `ai_blueprint_check`, `ai_blueprint_export`.

Build from a picture through your AI agent: `get_reference_image`, `ai_blueprint_save`. The result is the agent's estimate. Files in the Litematica `schematics` folder are read too.

Banner from a drawing or a picture: `ai_banner_design` matches the shapes in a picture against the banner patterns without spending AI tokens (best with flags, logos and flat drawings), previews it, and saves it to be built. Banners only allow the game patterns (6 layers in survival), so pictures are approximations.

Copy your house: `ai_blueprint_capture` reads the building next to you with every orientation, then it can be rebuilt at any coordinates.

Named houses: `ai_blueprint_capture` saves them, `ai_house_list` lists them, and each can be rebuilt anywhere.

Houses can be deleted and renamed (`ai_house_delete`, `ai_house_rename`); deleted files are kept in a trash folder.

Orientation is kept block by block, redstone components included.

Doors and repeaters are restored when a build pauses too.

A redstone dust dot stays a dot when copied.

Reaches high roofs, fights back while building and picks up its crafting table.

Climbs ladders and can use items, entities and screens, including villager trades.

Can ride and steer mounts, fly with elytra, write books and work beacons and command blocks.

Flies and rides to a destination on its own, avoiding obstacles.

Horses and camels swim across water when needed.

Works in the Nether and End: striders cross lava and flights turn back from the void. Nether elytra flight is still dangerous: the companion can die.

Nether flight now plans a 3D route through the caverns.

With no room to take off it breaks natural blocks overhead, never built ones.

Nether flight is safer: it keeps 12 spare rockets (carry more than 12 to take off under a roof), climbs out of lava and lands before the elytra breaks. It can still die.

Since 0.42.0 a rocket only fires with 12 clear blocks ahead. Nether flight can still kill.

Since 0.43.0 a Nether flight that stops closing in on its target gives up after 40 seconds. In 80 test routes: 62 landed, 13 turned back, no deaths. It can still die.

Since 0.44.0 copied buildings keep sign text, banner patterns and waterlogged blocks. In survival the companion spends the dyes, glow ink, honeycomb and water buckets needed. Only plain sign text is read, never click commands.

Since 0.45.0 one empty bucket is enough to copy water inside blocks (the companion refills it from nearby water) and banner patterns need a loom.

Since 0.46.0 `ai_banner_design` turns a request, drawing or picture into the closest banner and the companion builds it.

Since 0.46.1 the agent looks at the picture and picks the banner patterns itself.

Since 0.47.0 pictures are converted by shape matching, without spending AI tokens.

Since 0.48.0 `ai_search` sends the companion exploring until it finds a block or creature, without spending AI tokens.

Since 0.49.0 the companion can sleep (`ai_sleep`), light up an area (`ai_light`), go looking for missing materials, and search while riding or flying.

**0.50.0**: buildings fetch missing materials on their own, searches can dig to buried blocks, and flying searches use fewer than half the rockets.

**0.51.0**: copies now carry multi-face plants, water and lava sources, and command block text.

**0.52.0**: copies keep container contents, item frames and armor stands.

**0.53.0**: also reads old `.schematic` files and, partially, Bedrock `.mcstructure` files.

**0.54.0**: `ai_brew` brews potions, and `ai_make` now uses the stonecutter and the smithing table.

**0.55.0**: the companion fights back, runs from creepers, refuses beds that would explode and drinks fire resistance in lava.

**0.56.0**: `ai_make` now hunts for leather, wool, feathers, meat, string and bones, and gathers flowers and mushrooms.

**0.57.0**: `ai_pen` builds animal pens, `ai_herd` brings animals into them, `ai_level` flattens ground, and `ai_farm` stores spare seeds.

**0.58.0**: `ai_field` plants new fields from scratch, and levelling no longer hangs on rough ground.

**0.59.0**: `ai_make` harvests crops to make bread or paper, and a second seed chest is made when the first fills up.

**0.59.1**: seed chests are no longer placed on top of crafting tables, so as many as needed can be made.

**0.60.0**: the companion holds a totem of undying, and turns back to solid ground when low on rockets over lava.

**0.60.1**: the companion gets off the pig on arrival instead of being carried away.

**0.61.0**: the companion builds and lights a nether portal.

**0.62.0**: hunts blazes, endermen and creepers, sifts flint and casts a nether portal from water and lava.

**0.63.0**: `ai_gear` makes and equips weapons and armor, and the companion blocks with a shield.

**0.64.0**: o companheiro luta com arco. / Fights with a bow.

**0.65.0**: novo ai_shelter para passar a noite. / A shelter for the night.

**0.66.0**: novos ai_enchant e ai_repair. / Enchant and repair.

**0.67.0**: novos ai_sell e ai_buy com aldeões. / Villager trading.

**0.68.0**: novo ai_fortress. / Finds a nether fortress.

**0.69.0**: novo ai_end para chegar ao End. / Goes to the End.

**0.70.0**: GIFs de cada funcionalidade. / A GIF of each feature.

**0.71.0**: voo no Nether exige resistência ao fogo; versões estáveis. / Nether flight needs fire resistance; stable releases.

## Security and privacy

- The server listens **only on 127.0.0.1** and requires a locally generated **token**.
- **F8** pauses and resumes the agent, including the AI companion. **F9** opens the setup and permissions screen.
- Keyboard, click or scroll input from the player interrupts the agent's action on your character.
- Read-only mode.
- Chat, screenshots, notes, help mode and the AI companion are **off** until you allow them on screen. The agent cannot operate that screen, the chat screen, link prompts, or the LAN and world rule options.
- Commands use the player's real permission. `op`, `deop`, `publish` and the mod's own commands are refused.
- Through your own character it only sees what the client received.
- It downloads no code, runs no arbitrary code, has no obfuscated code and sends data nowhere by itself. What the agent reads, including `/ia` requests, goes to the MCP client you chose, which may send it to an AI provider.

## Requirements

Fabric Loader 0.19+, Fabric API, Minecraft 26.3, Java 25. In-game text ships in English, Brazilian Portuguese and Spanish, following the Minecraft language.

Source code and issues: https://github.com/fhfelipefh/TestMCP

## Português (pt-BR)

Mod de cliente que abre um servidor MCP local para um agente de IA jogar como um jogador normal, controlar um jogador próprio no seu mundo, aprender os mods instalados e testá-los.

Para pedir coisas: libere **Jogador IA** na tela F9, diga ao seu agente `fique atendendo meus pedidos no TestMCP` e, no jogo, digite `/ia faça uma casa`.

Muitos servidores multiplayer proíbem automação nas regras deles. Você é responsável por respeitá-las.

Gatilhos: a IA define uma reação uma única vez ("se aparecer um zumbi, mate, pegue a carne e me entregue") e o mod executa sozinho, sem gastar tokens: `ai_trigger_set`, `ai_trigger_list`, `ai_trigger_remove`.
