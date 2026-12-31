import time

from client import cmd, setup, status, tool


def night(label, x, gives):
    tool('ai_stop')
    cmd('time set noon')
    cmd('kill @e[type=!player]')
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('tp @s %d -40 0' % x)
    cmd('clear IA_TestMCP')
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 4 true')
    for give in gives:
        cmd('give IA_TestMCP ' + give)
    time.sleep(4)
    started = time.time()
    print(label, 'said:', tool('ai_shelter')[:200], flush=True)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < 90:
        time.sleep(2)
    print('%s: %.0fs | %s' % (label, time.time() - started, status()['lastResult'][:200]), flush=True)
    cmd('time set midnight')
    for offset in range(3):
        cmd('summon zombie %d -60 %d' % (x + 6, offset * 2 - 2))
        cmd('summon skeleton %d -60 %d' % (x - 8, offset * 2 - 2))
    lowest = 20.0
    for _ in range(30):
        time.sleep(1)
        lowest = min(lowest, status().get('health') or 0)
    print('%s: lowest health %.1f in 30s with monsters outside, at %s' % (label, lowest, status()['position']))


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
cmd('difficulty easy')
night('carrying blocks', 14000, ['cobblestone 32', 'torch 4'])
night('digging dirt', 14300, [])
