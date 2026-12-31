import time
from client import cmd, setup, status, tool

setup()
cmd('gamemode spectator @s')
cmd('time set noon')
cmd('tp IA_TestMCP 1500 -60 1500')
cmd('tp @s 1500 -40 1500')
cmd('kill @e[type=!player]')
cmd('clear IA_TestMCP')
cmd('give IA_TestMCP oak_planks 16')
cmd('give IA_TestMCP iron_sword')
for n in range(6):
    cmd('summon sheep %d -60 %d {Color:0b}' % (1508 + n, 1505))
time.sleep(3)
started = time.time()
print(tool('ai_make', item='white_bed', count=1)[:200])
while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < 200:
    time.sleep(3)
print('%.0fs | %s' % (time.time() - started, status()['lastResult'][:400]))
print(cmd('data get entity IA_TestMCP Inventory')[:500])
print(cmd('execute if entity @e[type=sheep]')[-60:])
