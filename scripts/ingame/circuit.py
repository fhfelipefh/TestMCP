import time, re
from client import cmd, setup, status, tool
def T(l,o): print(l,'=>',str(o)[:400].replace('\n',' '), flush=True)
def block(x,y,z,s): return 'ERROR' not in cmd('execute if block %d %d %d %s'%(x,y,z,s))
def put(x,y,z,s): cmd('setblock %d %d %d %s'%(x,y,z,s))
setup(); cmd('difficulty peaceful'); cmd('gamemode survival IA_TestMCP'); cmd('clear IA_TestMCP'); cmd('give IA_TestMCP water_bucket'); cmd('give IA_TestMCP bucket')
cmd('tp IA_TestMCP 90 -60 80'); tool('ai_use', x=88,y=-61,z=81, item='water_bucket'); T('scoop', tool('ai_use', x=88,y=-60,z=81, item='bucket')); T(' water gone', not block(88,-60,81,'water'))
cmd('gamemode creative IA_TestMCP')
X,Y,Z=100,-60,100
BR=[3,8,13,18,23,28]
dev=[]
def at(dx,dz,s,dy=0): dev.append((X+dx,Y+dy,Z+dz,s))
wires=[]
for dx in range(1,31):
    if dx in (5,10,15,20,25): at(dx,0,'repeater[facing=west,delay=%d]'%(dx//5%4+1))
    else: wires.append((X+dx,Y,Z))
for i,dx in enumerate(BR):
    at(dx,1,'repeater[facing=north,delay=%d]'%(i%4+1)); wires+= [(X+dx,Y,Z+2),(X+dx,Y,Z+3)]
a,b,c,d,e,f=BR
at(a,4,'sticky_piston[facing=south]'); at(a,5,'stone_bricks')
at(b,4,'redstone_lamp')
at(c,4,'stone_bricks'); at(c,5,'redstone_wall_torch[facing=south]'); at(c,6,'redstone_lamp')
at(d,4,'sticky_piston[facing=up]'); at(d,4,'white_wool',1)
at(e,4,'comparator[facing=north,mode=subtract]'); wires.append((X+e,Y,Z+5)); at(e,6,'redstone_lamp')
at(f,4,'redstone_lamp'); at(f,5,'observer[facing=north]'); at(f,6,'redstone_lamp')
for v in dev: put(*v)
for w in wires: put(*w,'redstone_wire')
put(X,Y,Z,'lever[face=floor,facing=east]')
def lever(x,y,z,on): put(x,y,z,'lever[face=floor,facing=east,powered=%s]'%str(on).lower()); time.sleep(5)
def same(o): return 'ERROR' not in cmd('execute if blocks %d %d %d %d %d %d %d %d %d all'%(X,Y,Z,X+30,Y+2,Z+7,o[0],o[1],o[2]))
def diff(o):
    out=[]
    for bx,by,bz,state in dev+[(w[0],w[1],w[2],'redstone_wire') for w in wires]:
        if 'ERROR' in cmd('execute if blocks %d %d %d %d %d %d %d %d %d all'%(bx,by,bz,bx,by,bz,o[0]+bx-X,o[1]+by-Y,o[2]+bz-Z)): out.append((bx-X,by-Y,bz-Z,state))
    return out
def marks(o):
    x,y,z=o
    return [block(x+a,y,z+6,'stone_bricks'), block(x+b,y,z+4,'redstone_lamp[lit=true]'), block(x+c,y,z+6,'redstone_lamp[lit=true]'), block(x+d,y+2,z+4,'white_wool'), block(x+e,y,z+6,'redstone_lamp[lit=true]')]
lever(X,Y,Z,True); on=marks((X,Y,Z)); lever(X,Y,Z,False); off=marks((X,Y,Z)); T('original on',on); T('original off',off)
time.sleep(2); cmd('tp @s %d %d %d'%(X+2,Y,Z-2)); time.sleep(3)
T('capture', tool('ai_blueprint_capture', name='circuito', replace=True))
def build(label, z):
    cmd('tp @s 100 -60 80'); cmd('tp IA_TestMCP 98 -60 %d'%(z-6))
    T('build', tool('ai_blueprint_build', name='casa_circuito', where='115 -60 %d'%z, rotation=0))
    for i in range(70):
        time.sleep(5)
        if i and status()['task']=='idle': break
    T(' result', status()['task'][:80]+' | '+status()['lastResult'])
    out=tool('ai_blueprint_check', name='casa_circuito'); T(' check', out)
    m=re.search(r' at (-?\d+), (-?\d+), (-?\d+):',out); o=tuple(map(int,m.groups()))
    ok=same(o); T(label+' same (off)', ok)
    if not ok: T(' differs', diff(o))
    lever(*o,True); lever(X,Y,Z,True); T(label+' marks on', marks(o)); T(label+' same (on)', same(o))
    lever(*o,False); lever(X,Y,Z,False); T(label+' marks off', marks(o)); T(label+' same (off again)', same(o))
build('creative',130)
cmd('gamemode survival IA_TestMCP'); cmd('clear IA_TestMCP')
for item in ['redstone 64','repeater 16','comparator 2','observer 1','redstone_lamp 8','sticky_piston 2','white_wool 2','stone_bricks 8','redstone_torch 2','lever 1','dirt 16']: cmd('give IA_TestMCP '+item)
build('survival',160)
