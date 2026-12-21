# GTNH 2.9.1 / MC 1.7.10 驱动边界契约

本文件是独立测试作者对目标原生 API 的约束说明，不是移植实现设计。未读取移植类、端口名或已有测试。目标来源见 `target-api/manifest.json`：MCP 补丁源码，Forge 10.13.4.1614；所列7个运行依赖只有版本和哈希被读取，未分析其运行时变换。不得把 native 源码视为全部 Mixin/CoreMod 生效后的行为。

源路径前缀约定：N=`target-api/native/`；O=`official/common/src/main/java/immersive_aircraft/`。

## 输入 → 事件 → 网络 → 世界观察

|官方用户动作|1.7.10 必须跨越的边界|应捕获的实际观察|依据与不能推断的部分|
|---|---|---|---|
|已骑乘时 W/A/S/D/升降|物理键/绑定与焦点 → 客户端输入采样 → 对应网络/驱动事件 → 实体物理|每tick驾驶端机体 position/velocity/yaw/pitch；按键绑定和按下/释放原始事件独立记录；服务器/旁观者各有自己的快照|N/net/minecraft/client/entity/EntityClientPlayerMP.java:92–105 在骑乘时发 Look 与 C0CPacketInput；N/net/minecraft/network/NetHandlerPlayServer.java:201–204 只转交玩家动作状态，不证明飞机已经消费。不得把原生 C0C 的量直接当飞机状态。|
|按 Shift 下降/减油门|原生 sneak 状态必须与飞机“下机”语义区分|动作期间驾驶关系持续存在；服务器与客户端关系分别采集|N/net/minecraft/entity/player/EntityPlayer.java:546–551 默认服务端 sneak 会 mountEntity(null)；N/net/minecraft/network/NetHandlerPlayServer.java:812–818 可设置 sneak。O/mixin/PlayerEntityMixin.java:24–28 官方抑制原生下机。目标如何拦截未知，但单改客户端显示不足以通过。|
|R 空中确认下机|自定义绑定去抖 → 客户端20tick窗口 → 命令发送 → 服务端解除关系 → 客户端更新|第一次警告、第二次时间差、真实骑乘关系消失；记录 command ingress 和 mutation tick|O/entity/VehicleEntity.java:701–708、O/network/c2s/CommandMessage.java:47–56；原生没有该确认规则。驱动不得直接调用 mountEntity(null) 然后声称键盘路径已通过。|
|失焦/打开界面后持键|输入事件/窗口焦点 → 采样屏蔽|与同前提无键基线对比的物理响应；真实焦点/屏幕证据|O/client/AircraftInput.java:65–78；N/net/minecraft/client/Minecraft.java:260、1378–1403 有游戏焦点状态。GTNH lwjgl3ify可能更改窗口输入，必须采最终运行时事件，不能只设内部轴为0。|
|机外交互上机/踢驾驶员|客户端实体交互包 → 服务端距离/可见性校验 → 玩家交互|实际交互目标ID、发送/接收、逻辑座位映射和世界关系|N/net/minecraft/network/NetHandlerPlayServer.java:850–870 可见时距离平方<36、不可见时<9；测试初始交互必须近距离，不能让原生拒绝误判为飞机权限。O/entity/InventoryVehicleEntity.java:155–166 无“主人”检查，不能凭空添加所有权作为官方预期。|
|换座/多乘客|每个玩家的骑乘关系与逻辑座位 → 服务端归属校验 → 同步|所有玩家座位、是否仍跟随机体、0号是否唯一驾驶员；不能只看第一乘客|N/net/minecraft/entity/Entity.java:64–66、1894–1928 只有一个 riddenByEntity。O/VehicleEntity.java:213–235 有多席换座。不能重复调用原生 mountEntity 就推断多人成功。测试按玩家逻辑座位归一化，不指定座位代理、嵌套实体或自定义协议方案。|
|服务端挂载同步到客户端|服务器attach/自定义同步 → 客户端世界更新|客户端独立采集，不从服务端快照复制；保留被同步的实体ID及追踪开始时间|N/net/minecraft/client/network/NetHandlerPlayClient.java:903–938 最终调用单关系 mountEntity，可能还显示原生 Shift 提示；官方 R 提示及多席表现不能只靠单个原生attach证明。|

`SimpleNetworkWrapper` 不是现代自动主线程调度的等价保证。N/cpw/mods/fml/common/network/simpleimpl/SimpleChannelHandlerWrapper.java:33–37 在channelRead0直接调用onMessage。驱动必须记录 packet receive 的 side/thread、入队/事件处理的 phase、世界变更发生的 tick/thread。N/cpw/mods/fml/common/gameevent/TickEvent.java:9–24、27–55 明确 side 与 START/END；不得混用 ClientTick、PlayerTick、ServerTick 后把一次输入多算两次。这里不替未知移植实现选队列或包名。

