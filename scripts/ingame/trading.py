import time

from client import cmd, setup, status, tool


def villager(x, z, recipe):
    cmd('summon villager %d -60 %d {NoAI:1b,VillagerData:{profession:"minecraft:farmer",level:2,type:"minecraft:plains"},'
        'Offers:{Recipes:[%s]}}' % (x, z, recipe))


def run(label, name, **arguments):
    print(label, 'said:', tool(name, **arguments)[:200], flush=True)
    started = time.time()
    time.sleep(3)
    while (status()['routine'] or status()['task'] != 'idle') and time.time() - started < 90:
        time.sleep(2)
    print(label, '|', status()['lastResult'][:200])
    print(status()['inventory'], flush=True)


setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('tp IA_TestMCP 16000 -60 0')
cmd('tp @s 16000 -40 0')
cmd('clear IA_TestMCP')
cmd('give IA_TestMCP wheat 100')
time.sleep(4)
sell = '{buy:{id:"minecraft:wheat",count:20},sell:{id:"minecraft:emerald",count:1},maxUses:16}'
buy = '{buy:{id:"minecraft:emerald",count:1},sell:{id:"minecraft:bread",count:6},maxUses:16}'
villager(16006, 0, sell)
villager(15994, 3, sell)
villager(16000, 8, buy)
time.sleep(2)
run('sell wheat', 'ai_sell', item='wheat')
run('buy bread', 'ai_buy', item='bread', count=12)
run('nobody sells diamonds', 'ai_buy', item='diamond', count=1)
