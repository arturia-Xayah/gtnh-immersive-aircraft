"""Official snapshot -> fixed declarative scenarios. No port import or game launch."""
import json, hashlib, argparse
from pathlib import Path
OUT=Path(__file__).resolve().parent
def default_input_root():
    parent=OUT.parent
    return parent/'.inputs' if (parent/'.inputs/official').is_dir() else parent
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--input-root',type=Path,default=default_input_root())
args=parser.parse_args()
ROOT=args.input_root.resolve()
J='official/common/src/main/java/immersive_aircraft/'
R='official/common/src/main/resources/data/immersive_aircraft/aircraft/'
COMMIT='7690eb782e8ca3d652a628c8ef74018722f64b0e'
def src(name,a,b):return {'file':J+name,'lines':[a,b]}
V=lambda a,b:src('entity/VehicleEntity.java',a,b)
I=lambda a,b:src('entity/InventoryVehicleEntity.java',a,b)
A=lambda a,b:src('entity/AircraftEntity.java',a,b)
F=lambda run,t,path:{'at':[run,t,path]}
def sub(a,b):return {'sub':[a,b]}
def assertion(op,left,right,why,tol=None):
 d={'op':op,'left':left,'right':right,'why':why}
 if tol is not None:d['tolerance']=tol
 return d
def eq(t,p,v,run='test'):return assertion('eq',F(run,t,p),v,p)
def near(a,b,why,tol=1e-6):return assertion('near',a,b,why,tol)
def greater(a,b,why):return assertion('gt',a,b,why,1e-6)
def action(t,kind,**kw):return dict(tick=t,action=kind,**kw)
models={};cases=[]
for p in sorted((ROOT/R).glob('*.json')):
 d=json.loads(p.read_text());slots=[]
 for s in d['inventorySlots']:
  for x in range(s.get('cols',1)):
   for y in range(s.get('rows',1)):
    slots.append(dict(index=len(slots),type=s['type'],x=s['x']+18*x,y=s['y']+18*y))
 models[p.stem]={'seats':len(d['passengerPositions']),'slots':slots,'cargo':sum(s['type']=='inventory' for s in slots),'source':{'file':R+p.name,'lines':[1,len(p.read_text().splitlines())]}}
COMMON={'world':'empty_overworld','seed':17,'weather':'clear','windClearWeather':0,'windRainWeather':0,'windThunderWeather':0,'collisionDamage':False,'mouse_control':False,'controller':'absent','window_active':True,'screen':None,'health':1.0,'position':[0,256,0],'velocity':[0,0,0],'yaw':0,'pitch':0,'player_food':20,'fuel':'sufficient','upgrades':[],'tick_semantics':'sample t immediately BEFORE actions at t; advance one simulation tick then sample t+1','latency_ticks':0}
def add(model,suffix,title,category,fixture,actions,asserts,sources,duration=30,baseline=None,boundary='client_and_server'):
 fs=dict(COMMON,**fixture)
 runs={'test':{'fixture':fs,'actions':actions,'duration':duration}}
 if baseline is not None:runs['baseline']={'fixture':fs.copy(),'actions':baseline,'duration':duration}
 cases.append({'id':model+'.'+suffix,'model':model,'title':title,'category':category,'requires':boundary,'sources':sources,'runs':runs,'assertions':asserts,'status':'fixed_source_contract_not_executed'})
