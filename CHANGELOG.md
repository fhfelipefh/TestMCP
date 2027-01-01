# Changelog - TestMCP

## [0.85.0] - 2027-01-01

### Added
- `ai_quests` reads the quest book texts of a mod in order, or the advancements still open.
- `item_info` lists every recipe that makes an item and the loot tables that give it.
### Fixed
- Crafting works next to mod crafting tables, and no longer blames a missing table for other recipes.

## [0.84.0] - 2027-01-01

### Added
- `ai_stairs` digs a staircase to the nearest mineshaft or to given coordinates, or a spiral staircase down to bedrock.
- `ai_totem` can start a raid at a village with a carried ominous bottle.

## [0.83.0] - 2027-01-01

### Fixed
- After a second death in a row the companion no longer walks back for its items; it reports where they are.

## [0.82.0] - 2027-01-01

### Added
- When there is no path the companion can climb by placing blocks under its feet and bridge gaps on its level.
### Fixed
- It no longer throws the totem through a floor: it needs to see you before delivering.

## [0.81.0] - 2027-01-01

### Added
- The companion breaks through floors and walls when there is no path, to reach an evoker, a mansion or its owner.
### Fixed
- The totem quest no longer stands still or hunts forever.

## [0.80.0] - 2027-01-01

### Added
- Against two or more melee attackers the companion builds a three block column, eats a golden apple when hurt and fights from the top.
### Fixed
- Drops of a hunted mob are picked up from farther away.

## [0.79.0] - 2027-01-01

### Changed
- Searches look as far as the loaded chunks allow, so villages are found much faster.
- `ai_mine` seals water next to its tunnel instead of giving up.
- `ai_totem` breaks walls towards an evoker and backs off when badly hurt.
- Natural test worlds generate structures.
### Fixed
- Long walks through water no longer give up halfway.
- Shelters close on sloped ground.

## [0.78.0] - 2027-01-01

### Added
- `ai_village` finds the nearest village and reports its coordinates.
- `ai_totem` hunts an evoker, following a woodland explorer map when needed, and brings the totem to the owner.

## [0.77.0] - 2027-01-01

### Added
- `/testmcp instincts <name> on|off` and `/testmcp instincts list`.
### Changed
- `ai_store` puts stackable items with no known chest into the nearest known chest with room.

## [0.76.0] - 2027-01-01

### Fixed
- Dark oak and pale oak are replanted with four saplings.
- Nether stems are no longer planted back as saplings.
### Changed
- README has a section about instincts.

## [0.75.0] - 2027-01-01

### Added
- Instincts: ledges, protecting and healing the owner, retreating when outnumbered, powder snow, overflow storage, worn tool replacement, fetching food and torches.

## [0.74.0] - 2027-01-01

### Added
- Instincts: puts out fire (water bucket, nearby water or fire resistance), comes up for air, digs out of blocks and drinks milk against poison.

## [0.73.0] - 2027-01-01

### Added
- `ai_tame` tames and saddles horses, donkeys and mules.
- Felled trees are replanted.
- An idle companion sleeps or builds a shelter at night.

## [0.72.0] - 2026-12-31

### Added
- `ai_shear`, `ai_milk` and `ai_tame` (wolf, cat, parrot).

## [0.71.0] - 2026-12-31

### Changed
- `ai_fly` now refuses to fly in the Nether without fire resistance, unless called with `risky` true. Searches walk instead.
- Releases are published as stable instead of beta.

## [0.70.0] - 2026-12-31

### Added
- README gallery with a GIF of each companion feature, recorded by `scripts/ingame/gifs.py`.
### Changed
- `ai_end` closes water and gaps with blocks while digging down to the portal room.

## [0.69.0] - 2026-12-31

### Added
- `ai_end` follows eyes of ender to the stronghold, fills the portal frames and jumps into the End.

## [0.68.0] - 2026-12-31

### Added
- `ai_fortress` looks for a nether fortress on foot or flying and goes there.

### Fixed
- A search no longer goes first to a remembered place that is outside its radius.

