import sys
import time

from client import cmd, setup, status, tool


def wait(label, seconds=150):
    for _ in range(seconds // 3):
        time.sleep(3)
        if status()['task'] == 'idle':
            break
    now = status()
    print(label, '|', now['lastResult'][:180], '| health', now['health'], flush=True)


def stage(x):
    tool('ai_stop')
    tool('ai_leave')
    cmd('kill @e[type=!player]')
    cmd('fill %d -60 -16 %d -52 16 air' % (x - 16, x + 16))
    cmd('fill %d -61 -16 %d -61 16 grass_block' % (x - 16, x + 16))
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('tp @s %d -50 12' % x)
    time.sleep(3)
    cmd('clear IA_TestMCP')


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
cmd('time set noon')
wanted = sys.argv[1:] or ['horse', 'mounts', 'tree', 'giant', 'night', 'bed']

if 'horse' in wanted:
    stage(25000)
    cmd('give IA_TestMCP saddle')
    cmd('summon horse 25005 -60 2')
    print(tool('ai_tame', animal='horse')[:160], flush=True)
    wait('horse')
    print(cmd('data get entity @e[type=horse,limit=1] equipment')[-160:], flush=True)

if 'tree' in wanted:
    for give in ([], ['oak_sapling']):
        stage(25200)
        cmd('give IA_TestMCP iron_axe')
        for item in give:
            cmd('give IA_TestMCP ' + item)
        cmd('fill 25205 -60 0 25205 -56 0 oak_log')
        cmd('fill 25203 -57 -2 25207 -55 2 oak_leaves[persistent=true] keep')
        print(tool('ai_fell', count=4)[:160], flush=True)
        wait('tree with %s' % (give or 'no sapling'))
        print(cmd('execute if block 25205 -60 0 oak_sapling run say PLANTED')[-80:], flush=True)

if 'night' in wanted:
    stage(25400)
    cmd('give IA_TestMCP cobblestone 40')
    cmd('time set midnight')
    time.sleep(20)
    wait('night shelter', 90)
    print(cmd('execute if block 25401 -60 0 cobblestone run say WALL')[-80:], flush=True)
    cmd('time set day')
    time.sleep(20)
    wait('morning', 40)
    print(cmd('execute if block 25400 -60 1 air run say DOOR')[-80:], flush=True)

if 'mounts' in wanted:
    for x, animal in ((25600, 'donkey'), (25700, 'mule')):
        stage(x)
        cmd('give IA_TestMCP saddle')
        cmd('summon %s %d -60 2' % (animal, x + 5))
        tool('ai_tame', animal='horse')
        wait(animal)
        print(cmd('data get entity @e[type=%s,limit=1] equipment' % animal)[-120:], flush=True)

if 'giant' in wanted:
    stage(25800)
    cmd('give IA_TestMCP iron_axe')
    cmd('give IA_TestMCP dark_oak_sapling 4')
    cmd('fill 25805 -60 0 25806 -57 1 dark_oak_log')
    cmd('fill 25804 -58 -1 25807 -56 2 dark_oak_leaves[persistent=true] keep')
    tool('ai_fell', count=8)
    wait('dark oak')
    for x, z in ((25805, 0), (25806, 0), (25805, 1), (25806, 1)):
        print(cmd('execute if block %d -60 %d dark_oak_sapling run say PLANTED' % (x, z))[-60:], flush=True)

if 'bed' in wanted:
    stage(25900)
    cmd('give IA_TestMCP red_bed')
    cmd('time set midnight')
    time.sleep(15)
    print('in bed |', status()['task'], '|', cmd('data get entity IA_TestMCP sleeping_pos')[-90:], flush=True)
    cmd('time set day')
    wait('woke', 40)
