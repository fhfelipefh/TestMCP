from client import setup, tool

setup()
print(tool('ai_quests')[:600], flush=True)
print(tool('ai_quests', mod='sandstorm')[:3000], flush=True)
print(tool('ai_quests', mod='sandstorm', **{'from': 20})[:1500], flush=True)
print(tool('item_info', item='sandstorm:raw_silicon')[:1500], flush=True)
print(tool('item_info', item='sandstorm:scrap_metal')[:1500], flush=True)
