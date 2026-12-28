import re
import time, sys
from client import cmd, setup, status, tool
def wait(n=80):
    time.sleep(4)
    for i in range(n):
        if status()['task']=='idle': break
        time.sleep(4)
    print('  ', status()['lastResult'][:250], flush=True)
def is_(x,y,z,s): return 'ERROR' not in cmd('execute if block %d %d %d %s'%(x,y,z,s))
def door(x,y,z):
    r=[is_(x+5,y,z,'stone_bricks'), is_(x+5,y+1,z,'stone_bricks'), is_(x+4,y,z,'sticky_piston[extended=false]'), is_(x+4,y+1,z,'sticky_piston[extended=false]')]
    return ('open(retracted)' if all(r) else 'closed(extended)' if is_(x+6,y,z,'stone_bricks') and is_(x+6,y+1,z,'stone_bricks') else 'BROKEN %s'%r)
def toggle(x,y,z,on):
    cmd('setblock %d %d %d lever[face=floor,facing=east,powered=%s]'%(x,y,z,str(on).lower())); time.sleep(2)
def cycle(label,x,y,z):
    a=door(x,y,z); toggle(x,y,z,True); b=door(x,y,z); toggle(x,y,z,False); c=door(x,y,z)
    print(label,'off:',a,'| on:',b,'| off again:',c, flush=True)
setup(); cmd('difficulty peaceful'); cmd('gamemode creative IA_TestMCP')
X,Y,Z=96,-60,100
CROSS='redstone_wire[north=side,south=side,east=side,west=side]'
for c in ['setblock %d %d %d lever[face=floor,facing=east]'%(X,Y,Z),'setblock %d %d %d redstone_wire'%(X+1,Y,Z),
  'setblock %d %d %d repeater[facing=west]'%(X+2,Y,Z),'setblock %d %d %d stone_bricks'%(X+3,Y,Z),'setblock %d %d %d %s'%(X+3,Y+1,Z,CROSS),
  'setblock %d %d %d sticky_piston[facing=east]'%(X+4,Y,Z),'setblock %d %d %d sticky_piston[facing=east]'%(X+4,Y+1,Z),
  'setblock %d %d %d stone_bricks'%(X+5,Y,Z),'setblock %d %d %d stone_bricks'%(X+5,Y+1,Z),'setblock %d %d %d redstone_wire'%(X+5,Y,Z+1)]: cmd(c)
print('dot in original', is_(X+5,Y,Z+1,'redstone_wire[north=none,east=none,south=none,west=none]'))
cycle('original',X,Y,Z)
cmd('tp @s %d %d %d'%(X+2,Y,Z+3))
print(tool('ai_blueprint_capture', name='porta', replace=True))
def build(label,z,extra=()):
    cmd('tp @s 96 -60 90'); cmd('tp IA_TestMCP 98 -60 %d'%(z+5))
    print(tool('ai_blueprint_build', name='casa_porta', where='96 -60 %d'%z, rotation=0)[:120]); wait()
    out=tool('ai_blueprint_check', name='casa_porta'); print(out[:400])
    m=re.search(r' at (-?\d+), (-?\d+), (-?\d+):',out); x0,y0,z0=map(int,m.groups())
    print('dot in copy', is_(x0+5,y0,z0+1,'redstone_wire[north=none,east=none,south=none,west=none]'))
    cycle(label,x0,y0,z0)
build('copy creative',130)
cmd('gamemode survival IA_TestMCP'); cmd('clear IA_TestMCP')
for c in ['sticky_piston 2','stone_bricks 3','redstone 3','repeater 1','lever 1','dirt 16']: cmd('give IA_TestMCP '+c)
build('copy survival',160)
