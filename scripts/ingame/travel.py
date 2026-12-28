import json
import re
import sys
import time

from client import cmd, setup, status, tool


def report(label, value):
    print(label, '=>', str(value)[:220].replace('\n', ' '), flush=True)


def position():
    return [int(v) for v in re.findall(r'-?\d+', str(status()['position']))[:3]]


def wait(seconds=300):
    for _ in range(seconds // 4):
        time.sleep(4)
        if status()['task'] == 'idle':
            break
    return status()['lastResult']


def reset():
    tool('ai_stop')
    tool('ai_menu', action='close')
    tool('ai_leave')
    cmd('kill @e[type=!player]')
    cmd('clear IA_TestMCP')
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 10')
    time.sleep(1)


def entity(kind):
    out = tool('ai_look_around')
    found = re.search(r'"id"\s*:\s*(\d+)[^}]*' + kind, out) or re.search(kind + r'[^}]*?"id"\s*:\s*(\d+)', out)
    return int(found.group(1)) if found else -1


def equip(name):
    out = tool('ai_menu', action='read')
    slots = re.findall(r'(\d+)=minecraft:%sx' % name, out)
    if slots:
        tool('ai_menu', action='click', slot=int(slots[-1]), mode='quick_move')


def flight(dx, dz):
    reset()
    cmd('give IA_TestMCP elytra')
    cmd('give IA_TestMCP firework_rocket 64')
    equip('elytra')
    x, y, z = position()
    report('flight from', (x, y, z))
    started = time.time()
    report(' start', tool('ai_fly', x=x + dx, z=z + dz))
    report(' result', wait())
    state = status()
    end = position()
    report(' off target', int(((end[0] - x - dx) ** 2 + (end[2] - z - dz) ** 2) ** 0.5))
    report(' health', state.get('health'))
    report(' rockets left', state['inventory'])
    report(' seconds', int(time.time() - started))


def mount(kind, summon, dx, dz, hold=None):
    home()
    cmd('execute at IA_TestMCP run summon %s ~1 ~1 ~ %s' % (kind, summon))
    time.sleep(0.3 if kind == 'happy_ghast' else 2)
    if hold:
        cmd('give IA_TestMCP ' + hold)
    report(kind + ' mount', tool('ai_use', entity_id=entity(kind)))
    if hold:
        tool('ai_use', item=hold)
    x, y, z = position()
    report(' start', tool('ai_drive', x=x + dx, z=z + dz))
    report(' result', wait())
    end = position()
    report(' off target', int(((end[0] - x - dx) ** 2 + (end[2] - z - dz) ** 2) ** 0.5))
    report(' health', status().get('health'))


def boat():
    reset()
    found = re.search(r'\[(-?\d+), (~|-?\d+), (-?\d+)\]', cmd('execute at IA_TestMCP run locate biome minecraft:ocean'))
    if not found:
        report('boat', 'no ocean found')
        return
    x, z = int(found.group(1)), int(found.group(3))
    cmd('tp IA_TestMCP %d 63 %d' % (x, z))
    time.sleep(6)
    cmd('summon oak_boat %d 64 %d' % (x + 1, z))
    time.sleep(2)
    report('boat mount', tool('ai_use', entity_id=entity('boat')))
    report(' start', tool('ai_drive', x=x + 90, z=z + 60))
    report(' result', wait())
    report(' position', position())


def section(name):
    return not sys.argv[1:] or name in sys.argv[1:]


setup('natural-smoke')
cmd('difficulty peaceful')
cmd('gamemode survival IA_TestMCP')
time.sleep(8)
HOME = position()


def home():
    reset()
    cmd('tp IA_TestMCP %d %d %d' % tuple(HOME))
    time.sleep(3)


if section('fly'):
    for offset in ((300, 0), (-250, 300), (0, -600), (450, 450)):
        flight(*offset)
if section('water'):
    home()
    found = re.search(r'\[(-?\d+), (~|-?\d+), (-?\d+)\]', cmd('execute at IA_TestMCP run locate biome minecraft:ocean'))
    if found:
        here = position()
        flight(int(found.group(1)) - here[0], int(found.group(3)) - here[2])
        time.sleep(10)
        report(' floating, health', (status().get('health'), position()))
        flight(HOME[0] - position()[0], HOME[2] - position()[2])
if section('mounts'):
    home()
    mount('horse', '{Tame:1b,equipment:{saddle:{id:"minecraft:saddle"}}}', 100, 40)
    mount('camel', '{Tame:1b,equipment:{saddle:{id:"minecraft:saddle"}}}', -80, 60)
    mount('pig', '{equipment:{saddle:{id:"minecraft:saddle"}}}', 50, -50, 'carrot_on_a_stick')
    mount('happy_ghast', '{equipment:{body:{id:"minecraft:white_harness"}}}', 120, -90)
    boat()
