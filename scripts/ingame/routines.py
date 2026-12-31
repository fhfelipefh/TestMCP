import time
from client import cmd, setup, status, tool


def wait(label, started, limit=180):
    time.sleep(3)
    while status()['task'] != 'idle' and time.time() - started < limit:
        time.sleep(3)
    now = status()
    print('%s: %.0fs | routine=%r | task=%s | %s' % (label, time.time() - started, now['routine'], now['task'][:120], now['lastResult'][:300]), flush=True)
    print(tool('ai_trigger_list')[:600])


def start(x):
    cmd('tp IA_TestMCP %d -60 %d' % (x, x))
    cmd('tp @s %d -40 %d' % (x, x))
    cmd('clear IA_TestMCP')
    time.sleep(3)


setup()
cmd('gamemode spectator @s')
cmd('time set noon')

start(700)
cmd('setblock 790 -60 700 gold_block')
cmd('forceload add 780 690 800 710')
cmd('setblock 790 -60 700 gold_block')
cmd('forceload remove all')
print(tool('ai_trigger_set', name='ouro', when={'type': 'command', 'phrases': ['procura ouro']},
           do=[{'action': 'search', 'item': 'gold_block'}]))
began = time.time()
print(tool('ai_trigger_run', name='ouro'))
wait('search by routine', began)

start(1000)
cmd('time set midnight')
cmd('give IA_TestMCP torch 32')
print(tool('ai_trigger_set', name='luz', when={'type': 'command', 'phrases': ['ilumina']},
           do=[{'action': 'light', 'count': 10}]))
began = time.time()
print(tool('ai_trigger_run', name='luz'))
wait('light by routine', began)

start(1300)
cmd('time set noon')
cmd('give IA_TestMCP red_bed')
print(tool('ai_trigger_set', name='dormir', when={'type': 'night'}, do=[{'action': 'sleep'}]))
time.sleep(8)
print('before night:', status()['task'], '|', status()['routine'])
cmd('time set midnight')
began = time.time()
time.sleep(6)
wait('sleep when night falls', began, 90)
print(cmd('data get entity IA_TestMCP sleeping_pos'))
