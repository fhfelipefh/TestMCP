import time, json, re
from client import cmd, setup, status, tool
def T(label, out): print(label, '=>', str(out)[:260].replace('\n',' '), flush=True)
def has(sel): return 'ERROR' not in cmd('execute if entity %s'%sel)
def block(x,y,z,s): return 'ERROR' not in cmd('execute if block %d %d %d %s'%(x,y,z,s))
def eid(tag):
    for l in [tool('ai_look_around')]:
        return l
def pos(): return status()['position']
setup(); cmd('difficulty peaceful'); cmd('gamemode survival IA_TestMCP'); cmd('clear IA_TestMCP')
setup(); cmd('difficulty peaceful'); cmd('gamemode survival IA_TestMCP'); cmd('clear IA_TestMCP')
cmd('fill 110 -60 100 110 -53 100 stone_bricks'); cmd('fill 111 -60 100 111 -53 100 ladder[facing=east]'); cmd('fill 108 -53 99 109 -53 101 stone_bricks')
cmd('tp @s 100 -60 90'); cmd('tp IA_TestMCP 114 -60 100')
T('climb up', tool('ai_goto', x=109, y=-52, z=100)); T(' at', pos())
T('climb down', tool('ai_goto', x=116, y=-60, z=100)); T(' at', pos())
cmd('tp IA_TestMCP 120 -60 100')
for c in ['shears','bucket','oak_sign','red_bed','oak_boat','bow','arrow 4','golden_apple 2','iron_chestplate','stone 2','stonecutter','emerald 5','name_tag','dirt 4']: cmd('give IA_TestMCP '+c)
cmd('effect give IA_TestMCP hunger 5 200')
cmd('setblock 122 -60 100 oak_sign'); T('sign', tool('ai_sign', x=122,y=-60,z=100,lines=['ola','mundo'])); T(' text ok', block(122,-60,100,'oak_sign{front_text:{messages:["ola","mundo","",""]}}') or cmd('data get block 122 -60 100 front_text')[:150])
def look(kind):
    out=tool('ai_look_around'); m=re.search(r'"id"\s*:\s*(\d+)[^}]*'+kind,out) or re.search(kind+r'[^}]*?"id"\s*:\s*(\d+)',out)
    if not m: print('look sample', out[:600])
    return int(m.group(1)) if m else -1
cmd('summon sheep 120 -60 102 {NoAI:1b}'); time.sleep(1); T('shear', tool('ai_use', entity_id=look('sheep'), item='shears')); T(' wool dropped', has('@e[type=item,nbt={Item:{id:"minecraft:white_wool"}}]') or status()['inventory'])
cmd('kill @e[type=!player]'); cmd('summon cow 120 -60 102 {NoAI:1b}'); time.sleep(1); T('milk', tool('ai_use', entity_id=look('cow'), item='bucket')); T(' inv', 'milk' in json.dumps(status()['inventory']))
cmd('kill @e[type=!player]'); cmd('summon villager 120 -60 102 {NoAI:1b,VillagerData:{profession:"minecraft:farmer",level:2,type:"minecraft:plains"},Offers:{Recipes:[{buy:{id:"minecraft:emerald",count:1},sell:{id:"minecraft:apple",count:3},maxUses:9}]}}'); time.sleep(1)
T('open trade', tool('ai_menu', action='open', entity_id=look('villager'))); T('read', tool('ai_menu', action='read')); T('trade', tool('ai_menu', action='trade', button=0)); tool('ai_menu', action='close')
cmd('kill @e[type=!player]'); cmd('setblock 122 -60 102 stonecutter')
T('cutter', tool('ai_menu', action='open', x=122,y=-60,z=102)); out=tool('ai_menu', action='read'); T(' read',out)
m=re.search(r'(\d+)=minecraft:stonex2',out); n=int(m.group(1)) if m else -1
tool('ai_menu', action='click', slot=n, mode='quick_move'); T(' choose', tool('ai_menu', action='button', button=0)); T(' take', tool('ai_menu', action='click', slot=1, mode='quick_move')); tool('ai_menu', action='close')
out=tool('ai_menu', action='read'); T('own', out); m=re.search(r'(\d+)=minecraft:iron_chestplatex1',out)
T('equip', tool('ai_menu', action='click', slot=int(m.group(1)) if m else -1, mode='quick_move'))
T('eat', tool('ai_use', item='golden_apple', hold_ticks=40))
cmd('setblock 124 -60 100 target'); T('bow', tool('ai_use', item='bow', hold_ticks=30, x=124,y=-60,z=100)); time.sleep(2); T(' arrow', has('@e[type=arrow]'))
T('boat place', tool('ai_use', x=120,y=-61,z=103, item='oak_boat', face='up')); time.sleep(1); T(' ride', tool('ai_use', entity_id=look('boat'), item='dirt')); T(' riding', has('@e[type=oak_boat,nbt={Passengers:[{}]}]') or cmd('data get entity IA_TestMCP RootVehicle')[:100]); T(' leave', tool('ai_leave'))
cmd('kill @e[type=!player]'); cmd('time set midnight'); T('bed place', tool('ai_use', x=118,y=-61,z=103, item='red_bed')); beds=[(x,z) for x in (117,118,119) for z in (102,103,104) if block(x,-60,z,'red_bed')]
T(' beds', beds); T('sleep', tool('ai_use', x=beds[0][0], y=-60, z=beds[0][1], item='dirt') if beds else 'no bed'); time.sleep(1); T(' leave', tool('ai_leave')); cmd('time set day')
