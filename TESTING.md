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
| `orientation.py` | Builds a matrix of oriented block states and compares every one |
| `piston.py` | Copies a small piston door and operates the lever on each copy |
| `circuit.py` | Copies a 31x7 redstone circuit and compares all block states on and off, in creative and survival |
| `basics.py` | Ladder, sign, shearing, milking, villager trade, stonecutter, armour, food, bow, boat, bed |
| `interactions.py` | Mounts, elytra, book, beacon, anvil, enchanting, brewing, loom, smithing, shield, trident, crossbow, spyglass, brush, vines, scaffolding, command block |

## Tools

"Game" means the tool was exercised in a running client. "Unit" means only automated tests cover it. "Not repeated" means it was not exercised again in the latest round.

| Tool | Coverage | How |
|---|---|---|
| `ai_spawn` | Game | every script |
| `ai_despawn` | Game | table and roof builds |
| `ai_status` | Game | every script |
| `ai_look_around` | Game | entity ids in `interactions.py` |
| `ai_goto` | Game | ladder, vines, scaffolding |
| `ai_follow` | Not repeated | |
| `ai_stop` | Game | flight check |
| `ai_break` | Game | used by build repair |
| `ai_collect` | Not repeated | |
| `ai_build` | Not repeated | |
| `ai_craft` | Game | builds that craft stairs |
| `ai_give` | Not repeated | |
| `ai_use` | Game | `basics.py`, `interactions.py` |
| `ai_menu` | Game | `basics.py`, `interactions.py` |
| `ai_sign` | Game | `basics.py` |
| `ai_leave` | Game | boat and bed |
| `ai_drive` | Game | boat, horse, minecart; pig not tried |
| `ai_fly` | Game | elytra |
| `ai_book` | Game | signed book |
| `ai_command_block` | Game | `interactions.py` |
| `ai_container` | Not repeated | |
| `ai_attack` | Not repeated | |
| `ai_fell` | Not repeated | |
| `ai_mine` | Not repeated | |
| `ai_portal` | Not repeated | |
| `ai_fill_bucket` | Not repeated | |
| `ai_farm` | Not repeated | |
| `ai_breed` | Not repeated | |
| `ai_fish` | Not repeated | |
| `ai_make` | Game | survival builds |
| `ai_store` | Not repeated | |
| `ai_guard` | Not repeated | |
| `ai_trigger_set` | Unit | |
| `ai_trigger_list` | Unit | |
| `ai_trigger_run` | Unit | |
| `ai_trigger_remove` | Unit | |
| `ai_trigger_export` | Unit | |
| `ai_trigger_import` | Unit | |
| `ai_place_set` | Unit | |
| `ai_place_list` | Unit | |
| `ai_memory_find` | Unit | |
| `ai_blueprint_list` | Not repeated | |
| `ai_blueprint_info` | Not repeated | |
| `ai_blueprint_build` | Game | every build script |
| `ai_blueprint_resume` | Game | resume after closing the game |
| `ai_blueprint_check` | Game | every build script |
| `ai_blueprint_export` | Not repeated | |
| `ai_blueprint_capture` | Game | piston door and circuit |
| `ai_blueprint_save` | Game | crafting table check |
| `ai_house_list` | Unit | |
| `ai_house_delete` | Unit | |
| `ai_house_rename` | Unit | |

The tools for perception, chat, screens and scenarios that do not start with `ai_` are used by the scripts (`run_command`, `run_scenario`, `get_scenario_status`) or covered by the automated scenario tests.

## Latest in-game run (0.36.0)

`interactions.py` and `basics.py` passed. `circuit.py` last passed on 0.35.0: 63 of 63 blocks, identical states on and off, in creative and survival. `orientation.py` and `piston.py` were not repeated for this version.

Limits of these checks:

- Flying and driving were tried only over flat, open ground.
- The elytra flight was made with a resistance effect on, so fall damage was not checked.
- The enchanting check confirms an enchantment appeared, not which one.
