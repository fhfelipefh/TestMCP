import re
import time
from client import cmd, setup, status, tool


def run(label, called, limit=300, **arguments):
    started = time.time()
    print(label, 'said:', tool(called, **arguments)[:300], flush=True)
    time.sleep(2)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | %s | %s' % (label, time.time() - started, now['lastResult'][-260:], now['task'][:120]), flush=True)
    print(now['inventory'], flush=True)


def start(x, *items):
    cmd('tp IA_TestMCP %d -60 %d' % (x, x))
    cmd('tp @s %d -40 %d' % (x, x))
    cmd('clear IA_TestMCP')
    for item in items:
        cmd('give IA_TestMCP ' + item)
    time.sleep(3)


def count(label, block, x, reach=6, y=-60):
    said = cmd('fill %d %d %d %d %d %d structure_void replace %s' % (
        x - reach, y, x - reach, x + reach, y, x + reach, block))
    found = re.findall(r'(\d+) bloco', said)
    print(label, found[0] if found else said[-80:], flush=True)


setup()
cmd('gamemode spectator @s')
cmd('time set noon')
cmd('gamerule random_tick_speed 0')
cmd('kill @e[type=!player]')

for x, crop, seed, block in ((5000, 'carrot', 'carrot', 'carrots'), (5100, 'potato', 'potato', 'potatoes'),
                             (5200, 'beetroot', 'beetroot_seeds', 'beetroots'),
                             (5300, 'melon', 'melon_seeds', 'melon_stem')):
    start(x, seed + ' 40', 'wooden_hoe', 'water_bucket')
    run('new %s field' % crop, 'ai_field', crop=crop, width=5, depth=5)
    count(crop + ' planted', block, x, 3)

start(5400, 'wheat_seeds 100', 'oak_log 6', 'iron_ingot 3', 'crafting_table')
cmd('fill 5412 -61 5400 5414 -61 5402 water')
run('9x9 wheat, tools and water from scratch', 'ai_field', crop='wheat', width=9, depth=9)
count('wheat planted', 'wheat', 5400)

start(5500, 'nether_wart 6')
cmd('fill 5502 -61 5500 5507 -61 5500 soul_sand')
time.sleep(1)
run('nether wart on soul sand', 'ai_field', crop='nether_wart')
count('wart planted', 'nether_wart', 5500)

for x, block, age, seed in ((5600, 'potatoes', 7, 'potato'), (5700, 'beetroots', 3, 'beetroot_seeds')):
    start(x)
    cmd('fill %d -61 %d %d -61 %d farmland[moisture=7]' % (x + 2, x, x + 6, x + 1))
    cmd('fill %d -60 %d %d -60 %d %s[age=%d]' % (x + 2, x, x + 6, x + 1, block, age))
    run('harvest and replant ' + block, 'ai_farm')
    count(block + ' standing', block, x)

start(5800, 'wooden_hoe', 'wheat_seeds 16')
cmd('setblock 5804 -61 5800 water')
cmd('fill 5802 -61 5801 5806 -61 5802 dirt')
time.sleep(1)
run('till and sow with ai_farm', 'ai_farm')
count('wheat sown', 'wheat', 5800)

start(5900, 'beetroot_seeds 640', 'melon_seeds 640', 'pumpkin_seeds 640', 'wheat_seeds 320', 'chest 2')
run('full of seeds', 'ai_farm')

start(6000, 'crafting_table')
cmd('fill 6002 -61 6000 6006 -61 6001 farmland[moisture=7]')
cmd('fill 6002 -60 6000 6006 -60 6001 wheat[age=7]')
time.sleep(1)
run('bread from the field', 'ai_make', item='bread', count=3)

start(6100, 'crafting_table')
cmd('fill 6102 -61 6100 6106 -61 6100 sand')
cmd('fill 6102 -61 6101 6106 -61 6101 water')
cmd('fill 6102 -60 6100 6106 -59 6100 sugar_cane')
time.sleep(1)
run('paper from cane', 'ai_make', item='paper', count=3)

start(6200, 'melon_seeds 8', 'pumpkin_seeds 8', 'wooden_hoe', 'water_bucket')
run('pumpkin field to grow', 'ai_field', crop='pumpkin', width=5, depth=5)
cmd('gamerule random_tick_speed 3000')
time.sleep(40)
cmd('gamerule random_tick_speed 0')
time.sleep(2)
run('harvest grown pumpkins', 'ai_farm')
