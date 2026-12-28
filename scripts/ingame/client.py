import json
import pathlib
import time
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
RUN = ROOT / 'run'


def rpc(method, params=None):
    token = (RUN / 'config' / 'testmcp' / 'token').read_text().strip()
    body = json.dumps({'jsonrpc': '2.0', 'id': 1, 'method': method, 'params': params or {}}).encode()
    request = urllib.request.Request('http://127.0.0.1:25599/mcp', body,
                                     {'Authorization': 'Bearer ' + token, 'Content-Type': 'application/json'})
    return json.load(urllib.request.urlopen(request, timeout=90))['result']


def tool(tool_name, **arguments):
    result = rpc('tools/call', {'name': tool_name, 'arguments': arguments})
    return ('ERROR ' if result['isError'] else '') + result['content'][0]['text']


def cmd(command):
    return tool('run_command', command=command)


def status():
    return json.loads(tool('ai_status'))


def wait_up():
    for _ in range(180):
        try:
            return rpc('ping')
        except Exception:
            time.sleep(2)
    raise SystemExit('server did not come up')


def setup(scenario='vanilla-smoke'):
    wait_up()
    time.sleep(6)
    print(tool('run_scenario', id=scenario))
    while True:
        time.sleep(3)
        if json.loads(tool('get_scenario_status'))['phase'] == 'IDLE':
            break
    for command in ['time set day', 'gamerule spawn_mobs false', 'kill @e[type=!player]', 'gamemode creative @s']:
        cmd(command)
    print(tool('ai_spawn'))
    time.sleep(2)
    cmd('gamemode survival IA_TestMCP')
    cmd('effect give IA_TestMCP resistance infinite 3')
