import time
from client import cmd, setup, status, tool

DONE = 'idle'
CELLS = ['500 -59 501', '501 -60 501', '503 -60 501', '505 -60 501', '500 -58 501']


def run(label, called, limit=420, **arguments):
    started = time.time()
    said = tool(called, **arguments)
    time.sleep(2)
    while status()['task'] != DONE and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | %s | %s' % (label, time.time() - started, said[:160], (now['lastResult'] if now['task'] == DONE else now['task'])[:500]), flush=True)


setup()
cmd('tp @s 505 -55 510')
cmd('gamemode spectator @s')
time.sleep(2)
cmd('fill 500 -60 500 506 -58 500 stone')
for x in (502, 504, 506):
    cmd('setblock %d -60 501 stone' % x)
cmd('fill 502 -60 502 506 -60 502 stone')
cmd('setblock 500 -59 501 vine[north=true]')
cmd('setblock 501 -60 501 glow_lichen[north=true,down=true]')
cmd('setblock 503 -60 501 water')
cmd('setblock 505 -60 501 lava')
print(cmd('setblock 500 -58 501 command_block{Command:"say oi"}'))
time.sleep(2)
print(tool('ai_blueprint_export', name='copia', x1=500, y1=-60, z1=500, x2=506, y2=-58, z2=502))


def verify(offset):
    blocks = ['vine[north=true]', 'glow_lichen[north=true,down=true]', 'water[level=0]', 'lava[level=0]', 'command_block']
    for cell, block in zip(CELLS, blocks):
        x, y, z = map(int, cell.split())
        print(block, cmd('execute if block %d %d %d %s' % (x + offset, y, z, block))[-60:])


for offset, mode in ((100, 'creative'), (200, 'survival')):
    cmd('tp IA_TestMCP %d -60 510' % (500 + offset))
    cmd('tp @s %d -40 510' % (500 + offset))
    cmd('clear IA_TestMCP')
    cmd('gamemode %s IA_TestMCP' % mode)
    if mode == 'survival':
        for item in ['stone 40', 'vine 1', 'glow_lichen 2', 'water_bucket 1', 'lava_bucket 1', 'dirt 32']:
            cmd('give IA_TestMCP ' + item)
    cmd('gamemode creative @s')
    cmd('setblock %d -58 501 command_block' % (500 + offset))
    time.sleep(3)
    run('copy in ' + mode, 'ai_blueprint_build', name='copia', where='%d -60 501' % (503 + offset), rotation=0)
    print(tool('ai_blueprint_check', name='copia', where='%d -60 501' % (503 + offset), rotation=0))
    verify(offset)
    print(cmd('data get block %d -58 501 Command' % (500 + offset)))
