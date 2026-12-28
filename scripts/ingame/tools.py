import json
import re
import sys
import time

from client import cmd, setup, status, tool


def report(label, value):
    print(label, '=>', str(value)[:200].replace('\n', ' '), flush=True)


def block(x, y, z, state):
    return 'ERROR' not in cmd('execute if block %d %d %d %s' % (x, y, z, state))


def wait(seconds=120):
    for _ in range(seconds // 3):
        time.sleep(3)
        if status()['task'] == 'idle':
            break
    return status()['lastResult']


def inventory():
    return status()['inventory']


def reset(x=100, z=100, *items):
    tool('ai_stop')
    tool('ai_menu', action='close')
    tool('ai_leave')
    cmd('kill @e[type=!player]')
    cmd('fill %d -60 %d %d -52 %d air' % (x - 12, z - 12, x + 12, z + 12))
    cmd('fill %d -61 %d %d -61 %d grass_block' % (x - 12, z - 12, x + 12, z + 12))
    cmd('clear IA_TestMCP')
    cmd('tp IA_TestMCP %d -60 %d' % (x, z))
    cmd('tp @s %d -60 %d' % (x - 6, z))
    for item in items:
        cmd('give IA_TestMCP ' + item)
    time.sleep(1)


def entity(kind):
    out = tool('ai_look_around')
    found = re.search(r'"id"\s*:\s*(\d+)[^}]*' + kind, out) or re.search(kind + r'[^}]*?"id"\s*:\s*(\d+)', out)
    return int(found.group(1)) if found else -1


def follow():
    reset()
    cmd('tp @s 110 -60 108')
    report('follow', tool('ai_follow'))
    time.sleep(8)
    report('follow at', status()['position'])


def collect():
    reset()
    cmd('fill 104 -60 100 106 -60 100 oak_log')
    report('collect', tool('ai_collect', block='oak_log', count=3))
    report('collect result', wait())
    report('collect inv', inventory())


def build():
    reset(100, 100, 'stone 8')
    report('build', tool('ai_build', fills=[{'from': [103, -60, 100], 'to': [105, -60, 100], 'block': 'stone'}]))
    report('build result', wait())
    report('build ok', block(104, -60, 100, 'stone'))


def give():
    reset(100, 100, 'apple 5')
    cmd('tp @s 101 -60 100')
    report('give', tool('ai_give', item='apple', count=5))


def container():
    reset(100, 100, 'dirt 10')
    cmd('setblock 102 -60 100 chest')
    report('container put', tool('ai_container', x=102, y=-60, z=100, mode='put', item='dirt', count=10))
    report('container read', tool('ai_container', x=102, y=-60, z=100))


def attack():
    reset(100, 100, 'iron_sword')
    cmd('summon pig 101.5 -60 100 {NoAI:1b,Health:2f}')
    time.sleep(1)
    report('attack', tool('ai_attack', entity_id=entity('pig')))


def fell():
    reset(100, 100, 'iron_axe')
    cmd('setblock 105 -61 100 dirt')
    cmd('fill 105 -60 100 105 -57 100 oak_log')
    cmd('fill 104 -57 99 106 -56 101 oak_leaves[persistent=false] keep')
    report('fell', tool('ai_fell', count=4))
    report('fell result', wait())
    report('fell inv', inventory())


def mine():
    reset(100, 100, 'iron_pickaxe')
    cmd('fill 104 -60 98 108 -58 102 stone')
    cmd('setblock 106 -59 100 iron_ore')
    report('mine', tool('ai_mine', block='iron_ore', count=1))
    report('mine result', wait())
    report('mine inv', inventory())


def break_block():
    reset()
    cmd('setblock 104 -60 100 dirt')
    report('break', tool('ai_break', x=104, y=-60, z=100))
    report('break result', wait())


def bucket():
    reset(100, 100, 'bucket')
    cmd('setblock 105 -61 100 water')
    report('bucket', tool('ai_fill_bucket', fluid='water'))
    report('bucket result', wait())
    report('bucket inv', inventory())


def farm():
    reset(100, 100, 'wheat_seeds 8')
    cmd('fill 103 -61 99 105 -61 101 farmland[moisture=7]')
    cmd('fill 103 -60 99 105 -60 101 wheat[age=7]')
    report('farm', tool('ai_farm'))
    report('farm result', wait())
    report('farm inv', inventory())


def breed():
    reset(100, 100, 'wheat 8')
    cmd('summon cow 103 -60 100')
    cmd('summon cow 104 -60 101')
    time.sleep(1)
    report('breed', tool('ai_breed', animal='cow', pairs=1))
    report('breed result', wait())


def fish():
    reset(100, 100, 'fishing_rod')
    cmd('fill 103 -63 96 111 -61 104 water')
    report('fish', tool('ai_fish', count=1))
    report('fish result', wait(180))
    report('fish inv', inventory())


def craft():
    reset(100, 100, 'oak_log 2')
    report('craft', tool('ai_craft', item='oak_planks', count=8))


def make():
    reset(100, 100, 'oak_log 3')
    report('make', tool('ai_make', item='stick', count=4))
    report('make result', wait())
    report('make inv', inventory())


def store():
    reset(100, 100, 'dirt 12')
    cmd('setblock 103 -60 100 chest')
    cmd('item replace block 103 -60 100 container.0 with dirt 1')
    report('store', tool('ai_store'))
    report('store result', wait())


def guard():
    reset(100, 100, 'iron_sword')
    report('place set', tool('ai_place_set', name='porta', x=106, y=-60, z=100))
    report('place list', tool('ai_place_list'))
    report('guard', tool('ai_guard', minutes=1))
    time.sleep(6)
    report('guard routine', status()['routine'])
    report('stop', tool('ai_stop'))


def portal():
    reset()
    cmd('fill 104 -61 100 107 -57 100 obsidian')
    cmd('fill 105 -60 100 106 -58 100 nether_portal[axis=x]')
    report('portal', tool('ai_portal'))
    report('portal result', wait(60))
    cmd('execute in minecraft:overworld run tp IA_TestMCP 100 -60 100')


def triggers():
    reset(100, 100, 'dirt 1')
    report('trigger set', tool('ai_trigger_set', name='oi', when={'type': 'command', 'phrases': ['oi']},
                               do=[{'action': 'say', 'message': 'ola'}]))
    report('trigger run', tool('ai_trigger_run', name='oi'))
    report('trigger list', tool('ai_trigger_list'))
    report('trigger export', tool('ai_trigger_export', file='teste'))
    report('trigger remove', tool('ai_trigger_remove', name='oi'))
    report('trigger import', tool('ai_trigger_import', file='teste'))
    report('trigger remove', tool('ai_trigger_remove', name='oi'))


def memory():
    reset()
    cmd('setblock 102 -60 100 chest')
    cmd('item replace block 102 -60 100 container.0 with diamond 2')
    tool('ai_container', x=102, y=-60, z=100)
    report('memory', tool('ai_memory_find', item='diamond'))


def blueprints():
    reset()
    report('bp save', tool('ai_blueprint_save', name='caixa', palette={'S': 'stone'}, layers=[['SS', 'SS']]))
    report('bp list', tool('ai_blueprint_list'))
    report('bp info', tool('ai_blueprint_info', name='caixa'))
    cmd('fill 104 -60 104 105 -59 105 oak_planks')
    cmd('tp @s 104 -60 107')
    time.sleep(1)
    report('bp export', tool('ai_blueprint_export', name='area', x1=104, y1=-60, z1=104, x2=105, y2=-60, z2=105))
    report('bp capture', tool('ai_blueprint_capture', name='teste', replace=True))
    report('house list', tool('ai_house_list'))
    report('house rename', tool('ai_house_rename', name='teste', to='teste2'))
    report('house delete', tool('ai_house_delete', name='teste2'))


setup()
cmd('difficulty normal')
cmd('gamemode survival IA_TestMCP')
for section in [follow, collect, build, give, container, attack, fell, mine, break_block, bucket, farm, breed, fish,
                craft, make, store, guard, portal, triggers, memory, blueprints]:
    if not sys.argv[1:] or section.__name__ in sys.argv[1:]:
        try:
            section()
        except Exception as error:
            report(section.__name__ + ' SCRIPT', repr(error))
