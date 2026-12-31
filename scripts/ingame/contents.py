import time
from client import cmd, setup, status, tool

DONE = 'idle'


def run(label, called, limit=420, **arguments):
    started = time.time()
    said = tool(called, **arguments)
    time.sleep(2)
    while status()['task'] != DONE and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | %s' % (label, time.time() - started, (now['lastResult'] if now['task'] == DONE else now['task'])[:500]), flush=True)


setup()
cmd('tp @s 503 -55 510')
cmd('gamemode spectator @s')
time.sleep(2)
cmd('fill 500 -60 500 505 -58 500 stone')
cmd('setblock 500 -60 501 chest[facing=south]{Items:[{Slot:0b,id:"minecraft:bread",count:5},{Slot:13b,id:"minecraft:torch",count:32}]}')
cmd('setblock 502 -60 501 barrel{Items:[{Slot:4b,id:"minecraft:iron_ingot",count:7}]}')
cmd('summon item_frame 503 -59 501 {Facing:3b,Item:{id:"minecraft:diamond",count:1}}')
cmd('summon armor_stand 504.5 -60 501.5 {Rotation:[0f,0f],equipment:{head:{id:"minecraft:iron_helmet",count:1},chest:{id:"minecraft:leather_chestplate",count:1}}}')
time.sleep(2)
print(tool('ai_blueprint_export', name='coisas', x1=500, y1=-60, z1=500, x2=505, y2=-58, z2=501))
print(tool('ai_blueprint_info', name='coisas')[:600])

for offset, mode in ((100, 'creative'), (200, 'survival')):
    cmd('tp IA_TestMCP %d -60 510' % (500 + offset))
    cmd('tp @s %d -40 510' % (500 + offset))
    cmd('clear IA_TestMCP')
    cmd('gamemode %s IA_TestMCP' % mode)
    if mode == 'survival':
        for item in ['stone 40', 'chest 1', 'barrel 1', 'bread 5', 'torch 32', 'iron_ingot 7', 'diamond 1',
                     'item_frame 1', 'armor_stand 1', 'iron_helmet 1', 'leather_chestplate 1', 'dirt 32']:
            cmd('give IA_TestMCP ' + item)
    time.sleep(3)
    run('copy in ' + mode, 'ai_blueprint_build', name='coisas', where='%d -60 501' % (503 + offset), rotation=0)
    print(tool('ai_blueprint_check', name='coisas', where='%d -60 501' % (503 + offset), rotation=0))
    print(cmd('data get block %d -60 501 Items' % (500 + offset)))
    print(cmd('data get block %d -60 501 Items' % (502 + offset)))
    print(cmd('data get entity @e[type=item_frame,limit=1,sort=nearest,x=%d,y=-59,z=501] Item' % (503 + offset)))
    print(cmd('data get entity @e[type=armor_stand,limit=1,sort=nearest,x=%d,y=-60,z=501] equipment' % (504 + offset)))
    print(cmd('data get entity IA_TestMCP Inventory'))
