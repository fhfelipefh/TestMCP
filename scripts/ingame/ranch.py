import time
from client import cmd, setup, status, tool


def run(label, called, limit=300, **arguments):
    started = time.time()
    said = tool(called, **arguments)
    time.sleep(2)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | %s | %s | %s' % (label, time.time() - started, said[:200], now['lastResult'][:400], now['task'][:200]), flush=True)
    print(now['position'], now['inventory'], flush=True)


setup()
cmd('gamemode spectator @s')
cmd('time set noon')
cmd('gamerule random_tick_speed 0')
cmd('kill @e[type=!player]')

cmd('tp IA_TestMCP 2000 -60 2000')
cmd('tp @s 2000 -40 2000')
cmd('fill 1998 -61 2003 2006 -61 2006 farmland[moisture=7]')
cmd('fill 1998 -60 2003 2006 -60 2004 wheat[age=7]')
cmd('fill 1998 -60 2005 2006 -60 2005 carrots[age=7]')
cmd('setblock 2007 -61 2006 water')
cmd('setblock 2006 -61 2007 sand')
cmd('setblock 2006 -61 2006 water')
cmd('fill 2006 -60 2007 2006 -58 2007 sugar_cane')
cmd('clear IA_TestMCP')
cmd('give IA_TestMCP wheat_seeds 100')
cmd('give IA_TestMCP chest 1')
time.sleep(3)
run('farm', 'ai_farm')
print(cmd('execute if block 1998 -60 2003 wheat'), cmd('execute if block 1998 -60 2005 carrots'))

cmd('tp IA_TestMCP 2100 -60 2100')
cmd('tp @s 2100 -40 2100')
cmd('setblock 2102 -60 2102 dirt')
cmd('setblock 2098 -61 2099 air')
cmd('clear IA_TestMCP')
cmd('give IA_TestMCP oak_log 32')
cmd('give IA_TestMCP iron_axe')
time.sleep(3)
run('pen', 'ai_pen', width=5, depth=5)

for n in range(3):
    cmd('summon sheep %d -60 2116 {Color:0b}' % (2094 + n * 4))
cmd('give IA_TestMCP wheat 16')
time.sleep(2)
run('herd', 'ai_herd', animal='sheep', count=2)
inside = 'execute if entity @e[type=sheep,x=2098,y=-60,z=2098,dx=4,dy=2,dz=4]'
print('inside', cmd(inside)[-60:])
run('breed', 'ai_breed', animal='sheep', pairs=1)
time.sleep(8)
print('inside after breeding', cmd(inside)[-60:])

cmd('clear IA_TestMCP wheat')
cmd('give IA_TestMCP lead 1')
cmd('summon cow 2108 -60 2112')
time.sleep(2)
run('herd with a lead', 'ai_herd', animal='cow', count=1)
print('cows inside', cmd(inside.replace('sheep', 'cow'))[-60:])
