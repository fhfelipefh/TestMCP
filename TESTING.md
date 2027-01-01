# TestMCP test record

Two layers. Automated tests run on every build. In-game checks need a running client and are repeated by hand with the scripts in `scripts/ingame`.

## Automated

```
./gradlew test build
```

Architecture tests live in `src/test/java/com/fhfelipefh/testmcp/architecture`. They fail the build when a rule is broken: a tool missing from the public pages or from this record, the companion writing blocks directly, a command block set without the owner's permission, comments, inline imports, untranslated interface text, or unsafe network and runtime calls.

## In game

Start a client with `./gradlew runClient`, then from `scripts/ingame` run a script with Python 3. The scripts read the local token from `run/config/testmcp/token` and talk to `127.0.0.1` only. They create a scratch superflat world.

| Script | What it checks |
|---|---|
| `decorations.py` | Copies signs, banners and waterlogged blocks in creative and survival and compares the block data |
| `banners.py` | Designs banners from drawings and a picture and builds them, in creative and survival |
| `search.py` | Finds a distant block and a distant sheep by walking a spiral |
| `copying.py` | Copies vines, glow lichen, water, lava and a command block in creative and survival |
| `contents.py` | Copies a chest, a barrel, an item frame and an armor stand with their items in creative and survival |
| `stations.py` | Stonecutter, smithing table and brewing, including a splash potion |
| `routines.py` | The search, light and sleep trigger actions, one of them fired by nightfall |
| `safety.py` | Self defence, creeper, a bed in the Nether and lava with a fire resistance potion |
| `harvest.py` | Hunting sheep for wool and making a bed from it |
| `ranch.py` | Harvest and seed chest, animal pen with double gate, herding by food and by lead, breeding |
| `fields.py` | New wheat, pumpkin and cane fields, and harvesting wart, cactus, pumpkin and melon. The wheat field needs a run without mods that remove the hoe recipes |
| `crops.py` | Every `ai_field` crop, a 9x9 field from scratch, replanting, tilling, two seed chests, bread and paper from the field, grown pumpkins. Needs a run without mods that remove the hoe recipes |
| `portal.py` | `ai_portal_build` with flint and steel, with flint sifted from gravel, mining the obsidian and with nothing |
| `supplies.py` | Flint from gravel, blaze rods, ender pearls, gunpowder and a portal cast from water and lava |
| `gear.py` | `ai_gear` with iron and with only wood and stone, and the same skeletons with and without a shield |
| `archery.py` | The same blazes and creepers fought with a sword and with a bow |
| `shelter.py` | `ai_shelter` with blocks carried and dug, then zombies and skeletons at night |
| `smithing.py` | `ai_enchant` at a table and `ai_repair` at an anvil |
| `trading.py` | `ai_sell` and `ai_buy` with villagers |
| `fortress.py` | `ai_fortress` in a natural Nether, starting away from a fortress, on foot and flying |
| `theend.py` | `ai_end` at a portal room and, in a world with structures (turned on by hand in ScratchWorlds), from far away following eyes |
| `gifs.py` | Records one GIF of each companion feature into docs/gifs |
| `animals.py` | `ai_shear`, `ai_milk` and `ai_tame` |
| `evolution.py` | Horse taming and saddling, replanting after felling, and the night instinct |
| `instincts.py` | On fire (bucket, water, potion), drowning, stuck in a block and poisoned |
| `care.py` | Ledges, protecting and healing the owner, overflow, worn tools, food, crowds, snow and torches |
| `options.py` | Storing in a chest that lacks the item, and a single instinct turned off |
| `quests.py` | Finding a village and getting a totem from a mansion |
| `nature.py` | Village, woodland mansion and everyday tasks in a normal world with structures |
| `combat.py` | Fighting four vindicators and an evoker in an arena |
| `escape.py` | Breaking out of closed rooms, downwards and upwards, to bring an item to the owner |
| `deaths.py` | Going back for the items once, and not after a second death in a row |
| `raid.py` | Starting a raid with an ominous bottle and taking the totem from its evoker |
| `stairs.py` | Digging a stair to the nearest mineshaft and a spiral stair to bedrock in a normal world |
| `quests_book.py` | Reading quest texts of installed mods and open advancements |
| `supply.py` | Building with no material nearby, digging to a buried block and searching while flying |
| `autonomy.py` | Crafting far from trees, search with memory and on horseback, sleeping and lighting an area |
| `orientation.py` | Builds a matrix of oriented block states and compares every one |
| `piston.py` | Copies a small piston door and operates the lever on each copy |
| `circuit.py` | Copies a 31x7 redstone circuit and compares all block states on and off, in creative and survival |
| `basics.py` | Ladder, sign, shearing, milking, villager trade, stonecutter, armour, food, bow, boat, bed |
| `travel.py` | Normal world: long elytra flights, landing by the sea, horse, camel, pig, happy ghast and boat |
| `course.py` | Flat obstacle course with walls, a lake and lava for horse, camel, pig and happy ghast |
| `launch.py` | Sealed room: take off by breaking the roof, and refusing lava or built blocks |
| `lava.py` | Lava lake: getting out with a rocket boost, or by walking to a near shore |
| `dimensions.py` | Nether and End: walking, elytra, strider, happy ghast and horse, including the void |
| `tools.py` | Follow, collect, build, give, container, attack, fell, mine, break, bucket, farm, breed, fish, craft, make, store, guard, portal, triggers, memory, blueprints and houses |
| `interactions.py` | Mounts, elytra, book, beacon, anvil, enchanting, brewing, loom, smithing, shield, trident, crossbow, spyglass, brush, vines, scaffolding, command block |

