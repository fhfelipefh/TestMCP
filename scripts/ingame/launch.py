import re
import time

from client import cmd, setup, status, tool


def report(label, value):
    print(label, '=>', str(value)[:200].replace('\n', ' '), flush=True)


def has(block, box):
    return 'ERROR' not in cmd('execute if block %s %s' % (box, block))


def wait(seconds=200):
    for _ in range(seconds // 4):
        time.sleep(4)
        if status()['task'] == 'idle':
            break
    return status()['lastResult']


def room(roof, above=None):
    tool('ai_stop')
    cmd('tp @s 100 -50 80')
    cmd('tp IA_TestMCP 130 -60 130')
    cmd('fill 90 -60 90 114 -50 114 air')
    cmd('fill 96 -60 96 104 -58 104 stone_bricks hollow')
    cmd('fill 97 -60 97 103 -58 103 air')
    cmd('fill 96 -57 96 104 -57 104 %s' % roof)
    if above:
        cmd('fill 96 -56 96 104 -56 104 %s' % above)
    cmd('kill @e[type=!player]')
    cmd('clear IA_TestMCP')
    cmd('tp IA_TestMCP 100 -60 100')
    cmd('give IA_TestMCP elytra')
    cmd('give IA_TestMCP firework_rocket 64')
    cmd('give IA_TestMCP iron_shovel')
    time.sleep(1)
    slots = re.findall(r'(\d+)=minecraft:elytrax', tool('ai_menu', action='read'))
    if slots:
        tool('ai_menu', action='click', slot=int(slots[-1]), mode='quick_move')


def attempt(name):
    report(name, tool('ai_fly', x=250, z=100))
    report(' result', wait())
    report(' health', status().get('health'))


setup()
cmd('difficulty peaceful')
cmd('gamemode survival IA_TestMCP')
room('dirt')
attempt('dirt roof')
room('stone_bricks')
attempt('built roof')
report(' roof intact', has('stone_bricks', '100 -57 100'))
room('dirt', 'lava')
attempt('lava above the roof')
report(' roof intact', has('dirt', '100 -57 100'))
room('oak_leaves[persistent=false]')
attempt('leaf roof')
