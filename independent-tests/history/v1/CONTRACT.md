# 官方行为契约 v1

固定输入：提供的 Immersive Aircraft 官方快照，提交标识 `7690eb782e8ca3d652a628c8ef74018722f64b0e`。提交归属以输入 manifest 为准，未联网或查询其他仓库。只阅读官方快照和获准的目标原生 API；未看移植实现、已有测试或运行报告。

**当前交付是 266 个固定场景和轨迹验证器。没有启动游戏，没有任何游戏通过结论。** 自测仅证明验证器可接受/拒绝合成观察。详细的前提、动作时间线、具体断言和逐项文件/行号在 `cases.json`；下表按场景族去重。`<机型>.<场景>` 是可执行 case ID。

## 七机型差异

|机型 ID|座位数|货物槽|总载具槽|操控性质|官方依据（相对 official/common/src/main）|
|---|---:|---:|---:|---|---|
|airship|2|16|23|A/D 偏航，W/S 前后推进，Space/Shift 升降|java/immersive_aircraft/entity/AirshipEntity.java:42–58；resources/data/immersive_aircraft/aircraft/airship.json:17–50|
|cargo_airship|2|80|87|继承飞艇；四个外置货物区也必须可点击|entity/CargoAirshipEntity.java:8–16；cargo_airship.json:15–38|
|warship|4|66|79|继承飞艇；座位 1 是炮手，不能自动当驾驶员|entity/WarshipEntity.java:23、87–92；warship.json:19–90|
|biplane|1|16|24|A/D 偏航，W 推杆/S 拉杆；Space 增油门，Shift 减油门兼刹车；松油门键保持设定|entity/BiplaneEntity.java:10–12；entity/AirplaneEntity.java:25–28、61–105；biplane.json:21–50|
|bamboo_hopper|3|16|24|固定翼操控；水上浮力、下机方向另有覆盖，不能据此认定水上视觉或碰撞已正确|entity/BambooHopperEntity.java:19、109–137；bamboo_hopper.json:24–78|
|gyrodyne|2|18|22|W 踩踏到启动；W/S 还影响俯仰，Space/Shift 沿顶部方向升降；食物值 >5 才有利用率|entity/GyrodyneEntity.java:61–96、109–118；gyrodyne.json:18–46|
|quadrocopter|1|6|9|A/D 是横移，W/S 前后推进；头部朝向控制偏航；Space/Shift 升降|entity/QuadrocopterEntity.java:41–78；quadrocopter.json:19–41|

表中缩写的实体文件位于 `official/common/src/main/java/immersive_aircraft/`，JSON 位于 `official/common/src/main/resources/data/immersive_aircraft/aircraft/`。控制使用逻辑动作名；默认按键来自 `client/KeyBindings.java:25–42`，驱动器必须记录实际按键绑定。

四旋翼源码在 yaw=0 时把 left 正轴施加到局部 right（+X），本契约忠实记录其实际方向；不能按中文“左”凭直觉反转预期（Rotorcraft.java:25–30，QuadrocopterEntity.java:72–74）。

## 操控场景

所有物理场景使用清空碰撞的高空、同种子同龄实体、无升级、无鼠控/手柄、相同初速与朝向；除明确测试燃料/饥饿边界外保证发动机充分可用。基线运行只改变被测动作。`engine_ready` 表示准备阶段把发动机目标及平滑动力置于稳定 1；不是可作为通过证据的观察值。未规定精确轨迹，不复制飞行算法。

