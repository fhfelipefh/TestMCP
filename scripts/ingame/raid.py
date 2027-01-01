import re
import time

from client import cmd, setup, status, tool

GEAR = ('netherite_sword[enchantments={sharpness:5}]', 'netherite_helmet', 'netherite_chestplate',
        'netherite_leggings', 'netherite_boots', 'iron_axe', 'golden_apple 32', 'cooked_beef 32', 'shield',
        'bow[enchantments={power:5,infinity:1}]', 'arrow', 'cobblestone 64', 'ominous_bottle')


def locate(what):
    for _ in range(4):
        found = re.search(r'\[(-?\d+), ~, (-?\d+)\]', cmd('locate structure ' + what))
        if found:
            return int(found.group(1)), int(found.group(2))
        time.sleep(15)


setup('natural-smoke')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
x, z = locate('#minecraft:village')
cmd('gamemode spectator @s')
cmd('tp @s %d 180 %d' % (x, z))
cmd('tp IA_TestMCP %d 200 %d' % (x, z))
cmd('effect give IA_TestMCP slow_falling 30 0')
time.sleep(12)
cmd('spreadplayers %d %d 0 12 false IA_TestMCP' % (x, z))
cmd('effect give IA_TestMCP instant_health 1 5')
time.sleep(3)
cmd('clear IA_TestMCP')
for give in GEAR:
    cmd('give IA_TestMCP ' + give)
cmd('gamemode creative @s')
cmd('tp @s %d 150 %d' % (x, z))
tool('ai_totem')
last = None
for number in range(150):
    time.sleep(10)
    now = status()
    task = now.get('task', '')[:75]
    if task != last or number % 6 == 0:
        print(now.get('position'), '| health %.0f |' % now.get('health', 0), task, flush=True)
        last = task
    if task == 'idle':
        break
print('result |', status().get('lastResult', '')[:250], flush=True)
