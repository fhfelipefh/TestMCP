import re
import sys
import time

from client import cmd, setup, status, tool


def report(label, value):
    print(label, '=>', str(value)[:200].replace('\n', ' '), flush=True)


def position():
    return [int(v) for v in re.findall(r'-?\d+', str(status()['position']))[:3]]


def wait(seconds=200):
    for _ in range(seconds // 4):
        time.sleep(4)
        if status()['task'] == 'idle':
            break
    return status()['lastResult']


def course():
    cmd('fill 90 -60 80 200 -52 140 air')
    cmd('fill 90 -61 80 200 -61 140 grass_block')
    cmd('fill 120 -60 90 121 -58 118 stone_bricks')
    cmd('fill 140 -61 100 150 -61 130 water')
    cmd('fill 140 -63 100 150 -62 130 water')
    cmd('fill 162 -60 82 163 -58 112 oak_log')
    cmd('fill 172 -61 95 176 -61 125 lava')


def ride(kind, nbt, hold=None, perch=False):
    tool('ai_stop')
    tool('ai_leave')
    cmd('kill @e[type=!player]')
    cmd('clear IA_TestMCP')
    cmd('tp IA_TestMCP 100 -60 100')
    cmd('tp @s 95 -60 95')
    if perch:
        cmd('fill 100 -55 98 104 -55 104 oak_leaves[persistent=true]')
        cmd('tp IA_TestMCP 100 -54 100')
    time.sleep(2)
    if hold:
        cmd('give IA_TestMCP ' + hold)
    for _ in range(4):
        cmd('kill @e[type=%s]' % kind)
        cmd('summon %s %s %s' % (kind, '100 -59 102' if kind == 'happy_ghast' else '102 -54 100' if perch else '102 -60 100', nbt))
        time.sleep(0.3 if kind == 'happy_ghast' else 2)
        nearby = tool('ai_look_around', radius=16).replace(' ', '')
        found = re.search(r'"id":(\d+),"type":"minecraft:%s"' % kind, nearby)
        mounted = tool('ai_use', entity_id=int(found.group(1)) if found else -1)
        if not mounted.startswith('ERROR'):
            break
    report(kind + ' mount', mounted)
    if hold:
        tool('ai_use', item=hold)
    started = time.time()
    report(' start', tool('ai_drive', x=195, z=100))
    report(' result', wait())
    report(' position', position())
    report(' health', status().get('health'))
    report(' seconds', int(time.time() - started))


setup()
cmd('difficulty peaceful')
cmd('gamemode survival IA_TestMCP')
course()
for kind, nbt, hold in [('horse', '{Tame:1b,equipment:{saddle:{id:"minecraft:saddle"}}}', None),
                        ('camel', '{Tame:1b,equipment:{saddle:{id:"minecraft:saddle"}}}', None),
                        ('pig', '{equipment:{saddle:{id:"minecraft:saddle"}}}', 'carrot_on_a_stick'),
                        ('happy_ghast', '{equipment:{body:{id:"minecraft:white_harness"}}}', None)]:
    if not sys.argv[1:] or kind in sys.argv[1:]:
        ride(kind, nbt, hold)
if not sys.argv[1:] or 'perch' in sys.argv[1:]:
    ride('camel', '{Tame:1b,equipment:{saddle:{id:"minecraft:saddle"}}}', perch=True)
