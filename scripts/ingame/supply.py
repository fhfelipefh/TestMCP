import time
from client import cmd, setup, status, tool
DONE = 'idle'


def run(label, called, limit=300, **arguments):
    started = time.time()
    said = tool(called, **arguments)
    time.sleep(2)
    while status()['task'] != DONE and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | %s | %s' % (label, time.time() - started, said[:200], (now['lastResult'] if now['task'] == DONE else now['task'])[:400]), flush=True)


def far(x, z, command):
    cmd('forceload add %d %d %d %d' % (x - 10, z - 10, x + 10, z + 10))
    cmd(command)
    cmd('forceload remove all')


def at(x, z):
    cmd('tp IA_TestMCP %d -60 %d' % (x, z))
    cmd('tp @s %d -40 %d' % (x, z))
    cmd('clear IA_TestMCP')
    time.sleep(3)


setup()
cmd('gamemode spectator @s')
cmd('time set noon')
cmd('gamerule spawn_mobs false')
cmd('kill @e[type=!player]')

at(1000, 1000)
far(1090, 1000, 'place feature minecraft:oak 1090 -60 1000')
far(1000, 1090, 'fill 998 -60 1088 1002 -60 1092 minecraft:sand')
print(tool('ai_blueprint_save', name='poste', palette={'P': 'oak_planks', 'S': 'sand'}, layers=[['SSS'], ['P.P'], ['PPP']]))
run('build with nothing nearby', 'ai_blueprint_build', 420, name='poste', where='1003 -60 1003')
print(tool('ai_blueprint_check', name='poste', where='1003 -60 1003'))
print(status()['position'] if 'position' in status() else status())

at(1400, 1400)
cmd('give IA_TestMCP iron_pickaxe')
far(1520, 1400, 'setblock 1520 -62 1400 minecraft:gold_block')
run('search and dig buried gold', 'ai_search', target='gold_block', radius=240, dig=True)
print(cmd('data get entity IA_TestMCP Inventory')[:300])

at(2600, 2600)
cmd('item replace entity IA_TestMCP armor.chest with minecraft:elytra')
cmd('give IA_TestMCP firework_rocket 64')
far(3000, 2600, 'setblock 3000 -60 2600 minecraft:emerald_block')
run('search while flying', 'ai_search', 420, target='emerald_block', radius=600)
print(status())
print(cmd('data get entity IA_TestMCP Inventory'))
print(cmd('data get entity IA_TestMCP equipment'))