## Tools

"Game" means the tool was exercised in a running client. "Unit" means only automated tests cover it. "Not repeated" means it was not exercised again in the latest round.

| Tool | Coverage | How |
|---|---|---|
| `ai_spawn` | Game | every script |
| `ai_brew` | Game | `stations.py`, healing and splash swiftness |
| `ai_level` | Game | `ranch.py`, as part of the pen |
| `ai_pen` | Game | `ranch.py`, 5x5 pen |
| `ai_herd` | Game | `ranch.py`, sheep by wheat and a cow by lead |
| `ai_field` | Game | `fields.py` |
| `ai_sleep` | Game | `autonomy.py`, with its own bed and with none |
| `ai_light` | Game | `autonomy.py`, with torches and making them |
| `ai_search` | Game | `search.py`, a distant block and a distant sheep; `supply.py`, digging and flying |
| `ai_banner_design` | Game | `banners.py`, four drawings, a picture and a survival build |
| `ai_despawn` | Game | table and roof builds |
| `ai_status` | Game | every script |
| `ai_look_around` | Game | entity ids in `interactions.py` |
| `ai_goto` | Game | ladder, vines, scaffolding |
| `ai_follow` | Game | `tools.py`, follows the owner |
| `ai_stop` | Game | flight check |
| `ai_break` | Game | used by build repair |
| `ai_collect` | Game | `tools.py`, 3 logs |
| `ai_build` | Game | `tools.py`, fill of 3 blocks |
| `ai_craft` | Game | `tools.py`, planks |
| `ai_give` | Game | `tools.py`, tosses to the owner |
| `ai_use` | Game | `basics.py`, `interactions.py` |
| `ai_menu` | Game | `basics.py`, `interactions.py` |
| `ai_sign` | Game | `basics.py` |
| `ai_leave` | Game | boat and bed |
| `ai_drive` | Game | `course.py` and `travel.py`: horse, camel, pig, happy ghast, boat; minecart in `interactions.py` |
| `ai_fly` | Game | `travel.py` in a normal world, `interactions.py`, and a flight simulator in the unit tests |
| `ai_book` | Game | signed book |
| `ai_command_block` | Game | `interactions.py` |
| `ai_container` | Game | `tools.py`, put and read a chest |
| `ai_attack` | Game | `tools.py`, killed a low health pig |
| `ai_fell` | Game | `tools.py`, one oak |
| `ai_mine` | Game | `tools.py`, one iron ore |
| `ai_portal_build` | Game | `portal.py` |
| `ai_gear` | Game | `gear.py` |
| `ai_shelter` | Game | `shelter.py` |
| `ai_enchant` | Game | `smithing.py` |
| `ai_repair` | Game | `smithing.py` |
| `ai_sell` | Game | `trading.py` |
| `ai_buy` | Game | `trading.py` |
| `ai_fortress` | Game | `fortress.py` |
| `ai_end` | Game | `theend.py` |
| `ai_village` | Game | `quests.py` |
| `ai_totem` | Game | `quests.py` |
| `ai_stairs` | Game | `stairs.py` |
| `ai_quests` | Game | `quests_book.py` |
| `ai_milk` | Game | `animals.py` |
| `ai_shear` | Game | `animals.py` |
| `ai_tame` | Game | `animals.py` |
| `ai_portal` | Game | `tools.py`, entered the nether |
| `ai_fill_bucket` | Game | `tools.py`, water source |
| `ai_farm` | Game | `tools.py`, harvest and replant |
| `ai_breed` | Game | `tools.py`, two cows |
| `ai_fish` | Game | `tools.py`, one catch |
| `ai_make` | Game | `tools.py`, sticks from logs |
| `ai_store` | Game | `tools.py`, into a chest |
| `ai_guard` | Game | `tools.py`, routine starts and stops; no fight tried |
| `ai_trigger_set` | Game | `tools.py`, command routine |
| `ai_trigger_list` | Game | `tools.py` |
| `ai_trigger_run` | Game | `tools.py` |
| `ai_trigger_remove` | Game | `tools.py` |
| `ai_trigger_export` | Game | `tools.py` |
| `ai_trigger_import` | Game | `tools.py` |
| `ai_place_set` | Game | `tools.py` |
| `ai_place_list` | Game | `tools.py` |
| `ai_memory_find` | Game | `tools.py`, item in an opened chest |
| `ai_blueprint_list` | Game | `tools.py` |
| `ai_blueprint_info` | Game | `tools.py` |
| `ai_blueprint_build` | Game | every build script |
| `ai_blueprint_resume` | Game | resume after closing the game |
| `ai_blueprint_check` | Game | every build script |
| `ai_blueprint_export` | Game | `tools.py` |
| `ai_blueprint_capture` | Game | `tools.py`, house next to the owner |
| `ai_blueprint_save` | Game | `tools.py` |
| `ai_house_list` | Game | `tools.py` |
| `ai_house_delete` | Game | `tools.py` |
| `ai_house_rename` | Game | `tools.py` |

