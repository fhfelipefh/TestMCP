import base64, json, math, pathlib, re, struct, sys, time, zlib
from client import RUN, cmd, rpc, setup, status, tool

OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else RUN)
PALETTE = {'k': 'black', 'w': 'white', 'p': 'purple', 'r': 'red', 'y': 'yellow'}


def grid(paint):
    return [''.join(paint(x, y) for x in range(20)) for y in range(40)]


def disc(x, y):
    return 'w' if math.hypot(x - 9.5, y - 19.5) <= 6 else 'k'


def skull(x, y):
    head = 5 <= x <= 14 and 11 <= y <= 20 and not (y in (15, 16) and x in (7, 8, 11, 12))
    bones = 21 <= y <= 28 and 3 <= x <= 16 and (abs((x - 3) - (y - 21) * 1.8) < 1.6 or abs((16 - x) - (y - 21) * 1.8) < 1.6)
    return 'w' if head or bones else 'k'


def flag(path):
    def pixel(x, y):
        if abs(x - 100) + abs(y - 200) < 70:
            return (249, 255, 254)
        return (176, 46, 38) if y < 200 else (254, 216, 61)
    raw = b''.join(b'\x00' + bytes(v for x in range(200) for v in pixel(x, y)) for y in range(400))
    chunk = lambda kind, data: struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 200, 400, 8, 2, 0, 0, 0))
                     + chunk(b'IDAT', zlib.compress(raw)) + chunk(b'IEND', b''))


def design(name, **arguments):
    started = time.time()
    result = rpc('tools/call', {'name': 'ai_banner_design', 'arguments': dict(name=name, **arguments)})
    for part in result['content']:
        if part['type'] == 'image':
            (OUT / ('preview_%s.png' % name)).write_bytes(base64.b64decode(part['data']))
    print(name, '%.1fs' % (time.time() - started), result['content'][0]['text'], flush=True)


def build(name, x, z):
    cmd('tp @s %d -55 %d 0 35' % (x, z - 8))
    cmd('tp IA_TestMCP %d -60 %d' % (x, z - 4))
    print(tool('ai_blueprint_build', name='banner_' + name, where='%d -60 %d' % (x, z), rotation=0), flush=True)
    time.sleep(5)
    for _ in range(60):
        if status()['task'] == 'idle':
            break
        time.sleep(5)
    print(status()['lastResult'][:600], flush=True)
    print(tool('ai_blueprint_check', name='banner_' + name), flush=True)


setup()
references = RUN / 'config' / 'testmcp' / 'references'
references.mkdir(parents=True, exist_ok=True)
flag(references / 'flag.png')
cmd('gamemode creative IA_TestMCP')
cmd('gamemode spectator @s')
cmd('tp IA_TestMCP 300 -60 300')
design('black', palette=PALETTE, rows=['k'])
design('purple', palette=PALETTE, rows=['p'])
design('disc', palette=PALETTE, rows=grid(disc))
design('skull', palette=PALETTE, rows=grid(skull))
design('flag', image='flag.png')
design('pirate', base='black', patterns=['white skull'])
for index, name in enumerate(['purple', 'disc', 'skull', 'flag', 'pirate']):
    build(name, 300 + index * 4, 310)
cmd('gamemode survival IA_TestMCP')
cmd('clear IA_TestMCP')
for item in ['black_wool 6', 'stick', 'oak_planks 4', 'white_dye 4', 'loom']:
    cmd('give IA_TestMCP ' + item)
design('survival', palette=PALETTE, rows=grid(skull), only_owned=True)
build('survival', 300, 330)
print(cmd('data get block 300 -60 330'), flush=True)
print(cmd('data get entity IA_TestMCP Inventory'), flush=True)
