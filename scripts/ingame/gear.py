import sys
import time

from client import cmd, setup, status, tool


def prepare(x, gives):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('tp @s %d -40 0' % x)
    cmd('clear IA_TestMCP')
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 4 true')
    for give in gives:
        cmd('give IA_TestMCP ' + give)
    time.sleep(4)


def run(label, **arguments):
    started = time.time()
    print(label, 'said:', tool('ai_gear', **arguments)[:240], flush=True)
    time.sleep(3)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < 240:
        time.sleep(3)
    print('%s: %.0fs | %s' % (label, time.time() - started, status()['lastResult'][:260]))
    print(cmd('data get entity IA_TestMCP equipment')[-260:], flush=True)


def skeletons(label, x, gives):
    prepare(x, ['iron_sword'] + gives)
    cmd('time set midnight')
    for offset in range(3):
        cmd('summon skeleton %d -60 %d' % (x + 10, offset * 3 - 3))
    lowest = 20.0
    print(label, 'said:', tool('ai_make', item='bone', count=3)[:160], flush=True)
    for _ in range(20):
        time.sleep(1)
        lowest = min(lowest, status().get('health') or 0)
    print('%s: lowest health %.1f' % (label, lowest), flush=True)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
cmd('difficulty easy')
if not sys.argv[1:]:
    prepare(11000, ['iron_ingot 40', 'oak_log 8', 'crafting_table'])
    run('iron gear')
    prepare(11200, ['cobblestone 8', 'oak_log 8', 'crafting_table'])
    run('only wood and stone')
for turn in range(3):
    skeletons('skeletons without shield %d' % turn, 11400 + turn * 200, [])
    skeletons('skeletons with shield %d' % turn, 12000 + turn * 200, ['shield'])
