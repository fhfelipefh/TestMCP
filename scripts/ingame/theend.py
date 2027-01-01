import re
import sys
import time

from client import cmd, setup, status, tool


def run(label, seconds):
    started = time.time()
    print(label, 'said:', tool('ai_end')[:200], flush=True)
    time.sleep(3)
    while status().get('task') != 'idle' and time.time() - started < seconds:
        time.sleep(5)
        if int(time.time() - started) % 60 < 5:
            print(' ', status().get('position'), status().get('task')[:120], flush=True)
    now = status()
    print('%s: %.0fs, health %s | %s' % (label, time.time() - started, now.get('health'),
                                         now.get('lastResult')[:220]))
    print(cmd('data get entity IA_TestMCP Dimension')[-50:], flush=True)


def kit():
    cmd('clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 10')
    cmd('give IA_TestMCP ender_eye 40')
    cmd('give IA_TestMCP diamond_pickaxe')
    cmd('give IA_TestMCP cobblestone 256')


def room(x):
    cmd('fill %d -61 -5 %d -61 5 stone' % (x - 5, x + 5))
    for offset in (-1, 0, 1):
        cmd('setblock %d -60 -2 end_portal_frame[facing=south]' % (x + offset))
        cmd('setblock %d -60 2 end_portal_frame[facing=north]' % (x + offset))
        cmd('setblock %d -60 %d end_portal_frame[facing=east]' % (x - 2, offset))
        cmd('setblock %d -60 %d end_portal_frame[facing=west]' % (x + 2, offset))


if 'far' in sys.argv:
    setup('natural-smoke')
    cmd('difficulty peaceful')
    cmd('gamemode spectator @s')
    found = re.search(r'\[(-?\d+), (~|-?\d+), (-?\d+)\]', cmd('locate structure minecraft:stronghold'))
    x, z = int(found.group(1)), int(found.group(3))
    print('stronghold', x, z)
    cmd('tp @s %d 120 %d' % (x - 250, z))
    cmd('tp IA_TestMCP %d 120 %d' % (x - 250, z))
    time.sleep(10)
    cmd('spreadplayers %d %d 0 16 false IA_TestMCP' % (x - 250, z))
    kit()
    time.sleep(3)
    run('from 250 blocks', 1300)
else:
    setup()
    cmd('gamemode spectator @s')
    cmd('tp IA_TestMCP 17000 -60 8')
    cmd('tp @s 17000 -40 8')
    time.sleep(5)
    room(17000)
    kit()
    time.sleep(2)
    run('portal room', 120)
