import re
import time

from client import cmd, setup, status, tool


def report(label, value):
    print(label, '=>', str(value)[:200].replace('\n', ' '), flush=True)


def lake(x, z, rockets):
    tool('ai_stop')
    cmd('tp @s 100 -40 60')
    cmd('tp IA_TestMCP 160 -60 160')
    cmd('fill 79 -60 79 121 -57 121 stone hollow')
    cmd('fill 80 -57 80 120 -57 120 air')
    cmd('fill 80 -60 80 120 -59 120 lava')
    if not rockets:
        cmd('fill 74 -60 90 79 -59 110 stone')
        cmd('fill 74 -58 90 79 -57 110 air')
    cmd('kill @e[type=!player]')
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 4 true')
    cmd('clear IA_TestMCP')
    cmd('give IA_TestMCP elytra')
    if rockets:
        cmd('give IA_TestMCP firework_rocket 64')
    time.sleep(1)
    slots = re.findall(r'(\d+)=minecraft:elytrax', tool('ai_menu', action='read'))
    if slots:
        tool('ai_menu', action='click', slot=int(slots[-1]), mode='quick_move')
    time.sleep(2)
    cmd('tp IA_TestMCP %s -59 %s' % (x, z))


def attempt(name, x, z, rockets):
    lake(x, z, rockets)
    seen = []
    for _ in range(20):
        now = status()
        seen.append((now.get('health'), now.get('position')))
        time.sleep(0.5)
    now = status()
    lowest = min(health for health, _ in seen if health is not None)
    report(name, 'health %s, lowest %s, at %s' % (now.get('health'), lowest, now.get('position')))
    report(' path', ' | '.join(str(position) for _, position in seen[::2]))


setup()
cmd('difficulty peaceful')
cmd('gamemode survival IA_TestMCP')
for turn in range(3):
    attempt('middle of the lake with rockets %d' % turn, 100, 100, True)
    attempt('near the shore without rockets %d' % turn, 82, 100, False)
    attempt('five blocks out without rockets %d' % turn, 85, 100, False)
