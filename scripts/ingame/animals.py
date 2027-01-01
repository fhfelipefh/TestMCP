import time

from client import cmd, setup, status, tool


def beside(what, x, z):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('tp IA_TestMCP 24000 -60 0')
    cmd('summon %s %d -60 %d' % (what, 24000 + x, z))
    time.sleep(2)


def run(label, name, **arguments):
    print(label, 'said:', tool(name, **arguments)[:160], flush=True)
    for _ in range(50):
        time.sleep(3)
        if status()['task'] == 'idle':
            break
    now = status()
    print(label, '|', now['lastResult'][:160], '|', now['inventory'], flush=True)


setup()
cmd('gamemode spectator @s')
cmd('gamerule spawn_mobs false')
cmd('gamemode survival IA_TestMCP')
cmd('tp IA_TestMCP 24000 -60 0')
cmd('tp @s 24000 -50 10')
time.sleep(5)
cmd('fill 23980 -60 -20 24020 -56 20 air')
for give in ('shears', 'bucket 2', 'bone 32', 'cod 32'):
    cmd('give IA_TestMCP ' + give)
cmd('kill @e[type=!player]')
for x in (3, 6, 9):
    cmd('summon sheep %d -60 3' % (24000 + x))
run('shear', 'ai_shear', count=3)
run('shear again', 'ai_shear', count=1)
beside('cow', -4, -3)
run('milk', 'ai_milk', count=2)
beside('wolf', -5, 4)
run('tame wolf', 'ai_tame', animal='wolf')
beside('cat', 4, -5)
run('tame cat', 'ai_tame', animal='cat')
cmd('give IA_TestMCP wheat_seeds 32')
beside('parrot', 3, 3)
run('tame parrot', 'ai_tame', animal='parrot')