The tools for perception, chat, screens and scenarios that do not start with `ai_` are used by the scripts (`run_command`, `run_scenario`, `get_scenario_status`) or covered by the automated scenario tests.

## Flight and driving simulator

`FlightPilotTest` and `RoutePlannerTest` run the pilots without the game, with vanilla elytra physics: flat ground, a wide wall, a mountain, tall pillars, a target behind, a target inside a lake and twelve forests. A control run with the steering disabled hits the pillars, so that test does depend on the avoidance.

## Nether and End (0.38.0)

`dimensions.py` in the normal world `natural-smoke` and in small arenas.

- End: walking off is refused by the horse, the happy ghast crosses the void, a flight over the island landed 3 to 6 blocks from the target, and a flight towards empty void turned back and landed at full health. Before 0.38.0 that last case killed the companion.
- Nether arenas: strider over lava, happy ghast and horse arrived at full health.
- Nether elytra, `dimensions.py netherfly`, 16 flights per version on the same routes: 0.40.0 landed within 65 blocks 11 times, never failed to take off, died 3 times. 0.39.0 rerun: 11 landed, 1 failed to take off, died 2 times. The 0.39.0 rounds with no deaths were luck.
- `launch.py` in a sealed room: breaks a dirt or natural leaf roof and lands 3 blocks from the target; leaves a stone brick roof and a roof with lava above untouched.
- Offline, the pilot over captured Nether terrain (180 trips): arrivals went from 103 to 131 and deaths from 13 to 4. Lava and walls can still kill.
- Interrupting a flight with `ai_stop` lands the companion.
- Happy ghast in the normal world: 8 of 8 arrived after adding a way out from under tree canopies; it had failed 2 of 5 traced trips before. One earlier batch with the fix had 2 of 8 that did not arrive; the cause was not logged, probably the script not managing to mount.
- A boat trip in the normal world stopped 14 blocks short of its target.
- A pig may wander some blocks after arriving.

## Latest in-game run (0.37.0)

Flat world: `interactions.py`, `tools.py` and `course.py`. Normal world, seed 20261227: `travel.py`.

- Obstacle course (wall, lake, lava): horse 26 s, camel 68 to 93 s, pig 45 s, happy ghast 21 s, all arrived at full health (0.37.1). A camel starting on a leaf platform also gets down and arrives; without the 0.37.1 fix it gave up 91 blocks short.
- Four elytra flights of 300 to 640 blocks: all landed at full health in the last run, 3 to 50 blocks from the target.
- Normal world mounts, repeated after the release: horse, pig, happy ghast and boat arrived at full health (2 to 5 blocks off); camel gave up 45 to 97 blocks short. Those camel failures were not about forest: the target was in the sea, and in one run the camel had spawned on a tree top. With the released 0.37.1 code the camel arrived in 4 of 4 normal world runs and the horse in 4 of 4. A pig stays still after `ai_stop`.
- Repeated after the release: `circuit.py` (63 of 63 blocks, creative and survival), `orientation.py` (292 block states, 0 wrong), `piston.py` (copied door works) and `basics.py` (ladders up and down, items and menus).

Limits of these checks:

- One world seed and four flight routes are a small sample. Earlier rounds did take damage before the landing fixes.
- No storms, Nether or End flights were tried.
- Horses and camels swim when going around is much longer. Pigs do not swim.
- A mount with no other way out drops up to 8 blocks and may take some damage.
