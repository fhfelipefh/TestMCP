import time
from client import cmd, setup, status, tool


def search(target, radius=256):
    cmd('tp IA_TestMCP 500 -60 500')
    time.sleep(3)
    started = time.time()
    said = tool('ai_search', target=target, radius=radius)
    time.sleep(2)
    while status()['task'] != 'idle':
        time.sleep(3)
    print('%s: %.0fs %s | %s' % (target, time.time() - started, said, status()['lastResult'][:200]), flush=True)


setup()
cmd('gamemode survival IA_TestMCP')
cmd('gamemode spectator @s')
cmd('time set noon')
cmd('gamerule spawn_mobs false')
cmd('kill @e[type=!player]')
cmd('tp @s 500 -40 500')
cmd('forceload add 380 560 396 576')
cmd('setblock 388 -60 568 minecraft:gold_block')
cmd('forceload add 620 380 640 400')
cmd('summon minecraft:sheep 630 -60 390 {NoAI:1b}')
cmd('forceload remove all')
search('gold_block')
search('sheep')
search('diamond_block', 160)