|场景后缀|前提与动作|外部可观察预期|官方依据|
|---|---|---|---|
|control_left/right|稳定动力，按单方向键 10 tick；四旋翼 20 tick|六种非四旋翼 yaw 相对基线减/增；四旋翼 X 速度正/负变化且不因横移键直接偏航|AircraftEntity.java:130–138；QuadrocopterEntity.java:55–78|
|control_forward/backward|高空 W/S（固定翼映射 push/pull）10 tick|固定翼/旋翼机 pitch 正/负变化；飞艇族/四旋翼 Z 速度正/负变化|AircraftEntity.java:130–138；AirshipEntity.java:49–58；GyrodyneEntity.java:61–96；QuadrocopterEntity.java:76–78|
|control_up/down|旋翼机或飞艇族，按升/降键 10 tick|相对基线 Y 速度增加/减少；不能误当下机|AirshipEntity.java:49–50；GyrodyneEntity.java:79–82；QuadrocopterEntity.java:52–53|
|head_-30/30|仅四旋翼，驾驶员头 yaw=-30/+30|实际机体 yaw 朝对应方向变化|QuadrocopterEntity.java:55–67|
|neutral/opposed|无键或同时按 left/right|无额外横向物理响应，和无输入基线一致；不要求空中悬停|AircraftInput.java:38–40；VehicleEntity.java:719–739|
|unfocused/screen_open|失焦或打开界面后按横向键|相对相同前提下的基线无横向响应|AircraftInput.java:65–78|
|nonpilot|乘客或机外人按键并请求改油门|驾驶员控制的飞机不响应他人的物理操控|VehicleEntity.java:720–739；network/c2s/EnginePowerMessage.java:34–37|
|throttle_latch|仅固定翼；油门增 10 tick 后松键至 30 tick|实际前向位移和速度高于从未加油门的基线|AirplaneEntity.java:68–105|
|brake|仅固定翼；已有前进速度，减油门 10 tick|前向速度低于未刹车基线|AirplaneEntity.java:68–84|
|pedal_start|仅旋翼机；地面、食物20、引擎未启动，W 100 tick|达到启动状态后产生实际离地高度|GyrodyneEntity.java:61–75|
|food_boundary/food_six|仅旋翼机；食物 5/6、稳定目标，按升键|5 时升键相对无输入不产生额外高度；6 时产生额外高度|GyrodyneEntity.java:109–118|

## 上下机、权限与生命周期

以下适用于七机型，容量和座位上界分别展开，完整的正常、反向、无输入及边界都具有独立 case ID。

|后缀|前提 → 动作|外部可观察预期|官方依据|
|---|---|---|---|
|mount/capacity|满血地面空机 → 逐玩家交互|第一个占0号，后续占空位；达到表中容量后额外人不能进入|VehicleEntity.java:238–255、298–305、951–952、1000–1020|
|underwater_mount|机体眼部浸水 → 普通交互|不增加骑乘关系；竹蜻蜓 worksUnderWater 不豁免登机限制|VehicleEntity.java:1000–1011|
|invalid_dimension|配置禁止当前维度 → 普通交互|无骑乘，显示 invalid_dimension 消息|VehicleEntity.java:944–952、1170–1172|
|repair_precedence|健康0.5、无需蹲修、repairSpeed=.025 → 交互|健康 .525，无骑乘、无库存界面|VehicleEntity.java:911–943|
|sneak_open|满血、空驾驶席、机外人 → 蹲下交互|打开库存且不登机|InventoryVehicleEntity.java:155–172|
|sneak_eject|满血、0号有人、机外人 → 蹲下交互|驾驶员被踢出，本次不打开库存；没有凭空增加所有权权限|InventoryVehicleEntity.java:155–166|
|shift_not_exit|已登机 → 持续下降/减油门键|仍在原座位；Shift 不能走原生下机路径|mixin/PlayerEntityMixin.java:24–28；VehicleEntity.java:694–708|
|ground_exit|地面、实体年龄100 → 单击下机键|服务端解除关系|VehicleEntity.java:701–708；CommandMessage.java:47–56|
|air_first_exit|高空、年龄100 → 第一次下机键|仍乘坐，提示 tried_dismount|VehicleEntity.java:701–708|
|air_exit_19/20|空中两次按键相隔19/20 tick|19：解除关系；20：再次警告并仍乘坐；条件是严格 <20|VehicleEntity.java:701–708|
|seat_swap|多座飞机，0/1号有人 → 1号请求0号|两人座位互换；观察逻辑座位与真实世界乘客，不绑定座位代理实体方案|VehicleEntity.java:213–235；SeatChangeMessage.java:39–42|
|seat_invalid_-1/N|0号有人 → 请求负座号/容量值|乘客与座号不变|VehicleEntity.java:213–219|

