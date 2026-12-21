# 服务端测试依据与边界

所有路径相对获准输入根；上游提交 `7690eb782e8ca3d652a628c8ef74018722f64b0e`。没有阅读移植实现、既有测试或旧运行结果。接口只定位真实生产对象并提交动作，不判断通过。

- `official/common/src/main/java/immersive_aircraft/entity/VehicleEntity.java:610–643`：物理更新受本地控制分支约束；`720–739`为本地驾驶员输入。因此服务端运动用例明确为目标移植的SERVER_PHYSICS_CONTRACT，并不是声称官方现代后台本已权威计算同样飞行。
- `official/common/src/main/java/immersive_aircraft/entity/AircraftEntity.java:130–138`：正横向轴减yaw，正纵向轴增pitch（非地面）；`AirshipEntity.java:49–58`、`QuadrocopterEntity.java:52–78`、`GyrodyneEntity.java:79–96`：升降/推进/横移来源。比较实际Δ位置/姿态的符号，不重写算法。
- `official/common/src/main/java/immersive_aircraft/entity/EngineVehicle.java:119–121`初始化目标0；`AirplaneEntity.java:68–105`、`AirshipEntity.java:49–58`、`QuadrocopterEntity.java:70–78`、`GyrodyneEntity.java:61–96`的地面推进依赖方向输入。冷机地面无消息/NONE流不能自行水平加速；旋翼机允许自动发动，不把“引擎必须保持0”冒充官方预期。
- `official/common/src/main/java/immersive_aircraft/entity/VehicleEntity.java:213–235,238–272,298–305,951–952,1000–1020`：座位容量、0号驾驶、互换/离开不自动压缩；`network/c2s/CommandMessage.java:47–56`：服务器下机命令。客户端双按R确认是另一层，后台不测。
- `official/common/src/main/java/immersive_aircraft/screen/VehicleScreenHandler.java:25–42,49–121`：真实生产容器槽位与移动；`entity/InventoryVehicleEntity.java:175–187`及`entity/inventory/SparseSimpleInventory.java:27–52`：库存NBT槽号保存。各机型JSON固定总槽与货物首槽，BackendAdapter不能替测试选择“方便的槽”。

目标原生读取：

- `target-api/native/cpw/mods/fml/common/gameevent/TickEvent.java:9–24,27–55`、`FMLCommonHandler.java:247–268`：server tick START/END自然调度。`network/simpleimpl/SimpleChannelHandlerWrapper.java:33–37`直接回调handler，因此队列/监听顺序不能假定。命令后3tick是明确有限夹具等待，不是源码推导的公网延迟保证；没有手动drain。
- `target-api/native/net/minecraft/entity/Entity.java:64–66,1894–1928`：单个原生骑乘引用；观察真实座位实体双向引用，不能假造多座位列表；`entity/player/EntityPlayer.java:1261–1267`真实交互事件入口。
- `target-api/native/net/minecraft/entity/player/EntityPlayerMP.java:641–645`原生骑乘会发包。`target-api/native/net/minecraftforge/common/util/FakePlayer.java:33–38`无真实openGui/onUpdate。`target-api/native/net/minecraft/network/NetworkManager.java:77–82,348–350,382–385`需要真实channel；`target-api/native/cpw/mods/fml/common/network/FMLOutboundHandler.java:95–110`在PLAYER路由取channel的dispatcher。测试用真实EmbeddedChannel，dispatcher为空，因此不做FML登录，不代表客户端连接或实际包收取。
- `target-api/native/net/minecraftforge/common/DimensionManager.java:50–58,110–139,226–256,308–312`注册/装载/卸载独立维度；`target-api/native/net/minecraft/world/WorldProvider.java:75–85,274–286,484–487`；`target-api/native/net/minecraft/world/gen/FlatGeneratorInfo.java:231–263`支持空层超平坦。平台只写入自有空维度；有限49区块；未知实体/方块不覆盖。
- `target-api/native/net/minecraft/world/WorldServer.java:501–515`原生世界实体自然更新；测试不调用任何Entity更新方法。FakePlayer进入真实world.playerEntities，避免无人维度长时跳过实体更新。
- `target-api/native/net/minecraft/inventory/Slot.java:137–139,196–203`用于关联真实IInventory和槽索引；`Container.java:523–531`关闭时可能掉落游标，故断言结束后清理游标而不是让失败残留物污染下一场景；`Entity.java:1482–1490`和`EntityList.java:151`执行真实NBT注册类往返。

未验证GTNH运行时Mixin/CoreMod变换，仅保留原样依赖版本/SHA清单。构建结果由主对话反馈，独立角色不读取实现。任何断言失败须保留首轮JSON；API/fixture修复与预期变更分别记日志。


## v1.1 原生后台夹具修复依据（行为预期不变）

`target-api/native/net/minecraft/util/FoodStats.java:154–158`的setFoodLevel明确标@SideOnly(CLIENT)，专用服不能调用；`94–114`的readNBT/writeNBT无侧别，字段为foodLevel/foodTickTimer/foodSaturationLevel/foodExhaustionLevel。TestPlayer在创建本地通道前通过此原生持久化接口一次性初始化食物20、饱和5、耗尽0、计时0，并检查原生getFoodLevel=20。

`target-api/native/net/minecraft/world/World.java:1491–1493`在非forceSpawn且chunk不存在时返回false。`world/gen/ChunkProviderServer.java:80–97,369–399`说明一次loadChunk不构成持有租约，卸载队列仅移除getPersistentChunks中的区块。测试不改Entity.forceSpawn，不绕过EntityJoinWorld事件。

`target-api/native/net/minecraftforge/common/ForgeChunkManager.java:114–126,232–264,569–579,652–681,689–714,725–749,775–786`定义注册回调、票据上限、请求/强制/释放。会话按getChunkListDepth拆分NORMAL票据覆盖固定49格，不突破配置深度；每个START/END同时核验persistent键与chunkExists；结束释放票据再卸载。额度不足、区块丢失或实体spawn拒绝是fixture ERROR，不能列为飞机行为FAIL；原首轮JSON不重写。
