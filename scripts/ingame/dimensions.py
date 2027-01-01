import math
import random
import re
import sys
import time

from client import cmd, setup, status, tool

NETHER = 'minecraft:the_nether'
END = 'minecraft:the_end'
SADDLE = 'equipment:{saddle:{id:"minecraft:saddle"}}'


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


def inside(dimension, command):
    return cmd('execute in %s run %s' % (dimension, command))


def outcome(started):
    report(' result', wait())
    time.sleep(3)
    state = status()
    report(' position', state.get('position'))
    report(' dimension', cmd('data get entity IA_TestMCP Dimension')[-60:])
    report(' health', state.get('health'))
    report(' seconds', int(time.time() - started))


def reset():
    tool('ai_stop')
    tool('ai_menu', action='close')
    tool('ai_leave')
    cmd('clear IA_TestMCP')
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 10')


def move(dimension, x, y, z):
    reset()
    inside(dimension, 'tp @s %d %d %d' % (x, y + 6, z))
    inside(dimension, 'tp IA_TestMCP %d %d %d' % (x, y, z))
    time.sleep(6)
    inside(dimension, 'kill @e[type=!player]')
    cmd('effect give IA_TestMCP instant_health 1 10')
    time.sleep(1)


def arena(dimension, floor, fill):
    move(dimension, 1000, floor + 1, 1000)
    inside(dimension, 'fill 990 %d 990 1060 %d 1012 air' % (floor, floor + 12))
    inside(dimension, 'fill 990 %d 990 1060 %d 1012 %s' % (floor - 2, floor - 1, fill))
    inside(dimension, 'fill 990 %d 990 1006 %d 1012 obsidian' % (floor - 2, floor - 1))
    inside(dimension, 'fill 1044 %d 990 1060 %d 1012 obsidian' % (floor - 2, floor - 1))
    move(dimension, 1000, floor, 1000)


def elytra(dx, dz):
    cmd('give IA_TestMCP elytra')
    cmd('give IA_TestMCP firework_rocket 64')
    out = tool('ai_menu', action='read')
    slots = re.findall(r'(\d+)=minecraft:elytrax', out)
    if slots:
        tool('ai_menu', action='click', slot=int(slots[-1]), mode='quick_move')
    x, y, z = position()
    report(' from', (x, y, z))
    started = time.time()
    report(' start', tool('ai_fly', x=x + dx, z=z + dz, risky=True))
    outcome(started)


def mount(dimension, kind, nbt, target, hold=None, lift=0):
    if hold:
        cmd('give IA_TestMCP ' + hold)
    for _ in range(4):
        inside(dimension, 'kill @e[type=%s]' % kind)
        inside(dimension, 'execute at IA_TestMCP run summon %s ~2 ~%d ~ %s' % (kind, lift, nbt))
        time.sleep(0.3 if kind == 'happy_ghast' else 2)
        nearby = tool('ai_look_around', radius=16).replace(' ', '')
        found = re.search(r'"id":(\d+),"type":"minecraft:%s"' % kind, nearby)
        mounted = tool('ai_use', entity_id=int(found.group(1)) if found else -1)
        if not mounted.startswith('ERROR'):
            break
    report(kind + ' mount', mounted)
    started = time.time()
    report(' start', tool('ai_drive', x=target[0], z=target[1]))
    outcome(started)


def wild(dimension, y):
    reset()
    inside(dimension, 'tp @s 0 %d 0' % y)
    inside(dimension, 'tp IA_TestMCP 0 %d 0' % y)
    time.sleep(8)
    report('spread', inside(dimension, 'spreadplayers 0 0 0 40 under %d false IA_TestMCP' % y))
    time.sleep(3)
    cmd('effect give IA_TestMCP instant_health 1 10')
    x, height, z = position()
    move(dimension, x, height, z)


def section(name):
    return not sys.argv[1:] or name in sys.argv[1:]


setup('natural-smoke')
cmd('difficulty peaceful')
cmd('gamemode survival IA_TestMCP')
cmd('gamemode creative @s')

if section('nether'):
    wild(NETHER, 100)
    report('nether walk', position())
    x, y, z = position()
    started = time.time()
    report(' start', tool('ai_goto', x=x + 25, y=y, z=z + 15))
    outcome(started)
    for offset in ((120, 40), (-90, -90)):
        wild(NETHER, 100)
        report('nether flight', offset)
        elytra(*offset)
    arena(NETHER, 60, 'lava')
    mount(NETHER, 'strider', '{%s}' % SADDLE, (1052, 1000), 'warped_fungus_on_a_stick')
    arena(NETHER, 60, 'lava')
    mount(NETHER, 'happy_ghast', '{equipment:{body:{id:"minecraft:white_harness"}}}', (1052, 1000), lift=1)
    arena(NETHER, 60, 'netherrack')
    mount(NETHER, 'horse', '{Tame:1b,%s}' % SADDLE, (1052, 1000))

if section('end'):
    move(END, 0, 80, 40)
    report('end spread', inside(END, 'spreadplayers 0 40 0 10 false IA_TestMCP'))
    time.sleep(3)
    report('end flight over the island', position())
    elytra(-50, -90)
    move(END, 0, 80, 40)
    inside(END, 'spreadplayers 0 40 0 10 false IA_TestMCP')
    time.sleep(3)
    report('end flight to the void', position())
    elytra(0, 400)
    arena(END, 70, 'air')
    mount(END, 'happy_ghast', '{equipment:{body:{id:"minecraft:white_harness"}}}', (1052, 1000), lift=1)
    arena(END, 70, 'end_stone')
    mount(END, 'horse', '{Tame:1b,%s}' % SADDLE, (1052, 1000))

def routes(count, seed):
    pick = random.Random(seed)
    for _ in range(count):
        angle = pick.uniform(0, 2 * math.pi)
        radius = pick.uniform(100, 280)
        yield int(radius * math.cos(angle)), int(radius * math.sin(angle))


if sys.argv[1:2] == ['netherfly']:
    count = int(sys.argv[2]) if len(sys.argv) > 2 else 40
    only = [int(n) for n in sys.argv[4].split(',')] if len(sys.argv) > 4 else range(count)
    for index, offset in enumerate(routes(count, int(sys.argv[3]) if len(sys.argv) > 3 else 1)):
        if index not in only:
            continue
        wild(NETHER, 100)
        cmd('say ROUTE %d' % index)
        report('nether flight %d' % index, offset)
        elytra(*offset)
        wait(240)
        time.sleep(3)
        report(' final', status().get('lastResult'))
