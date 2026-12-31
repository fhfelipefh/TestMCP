import time

from client import cmd, setup, status, tool

ARMOR = ('iron_helmet', 'iron_chestplate', 'iron_leggings', 'iron_boots', 'iron_sword', 'cooked_beef 16')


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


def run(label, name, seconds=240, **arguments):
    started = time.time()
    print(label, 'said:', tool(name, **arguments)[:240], flush=True)
    time.sleep(3)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < seconds:
        time.sleep(3)
    now = status()
    print('%s: %.0fs, health %s | %s' % (label, time.time() - started, now.get('health'), now['lastResult'][:200]))
    print(now.get('inventory'), flush=True)


def hunt(label, x, mob, item, count, night=False):
    prepare(x, ARMOR)
    cmd('time set %s' % ('midnight' if night else 'noon'))
    for offset in range(4):
        cmd('summon %s %d -60 %d' % (mob, x + 8 + offset * 2, offset * 3 - 4))
    run(label, 'ai_make', item=item, count=count)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
cmd('difficulty easy')
prepare(10000, ['gravel 40'])
run('flint from gravel', 'ai_make', item='flint', count=2)
hunt('blaze rods', 10200, 'blaze', 'blaze_rod', 2)
hunt('ender pearl', 10400, 'enderman', 'ender_pearl', 1, True)
hunt('gunpowder', 10600, 'creeper', 'gunpowder', 2)
cmd('time set noon')
prepare(10800, ['bucket 2', 'flint_and_steel'])
cmd('fill 10806 -61 2 10807 -61 3 water')
cmd('fill 10790 -61 -6 10793 -61 6 lava')
run('portal from water and lava', 'ai_portal_build', 420)