官方快照的 `getPilotInput` 没有被飞行控制调用，且 tickPilot 在非本地驾驶员分支归零（O/entity/VehicleEntity.java:720–739、1039–1077）。因此首版不会以服务器输入字段“正确”认证服务端实际飞行。若移植选择服务器飞行，需独立采真实服务器位置、速度、yaw/pitch，再以同一已固定行为性质验证；网络字段与物理结果分开报告。同步延迟、无包30tick后的物理行为仍需明确新的官方依据或作为目标增强需求单列，不修改本版预期迎合实现。

## 容器 → 网络 → 窗口观察

|官方动作|目标边界与应观测内容|来源|
|---|---|---|
|满血空机蹲交互打开库存|必须同时存在服务端 openContainer 与客户端真实 GuiContainer；windowId相同、槽数/槽顺序一致。只设置 currentScreen 不能通过。|O/entity/InventoryVehicleEntity.java:143–150；N/cpw/mods/fml/common/network/internal/FMLNetworkHandler.java:69–95 会取得服务端容器、分配windowId、发送打开消息、添加监听；N/cpw/mods/fml/common/network/IGuiHandler.java:31、45分别定义两侧。目标不必须使用FML这条实现，但必须满足相同可观察关系。|
|骑乘中库存入口|不可假设原生 E 就能打开任意飞机库存；驱动应记录真实入口及服务端响应，再新增对应输入场景。首版只以官方明确的机外蹲交互为主。|N/net/minecraft/client/Minecraft.java:1977–1986 库存键走马特例/玩家库存；N/net/minecraft/network/NetHandlerPlayServer.java:840–842 action7仅处理EntityHorse。O/entity/InventoryVehicleEntity.java:444–447 的现代custom inventory接口不能原名照搬。|
|普通点击/Shift快速移动|实际客户端点击 → C0E/等价事务入口 → 服务端容器slotClick/transfer → 确认或回滚 → 客户端槽快照；记录游标栈|N/net/minecraft/network/NetHandlerPlayServer.java:949–977 根据windowId校验、调用slotClick、确认或重发。玩家物品计数包含其库存与游标栈；不能丢掉游标而报物品消失。|
|燃料、类型、重复升级、升级最大1|分别观察直接点击与快速移动后的实际槽、游标和玩家余量；不能只调用 isItemValid 判断|N/net/minecraft/inventory/Slot.java:78–80默认接受、120–122默认库存上限；Container.java:603–690原生合并使用物品上限且空槽分支直接putStack，不等价于 O/screen/VehicleScreenHandler.java:73–121 自定义校验/上限。|
|服务端修改后窗口更新|分别捕获服务端槽、S2F/S30/等价包及客户端槽；不能把其服务端快照复制成客户端证据|N/net/minecraft/entity/player/EntityPlayerMP.java:832–850；与N/net/minecraft/network/NetHandlerPlayServer.java:953–977事务匹配。|
|走到8格/载具移除/关闭界面|服务端容器有效性结果和客户端窗口关闭都要独立捕获|O/screen/VehicleScreenHandler.java:45–47；N/net/minecraft/entity/player/EntityPlayerMP.java:868–891发送关闭并回到inventoryContainer；N/net/minecraft/network/NetHandlerPlayServer.java:939–942接收客户端关闭。原生与运行补丁影响的具体调度仍需实际采集。|
|保存/物品往返|实际NBT序列化卸载重载；物品打包seam明确标出，不伪装为普通玩家快捷键|O/entity/InventoryVehicleEntity.java:175–203保存槽位与现代DataComponents；N/net/minecraft/item/ItemStack.java:175–205使用NBT的tag字段。测试规范化 item/count/slot/NBT，不能要求1.7.10拥有现代DataComponents类型。|

货运飞艇/战舰的额外面板在主框外。逻辑槽相同仍需真实客户端检查负x、大于176的区域可点击、不会触发“点击界面外丢物品”；依据 O/client/gui/VehicleScreen.java:101–110。首版形状契约检查实际槽坐标；截图与鼠标命中验证尚无真实驱动器。

## 证据层级和剩余驱动器

现有 `cases.json` 不依赖任何移植类名。动作 `hold_keys/interact/press_dismount/gui_*` 是用户动作协议；`send_engine_request/request_seat` 是受控网络边界协议，不指定包类、channel或方法名；`save_unload_reload/pack_vehicle_item/place_packed_vehicle` 是明确的fixture/生命周期seam。未知驱动器必须把协议映射到真实入口并保留映射版本。实现不了某入口应报告“缺驱动/未执行”，不得改成调用目标setter后输出PASS。

尚缺：1）真实客户端键盘/焦点/消息/窗口采集；2）服务器实体和逻辑座位观察；3）独立旁观客户端和对时；4）网络入站与tick/线程关联；5）真实容器点击、游标及事务观察；6）可隔离的存档/物品生命周期fixture；7）完整GTNH启动后的变换清单/运行记录。纯后台服务器可验证部分关系与容器，但不能完成键盘与视觉验证。

依赖清单版本：unimixins 0.3.1、archaicfix 0.8.2、coretweaks 0.3.4.8-GTNH、etfuturum 2.6.66-GTNH、gtnhlib 0.11.58、hodgepodge 2.7.226、lwjgl3ify 3.1.0；SHA256见输入manifest与 `read-log.json`。本次未打开这些jar，不做其运行补丁行为结论。