for m,meta in models.items():
 n=meta['seats']; ds=meta['source']; invsrc=[I(155,172)]
 ground={'position':[0,64,0],'ground':'flat_solid','on_ground':True,'riders':{}}
 add(m,'mount','满血空机上机','mount',ground,[action(0,'interact',player='p1',secondary=False)],[eq(2,'riders',{'p1':0})],[V(911,957),V(238,255)],5)
 add(m,'capacity','座位容量与额外玩家拒绝','mount',ground,[action(k,'interact',player='p'+str(k+1),secondary=False) for k in range(n+1)],[eq(n+2,'riders',{'p'+str(k+1):k for k in range(n)})],[V(1000,1020),ds],n+3)
 add(m,'underwater_mount','眼部浸水拒绝上机','boundary',dict(ground,eye_in_water=True),[action(0,'interact',player='p1',secondary=False)],[eq(2,'riders',{})],[V(1000,1011)],5)
 add(m,'invalid_dimension','禁用维度拒绝普通上机','permission',dict(ground,dimension_allowed=False),[action(0,'interact',player='p1',secondary=False)],[eq(2,'riders',{}),eq(2,'messages.p1.0.key','immersive_aircraft.invalid_dimension')],[V(944,952),V(1170,1172)],5)
 add(m,'repair_precedence','损伤时交互先维修','boundary',dict(ground,health=0.5,requireShiftForRepair=False,repairSpeed=0.025),[action(0,'interact',player='p1',secondary=False)],[near(F('test',2,'health'),0.525,'维修增加健康值'),eq(2,'riders',{}),eq(2,'gui.open',False)],[V(911,943)],5)
 add(m,'sneak_open','满血空机蹲下交互打开库存','gui',ground,[action(0,'interact',player='p1',secondary=True)],[eq(2,'gui.open',True),eq(2,'riders',{})],invsrc,5)
 add(m,'sneak_eject','机外蹲下交互踢出驾驶员','mount',dict(ground,riders={'p1':0}),[action(0,'interact',player='outsider',secondary=True)],[eq(2,'riders',{}),eq(2,'gui.open',False)],invsrc,5)
 add(m,'shift_not_exit','降速/下降键不等于下机','dismount',dict(ground,riders={'p1':0}),[action(0,'hold_keys',player='p1',keys=['down' if m not in ('biplane','bamboo_hopper') else 'throttleDown'])],[eq(10,'riders',{'p1':0})],[src('mixin/PlayerEntityMixin.java',24,28),V(694,708)],10)
 add(m,'ground_exit','地面单次 R 下机','dismount',dict(ground,riders={'p1':0},entity_age=100),[action(0,'press_dismount',player='p1')],[eq(2,'riders',{})],[V(701,708),src('network/c2s/CommandMessage.java',47,56)],5)
 air=dict(riders={'p1':0},on_ground=False,entity_age=100,engine_ready=True)
 add(m,'air_first_exit','空中第一次 R 只警告','dismount',air,[action(0,'press_dismount',player='p1')],[eq(2,'riders',{'p1':0}),eq(2,'messages.p1.0.key','immersive_aircraft.tried_dismount')],[V(701,708)],5)
 for gap in (19,20):
  add(m,'air_exit_'+str(gap),'空中确认窗口 '+str(gap)+' tick','boundary',air,[action(0,'press_dismount',player='p1'),action(gap,'press_dismount',player='p1')],[eq(gap+2,'riders',{} if gap==19 else {'p1':0})],[V(701,708)],gap+3)
 # Full inventory shape is an external container observation, not a copy of implementation logic.
 add(m,'gui_shape','库存槽位类型、索引、坐标与玩家 36 槽','gui',ground,[action(0,'interact',player='p1',secondary=True)],[eq(2,'gui.vehicle_slots',meta['slots']),eq(2,'gui.player_slot_count',36),eq(2,'gui.open',True)],[ds,src('entity/inventory/VehicleInventoryDescription.java',45,61),src('entity/inventory/VehicleInventoryDescription.java',133,141),src('screen/VehicleScreenHandler.java',25,42)],5)
 cargo=next(s['index'] for s in meta['slots'] if s['type']=='inventory')
 add(m,'cargo_roundtrip','普通物品存取守恒','inventory',dict(ground,player_items={'minecraft:stone':32}),[action(0,'interact',player='p1',secondary=True),action(2,'gui_deposit',slot=cargo,item='minecraft:stone',count=17),action(4,'gui_withdraw',slot=cargo,count=17)],[eq(3,'inventory.'+str(cargo),{'item':'minecraft:stone','count':17}),eq(3,'player_items.minecraft:stone',15),eq(5,'inventory.'+str(cargo),None),eq(5,'player_items.minecraft:stone',32)],[src('entity/inventory/slots/SlotDescription.java',33,35),ds],6)
 for distance in (7.99,8.0):
  add(m,'gui_distance_'+str(distance),'容器距离有效边界','boundary',ground,[action(0,'interact',player='p1',secondary=True),action(2,'set_player_distance',player='p1',distance=distance)],[eq(4,'gui.open',distance<8)],[src('screen/VehicleScreenHandler.java',45,47)],5)
 add(m,'gui_destroy','载具移除关闭容器','lifecycle',ground,[action(0,'interact',player='p1',secondary=True),action(2,'remove_vehicle')],[eq(4,'gui.open',False),eq(4,'alive',False)],[src('screen/VehicleScreenHandler.java',45,47)],5)
 initial={str(cargo):{'item':'minecraft:stone','count':23}}
 add(m,'save_reload','存档重载保留物品所在槽','lifecycle',dict(ground,inventory=initial),[action(0,'save_unload_reload')],[eq(3,'inventory.'+str(cargo),initial[str(cargo)])],[I(175,187),src('entity/inventory/SparseSimpleInventory.java',27,52)],5)
 add(m,'item_roundtrip','打包为物品再放置保留库存','lifecycle',dict(ground,inventory=initial),[action(0,'pack_vehicle_item'),action(2,'place_packed_vehicle')],[eq(4,'inventory.'+str(cargo),initial[str(cargo)])],[I(190,203)],5,boundary='server_driver_item_component_roundtrip')
 boiler=[s['index'] for s in meta['slots'] if s['type']=='boiler']
 if boiler:
  for item,accepted in [('minecraft:coal',True),('minecraft:stone',False)]:
   add(m,'boiler_'+item.split(':')[1],'燃料槽校验 '+item,'inventory',dict(ground,acceptVanillaFuel=True,player_items={item:1}),[action(0,'interact',player='p1',secondary=True),action(2,'gui_deposit',slot=boiler[0],item=item,count=1)],[eq(3,'inventory.'+str(boiler[0]),{'item':item,'count':1} if accepted else None),eq(3,'player_items.'+item,0 if accepted else 1)],[src('screen/slot/FuelSlot.java',13,16)],5)
 ups=[s['index'] for s in meta['slots'] if s['type']=='upgrade']
 add(m,'upgrade_max','升级槽一次最多一件','inventory',dict(ground,player_items={'immersive_aircraft:enhanced_propeller':2}),[action(0,'interact',player='p1',secondary=True),action(2,'gui_deposit',slot=ups[0],item='immersive_aircraft:enhanced_propeller',count=2)],[eq(3,'inventory.'+str(ups[0]),{'item':'immersive_aircraft:enhanced_propeller','count':1}),eq(3,'player_items.immersive_aircraft:enhanced_propeller',1)],[src('screen/slot/UpgradeSlot.java',23,30),src('entity/inventory/slots/UpgradeSlotDescription.java',19,21)],5)
 if len(ups)>1:
  add(m,'duplicate_upgrade','相同升级跨槽重复拒绝','inventory',dict(ground,inventory={str(ups[0]):{'item':'immersive_aircraft:enhanced_propeller','count':1}},player_items={'immersive_aircraft:enhanced_propeller':1}),[action(0,'interact',player='p1',secondary=True),action(2,'gui_deposit',slot=ups[1],item='immersive_aircraft:enhanced_propeller',count=1)],[eq(3,'inventory.'+str(ups[1]),None),eq(3,'player_items.immersive_aircraft:enhanced_propeller',1)],[src('screen/slot/UpgradeSlot.java',23,25)],5)
 # Test direct ordinary placement and quick move independently; no occupied pilot refuels during these transactions.
 add(m,'quickmove_merge','Shift 点击先合并再分配空货物槽','inventory',dict(ground,inventory={str(cargo):{'item':'minecraft:stone','count':60}},player_items={'minecraft:stone':10}),[action(0,'interact',player='p1',secondary=True),action(2,'gui_quick_move_player_stack',item='minecraft:stone',count=10)],[eq(3,'inventory.'+str(cargo),{'item':'minecraft:stone','count':64}),eq(3,'totals.vehicle.minecraft:stone',70),eq(3,'player_items.minecraft:stone',0)],[src('screen/VehicleScreenHandler.java',49,121)],5)
 # Physical controls: matched fixtures, same entity age and weather; no exact trajectory parallel simulator.
 cf=dict(air,engine_ready=True,velocity=[0,0,0],fuelConsumption=0)
 if m=='gyrodyne':cf['engine_latched']=True
 if m=='quadrocopter':
  for key,sign in [('left',1),('right',-1)]:
   delta=sub(F('test',20,'velocity.0'),F('baseline',20,'velocity.0'))
   add(m,'control_'+key,'四旋翼横向平移 '+key,'control',cf,[action(0,'hold_keys',player='p1',keys=[key])],[greater(delta,0,'左键沿局部右方向 (+X) 加速') if sign>0 else greater(0,delta,'右键沿局部右方向反向加速'),near(F('test',20,'yaw'),F('baseline',20,'yaw'),'横向键不直接偏航')],[src('entity/QuadrocopterEntity.java',41,78),src('entity/Rotorcraft.java',15,30)],20,baseline=[])
  for yaw in (-30,30):
   add(m,'head_'+str(yaw),'四旋翼朝头部方向转向','control',cf,[action(0,'set_head_yaw',player='p1',yaw=yaw)],[greater(sub(F('test',10,'yaw'),F('test',0,'yaw')),0,'正向头部差驱动正偏航') if yaw>0 else greater(0,sub(F('test',10,'yaw'),F('test',0,'yaw')),'负向头部差驱动负偏航')],[src('entity/QuadrocopterEntity.java',55,67)],10)
 else:
  for key,sign in [('left',-1),('right',1)]:
   delta=sub(F('test',10,'yaw'),F('baseline',10,'yaw'))
   add(m,'control_'+key,'转向 '+key,'control',cf,[action(0,'hold_keys',player='p1',keys=[key])],[greater(delta,0,'右键增加 MC yaw') if sign>0 else greater(0,delta,'左键减少 MC yaw')],[A(130,138),V(719,726)],10,baseline=[])
 for key,sign in [('forward',1),('backward',-1)]:
  plane=m in ('biplane','bamboo_hopper')
  actual=('push' if sign>0 else 'pull') if plane else key
  path='pitch' if plane or m=='gyrodyne' else 'velocity.2'
  delta=sub(F('test',10,path),F('baseline',10,path))
  add(m,'control_'+key,'前后输入 '+actual,'control',cf,[action(0,'hold_keys',player='p1',keys=[actual])],[greater(delta,0,'正向输入改变实际姿态或速度') if sign>0 else greater(0,delta,'反向输入改变实际姿态或速度')],[A(130,138),src('entity/AirplaneEntity.java',25,28)] if plane else [src('entity/GyrodyneEntity.java',61,96)] if m=='gyrodyne' else [src('entity/QuadrocopterEntity.java',76,78)] if m=='quadrocopter' else [src('entity/AirshipEntity.java',49,58)],10,baseline=[])
 if m not in ('biplane','bamboo_hopper'):
  for key,sign in [('up',1),('down',-1)]:
   delta=sub(F('test',10,'velocity.1'),F('baseline',10,'velocity.1'))
   add(m,'control_'+key,'升降 '+key,'control',cf,[action(0,'hold_keys',player='p1',keys=[key])],[greater(delta,0,'升键增加相对垂直速度') if sign>0 else greater(0,delta,'降键减少相对垂直速度')],[src('entity/GyrodyneEntity.java',79,82)] if m=='gyrodyne' else [src('entity/QuadrocopterEntity.java',52,53)] if m=='quadrocopter' else [src('entity/AirshipEntity.java',49,50)],10,baseline=[])
 # Neutral and simultaneous opposing keys: compare real response, not sampled axes.
 physical='velocity.0' if m=='quadrocopter' else 'yaw'
 for suffix,keys in [('neutral',[]),('opposed',['left','right'])]:
  add(m,suffix,'无输入/相反键抵消 '+suffix,'control',cf,[action(0,'hold_keys',player='p1',keys=keys)],[near(F('test',10,physical),F('baseline',10,physical),'无额外横向驱动')],[src('client/AircraftInput.java',38,40),V(719,739)],10,baseline=[])
 for gate in ('unfocused','screen_open'):
  g=dict(cf,window_active=False) if gate=='unfocused' else dict(cf,screen='player_inventory')
  add(m,gate,'焦点/界面屏蔽键盘操控 '+gate,'control',g,[action(0,'hold_keys',player='p1',keys=['left'])],[near(F('test',10,physical),F('baseline',10,physical),'屏蔽期间无横向响应')],[src('client/AircraftInput.java',65,78)],10,baseline=[])
 # Permission: a passenger or outsider's key/engine requests cannot become pilot commands.
 denied={'p1':0,'p2':1} if n>1 else {'p1':0}
 who='p2' if n>1 else 'outsider'
 add(m,'nonpilot','非驾驶员操控无效','permission',dict(cf,riders=denied),[action(0,'hold_keys',player=who,keys=['left']),action(0,'send_engine_request',player=who,target=0.1)],[near(F('test',10,physical),F('baseline',10,physical),'非驾驶员不能影响物理操控')],[V(720,739),src('network/c2s/EnginePowerMessage.java',34,37)],10,baseline=[])
 if n>1:
  add(m,'seat_swap','换座交换已占座位并转移驾驶身份','lifecycle',dict(ground,riders={'p1':0,'p2':1}),[action(0,'request_seat',player='p2',vehicle='subject',seat=0)],[eq(2,'riders',{'p1':1,'p2':0})],[V(213,235),src('network/c2s/SeatChangeMessage.java',39,42)],5)
 for target in (-1,n):
  add(m,'seat_invalid_'+str(target),'非法座位请求不改变乘客','permission',dict(ground,riders={'p1':0}),[action(0,'request_seat',player='p1',vehicle='subject',seat=target)],[eq(2,'riders',{'p1':0})],[V(213,219)],5)
 if m in ('biplane','bamboo_hopper'):
  # Keyboard throttle latches after release; engine zero and engine positive must produce different motion.
  base=dict(cf,engine_ready=False,engine_latched=False)
  add(m,'throttle_latch','油门上调松键后继续推进','control',base,[action(0,'hold_keys',player='p1',keys=['throttleUp']),action(10,'hold_keys',player='p1',keys=[])],[greater(F('test',30,'position.2'),F('baseline',30,'position.2'),'油门松键后实际前向位移高于未加油门'),greater(F('test',30,'velocity.2'),F('baseline',30,'velocity.2'),'持续推进的实际速度证据')],[src('entity/AirplaneEntity.java',68,105)],30,baseline=[])
  braking=dict(cf,velocity=[0,0,0.5])
  add(m,'brake','下调油门兼刹车','control',braking,[action(0,'hold_keys',player='p1',keys=['throttleDown'])],[greater(F('baseline',10,'velocity.2'),F('test',10,'velocity.2'),'刹车减少前向速度')],[src('entity/AirplaneEntity.java',68,84)],10,baseline=[])
 if m=='gyrodyne':
  add(m,'pedal_start','持续前键踩踏启动并离地','control',dict(ground,riders={'p1':0},player_food=20,engine_ready=False,fuelConsumption=0),[action(0,'hold_keys',player='p1',keys=['forward'])],[greater(F('test',100,'position.1'),64,'踩踏达到启动门槛后离地')],[src('entity/GyrodyneEntity.java',61,75)],100)
  add(m,'food_boundary','饥饿值 5 与 6 的动力边界','control',dict(cf,player_food=5),[action(0,'hold_keys',player='p1',keys=['up'])],[near(F('test',10,'position.1'),F('baseline',10,'position.1'),'食物值5时升键无动力响应')],[src('entity/GyrodyneEntity.java',109,118)],10,baseline=[])
  # Separate matched run with food 6; baseline also food 6.
  add(m,'food_six','饥饿值6仍可获得升力','control',dict(cf,player_food=6,fuelConsumption=0),[action(0,'hold_keys',player='p1',keys=['up'])],[greater(F('test',10,'position.1'),F('baseline',10,'position.1'),'食物值6时升键增加高度')],[src('entity/GyrodyneEntity.java',109,118)],10,baseline=[])