## [0.67.0] - 2026-12-31

### Added
- `ai_sell` sells to nearby villagers and `ai_buy` buys from them with emeralds.

## [0.66.0] - 2026-12-31

### Added
- `ai_enchant` enchants an item at an enchanting table and `ai_repair` repairs it at an anvil.

## [0.65.0] - 2026-12-31

### Added
- `ai_shelter` closes the companion in a small hut with a roof and a torch, digging dirt if it carries no blocks.

## [0.64.0] - 2026-12-31

### Added
- The companion shoots with a bow when it carries arrows, and `ai_gear` includes bow and arrows. Creepers did no damage in 2 of 2 bow fights; against 4 blazes it still ends badly hurt.

## [0.63.0] - 2026-12-31

### Added
- `ai_gear` equips a sword, pickaxe, shield and armor of the asked tier, or the next one that can be made from what is near.
- The companion keeps a shield in the free off hand and raises it in fights. Against three skeletons it survived 3 of 3 runs with a shield and 0 of 3 without.

## [0.62.0] - 2026-12-31

### Added
- `ai_make` gets flint by sifting gravel, and hunts blazes, endermen and creepers for blaze rods, ender pearls and gunpowder.
- `ai_portal_build` casts the frame from water and lava when there is no obsidian to take or mine.

### Fixed
- A hunting companion that gets badly hurt backs off instead of dying.

## [0.61.0] - 2026-12-31

### Added
- `ai_portal_build` builds and lights a nether portal. It takes obsidian from the inventory, chests or by mining it with a diamond pickaxe, and makes flint and steel, sifting flint out of gravel if needed.

## [0.60.1] - 2026-12-31

### Fixed
- After driving a pig to the target the companion gets off, so the pig no longer carries it away.

## [0.60.0] - 2026-12-31

### Added
- The companion holds a totem of undying in the off hand when it has one. In the lava test it reached the shore with it and died in 3 seconds without it.

### Fixed
- In the Nether, a companion low on rockets over lava turns back to solid ground. On 16 test routes deaths went from 1 to 0, and landings near the target from 13 to 11.

## [0.59.1] - 2026-12-31

### Fixed
- Seed chests are no longer placed on top of a crafting table or another chest, so as many as needed can be made.

## [0.59.0] - 2026-12-31

### Added
- `ai_make` harvests ripe crops and cane nearby, so it can make bread or paper from the field.
- `ai_field` plants nether wart on soul sand.

### Fixed
- A second seed chest is made when the first one is full.
- A crafting table or other station is placed even in the middle of a farm.

## [0.58.0] - 2026-12-31

### Added
- `ai_field` plants a new field: flattens, waters, tills and sows wheat, carrots, potatoes, beetroot, pumpkin or melon, or sugar cane along water.

### Fixed
- Levelling, farming and planting no longer wait forever a few centimetres out of reach of a block.

## [0.57.0] - 2026-12-31

### Added
- `ai_pen` builds an animal pen with a double gate, `ai_level` flattens ground, `ai_herd` brings animals in with a lead or their food.
- `ai_farm` also harvests sugar cane, cactus, pumpkins, melons and nether wart, replants the same crop and stores spare seeds in a chest, making one if needed.

### Fixed
- `ai_breed` pairs animals that are near each other.

## [0.56.0] - 2026-12-31

### Added
- `ai_make` and blueprints hunt nearby animals and monsters for leather, wool, feathers, meat, string and bones, sparing babies, named ones and the last two of each animal.
- Flowers, mushrooms, cactus and pumpkins are gathered as materials.

### Fixed
- Fire resistance is only drunk before take-off, so it cannot interrupt the steering in flight.

## [0.55.0] - 2026-12-31

### Added
- Instincts: fight back against whatever hits the companion, and run from a creeper nearby.
- Drinks a fire resistance potion in lava, and while flying in the Nether.

### Fixed
- Beds and charged respawn anchors that would explode are refused.
- Fleeing now keeps running while the monster follows, instead of stopping at the first spot.
- The companion no longer keeps walking after getting out of lava.

