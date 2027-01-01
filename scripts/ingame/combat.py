import sys
import threading
import time

from client import cmd, setup, status, tool

GEAR = ('netherite_sword[enchantments={sharpness:5}]', 'netherite_helmet', 'netherite_chestplate',
        'netherite_leggings', 'netherite_boots', 'shield', 'bow', 'arrow 64', 'golden_apple 16', 'cobblestone 64')


def trial(number, x):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('tp @s %d -60 -11' % (x - 11))
    cmd('gamemode creative @s')
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('fill %d -60 -14 %d -56 14 air' % (x - 14, x + 14))
    cmd('fill %d -60 -15 %d -57 -15 stone' % (x - 15, x + 15))
    cmd('fill %d -60 15 %d -57 15 stone' % (x - 15, x + 15))
    cmd('fill %d -60 -15 %d -57 15 stone' % (x - 15, x - 15))
    cmd('fill %d -60 -15 %d -57 15 stone' % (x + 15, x + 15))
    cmd('clear IA_TestMCP')
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 5')
    time.sleep(3)
    for give in GEAR:
        cmd('give IA_TestMCP ' + give)
    time.sleep(3)
    for dx, dz in ((9, -2), (9, 2), (10, -5), (10, 5)):
        cmd('summon vindicator %d -60 %d {PersistenceRequired:1b,equipment:{mainhand:{id:"iron_axe"}}}' % (x + dx, dz))
    cmd('summon evoker %d -60 0 {PersistenceRequired:1b}' % (x + 12))
    threading.Thread(target=tool, args=('ai_totem',), daemon=True).start()
    time.sleep(0.5)
    lowest = 20
    for _ in range(150):
        time.sleep(0.6)
        now = status()
        if 'trace' in sys.argv:
            print(now.get('position'), now.get('health'), cmd('data get entity IA_TestMCP Pos')[-70:-3], now.get('inventory', {}).get('minecraft:cobblestone'), flush=True)
        lowest = min(lowest, now.get('health', 0) if 'position' in now else 0)
        if lowest == 0 or now.get('task') == 'idle' and not now.get('routine'):
            break
    now = status()
    print('trial', number, '| died' if lowest == 0 else '| alive', '| lowest %.0f' % lowest, '|',
          now.get('lastResult', '')[:90], flush=True)
    time.sleep(3)


setup()
cmd('gamerule spawn_mobs false')
cmd('gamemode survival IA_TestMCP')
for number in range(1, 2 if 'trace' in sys.argv else 5):
    trial(number, 40000 + number * 100)
