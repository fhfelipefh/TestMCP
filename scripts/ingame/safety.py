import json
import time
from client import cmd, setup, status, tool


def report(label):
    now = status()
    print('%s | health=%s pos=%s routine=%r' % (label, now.get('health'), now.get('position'), now.get('routine')), flush=True)
    print(tool('ai_status')[-500:])


def start(x, *items):
    cmd('tp IA_TestMCP %d -60 %d' % (x, x))
    cmd('tp @s %d -40 %d' % (x, x))
    cmd('clear IA_TestMCP')
    cmd('effect clear IA_TestMCP')
    for item in items:
        cmd('give IA_TestMCP ' + item)
    cmd('effect give IA_TestMCP instant_health 1 5')
    time.sleep(3)


setup()
cmd('gamemode spectator @s')
cmd('time set midnight')

start(700, 'iron_sword 1')
cmd('summon zombie 702 -60 700 {PersistenceRequired:1b}')
time.sleep(20)
report('zombie with sword')
print('zombie alive:', cmd('execute if entity @e[type=zombie]')[-60:])
cmd('kill @e[type=!player]')

start(900)
cmd('summon creeper 903 -60 900 {PersistenceRequired:1b}')
time.sleep(8)
report('creeper')
cmd('kill @e[type=!player]')

cmd('execute in minecraft:the_nether run forceload add -20 -20 20 20')
cmd('execute in minecraft:the_nether run fill -12 99 -12 12 106 12 air')
cmd('execute in minecraft:the_nether run fill -12 98 -12 12 99 12 netherrack')
cmd('execute in minecraft:the_nether run setblock 2 100 0 red_bed[facing=east,part=foot]')
cmd('execute in minecraft:the_nether run setblock 3 100 0 red_bed[facing=east,part=head]')
cmd('clear IA_TestMCP')
cmd('execute in minecraft:the_nether run tp IA_TestMCP 0.5 100 0.5')
time.sleep(4)
cmd('effect give IA_TestMCP instant_health 1 5')
report('arrived in the nether')
print(tool('ai_use', x=2, y=100, z=0))
report('after using a nether bed')

cmd('execute in minecraft:the_nether run tp IA_TestMCP 10.5 100 10.5')
cmd('execute in minecraft:the_nether run fill -6 99 -6 6 99 6 lava')
cmd('clear IA_TestMCP')
cmd('effect clear IA_TestMCP')
cmd('give IA_TestMCP potion[potion_contents={potion:"minecraft:fire_resistance"}] 1')
cmd('effect give IA_TestMCP instant_health 1 5')
cmd('execute in minecraft:the_nether run tp IA_TestMCP 0.5 100 0.5')
time.sleep(20)
report('lava with fire resistance potion')
print(cmd('data get entity IA_TestMCP active_effects')[:300])