## [0.54.0] - 2026-12-31

### Added
- `ai_brew`: brew potions, including splash and lingering, fetching ingredients and filling bottles.
- `ai_make` uses the stonecutter and the smithing table.

## [0.53.0] - 2026-12-31

### Added
- Blueprints can be read from `.schematic` (old MCEdit format) and `.mcstructure` (Bedrock).
- Bedrock conversion covers common names and orientation states only.

## [0.52.0] - 2026-12-31

### Added
- Copies keep the items inside chests, barrels and other containers.
- Copies keep item frames and armor stands with what they hold.

### Changed
- In survival the items come from the companion's own inventory. It never takes them from chests, so the original is not emptied.

## [0.51.0] - 2026-12-31

### Added
- Copies reproduce vines, glow lichen, sculk veins and resin on several faces.
- Copies pour water and lava sources back.
- Copies keep the text of command blocks. It is applied only when the owner has cheats on and the companion is in creative.

## [0.50.0] - 2026-12-31

### Added
- `ai_search` with `dig`: tunnel to a buried block and take it.
- The companion can also gather quartz, netherrack, obsidian, soul sand and clay.

### Changed
- Buildings and their decorations now go looking for wood and minable materials that are not nearby, and walk back to the site.
- A flying search passes over its waypoints instead of landing at each one. On a 400 block trip it went from 54 rockets to 24.

### Fixed
- Mining a block below floor level left the drop behind.

## [0.49.0] - 2026-12-30

### Added
- `ai_sleep`: sleep in a nearby bed or the one carried, and take it back.
- `ai_light`: place torches until no spot around is dark, making them when needed.
- Trigger actions `search`, `sleep` and `light`.

### Changed
- `ai_make` goes looking for wood or ore when there is none nearby.
- `ai_search` rides the current mount or flies with elytra, and remembers where it found things.

## [0.48.0] - 2026-12-30

### Added
- `ai_search`: the companion walks out in a growing spiral until it sees a block or creature, then goes to it, without spending AI tokens.

## [0.47.0] - 2026-12-30

### Changed
- Pictures given to `ai_banner_design` are now converted by shape matching, with no AI tokens: the picture is split into colour areas and each area is compared with the shape of every banner pattern, pair of patterns and trimmed pattern. Well under two seconds per picture.

## [0.46.1] - 2026-12-30

### Changed
- `ai_banner_design` now tells the agent to pick the patterns itself when it can see the picture, which gives far better banners than automatic matching.

## [0.46.0] - 2026-12-30

### Added
- `ai_banner_design`: turns a picture, a drawing or a list of patterns into the closest banner the game allows, shows a preview and saves it as a blueprint the companion builds. In survival it can be limited to the dyes at hand.

## [0.45.0] - 2026-12-30

### Changed
- In survival one empty bucket is now enough to copy water inside blocks: the companion refills it from nearby water, starting in the middle of it.
- Banner patterns now need a loom. The companion uses one nearby, or places its own and picks it up afterwards.
- A paused building also gets its sign text, banner patterns and water on what was already built.

### Fixed
- When a block had to be redone in survival, the companion now picks up the item first instead of pausing for lack of it.

## [0.44.0] - 2026-12-30

### Added
- Copying a building now keeps sign text (both sides, color, glow, wax), banner patterns and water inside blocks. In survival the companion spends dyes, glow ink, honeycomb and one water bucket per block; text is free. Missing items are listed when the building finishes.
- Only the plain text of a sign is read: click commands in downloaded files are dropped.

### Fixed
- Hanging signs under a ceiling were not placed, or came out turned.

## [0.43.0] - 2026-12-30

### Changed
- A Nether flight that stops getting closer to its target now gives up after 40 seconds instead of 60, saving rockets.

### Test results
- 80 test routes: 62 landed, 13 turned back, no deaths, 620 rockets in total (0.42.0: 56 landed, 3 deaths, 971 rockets). 80 routes are too few to prove that deaths are gone.

