import time

from client import cmd, setup, status, tool


def stage(x, *gives):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('fill %d -63 -8 %d -55 8 air' % (x - 8, x + 8))
    cmd('fill %d -63 -8 %d -61 8 dirt' % (x - 8, x + 8))
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('tp @s %d -50 10' % x)
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 5')
    cmd('clear IA_TestMCP')
    for give in gives:
        cmd('give IA_TestMCP ' + give)
    time.sleep(3)


def report(label, seconds):
    time.sleep(seconds)
    now = status()
    fire = cmd('data get entity IA_TestMCP Fire')[-24:]
    print(label, '| health', now['health'], '|', now['position'], '|', fire, '|', now['inventory'], flush=True)


def burn():
    cmd('data merge entity IA_TestMCP {Fire:300s}')
    cmd('execute as IA_TestMCP at @s run summon small_fireball ~ ~2 ~ {Motion:[0.0,-1.0,0.0]}')


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
cmd('time set noon')

stage(26000, 'water_bucket')
burn()
report('fire, water bucket', 5)
stage(26100)
cmd('fill 26105 -61 0 26106 -61 1 water')
burn()
report('fire, pool 5 away', 5)
stage(26200, 'potion[potion_contents="fire_resistance"]')
burn()
report('fire, potion', 5)
print(cmd('data get entity IA_TestMCP active_effects')[-120:], flush=True)

stage(26300)
cmd('fill 26297 -60 -3 26306 -55 3 glass')
cmd('fill 26298 -60 -2 26305 -56 2 water')
cmd('fill 26298 -55 -2 26305 -55 2 air')
cmd('fill 26298 -56 -2 26303 -56 2 glass')
cmd('tp IA_TestMCP 26299 -59 0')
for second in range(12):
    report('under a lid, %ds' % (second * 3), 2.7)
    print(cmd('data get entity IA_TestMCP Air')[-16:], flush=True)

stage(26400, 'iron_pickaxe')
cmd('fill 26400 -60 0 26400 -59 0 stone')
report('inside stone', 8)

stage(26500, 'milk_bucket')
cmd('effect give IA_TestMCP poison 60 1')
report('poisoned', 15)
