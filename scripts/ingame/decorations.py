import json, re, time
from client import cmd, setup, status, tool

SIGN = ('{front_text:{messages:["Casa","do","Felipe",""],color:"red",has_glowing_text:1b},'
        'back_text:{messages:["","atras","",""]},is_waxed:1b}')
CELLS = [
    ((1, 0, 1), 'oak_sign[rotation=0]', SIGN),
    ((3, 0, 1), 'stone', ''),
    ((3, 0, 2), 'spruce_wall_sign[facing=south]', '{front_text:{messages:["parede","","",""]}}'),
    ((5, 0, 0), 'stone', ''),
    ((5, 1, 0), 'stone', ''),
    ((5, 1, 1), 'stone', ''),
    ((5, 0, 1), 'oak_hanging_sign[rotation=0]', '{front_text:{messages:["placa","pendurada","",""],color:"blue"}}'),
    ((7, 0, 1), 'white_banner[rotation=0]',
     '{patterns:[{pattern:"minecraft:stripe_top",color:"blue"},{pattern:"minecraft:creeper",color:"black"}]}'),
    ((9, 0, 1), 'stone', ''),
    ((9, 0, 2), 'red_wall_banner[facing=south]', '{patterns:[{pattern:"minecraft:cross",color:"yellow"}]}'),
    ((1, 0, 5), 'oak_stairs[facing=north,waterlogged=true]', ''),
    ((3, 0, 5), 'stone_brick_slab[type=bottom,waterlogged=true]', ''),
    ((5, 0, 5), 'oak_fence[waterlogged=true]', ''),
]
CELLS += [((x, 0, z), 'stone', '') for x in range(0, 7) for z in (4, 5, 6)
          if not (z == 5 and x in (1, 3, 5))]
SUPPLIES = {'stone': 30, 'oak_sign': 1, 'spruce_sign': 1, 'oak_hanging_sign': 1, 'white_banner': 1, 'red_banner': 1,
            'oak_stairs': 1, 'stone_brick_slab': 1, 'oak_fence': 1}
EXTRAS = {'red_dye': 1, 'blue_dye': 2, 'black_dye': 1, 'yellow_dye': 1, 'glow_ink_sac': 1, 'honeycomb': 1,
          'creeper_banner_pattern': 1}
ORIGIN = (200, -60, 200)


def place(base, offset):
    return tuple(a + b for a, b in zip(base, offset))


def data(pos):
    reply = json.loads(cmd('data get block %d %d %d' % pos))['output'][0]
    text = reply[reply.index('{'):]
    return sorted(re.sub(r'\b[xyz]: -?\d+', '', text).strip('{}').split(', '))


def wait():
    time.sleep(5)
    for _ in range(60):
        if status()['task'] == 'idle':
            break
        time.sleep(5)
    return status()['lastResult']


def build(point, label):
    cmd('tp @s %d -50 %d 0 40' % (point[0], point[2] - 14))
    cmd('tp IA_TestMCP %d -60 %d' % (point[0], point[2] - 8))
    said = tool('ai_blueprint_build', name='decor', where='%d %d %d' % point, rotation=0)
    print(said, flush=True)
    corner = [int(v) for v in re.findall(r'-?\d+', said.split(' em ')[-1])[:3]]
    print(label, wait(), flush=True)
    return tuple(corner)


def compare(base, corner, label):
    bad = []
    for offset, state, nbt in CELLS:
        target = place(corner, offset)
        if 'ERROR' in cmd('execute if block %d %d %d %s' % (*target, state)):
            bad.append((offset, state, 'state'))
        elif nbt and data(target) != data(place(base, offset)):
            bad.append((offset, state, data(target)))
    print(label, 'CELLS', len(CELLS), 'BAD', len(bad), flush=True)
    for entry in bad:
        print(' ', entry, flush=True)


def stock(items):
    for item, count in items.items():
        cmd('give IA_TestMCP %s %d' % (item, count))


def inventory():
    return tool('run_command', command='data get entity IA_TestMCP Inventory')


setup()
cmd('gamemode creative IA_TestMCP')
cmd('gamemode spectator @s')
cmd('tp @s 205 -50 190 0 40')
for offset, state, nbt in sorted(CELLS, key=lambda cell: cell[1].find('sign') + cell[1].find('banner') > -2):
    print(state, cmd('setblock %d %d %d %s%s' % (*place(ORIGIN, offset), state, nbt))[:60])
cmd('tp IA_TestMCP 205 -60 195')
print(tool('ai_blueprint_export', name='decor', x1=200, y1=-60, z1=200, x2=210, y2=-59, z2=206), flush=True)
print(tool('ai_blueprint_info', name='decor')[:600], flush=True)
base = (200, -60, 200)
compare(base, build((205, -60, 220), 'creative'), 'CREATIVE')
print(tool('ai_blueprint_check', name='decor'), flush=True)
cmd('gamemode survival IA_TestMCP')
cmd('clear IA_TestMCP')
stock(SUPPLIES)
stock(EXTRAS)
stock({'bucket': 1, 'loom': 1})
cmd('fill 212 -61 232 214 -61 234 water')
compare(base, build((205, -60, 240), 'survival'), 'SURVIVAL')
print('left', inventory(), flush=True)
cmd('fill 212 -61 232 214 -61 234 smooth_stone')
cmd('clear IA_TestMCP')
stock(SUPPLIES)
corner = build((205, -60, 260), 'without extras')
compare(base, corner, 'WITHOUT EXTRAS')
print('left', inventory(), flush=True)
cmd('clear IA_TestMCP')
stock({item: count for item, count in SUPPLIES.items() if item != 'oak_fence'})
stock(EXTRAS)
stock({'bucket': 1, 'loom': 1})
cmd('fill 212 -61 272 214 -61 274 water')
compare(base, build((205, -60, 280), 'paused without the fence'), 'PAUSED')
print('left', inventory(), flush=True)
