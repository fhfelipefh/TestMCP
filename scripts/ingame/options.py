import time

from client import RUN, cmd, setup, status, tool


def stage(x, *gives):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('fill %d -60 -10 %d -52 10 air' % (x - 10, x + 10))
    cmd('fill %d -63 -10 %d -61 10 dirt' % (x - 10, x + 10))
    cmd('time set noon')
    cmd('tp @s %d -50 12' % x)
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('clear IA_TestMCP')
    time.sleep(2)
    for give in gives:
        cmd('give IA_TestMCP ' + give)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')

stage(28000)
cmd('setblock 28003 -60 0 chest')
tool('ai_container', x=28003, y=-60, z=0, mode='list')
for give in ('cobblestone 64', 'torch 8', 'saddle', 'bucket'):
    cmd('give IA_TestMCP ' + give)
print(tool('ai_store')[:200], flush=True)
time.sleep(12)
print('kept |', status()['inventory'], flush=True)
print(cmd('data get block 28003 -60 0 Items')[-160:], flush=True)

stage(28100, 'torch 4')
cmd('time set midnight')
time.sleep(14)
print('torches off |', cmd('execute if block 28100 -60 0 torch run say TORCH')[-60:], status()['inventory'], flush=True)
