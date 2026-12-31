import time

from client import cmd, setup, status, tool


def run(label, z, gives):
    tool('ai_stop')
    cmd('tp IA_TestMCP 9000 -60 %d' % z)
    cmd('tp @s 9000 -40 %d' % z)
    cmd('clear IA_TestMCP')
    for give in gives:
        cmd('give IA_TestMCP ' + give)
    time.sleep(3)
    started = time.time()
    print(label, 'said:', tool('ai_portal_build')[:200], flush=True)
    time.sleep(2)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < 200:
        time.sleep(3)
    print('%s: %.0fs | %s' % (label, time.time() - started, status()['lastResult'][:220]), flush=True)
    print(status()['inventory'], flush=True)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
run('with flint and steel', 9000, ['obsidian 10', 'flint_and_steel', 'dirt'])
tool('ai_portal')
time.sleep(20)
print('dimension', cmd('data get entity IA_TestMCP Dimension')[-60:])
cmd('execute in minecraft:overworld run tp IA_TestMCP 9100 -60 9100')
time.sleep(5)
run('flint from gravel', 9200, ['obsidian 10', 'gravel 40', 'iron_ingot', 'dirt 2'])
cmd('fill 9396 -60 9396 9399 -58 9397 obsidian')
run('mining the obsidian', 9400, ['diamond_pickaxe', 'flint_and_steel', 'dirt'])
run('nothing', 9600, [])
