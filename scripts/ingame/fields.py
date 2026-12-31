import time
from client import cmd, setup, status, tool


def run(label, called, limit=300, **arguments):
    started = time.time()
    tool(called, **arguments)
    time.sleep(2)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | %s | %s' % (label, time.time() - started, now['lastResult'][:250], now['task'][:120]), flush=True)
    print(now['inventory'], flush=True)


def start(x, *items):
    cmd('tp IA_TestMCP %d -60 %d' % (x, x))
    cmd('tp @s %d -40 %d' % (x, x))
    cmd('clear IA_TestMCP')
    for item in items:
        cmd('give IA_TestMCP ' + item)
    time.sleep(3)


def count(label, block, x, y=-60, reach=6):
    total = 0
    for dx in range(-reach, reach + 1):
        for dz in range(-reach, reach + 1):
            if 'Teste concl' in cmd('execute if block %d %d %d %s' % (x + dx, y, x + dz, block)):
                total += 1
    print(label, total, flush=True)


setup()
cmd('gamemode spectator @s')
cmd('time set noon')
cmd('gamerule random_tick_speed 0')
cmd('kill @e[type=!player]')

start(3000, 'wheat_seeds 64', 'oak_log 6', 'cobblestone 4', 'iron_ingot 3', 'crafting_table')
cmd('fill 3012 -61 3000 3014 -61 3002 water')
run('new wheat field', 'ai_field', crop='wheat', width=5, depth=5)
count('wheat planted', 'wheat', 3000, reach=3)

start(3100, 'pumpkin_seeds 16', 'iron_hoe', 'water_bucket')
run('new pumpkin field', 'ai_field', crop='pumpkin', width=5, depth=5)
count('pumpkin stems', 'pumpkin_stem', 3100, reach=3)

start(3200, 'sugar_cane 8')
cmd('fill 3203 -61 3198 3203 -61 3202 water')
run('cane along water', 'ai_field', crop='sugar_cane')
count('cane planted', 'sugar_cane', 3200)

start(3300)
cmd('fill 3302 -61 3300 3304 -61 3300 soul_sand')
cmd('fill 3302 -60 3300 3304 -60 3300 nether_wart[age=3]')
cmd('setblock 3302 -61 3303 sand')
cmd('fill 3302 -60 3303 3302 -59 3303 cactus')
cmd('setblock 3299 -61 3296 farmland')
cmd('setblock 3300 -60 3296 pumpkin')
cmd('setblock 3299 -60 3296 attached_pumpkin_stem[facing=east]')
cmd('setblock 3296 -60 3300 melon')
cmd('setblock 3295 -61 3300 farmland')
cmd('setblock 3295 -60 3300 attached_melon_stem[facing=east]')
time.sleep(2)
run('wart, cactus, pumpkin, melon', 'ai_farm')