`lastTriedToExit` 初值为0，幼龄实体在空中第一次按键可能命中 `<20`；因此确认窗口测试明确使用年龄100，不能把幼龄行为伪装成一般双击规则。现代下机算法尝试地板/姿态并回退父类（VehicleEntity.java:812–851），目标原生碰撞和姿态 API 不同；本版没有编造任意地形下的精确落点预期。

## 库存与 GUI

|后缀|前提 → 动作|外部可观察预期|官方依据|
|---|---|---|---|
|gui_shape|空机蹲交互|所有载具槽的索引、类型、坐标与逐机型 JSON 展开一致；另有36玩家槽|VehicleInventoryDescription.java:45–61、133–141；VehicleScreenHandler.java:25–42；各机型 JSON 的 inventorySlots|
|cargo_roundtrip|玩家32石头 → 存17再取17|中间槽17/玩家15，最后槽空/玩家32|slots/SlotDescription.java:33–35；逐机型 JSON|
|boiler_coal/stone|有锅炉机型、无人驾驶避免自动加燃料 → 放入煤/石头|煤接受、石头拒绝，未接受物品留在玩家处|screen/slot/FuelSlot.java:13–16；util/Utils.java:33–61；前提 acceptVanillaFuel=true|
|upgrade_max|玩家有2个 enhanced_propeller → 放入升级槽|该槽1个、玩家剩1个|UpgradeSlot.java:23–30；UpgradeSlotDescription.java:19–21|
|duplicate_upgrade|有多个升级槽，已装相同升级 → 放第二槽|第二槽仍空、玩家物品不消失|UpgradeSlot.java:23–25|
|quickmove_merge|货物槽60石头、玩家10 → Shift移入|原槽64，载具共70，玩家0|VehicleScreenHandler.java:49–121|
|gui_distance_7.99/8.0|已打开库存 → 距离7.99/8.0|7.99保持，8.0关闭；严格 <8|VehicleScreenHandler.java:45–47|
|gui_destroy|库存打开 → 移除载具|载具不存活，界面关闭|VehicleScreenHandler.java:45–47|
|save_reload|指定货物槽23石头 → 保存卸载重载|同槽同物品同数量，不能只比非空槽数|InventoryVehicleEntity.java:175–187；SparseSimpleInventory.java:27–52|
|item_roundtrip|指定货物槽23石头 → 官方物品数据往返|放置后同槽同物品同数量；这是服务器驱动 seam，不假设玩家存在通用打包快捷键|InventoryVehicleEntity.java:190–203|

GUI_STYLE.NONE 仅是旋翼机发动机样式（GyrodyneEntity.java:17–20），不能解释成没有库存：VehicleScreenRegistry.java:18–30 使用通用库存屏幕。

## 真实客户端/服务器边界与不确定项

- 操控性质以驾驶端真实世界 position/velocity/yaw/pitch 为证据。输入轴、setInputs、包内 x/y/z、内部目标油门值或自填 PASS 均不能替代物理结果。服务端/旁观者收敛需要额外多端轨迹，不能由此声称完成。
- 上下机和库存需要服务端真实关系/容器观察，同时保留客户端关系、窗口和实际交互记录。只有后台服时，键盘、失焦、空中第一次按键提示、真实窗口不可判定为通过。
- 30 tick 输入过期、驾驶员所有权、NaN/Infinity 拒绝在 VehicleEntity.java:1052–1077 有状态依据；但 `getPilotInput` 在所给 Java 树没有调用者，tickPilot 在非本地驾驶员时归零 movement（720–739）。**不能据此确定服务端物理飞行消费输入的方式**，本版未编造“30 tick 后飞机停转”测试。
- 界面距离/关闭的2～4 tick检查是可控同步驱动器的采样窗口，不是从源码推导的公网延迟保证。网络有延迟时先提交独立对时方案并保留原始时钟，不能任意放宽预期。
- 客户端截图仍需检查贴图、按钮、工具提示、额外货物面板裁切和可点击性；逻辑槽位通过不等于视觉通过。水上操控、鼠控/手柄兼容、音效、武器发射等未在本版扩展为已确定场景。
