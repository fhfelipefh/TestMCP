import time

from client import cmd, setup, status, tool


def trial(x, owner):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('gamemode creative @s')
    cmd('tp @s %d -60 0' % (x + owner))
    cmd('fill %d -61 -8 %d -61 8 grass_block' % (x - 8, x + owner + 8))
    cmd('fill %d -60 -8 %d -48 8 air' % (x - 8, x + 8))
    cmd('fill %d -53 -5 %d -48 5 oak_planks hollow' % (x - 5, x + 5))
    cmd('tp IA_TestMCP %d -52 0' % x)
    cmd('clear IA_TestMCP')
    cmd('clear @s')
    cmd('effect give IA_TestMCP instant_health 1 5')
    cmd('give IA_TestMCP iron_axe')
    cmd('give IA_TestMCP totem_of_undying')
    time.sleep(3)
    tool('ai_totem')
    for _ in range(20):
        time.sleep(5)
        if status().get('task') == 'idle':
            break
    now = status()
    print('owner %d away |' % owner, now.get('position'), '| health %.0f' % now.get('health', 0), '|',
          now.get('lastResult', '')[:150], flush=True)
    print(cmd('clear @s totem_of_undying 0')[-90:], flush=True)


def upstairs(x):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('gamemode creative @s')
    cmd('tp @s %d -60 12' % x)
    cmd('fill %d -60 -8 %d -44 8 air' % (x - 8, x + 8))
    cmd('fill %d -61 -5 %d -46 5 oak_planks hollow' % (x - 5, x + 5))
    cmd('fill %d -53 -5 %d -53 5 oak_planks' % (x - 5, x + 5))
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('tp @s %d -52 -3' % (x - 3))
    cmd('clear IA_TestMCP')
    cmd('clear @s')
    for give in ('iron_axe', 'cobblestone 32', 'totem_of_undying'):
        cmd('give IA_TestMCP ' + give)
    time.sleep(3)
    tool('ai_totem')
    for _ in range(20):
        time.sleep(5)
        if status().get('task') == 'idle':
            break
    time.sleep(3)
    now = status()
    print('owner upstairs |', now.get('position'), '|', now.get('lastResult', '')[:150], flush=True)
    print(cmd('clear @s totem_of_undying 0')[-90:], flush=True)


setup()
cmd('gamerule spawn_mobs false')
cmd('gamemode survival IA_TestMCP')
trial(50000, 25)
trial(50200, 120)
upstairs(50500)
