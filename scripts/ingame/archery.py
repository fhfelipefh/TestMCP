import time

from client import cmd, setup, status, tool

ARMOR = ['iron_helmet', 'iron_chestplate', 'iron_leggings', 'iron_boots', 'iron_sword']
BOW = ['bow', 'arrow 64']


def fight(label, x, mob, item, count, many, gives):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('tp @s %d -40 0' % x)
    cmd('clear IA_TestMCP')
    cmd('effect clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 4 true')
    for give in ARMOR + gives:
        cmd('give IA_TestMCP ' + give)
    time.sleep(4)
    for offset in range(many):
        cmd('summon %s %d -60 %d' % (mob, x + 16 + offset * 2, offset * 3 - 4))
    tool('ai_make', item=item, count=count)
    lowest = 20.0
    for _ in range(40):
        time.sleep(1)
        now = status()
        lowest = min(lowest, now.get('health') or 0)
        if now.get('task') == 'idle' and not now.get('routine'):
            break
    held = (now.get('inventory') or {})
    print('%s: lowest health %.1f, %s %s, arrows %s' % (label, lowest, item, held.get('minecraft:' + item),
                                                        held.get('minecraft:arrow')), flush=True)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule spawn_mobs false')
cmd('difficulty easy')
x = 13000
for turn in range(2):
    for mob, item, many in (('blaze', 'blaze_rod', 4), ('creeper', 'gunpowder', 6)):
        for label, gives in (('sword', []), ('bow', BOW)):
            x += 200
            fight('%s with %s %d' % (mob, label, turn), x, mob, item, 2, many, gives)
