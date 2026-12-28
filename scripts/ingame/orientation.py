import re, sys, time, collections, json
from client import RUN, cmd, setup, status, tool
H=['north','south','east','west']; S=H+['up','down']
OPP={'north':(0,0,1),'south':(0,0,-1),'east':(-1,0,0),'west':(1,0,0),'up':(0,-1,0),'down':(0,1,0)}
cells=[]
def add(state, *supports): cells.append((state, supports))
for f in H:
    for half in ['bottom','top']:
        add('oak_stairs[facing=%s,half=%s]'%(f,half)); add('oak_trapdoor[facing=%s,half=%s,open=false]'%(f,half))
    add('oak_trapdoor[facing=%s,half=bottom,open=true]'%f)
    for d in [1,2,4]: add('repeater[facing=%s,delay=%d]'%(f,d))
    for m in ['compare','subtract']: add('comparator[facing=%s,mode=%s]'%(f,m))
    for b in ['furnace','chest','ender_chest','carved_pumpkin','white_glazed_terracotta','lectern','stonecutter','campfire','anvil','loom','beehive','end_portal_frame']:
        add('%s[facing=%s]'%(b,f))
    add('oak_fence_gate[facing=%s,open=false]'%f); add('oak_fence_gate[facing=%s,open=true]'%f)
    for hinge in ['left','right']: add('oak_door[facing=%s,half=lower,hinge=%s]'%(f,hinge))
    wall=(OPP[f],'stone')
    add('wall_torch[facing=%s]'%f,(wall[0],wall[1])); add('redstone_wall_torch[facing=%s]'%f,wall); add('ladder[facing=%s]'%f,wall)
    add('oak_wall_sign[facing=%s]'%f,wall); add('stone_button[face=wall,facing=%s]'%f,wall); add('lever[face=wall,facing=%s,powered=false]'%f,wall)
    add('tripwire_hook[facing=%s]'%f,wall)
    for face in ['floor','ceiling']:
        sup=((0,-1,0),'stone') if face=='floor' else ((0,1,0),'stone')
        add('lever[face=%s,facing=%s,powered=false]'%(face,f),sup); add('stone_button[face=%s,facing=%s]'%(face,f),sup)
    add('grindstone[face=floor,facing=%s]'%f)
    add('red_bed[facing=%s,part=foot]'%f)
for f in S:
    for b in ['piston','sticky_piston','observer','dispenser','dropper','barrel','shulker_box','end_rod','lightning_rod','amethyst_cluster']:
        sup=((OPP[f],'stone'),) if b in ('end_rod','amethyst_cluster') else ()
        add('%s[facing=%s]'%(b,f),*sup)
for f in H+['down']: add('hopper[facing=%s]'%f)
for o in ['down_north','down_south','down_east','down_west','up_north','up_south','up_east','up_west','north_up','south_up','east_up','west_up']:
    add('crafter[orientation=%s]'%o)
for a in 'xyz': add('oak_log[axis=%s]'%a); add('iron_chain[axis=%s]'%a,((0,0,0),'stone')) if False else add('quartz_pillar[axis=%s]'%a)
for r in range(16): add('oak_sign[rotation=%d]'%r)
for r in [0,3,5,8,11,14]: add('white_banner[rotation=%d]'%r); add('skeleton_skull[rotation=%d]'%r)
for t in ['bottom','top','double']: add('oak_slab[type=%s]'%t)
for h in ['false','true']: add('lantern[hanging=%s]'%h, ((0,1,0),'stone') if h=='true' else ((0,-1,0),'stone'))
for i in ['false','true']: add('daylight_detector[inverted=%s]'%i)
for n in [0,1,12,24]: add('note_block[note=%d]'%n)
for n in [2,4]: add('candle[candles=%d]'%n); add('sea_pickle[pickles=%d]'%n); add('snow[layers=%d]'%n)
add('pink_petals[flower_amount=3]',((0,-1,0),'grass_block')); add('turtle_egg[eggs=3]')
for s in ['north_south','east_west']: add('rail[shape=%s]'%s)
for a in ['floor','ceiling']:
    add('bell[attachment=%s]'%a, ((0,1,0),'stone') if a=='ceiling' else ((0,-1,0),'stone'))
add('redstone_torch'); add('redstone_wire')
W=16
pal={'#':'smooth_stone'}; layers=collections.defaultdict(dict); chars={}
def ch(state):
    if state not in chars: chars[state]=chr(0x100+len(chars)); pal[chars[state]]=state
    return chars[state]
targets=[]
for n,(state,sups) in enumerate(cells):
    ox,oz=(n%W)*3+1,(n//W)*3+1
    for (dx,dy,dz),s in sups:
        if dy>=0 or s!='stone': layers[1+dy][(ox+dx,oz+dz)]=ch(s)
    layers[1][(ox,oz)]=ch(state); targets.append(((ox,1,oz),state))
    m=re.match(r'(red_bed|oak_door)\[facing=(\w+)',state)
    if m and m.group(1)=='red_bed':
        d=OPP[m.group(2)]; layers[1][(ox-d[0],oz-d[2])]=ch('red_bed[facing=%s,part=head]'%m.group(2))
    if m and m.group(1)=='oak_door': layers[2][(ox,oz)]=ch(state.replace('lower','upper'))
rows=((len(cells)-1)//W+1)*3; width=W*3
for x in range(width):
    for z in range(rows): layers[0].setdefault((x,z),'#')
rowsdata=[[''.join(layers[y].get((x,z),'.') for x in range(width)) for z in range(rows)] for y in range(3)]
setup(); cmd('gamemode creative IA_TestMCP'); cmd('time set noon'); cmd('gamerule spawn_mobs false'); cmd('gamerule random_tick_speed 0')
cmd('tp @s 124 -55 90 0 30'); cmd('gamemode spectator @s'); cmd('tp IA_TestMCP 124 -60 90')
print(len(cells),'cells', tool('ai_blueprint_save', name='matrix', palette=pal, layers=rowsdata)[:200], flush=True)
r=tool('ai_blueprint_build', name='matrix', where='124 -60 130', rotation=0); print(r, flush=True)
corner=[int(v) for v in re.findall(r'-?\d+', r.split(' em ')[-1])[:3]]
time.sleep(10); t=0
while status()['task']!='idle' and t<150: time.sleep(10); t+=1
print(status()['task'], status()['lastResult'][:1500], flush=True)
bad=[]
for (x,y,z),state in targets:
    p=(corner[0]+x,corner[1]+y,corner[2]+z)
    if 'ERROR' in cmd('execute if block %d %d %d %s'%(*p,state)):
        base=state.split('[')[0]
        kind='wrong-state' if 'ERROR' not in cmd('execute if block %d %d %d %s'%(*p,base)) else 'missing'
        got=[]
        if kind=='wrong-state':
            for part in state[len(base)+1:-1].split(','):
                if part and 'ERROR' in cmd('execute if block %d %d %d %s[%s]'%(*p,base,part)): got.append(part)
        bad.append((kind,state,got,p))
json.dump(bad, open(RUN / 'matrix_bad.json', 'w'))
print('TOTAL', len(targets), 'BAD', len(bad))
for kind,state,got,p in bad: print(kind,state,got)
