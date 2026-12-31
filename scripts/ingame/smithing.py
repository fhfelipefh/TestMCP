import time

from client import cmd, setup, status, tool


def run(label, name, item, x, gives, levels):
    tool('ai_stop')
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('tp @s %d -40 0' % x)
    cmd('clear IA_TestMCP')
    cmd('xp set IA_TestMCP %d levels' % levels)
    for give in gives:
        cmd('give IA_TestMCP ' + give)
    time.sleep(4)
    print(label, 'said:', tool(name, item=item)[:200], flush=True)
    time.sleep(3)
    print(label, '|', status()['lastResult'][:200])
    print(cmd('data get entity IA_TestMCP Inventory')[-300:])
    print(cmd('xp query IA_TestMCP levels')[-50:], flush=True)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
run('enchant', 'ai_enchant', 'iron_sword', 15000, ['enchanting_table', 'iron_sword', 'lapis_lazuli 3'], 30)
run('repair', 'ai_repair', 'iron_pickaxe', 15300, ['anvil', 'iron_pickaxe[damage=200]', 'iron_ingot 4'], 30)
run('no levels', 'ai_enchant', 'iron_sword', 15600, ['enchanting_table', 'iron_sword', 'lapis_lazuli 3'], 0)
