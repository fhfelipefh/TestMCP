import time
from client import cmd, setup, status, tool

DONE = 'idle'


def run(label, called, limit=200, **arguments):
    started = time.time()
    said = tool(called, **arguments)
    time.sleep(2)
    while status()['task'] != DONE and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | %s | %s' % (label, time.time() - started, said[:150], (now['lastResult'] if now['task'] == DONE else now['task'])[:400]), flush=True)
    print(cmd('data get entity IA_TestMCP Inventory')[:600])


def start(x, *items):
    cmd('tp IA_TestMCP %d -60 600' % x)
    cmd('tp @s %d -40 600' % x)
    cmd('clear IA_TestMCP')
    for item in items:
        cmd('give IA_TestMCP ' + item)
    time.sleep(3)


setup()
cmd('gamemode spectator @s')

start(600, 'stone 1', 'stonecutter 1')
run('stonecutter', 'ai_make', item='stone_brick_slab', count=2)

start(700, 'netherite_upgrade_smithing_template 1', 'diamond_sword 1', 'netherite_ingot 1', 'smithing_table 1')
run('smithing', 'ai_make', item='netherite_sword', count=1)

start(800, 'glass_bottle 3', 'nether_wart 1', 'glistering_melon_slice 1', 'blaze_powder 1', 'brewing_stand 1')
cmd('fill 804 -61 599 806 -61 601 water')
run('brew healing', 'ai_brew', potion='healing', count=3)

start(900, 'glass_bottle 1', 'nether_wart 1', 'sugar 1', 'gunpowder 1', 'blaze_powder 1', 'brewing_stand 1')
cmd('fill 904 -61 599 906 -61 601 water')
run('brew splash swiftness', 'ai_brew', potion='swiftness', form='splash_potion', count=1)