for case in cases:
    cat=case['category']
    case['capture_requirements']=(['pilot_client_world'] if cat=='control' else ['server_container','client_window'] if cat in ('gui','inventory') else ['server_relationships','pilot_client_relationships'] if cat in ('mount','dismount','permission') else ['server_world','pilot_client_world'])
    if case['requires']=='server_driver_item_component_roundtrip':case['capture_requirements']=['server_item_lifecycle']
spec={'schema':1,'upstream_commit':COMMIT,'provenance':'Only the supplied official snapshot was read. No port or existing tests were inspected.','models':models,'observation_roots':['position','velocity','yaw','pitch','roll','riders','gui','inventory','player_items','totals','messages','health','alive'],'epsilon_policy':'1e-6 numeric comparisons; sampling windows are controlled local harness deadlines, not real-network SLAs.','uncertainties':[{'topic':'server_flight_authority','detail':'VehicleEntity.tickPilot samples local pilot keys and writes zero movement otherwise (720-739); getPilotInput has no callers in supplied Java tree. Do not infer authoritative server flight from input-sync fields.'},{'topic':'network_input_lifecycle','detail':'PilotInput ownership, finite clamp and 30-tick expiry are explicit state contracts (1052-1077), but input field readback alone cannot validate flying. No physical server-input expiry assertion invented.'},{'topic':'gui_native_trigger','detail':'openCustomInventoryScreen is implemented; the Minecraft native inventory-key dispatch and close processing are outside supplied source. Driver must use actual supported entry point and record it.'},{'topic':'item_pack_trigger','detail':'Inventory component roundtrip is defined; no universal player pack trigger is assumed. Item lifecycle cases use a server driver seam and must be reported separately.'},{'topic':'real_network_timing','detail':'Exact observer convergence tolerances and lag/disconnect behavior need real client/server evidence. No deadline inferred from interpolationSteps alone.'},{'topic':'render_visual','detail':'Slot coordinates/types are contractual, but screenshots, tooltips, textures and clipping require real client render review.'}], 'cases':cases}
(OUT/'cases.json').write_text(json.dumps(spec,ensure_ascii=False,indent=2)+'\n')
print('fixed cases',len(cases),'models',len(models))
