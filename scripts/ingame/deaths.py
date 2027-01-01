import time

from client import cmd, setup, status


def die():
    cmd('kill IA_TestMCP')
    time.sleep(9)
    now = status()
    print(now.get('position'), '|', now.get('task', '')[:60], '|', now.get('lastResult', '')[:120], flush=True)


setup()
cmd('gamemode survival IA_TestMCP')
cmd('give IA_TestMCP cobblestone 8')
cmd('tp IA_TestMCP 30 -60 30')
time.sleep(2)
die()
time.sleep(5)
die()
