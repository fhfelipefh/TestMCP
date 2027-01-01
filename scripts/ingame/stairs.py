import time

from client import cmd, setup, status, tool


def run(label, seconds, **arguments):
    tool('ai_stop')
    cmd('tp IA_TestMCP @s')
    time.sleep(2)
    print(label, '|', tool('ai_stairs', **arguments)[:160], flush=True)
    last = None
    for number in range(seconds // 10):
        time.sleep(10)
        now = status()
        if number % 3 == 0:
            print(label, now.get('position'), '| health %.0f |' % now.get('health', 0), now.get('task', '')[:90], flush=True)
        if now.get('task') == 'idle':
            break
    now = status()
    print(label, '| result |', now.get('position'), '|', now.get('lastResult', '')[:200], flush=True)


setup('natural-smoke')
cmd('gamerule spawn_mobs false')
cmd('gamemode survival IA_TestMCP')
cmd('gamemode creative @s')
for give in ('diamond_pickaxe[enchantments={efficiency:5,unbreaking:3}]', 'cobblestone 64', 'torch 64', 'cooked_beef 32'):
    cmd('give IA_TestMCP ' + give)
cmd('spreadplayers 0 0 0 30 false @s')
time.sleep(3)
run('mine', 500, to='mine')
cmd('spreadplayers 300 300 0 30 false @s')
time.sleep(5)
run('spiral', 500, to='bedrock', spiral=True)