## [0.42.0] - 2026-12-29

### Changed
- Under way, a rocket is only fired with 12 clear blocks ahead instead of 3, to avoid hitting walls in tight caverns.

### Known issues
- Nether flight can still kill: 3 deaths in 80 test routes (0.41.0: 4 in 80, too small a difference to be conclusive): 2 collisions and 1 in lava after running out of rockets.
- The 12 rocket reserve does not stop rockets being used up while circling to land.

## [0.41.0] - 2026-12-29

### Changed
- Under a roof (the Nether) the companion keeps its last 12 rockets: it lands early instead of running dry over lava, and does not take off with 12 or fewer.
- It also lands when the elytra is about to break.

### Fixed
- Climbs out of lava with its elytra and rockets when it has them.
- Levels out instead of falling with the nose up, and picks another spot after hovering too long while landing.

### Known issues
- Nether flight can still kill: 4 deaths in 80 test routes (0.40.0: 5 in 40), all collisions in tight caverns.
- Without rockets, lava more than a few blocks from shore is still deadly.

## [0.40.0] - 2026-12-28

### Added
- With no room to take off, the companion breaks natural blocks overhead: never built blocks, nor under lava or falling blocks.

### Fixed
- Stop walking forever towards a launch spot it cannot reach.

### Known issues
- Nether elytra flight can still kill the companion.

## [0.39.0] - 2026-12-28

### Changed
- In the Nether, elytra flight plans a 3D route through the caverns, keeps clear of lava when landing and takes off again after coming down short.

### Fixed
- Take off under a low ceiling; try other launch spots when one cannot be reached.

## [0.38.0] - 2026-12-28

### Added
- Strider riding over lava.
- The flight pilot knows the Nether roof and the End void.
- `dimensions.py` in-game script for the Nether and the End.

### Fixed
- Flying towards empty void in the End killed the companion; it now turns back and lands.
- A flight that gave up or was stopped left the companion gliding; it now lands.
- Happy ghast trapped under tree canopies.

## [0.37.1] - 2026-12-28

### Fixed
- Horses and camels now swim across water when going around is much longer, and say so when a mount cannot reach a target in the water.
- A mount stuck on a tree top or ledge climbs down up to 8 blocks instead of giving up.
- A ridden pig no longer walks past the target or keeps walking after `ai_stop`.

## [0.37.0] - 2026-12-27

### Added
- Reactive pilots that run in game: elytra flight avoids terrain and obstacles and lands on safe ground; mounts plan around walls, cliffs, water and lava.
- A normal-world scenario (`natural-smoke`), a flight simulator in the tests and in-game scripts for travel, obstacle course and tools.

### Fixed
- Landing in water and staying at the bottom; idle companions now float.
- Filling a bucket from a few blocks away; reaching large entities; the status now shows the running routine.

## [0.36.0] - 2026-12-27

### Added
- Steering boats, horses and minecarts (`ai_drive`), elytra flight (`ai_fly`), books (`ai_book`), command blocks (`ai_command_block`) and beacon effects.
- `TESTING.md`, in-game scripts and architecture tests that keep them current.

### Fixed
- Brushing and other hold actions aimed at a block.

## [0.35.0] - 2026-12-27

### Added
- Ladders, and using any item, entity or screen: `ai_menu`, `ai_sign`, `ai_leave`, and a fuller `ai_use`.

## [0.34.0] - 2026-12-27

### Fixed
- High roof ridges are reached with a temporary dirt bridge.
- The companion defends itself while building, picks up its crafting table and no longer hangs on a door.

## [0.33.0] - 2026-12-27

### Fixed
- A redstone dust dot is no longer copied as a cross.

## [0.32.0] - 2026-12-27

### Fixed
- Doors, repeaters and other clicked states are also restored when a build pauses.

## [0.31.0] - 2026-12-27

### Fixed
- Orientation: every player-defined block property is now placed and checked, including repeaters, comparators, pistons, observers, hoppers, rails, signs, candles and stairs with no neighbor.

