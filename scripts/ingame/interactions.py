import time, json, re
from client import cmd, setup, status, tool
def T(l,o): print(l,'=>',str(o)[:230].replace('\n',' '), flush=True)
def block(x,y,z,s): return 'ERROR' not in cmd('execute if block %d %d %d %s'%(x,y,z,s))
def pos(): return status()['position']
def inv(): return status()['inventory']
def look(kind):
    out=tool('ai_look_around'); m=re.search(r'"id"\s*:\s*(\d+)[^}]*'+kind,out) or re.search(kind+r'[^}]*?"id"\s*:\s*(\d+)',out)
    return int(m.group(1)) if m else -1
def wait(n=40):
    for i in range(n):
        time.sleep(3)
        if status()['task']=='idle': break
    return status()['lastResult']
def reset(x=100,z=100,*items):
    tool('ai_menu',action='close'); tool('ai_leave'); cmd('kill @e[type=!player]'); cmd('clear IA_TestMCP'); cmd('tp IA_TestMCP %d -60 %d'%(x,z))
    for i in items: cmd('give IA_TestMCP '+i)
def slot(name):
    out=tool('ai_menu',action='read'); f=re.findall(r'(\d+)=minecraft:%sx'%name,out); return int(f[-1]) if f else -1
def move(name): return tool('ai_menu',action='click',slot=slot(name),mode='quick_move')
setup(); cmd('difficulty peaceful'); cmd('gamemode survival IA_TestMCP'); cmd('tp @s 90 -60 90')
def sec(name, fn):
    try: fn()
    except Exception as e: T(name+' SCRIPT', repr(e))
def boat():
    reset(100,99); cmd('fill 100 -61 101 130 -61 105 water'); cmd('summon oak_boat 101 -60 103'); time.sleep(1)
    T('boat mount', tool('ai_use', entity_id=look('boat'))); T('boat drive', tool('ai_drive', x=126,z=103)); T(' r', wait()); T(' pos', pos())
def horse():
    reset(100,110); cmd('summon horse 101 -60 110 {Tame:1b,equipment:{saddle:{id:"minecraft:saddle"}}}'); time.sleep(1)
    T('horse mount', tool('ai_use', entity_id=look('horse'))); T('horse drive', tool('ai_drive', x=130,z=110)); T(' r', wait()); T(' pos', pos())
def cart():
    reset(100,115); cmd('fill 101 -60 116 130 -60 116 rail'); cmd('summon minecart 101 -60 116'); time.sleep(1)
    T('cart mount', tool('ai_use', entity_id=look('minecart'))); T('cart drive', tool('ai_drive', x=126,z=116)); T(' r', wait()); T(' pos', pos())
def elytra():
    reset(100,130,'elytra','firework_rocket 16'); move('elytra'); T('fly', tool('ai_fly', x=200,z=130, altitude=-30)); T(' r', wait(60)); T(' pos', pos()); T(' hp', status().get('health'))
def book():
    reset(100,100,'writable_book'); T('book', tool('ai_book', pages=['primeira pagina','segunda'], title='Diario')); T(' inv', inv())
def beacon():
    reset(150,148,'iron_ingot 1'); cmd('fill 149 -60 149 151 -60 151 iron_block'); cmd('setblock 150 -59 150 beacon'); time.sleep(5)
    T('beacon open', tool('ai_menu', action='open', x=150,y=-59,z=150)); move('iron_ingot'); T('beacon set', tool('ai_menu', action='beacon', text='speed')); T(' data', cmd('data get block 150 -59 150')[:200])
def anvil():
    reset(100,100,'dirt 1'); cmd('xp set IA_TestMCP 30 levels'); cmd('setblock 102 -60 100 anvil')
    T('anvil', tool('ai_menu', action='open', x=102,y=-60,z=100)); move('dirt'); tool('ai_menu',action='rename',text='Terra Boa'); tool('ai_menu',action='click',slot=2,mode='quick_move'); tool('ai_menu',action='close'); T(' name', cmd('data get entity IA_TestMCP Inventory')[:220])
def enchant():
    reset(100,100,'iron_sword','lapis_lazuli 3'); cmd('xp set IA_TestMCP 30 levels'); cmd('setblock 102 -60 102 enchanting_table')
    T('enchant', tool('ai_menu', action='open', x=102,y=-60,z=102)); move('iron_sword'); move('lapis_lazuli'); T(' btn', tool('ai_menu',action='button',button=0)); tool('ai_menu',action='click',slot=0,mode='quick_move'); tool('ai_menu',action='close'); T(' data', 'enchantments' in cmd('data get entity IA_TestMCP Inventory'))
