import re
import sys
import time

from client import cmd, setup, status, tool

NETHER = 'execute in minecraft:the_nether run '


def nether(command):
    return cmd(NETHER + command)


def attempt(label, spot, gives, away, seconds):
    tool('ai_stop')
    x, z = spot, 0
    nether('tp @s %d 100 %d' % (x, z))
    time.sleep(10)
    print(nether('place structure minecraft:fortress %d 64 %d' % (x, z))[-90:])
    time.sleep(3)
    nether('tp @s %d 100 %d' % (x - away, z))
    nether('tp IA_TestMCP %d 100 %d' % (x - away, z))
    time.sleep(8)
    print(nether('spreadplayers %d %d 0 24 under 100 false IA_TestMCP' % (x - away, z))[-80:])
    cmd('clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 10')
    for give in gives:
        cmd('give IA_TestMCP ' + give)
    time.sleep(2)
    if 'elytra' in gives:
        slots = re.findall(r'(\d+)=minecraft:elytrax', tool('ai_menu', action='read'))
        if slots:
            tool('ai_menu', action='click', slot=int(slots[-1]), mode='quick_move')
    started = time.time()
    print(label, 'fortress at', x, z, '| said:', tool('ai_fortress')[:160], flush=True)
    time.sleep(3)
    while status().get('task') != 'idle' and time.time() - started < seconds:
        time.sleep(5)
    now = status()
    print('%s: %.0fs, health %s, at %s | %s %s' % (label, time.time() - started, now.get('health'),
                                                   now.get('position'), now.get('task')[:100],
                                                   now.get('lastResult')[:220]), flush=True)


setup('natural-smoke')
cmd('difficulty peaceful')
cmd('gamemode survival IA_TestMCP')
cmd('gamemode spectator @s')
if 'flying' not in sys.argv:
    attempt('on foot', 2000, [], 200, 240)
attempt('flying', 6000, ['elytra', 'firework_rocket 64'], 300, 240)