## [0.30.0] - 2026-12-27

### Added
- Delete and rename houses: `/ia apague a casa praia`, `/ia renomeie a casa praia para lago`; `ai_house_delete`, `ai_house_rename`.

## [0.29.0] - 2026-12-27

### Added
- Many named houses: `/ia salve esta casa como praia`, `/ia minhas casas`, `/ia construa a casa praia em X,Y,Z`; `ai_house_list` for the agent.

### Fixed
- `check` with a location compared against the wrong rotation.
- Saving a house no longer overwrites a previous one.

## [0.28.0] - 2026-12-27

### Added
- Copy a building: `/ia gere um schematic da minha casa e reconstrua igual nas coordenadas X,Y,Z` (also in English and Spanish), or `ai_blueprint_capture` for the agent.
- Tests for block orientation, build order and structure capture.

### Fixed
- Blocks placed turned (sideways logs, ladders) are removed and placed again once their neighbors exist.

## [0.27.0] - 2026-12-27

### Added
- Build from a picture: the connected agent reads it (`get_reference_image` or an attachment in its own chat), designs it with `ai_blueprint_save` and builds it.
- Blueprints are also read from the game `schematics` folder used by Litematica.
- In creative the companion flies to reach high blocks, and it waits for a neighbor before placing blocks that need one to face the right way.

## [0.26.0] - 2026-12-27

### Added
- Check a building against its blueprint (missing, wrong, extra and turned blocks) and export any area as a shareable `.litematic`. `ai_blueprint_check`, `ai_blueprint_export`, `/ia check <name>`, `/ia export <name> x1 y1 z1 x2 y2 z2`.

## [0.25.0] - 2026-12-27

### Added
- Builds fetch their own materials from chests and recipes, layer by layer, climb a dirt scaffold for high parts, report progress, pause when something is missing and resume with `/ia continue` or `ai_blueprint_resume`, even after restarting the game.

## [0.24.0] - 2026-12-27

### Added
- Build a blueprint where you say: here, coordinates, "10 blocks in front", a saved place or beside the nearest portal. Rotation, oriented blocks, particle preview and ground leveling after `/ia yes`. `ai_blueprint_build`, `/ia build <name>`.

## [0.23.0] - 2026-12-27

### Added
- Blueprints: reads `.litematic`, `.schem` and `.nbt` files from `config/testmcp/blueprints`, lists materials and what is missing. `ai_blueprint_list`, `ai_blueprint_info`, `/ia materials <name>`.

## [0.22.0] - 2026-12-26

### Added
- Base guard: `/ia guard the base`, `ai_guard` and the `guard` routine action patrol the saved places, warn and fight hostiles. `/ia stop` ends what the companion is doing.

## [0.21.0] - 2026-12-26

### Added
- Schedules: `at_time` and `every_minutes` conditions. `/ia every morning <routine>` or `/ia every 10 minutes store everything`.

## [0.20.0] - 2026-12-26

### Added
- Store everything: `/ia store everything`, `ai_store` and the `store` routine action put each item in the chest that already holds it. Tools, armor and food stay.

## [0.19.0] - 2026-12-26

### Added
- Learn by watching: `/ia learn <name>`, play the task, `/ia done`. Chopping, mining, farming, placing blocks, chests, levers, doors, kills and crafting become a routine, with no AI.

## [0.18.0] - 2026-12-26

### Added
- Recorded routines keep building (relative to where you stand), attacking (as `hunt`) and following. New routine actions `build`, `hunt` and `follow`.

## [0.17.0] - 2026-12-26

### Added
- Make anything: `ai_make`, the `make` routine action and `/ia craft <item>` take from chests, chop, mine, smelt and craft whatever is missing.

## [0.16.0] - 2026-12-26

### Added
- Export and import routines as shareable files: `/testmcp export <file>`, `/testmcp import <file>`, `ai_trigger_export`, `ai_trigger_import`.
- Estimate of tokens saved by local routines in `/testmcp tokens` and in the panel.