def brew():
    reset(100,100,'potion[potion_contents={potion:"minecraft:water"}]','nether_wart','blaze_powder'); cmd('setblock 102 -60 98 brewing_stand')
    T('brew', tool('ai_menu', action='open', x=102,y=-60,z=98)); move('blaze_powder'); move('potion'); move('nether_wart'); time.sleep(24); T(' data', cmd('data get block 102 -60 98 Items')[:220])
def loom():
    reset(100,100,'white_banner','red_dye'); cmd('setblock 98 -60 100 loom')
    T('loom', tool('ai_menu', action='open', x=98,y=-60,z=100)); move('white_banner'); move('red_dye'); tool('ai_menu',action='button',button=1); tool('ai_menu',action='click',slot=3,mode='quick_move'); tool('ai_menu',action='close'); T(' data', 'banner_patterns' in cmd('data get entity IA_TestMCP Inventory'))
def smithing():
    reset(100,100,'netherite_upgrade_smithing_template','diamond_sword','netherite_ingot'); cmd('setblock 98 -60 102 smithing_table')
    T('smith', tool('ai_menu', action='open', x=98,y=-60,z=102)); move('netherite_upgrade_smithing_template'); move('diamond_sword'); move('netherite_ingot'); tool('ai_menu',action='click',slot=3,mode='quick_move'); tool('ai_menu',action='close'); T(' inv', inv())
def held():
    reset(100,100,'trident','crossbow','arrow 4','spyglass','shield'); cmd('tp IA_TestMCP 100 -60 100 0 0')
    T('shield', tool('ai_use', item='shield', hold_ticks=20)); T('spyglass', tool('ai_use', item='spyglass', hold_ticks=10))
    T('crossbow load', tool('ai_use', item='crossbow', hold_ticks=30)); T('crossbow shoot', tool('ai_use', x=100,y=-59,z=110, item='crossbow', hold_ticks=1) if False else tool('ai_use', item='crossbow')); time.sleep(1); T(' arrows', inv())
    T('trident', tool('ai_use', item='trident', hold_ticks=20, x=100,y=-59,z=115)); time.sleep(1); T(' thrown', 'trident' not in json.dumps(inv()))
def brush():
    reset(100,100,'brush'); cmd('setblock 101 -60 100 suspicious_sand{item:{id:"minecraft:diamond",count:1}}')
    T('brush', tool('ai_use', x=101,y=-60,z=100, item='brush', hold_ticks=120)); T(' brushed', not block(101,-60,100,'suspicious_sand')); T(' now', block(101,-60,100,'sand'))
def climb():
    for x,kind in ((160,'vine[west=true]'),(170,'scaffolding')):
        reset(x-4,100); cmd('fill %d -60 100 %d -53 100 %s'%(x,x,'stone_bricks' if 'vine' in kind else 'air'))
        if 'vine' in kind: cmd('fill %d -60 100 %d -53 100 vine[east=true]'%(x-1,x-1)); cmd('fill %d -53 99 %d -53 101 stone_bricks'%(x+1,x+2)); T('vine up', tool('ai_goto', x=x+1,y=-52,z=100))
        else: cmd('fill %d -60 100 %d -53 100 scaffolding'%(x,x)); cmd('fill %d -53 99 %d -53 101 stone_bricks'%(x+1,x+3)); T('scaffold up', tool('ai_goto', x=x+2,y=-52,z=100))
        T(' pos', pos())
def command():
    reset(100,120); cmd('gamemode creative IA_TestMCP'); cmd('setblock 102 -60 120 command_block')
    T('command', tool('ai_command_block', x=102,y=-60,z=120, command='setblock 104 -60 120 gold_block', always_active=True)); time.sleep(2); T(' gold', block(104,-60,120,'gold_block')); cmd('gamemode survival IA_TestMCP')
for n,f in [('boat',boat),('horse',horse),('cart',cart),('elytra',elytra),('book',book),('beacon',beacon),('anvil',anvil),('enchant',enchant),('brew',brew),('loom',loom),('smith',smithing),('held',held),('brush',brush),('climb',climb),('command',command)]: sec(n,f)
