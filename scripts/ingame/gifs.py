import base64
import io
import re
import sys
import threading
import time

from PIL import Image

from client import ROOT, cmd, rpc, setup, status, tool

OUT = ROOT / 'docs' / 'gifs'
WIDTH = 420
MAX_FRAMES = 60


def frame():
    result = rpc('tools/call', {'name': 'screenshot', 'arguments': {}})
    data = next(part['data'] for part in result['content'] if part['type'] == 'image')
    image = Image.open(io.BytesIO(base64.b64decode(data))).convert('RGB')
    wide, high = image.size
    image = image.crop((int(wide * 0.23), int(high * 0.20), int(wide * 0.77), int(high * 0.74)))
    return image.resize((WIDTH, round(image.height * WIDTH / image.width)), Image.LANCZOS)


def record(name, seconds, action, done=True, shot=None):
    frames = []
    worker = threading.Thread(target=action)
    worker.start()
    started = time.time()
    idle = 0
    while time.time() - started < seconds:
        if shot:
            cmd(shot(time.time() - started))
        frames.append(frame())
        if done and not worker.is_alive() and time.time() - started > 3:
            now = status()
            idle = idle + 1 if now.get('task') == 'idle' and not now.get('routine') else 0
            if idle > 4:
                break
    worker.join()
    step = max(1, len(frames) // MAX_FRAMES)
    kept = [picture.quantize(96, method=Image.MEDIANCUT) for picture in frames[::step]]
    took = time.time() - started
    OUT.mkdir(parents=True, exist_ok=True)
    kept[0].save(OUT / (name + '.gif'), save_all=True, append_images=kept[1:], loop=0, optimize=True,
                 duration=max(80, min(250, int(took * 1000 / max(1, len(kept))))))
    print(name, len(kept), 'frames', (OUT / (name + '.gif')).stat().st_size // 1024, 'KiB', '|',
          status().get('lastResult', '')[:100], flush=True)


def camera(x, z, back=7, up=4, side=4, focus=2):
    cmd('tp @s %s %s %s facing %s -59.2 %s' % (x + focus + side * 0.5, -60 + up * 0.8, z + back * 0.8, x + focus, z))


def stage(x, gives=(), back=7, up=4, side=4, focus=2):
    tool('ai_stop')
    cmd('kill @e[type=!player]')
    cmd('time set noon')
    cmd('fill %d -60 -16 %d -52 16 air' % (x - 16, x + 16))
    cmd('fill %d -61 -16 %d -61 16 grass_block' % (x - 16, x + 16))
    cmd('tp IA_TestMCP %d -60 0' % x)
    cmd('clear IA_TestMCP')
    cmd('effect give IA_TestMCP instant_health 1 4 true')
    for give in gives:
        cmd('give IA_TestMCP ' + give)
    camera(x, 0, back, up, side, focus)
    time.sleep(3)


def call(tool_name, **arguments):
    return lambda: print(tool_name, '->', tool(tool_name, **arguments)[:120], flush=True)


def summon(what, x, z, nbt=''):
    cmd('summon %s %d -60 %d %s' % (what, x, z, nbt))


def entity(kind):
    found = re.search(r'"id":(\d+),"type":"minecraft:%s"' % kind, tool('ai_look_around', radius=16).replace(' ', ''))
    return int(found.group(1)) if found else -1


def walk(x):
    stage(x, up=8, back=13, focus=4)
    cmd('fill %d -60 -6 %d -58 4 stone' % (x + 4, x + 4))
    record('walk', 20, call('ai_goto', x=x + 9, y=-60, z=0))


def fell(x):
    stage(x, ['iron_axe'], back=13, up=9, focus=3)
    for dz in (-7, -2):
        cmd('fill %d -61 %d %d -61 %d dirt' % (x + 6, dz, x + 6, dz))
        cmd('fill %d -60 %d %d -57 %d oak_log' % (x + 6, dz, x + 6, dz))
        cmd('fill %d -57 %d %d -56 %d oak_leaves keep' % (x + 5, dz - 1, x + 7, dz + 1))
    record('fell', 45, call('ai_fell', count=8))


def mine(x):
    stage(x, ['iron_pickaxe'], back=10, up=7, focus=3)
    cmd('fill %d -60 -2 %d -58 2 stone' % (x + 5, x + 7))
    cmd('fill %d -60 -1 %d -59 1 iron_ore' % (x + 5, x + 5))
    record('mine', 35, call('ai_mine', block='iron_ore', count=4))


def build(x):
    stage(x, ['oak_planks 64', 'glass 8'])
    blocks = [{'x': x + 4, 'y': -60 + y, 'z': z, 'block': 'glass' if y == 1 and z == 0 else 'oak_planks'}
              for y in range(3) for z in range(-2, 3)]
    record('build', 40, call('ai_build', blocks=blocks))


def craft(x):
    stage(x, ['oak_log 16'], back=7, up=4, side=2, focus=0.5)
    cmd('setblock %d -60 -1 crafting_table' % (x + 2))
    record('craft', 30, call('ai_make', item='crafting_table', count=1))


def gear(x):
    stage(x, ['iron_ingot 40', 'oak_log 8', 'crafting_table'], back=5, up=3, side=1, focus=0)
    record('gear', 30, call('ai_gear'))


def store(x):
    stage(x, ['cobblestone 64', 'dirt 32', 'oak_log 16'])
    cmd('setblock %d -60 0 chest' % (x + 3))
    record('store', 30, call('ai_container', x=x + 3, y=-60, z=0, mode='put', item='cobblestone', count=64), False)


def field(x):
    stage(x, ['wheat_seeds 64', 'iron_hoe', 'water_bucket'], back=8, up=6)
    record('field', 90, call('ai_field', crop='wheat', width=5, depth=5))


def farm(x):
    stage(x, back=7, up=5)
    cmd('fill %d -61 -2 %d -61 2 farmland[moisture=7]' % (x + 2, x + 6))
    cmd('fill %d -60 -2 %d -60 2 wheat[age=7]' % (x + 2, x + 6))
    record('farm', 60, call('ai_farm'))


def pen(x):
    stage(x, ['oak_log 32', 'crafting_table', 'iron_axe'], back=10, up=8, side=6)
    record('pen', 90, call('ai_pen', name='sheep', width=6, depth=6))
    for offset in range(2):
        summon('sheep', x - 8, offset * 3)
    cmd('give IA_TestMCP lead 4')
    cmd('give IA_TestMCP wheat 8')
    record('herd', 80, call('ai_herd', animal='sheep', name='sheep', count=2))


def breed(x):
    stage(x, ['wheat 8'])
    summon('cow', x + 3, -1)
    summon('cow', x + 4, 2)
    record('breed', 30, call('ai_breed', animal='cow'))


def fish(x):
    stage(x, ['fishing_rod'])
    cmd('fill %d -61 -3 %d -61 3 water' % (x + 2, x + 7))
    record('fish', 45, call('ai_fish', count=1))


def level(x):
    stage(x, ['iron_shovel', 'dirt 32'], back=9, up=6)
    for dx, dz in ((1, 1), (2, -2), (-2, 2), (3, 0), (0, -3)):
        cmd('fill %d -60 %d %d -59 %d dirt' % (x + dx, dz, x + dx, dz))
    record('level', 60, call('ai_level', width=7, depth=7))


def light(x):
    stage(x, ['torch 16'], back=12, up=9)
    cmd('time set midnight')
    record('light', 30, call('ai_light', radius=12))


def sleep(x):
    stage(x, ['red_bed'], back=5, up=3)
    cmd('time set midnight')
    record('sleep', 15, call('ai_sleep'), False)
    tool('ai_leave')


def shelter(x):
    stage(x, ['cobblestone 32', 'torch 2'], back=6, up=4)
    cmd('time set midnight')
    record('shelter', 25, call('ai_shelter'))


def fight(name, x, mob, item, gives, nbt='', away=10):
    stage(x, ['iron_helmet', 'iron_chestplate', 'iron_leggings', 'iron_boots'] + gives, back=10, up=6, side=0, focus=5)
    cmd('effect give IA_TestMCP resistance 90 2 true')
    summon(mob, x + away, 0, nbt)
    record(name, 30, call('ai_make', item=item, count=1))


def bow(x):
    fight('bow', x, 'creeper', 'gunpowder', ['bow', 'arrow 32'], away=14)


def sword(x):
    fight('shield', x, 'skeleton', 'bone', ['iron_sword', 'shield'],
          '{equipment:{head:{id:"minecraft:leather_helmet"},mainhand:{id:"minecraft:bow"}}}')


def brew(x):
    stage(x, ['blaze_powder 2', 'glistering_melon_slice', 'nether_wart', 'potion[potion_contents="water"] 1',
              'potion[potion_contents="water"] 1', 'potion[potion_contents="water"] 1'], back=7, up=5, side=2, focus=0.5)
    cmd('setblock %d -60 -1 brewing_stand' % (x + 2))
    record('brew', 60, call('ai_brew', potion='healing', count=3))


def enchant(x):
    stage(x, ['iron_sword', 'lapis_lazuli 3'], back=7, up=5, side=2, focus=0.5)
    cmd('xp set IA_TestMCP 30 levels')
    cmd('setblock %d -60 -1 enchanting_table' % (x + 2))
    record('enchant', 12, call('ai_enchant', item='iron_sword'), False)


def repair(x):
    stage(x, ['iron_pickaxe[damage=200]', 'iron_ingot 4'], back=7, up=5, side=2, focus=0.5)
    cmd('xp set IA_TestMCP 30 levels')
    cmd('setblock %d -60 -1 anvil' % (x + 2))
    record('repair', 12, call('ai_repair', item='iron_pickaxe'), False)


def trade(x):
    stage(x, ['wheat 64'])
    summon('villager', x + 5, 0, '{NoAI:1b,VillagerData:{profession:"minecraft:farmer",level:2,type:"minecraft:plains"},'
           'Offers:{Recipes:[{buy:{id:"minecraft:wheat",count:20},sell:{id:"minecraft:emerald",count:1},maxUses:16}]}}')
    record('trade', 25, call('ai_sell', item='wheat'))


def ride(x):
    stage(x, back=12, up=6, side=6)
    summon('horse', x + 2, 0, '{Tame:1b,equipment:{saddle:{id:"minecraft:saddle"}}}')
    time.sleep(1)
    tool('ai_use', entity_id=entity('horse'))
    record('ride', 25, call('ai_drive', x=x + 14, z=-6))
    tool('ai_leave')


def portal(x):
    stage(x, ['obsidian 10', 'flint_and_steel', 'dirt 2'], back=12, up=7, side=2, focus=2)
    record('portal', 45, call('ai_portal_build'))


def bucket(x):
    stage(x, ['bucket'])
    cmd('fill %d -61 -1 %d -61 1 lava' % (x + 4, x + 5))
    record('bucket', 20, call('ai_fill_bucket', fluid='lava'))


def endportal(x):
    stage(x, ['ender_eye 16'], back=7, up=6)
    cmd('fill %d -61 -5 %d -61 5 stone' % (x - 2, x + 8))
    for offset in (-1, 0, 1):
        cmd('setblock %d -60 -2 end_portal_frame[facing=south]' % (x + 4 + offset))
        cmd('setblock %d -60 2 end_portal_frame[facing=north]' % (x + 4 + offset))
        cmd('setblock %d -60 %d end_portal_frame[facing=east]' % (x + 2, offset))
        cmd('setblock %d -60 %d end_portal_frame[facing=west]' % (x + 6, offset))
    record('end', 25, call('ai_end'), False)


def behind(back, up, side):
    return lambda passed: ('execute at IA_TestMCP run tp @s ~%d ~%d ~%d facing entity IA_TestMCP' % (side, up, back))


def collect(x):
    stage(x, ['iron_axe'], back=13, up=9, focus=4)
    for dx, dz in ((5, -4), (7, -1), (9, -5), (6, 2)):
        cmd('fill %d -60 %d %d -59 %d birch_log' % (x + dx, dz, x + dx, dz))
    record('collect', 40, call('ai_collect', block='birch_log', count=8))


def follow(x):
    stage(x, back=8, up=5, side=0, focus=0)
    tool('ai_follow')
    record('follow', 12, lambda: time.sleep(12), False,
           lambda passed: 'tp @s %f -56 %f facing entity IA_TestMCP' % (x + passed * 2.5, 7 + passed * 0.3))
    tool('ai_stop')


def fly(x):
    stage(x, ['firework_rocket 64'], back=8, up=5)
    cmd('item replace entity IA_TestMCP armor.chest with elytra')
    record('fly', 25, call('ai_fly', x=x + 150, z=60), True, behind(9, 4, -6))
    tool('ai_stop')


def banner(x):
    stage(x, ['white_wool 64'], back=8, up=5, side=2, focus=-1)
    cmd('gamemode creative IA_TestMCP')
    rows = [''.join('w' if (col - 9.5) ** 2 + (row - 19.5) ** 2 <= 40 else 'r' for col in range(20))
            for row in range(40)]
    rpc('tools/call', {'name': 'ai_banner_design', 'arguments': {'name': 'gif', 'rows': rows,
                                                                 'palette': {'w': 'white', 'r': 'red'}}})
    record('banner', 40, call('ai_blueprint_build', name='banner_gif', where='%d -60 -2' % (x - 2), rotation=0))
    cmd('gamemode survival IA_TestMCP')


def animals(name, x, what, many, gives, **arguments):
    stage(x, gives, back=9, up=6, side=2, focus=2)
    for index in range(many):
        summon(what, x + 4 + index, -1 + index)
    record(name, 45, call('ai_' + name, **arguments))


def shear(x):
    animals('shear', x, 'sheep', 3, ['shears'], count=3)


def milk(x):
    animals('milk', x, 'cow', 1, ['bucket 2'], count=2)


def tame(x):
    animals('tame', x, 'wolf', 1, ['bone 32'], animal='wolf')


def horse(x):
    stage(x, ['saddle'], back=10, up=6, side=2, focus=3)
    summon('horse', x + 5, 0)
    record('horse', 60, call('ai_tame', animal='horse'))


def night(x):
    stage(x, ['cobblestone 40'], back=8, up=5)
    cmd('time set midnight')
    record('night', 20, lambda: time.sleep(20), False)


def watch(name, seconds, action):
    def run():
        action()
        time.sleep(seconds)
    record(name, seconds, run, False)


def fire(x):
    stage(x, [], back=11, up=7, side=0, focus=4)
    cmd('fill %d -61 -1 %d -61 1 water' % (x + 6, x + 7))

    def burn():
        cmd('data merge entity IA_TestMCP {Fire:300s}')
        cmd('execute as IA_TestMCP at @s run summon small_fireball ~ ~2 ~ {Motion:[0.0,-1.0,0.0]}')

    watch('fire', 7, burn)


def outnumbered(x):
    stage(x, [], back=10, up=8, side=0, focus=3)

    cmd('effect clear IA_TestMCP')
    time.sleep(8)

    def surround():
        cmd('damage IA_TestMCP 10')
        for dx, dz in ((2, 0), (-2, 0), (0, 2), (0, -2)):
            summon('zombie', x + dx, dz, '{NoAI:1b,equipment:{head:{id:"leather_helmet"}}}')

    watch('outnumbered', 8, surround)


SCENES = [walk, fell, mine, build, craft, gear, store, field, farm, pen, breed, fish, level, light, sleep, shelter,
          bow, sword, brew, enchant, repair, trade, ride, portal, bucket, endportal,
          collect, follow, fly, banner,
          shear, milk, tame, horse, night, fire, outnumbered]

setup()
cmd('gamemode spectator @s')
cmd('gamemode survival IA_TestMCP')
cmd('gamerule send_command_feedback false')
cmd('gamerule show_advancement_messages false')
cmd('gamerule spawn_mobs false')
cmd('difficulty easy')
cmd('effect give @s night_vision infinite 0 true')
wanted = sys.argv[1:]
for index, scene in enumerate(SCENES):
    if not wanted or scene.__name__ in wanted:
        try:
            scene(20000 + index * 100)
        except Exception as problem:
            print(scene.__name__, 'failed:', repr(problem)[:200], flush=True)