## [0.15.0] - 2026-12-26

### Added
- `generate_recipe_tests` tool and `/testmcp recipetests <mod>`: writes a scenario asserting every current crafting, cooking and stonecutting recipe of any mod, including vanilla recipes the mod changed.
### Changed
- The `recipe` assertion also checks cooking and stonecutting recipes.

## [0.14.0] - 2026-12-26

- `ai_farm` tills dirt near water when carrying a hoe and seeds.
- Items are recovered through a nearby nether portal after dying in another dimension.
- Recording keeps breaking and using blocks (new `break` and `use` steps).
- Phrases with `{item}` or `{place}` accept synonyms, plurals and filler words.
- Fishing waits for the last catch to land.
- Fixed: `gui_click` did not press buttons on Minecraft 26.3.

## [0.13.0] - 2026-12-26

- New scenario assertion `recipe` (item and ingredients).
- New scenario `sandstorm-recipes`: checks the SandStorm recipes that need the Ancient Data Core and that breaking the core drops loot.

## [0.12.0] - 2026-12-26

- New tools and routine steps: `ai_farm` (harvest and replant), `ai_breed` (feed animal pairs), `ai_fish`.

## [0.11.0] - 2026-12-26

- Chest memory: chests opened by you or by the AI are remembered. `/ia where is iron` answers locally; `ai_memory_find` does it for the agent.
- Routines panel (`/testmcp panel`): run, delete and toggle instincts without commands.

## [0.10.0] - 2026-12-26

- Phrases accept `{item}` (game names in your language) and `{place}`.
- Named places: `/testmcp place <name>`, `/testmcp places`, `ai_place_set`, `ai_place_list`.
- Routine steps accept `if` (run only when) and `while` (repeat while).

## [0.9.0] - 2026-12-26

- Survival instincts, on by default: eats when hungry, eats a golden apple when hurt, flees when nearly dead and wears the best armor it carries. `/testmcp instincts off` turns them off.
- After dying, the AI player comes back next to you and goes to recover its items.

## [0.8.0] - 2026-12-26

- `/ia save` (`/ia salvar`) turns what the AI just did into a routine, with numbers as parameters.
- Phrases understand common synonyms; a near miss asks "did you mean...?".
- A failed routine sends the AI only the failing step and what was already done.
- New routine action `take`; routines can have up to 20 steps.

## [0.7.0] - 2026-12-26

Spend fewer AI tokens.

- Phrase routines: a trigger of type `command` runs when the owner types `/ia <phrase>`, with no model call. `{n}` carries a number.
- Routines can chain `fell`, `mine`, `collect`, `craft`, `portal` and `fill_bucket`, and are resumed after a reflex interrupts them.
- New tool `ai_trigger_run`; `ai_trigger_list` answers with one line per routine.
- `wait_for_request` includes a short state, so no extra status call is needed.
- Lighter tool list at `/mcp/companion` (25 tools, less than half the size).
- `/testmcp tokens` shows estimated usage and how many routines ran without AI.

## [0.6.0] - 2026-12-26

- New tools: `ai_fell` (whole trees, delivery to the owner), `ai_mine` (ore, tunnelling, crafts a stone pickaxe or points to a chest), `ai_portal` (nearest nether portal), `ai_fill_bucket` (lava or water).
- Triggers: `owner_hurt` condition, `heal_owner` action (splash healing potion), `hostile` target and `around: owner` to guard the owner.
- Safer walking: keeps away from lava edges and magma blocks, no sprinting in the Nether.
- Crafting failures now show the recipe the game actually uses, including modded ones.

## [0.5.0] - 2026-12-26

- AI triggers: the AI defines a reaction once and the mod runs it by itself (`ai_trigger_set`, `ai_trigger_list`, `ai_trigger_remove`, `/testmcp triggers`, `/testmcp untrigger`).
- Triggers pause the current task and resume it afterwards.
- Fixed the builder stalling when out of blocks or standing in the last gap, and the missing block count in its report.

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
