import re
import sys
import time

from client import cmd, setup, status, tool


def wait(label, seconds):
    last = None
    for _ in range(seconds // 10):
        time.sleep(10)
        now = status()
        line = '%s | %s | health %.0f | %s' % (label, now.get('position'), now.get('health', 0), now.get('task', '')[:70])
        if now.get('task', '')[:20] != last or _ % 6 == 0:
            print(line, flush=True)
            last = now.get('task', '')[:20]
        if now.get('task') == 'idle':
            break
    print(label, '| result |', status().get('lastResult', '')[:300], flush=True)


def locate(what):
    for _ in range(3):
        found = re.search(r'\[(-?\d+), ~, (-?\d+)\]', cmd('locate structure ' + what))
        if found:
            break
        time.sleep(15)
    return int(found.group(1)), int(found.group(2))


def arrive(x, z):
    tool('ai_stop')
    cmd('gamemode spectator @s')
    cmd('tp @s %d 180 %d' % (x, z))
    cmd('tp IA_TestMCP %d 200 %d' % (x, z))
    cmd('effect give IA_TestMCP slow_falling 30 0')
    time.sleep(8)
    cmd('spreadplayers %d %d 0 12 false IA_TestMCP' % (x, z))
    cmd('effect give IA_TestMCP instant_health 1 5')
    time.sleep(3)
    cmd('clear IA_TestMCP')


def gear():
    for give in ('netherite_sword[enchantments={sharpness:5}]', 'netherite_helmet', 'netherite_chestplate',
                 'netherite_leggings', 'netherite_boots', 'iron_axe', 'iron_pickaxe', 'golden_apple 16',
                 'cooked_beef 32', 'shield', 'bow[enchantments={power:5,infinity:1}]', 'arrow', 'cobblestone 64', 'torch 16'):
        cmd('give IA_TestMCP ' + give)


setup('natural-smoke')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
wanted = sys.argv[1:] or ['village', 'mansion']

if 'village' in wanted:
    x, z = locate('#minecraft:village')
    arrive(x + 300, z)
    print('village at', x, z, flush=True)
    gear()
    tool('ai_village', radius=512)
    wait('village', 520)

if 'mansion' in wanted:
    x, z = locate('minecraft:mansion')
    arrive(x + 200, z)
    gear()
    cmd('give IA_TestMCP filled_map[map_decorations={m:{type:"minecraft:mansion",x:%d.0,z:%d.0,rotation:0.0}}]' % (x, z))
    cmd('spreadplayers %d %d 0 8 false @s' % (x + 200, z))
    cmd('gamemode creative @s')
    tool('ai_totem')
    wait('mansion', 400)
    print(cmd('clear @s totem_of_undying 0')[-90:], flush=True)

if 'daily' in wanted:
    tool('ai_stop')
    cmd('gamemode spectator @s')
    for label, gives, call, args, seconds in (
            ('fell', ['iron_axe'], 'ai_fell', {'count': 8}, 150),
            ('mine', ['iron_pickaxe', 'torch 16', 'cobblestone 32'], 'ai_mine', {'block': 'coal_ore', 'count': 3}, 150),
            ('shelter', ['cobblestone 64'], 'ai_shelter', {}, 90),
            ('farm', ['iron_hoe', 'wheat_seeds 16', 'water_bucket', 'dirt 32'], 'ai_field', {'crop': 'wheat', 'width': 3,
                                                                                  'depth': 3}, 150)):
        tool('ai_stop')
        cmd('clear IA_TestMCP')
        cmd('effect give IA_TestMCP instant_health 1 5')
        for give in gives:
            cmd('give IA_TestMCP ' + give)
        time.sleep(1)
        print(label, '|', tool(call, **args)[:150], flush=True)
        wait(label, seconds)
