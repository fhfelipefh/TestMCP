import sys
import time

from client import cmd, setup, status, tool


def wait(label, seconds):
    for _ in range(seconds // 10):
        time.sleep(10)
        now = status()
        print(label, '|', now['position'], '| health', now['health'], '|', now['task'][:90], flush=True)
        if now['task'] == 'idle':
            break
    print(label, '| result |', status()['lastResult'][:250], status()['inventory'], flush=True)


def ground(x):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('tp @s %d -40 20' % x)
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('clear IA_TestMCP')
    time.sleep(3)


def gear():
    for give in ('netherite_sword[enchantments={sharpness:5}]', 'netherite_helmet', 'netherite_chestplate',
                 'netherite_leggings', 'netherite_boots', 'golden_apple 16', 'cooked_beef 32'):
        cmd('give IA_TestMCP ' + give)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
cmd('time set noon')
wanted = sys.argv[1:] or ['village', 'evoker', 'mansion']

if 'village' in wanted:
    ground(33000)
    cmd('forceload add 33090 0 33210 100')
    time.sleep(8)
    print(cmd('place structure minecraft:village_plains 33140 -60 40')[-120:], flush=True)
    time.sleep(3)
    tool('ai_village', radius=512)
    wait('village', 240)

if 'evoker' in wanted:
    ground(34000)
    gear()
    cmd('tp @s 33998 -60 3')
    cmd('gamemode creative @s')
    cmd('summon evoker 34014 -60 0')
    tool('ai_totem')
    wait('evoker', 90)
    print(cmd('clear @s totem_of_undying 0')[-90:], flush=True)
    cmd('gamemode spectator @s')

if 'mansion' in wanted:
    ground(36000)
    gear()
    cmd('forceload add 36280 -20 36320 20')
    time.sleep(5)
    cmd('summon evoker 36300 -60 0 {NoAI:1b,PersistenceRequired:1b}')
    cmd('give IA_TestMCP filled_map[map_decorations={m:{type:"minecraft:mansion",x:36300.0,z:0.0,rotation:0.0}}]')
    cmd('gamemode creative @s')
    cmd('tp @s 36000 -60 4')
    tool('ai_totem')
    wait('mansion', 180)
    print(cmd('clear @s totem_of_undying 0')[-90:], status()['position'], flush=True)
