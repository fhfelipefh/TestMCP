import sys
import time

from client import cmd, setup, status, tool


def stage(x, *gives):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('fill %d -60 -10 %d -52 10 air' % (x - 10, x + 10))
    cmd('fill %d -63 -10 %d -61 10 dirt' % (x - 10, x + 10))
    cmd('time set noon')
    cmd('tp @s %d -50 12' % x)
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 5')
    cmd('clear IA_TestMCP')
    time.sleep(2)
    for give in gives:
        cmd('give IA_TestMCP ' + give)


def report(label, seconds, *checks):
    time.sleep(seconds)
    now = status()
    found = [cmd(check)[-90:] for check in checks]
    print(label, '| health', now['health'], '|', now['position'], '|', now['lastResult'][:90], '|', found,
          '|', now['inventory'], flush=True)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
wanted = sys.argv[1:] or ['ledge', 'protect', 'store', 'tool', 'food', 'crowd', 'snow', 'torch']

if 'ledge' in wanted:
    stage(27000)
    cmd('fill 26996 -53 -2 27000 -53 2 stone')
    sneaking = '{type:"minecraft:entity_properties",entity:"this",predicate:{flags:{is_sneaking:true}}}'
    for spot, label in (('27000.9', 'at edge'), ('26998.5', 'middle')):
        cmd('tp IA_TestMCP %s -52 0.5' % spot)
        report(label, 3, 'execute as IA_TestMCP if predicate %s run say SNEAKING' % sneaking)

if 'protect' in wanted:
    stage(27100, 'iron_sword')
    cmd('gamemode survival @s')
    cmd('tp @s 27103 -60 5')
    cmd('summon zombie 27104 -60 5 {equipment:{head:{id:"leather_helmet"}}}')
    cmd('damage @s 1 mob_attack by @e[type=zombie,limit=1]')
    report('protect', 12, 'execute if entity @e[type=zombie] run say ZOMBIE ALIVE')
    cmd('effect give @s instant_health 1 5')
    cmd('give IA_TestMCP splash_potion[potion_contents="strong_healing"] 1')
    cmd('damage @s 14')
    report('heal owner', 10, 'data get entity @s Health')
    cmd('gamemode spectator @s')

if 'store' in wanted:
    stage(27200)
    cmd('setblock 27203 -60 0 chest')
    cmd('item replace block 27203 -60 0 container.0 with dirt 1')
    tool('ai_container', x=27203, y=-60, z=0, mode='list')
    cmd('give IA_TestMCP dirt 2240')
    report('overflow', 30)

if 'tool' in wanted:
    stage(27300, 'iron_ingot 3', 'oak_planks 8', 'crafting_table', 'iron_pickaxe[damage=245]')
    report('worn tool', 30)
    print(status()['lastResult'], flush=True)

if 'food' in wanted:
    stage(27400, 'iron_sword')
    for x in (3, 5, 7):
        cmd('summon cow %d -60 2' % (27400 + x))
    cmd('effect give IA_TestMCP hunger 20 200')
    report('no food', 45, 'data get entity IA_TestMCP foodLevel')

if 'crowd' in wanted:
    stage(27500)
    cmd('damage IA_TestMCP 8')
    for x, z in ((2, 0), (-2, 0), (0, 2), (0, -2)):
        cmd('summon zombie %d -60 %d {NoAI:1b}' % (27500 + x, z))
    report('outnumbered', 8)

if 'snow' in wanted:
    stage(27600)
    cmd('fill 27600 -60 0 27600 -59 0 powder_snow')
    report('powder snow', 10, 'execute if block 27600 -60 0 powder_snow run say STILL SNOW')

if 'torch' in wanted:
    stage(27700, 'torch 4')
    cmd('time set midnight')
    report('dark', 14, 'execute if block 27700 -60 0 torch run say TORCH')
