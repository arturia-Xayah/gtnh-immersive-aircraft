# 独立服务端测试 Mod / Independent server test mod

此Mod由只阅读官方及目标原生API的独立角色编写。接入方仅实现 `BackendAdapter`；测试步骤与预期不在绑定中。用于隔离 GTNH2.9.1 / Minecraft1.7.10 / Forge10.13.4.1614 后台服，Java8字节码。**v1已收到build-03编译回执；首轮暴露夹具错误，见FIXTURE-REVISIONS.md。当前v1.1已收到主对话build-04编译及SRG重混淆成功回执，等待冻结后重跑。独立角色未自行启动游戏，未声明行为通过。**

This is an independent dedicated-server test mod. The binding only connects production entry points. Assertions belong to this suite. Client keyboard, real windows, packet transport and visuals are unsupported here.

## 构建与接入

将 `src/main/java` 作为单独测试Mod源集，使用目标Forge/MC开发命名编译classpath，Java8目标，按现有RFG流程重混淆。资源包含 `mcmod.info`。不把测试Mod混入玩家发行jar；本目录不自带下载依赖的Gradle包装器。可用 `build-with-classpath.sh` 在外部传入完整开发classpath做javac类型检查，但仍须按现有构建环境重混淆后才能放进运行服。

`BackendAdapter.java` ABI1已先行冻结，见ADAPTER-ABI.md。绑定实现 public 无参构造后用JVM参数 `-Dia.independent.adapter=完整类名`，或测试Mod初始化后调用 `IndependentAircraftTests.install(adapter)`。套件会自行实例化绑定；不存在绑定时命令明确报错，不输出通过。

## 命令与输出

```
ia_independent run all
ia_independent run airship
ia_independent status
ia_independent cancel
```

控制台无斜杠，玩家管理员使用 `/ia_independent ...`，权限等级4。每次运行只接受一个串行会话；自然 `ServerTick START` 提交动作，`END` 读取世界。JSON持续写入服务器工作目录 `ia-independent-results/<毫秒>-<nano后缀>.json`，临时文件原子替换；每个场景完成就保存，最后汇总。cancel和serverStopping也做清理。严重JVM崩溃只能保证已落盘场景，不能保证配置恢复。

全机型共80个服务端场景 + 7个明确UNSUPPORTED客户端场景。每个运动场景包含独立新实体的无输入、正向、反向三轮；每轮4tick预热+12tick观察。总计约2010个自然服务器tick，20TPS时约101秒，加维度初始化/保存和后台负载耗时。无Sleep、无测试主动调用onUpdate、无手动补帧。可单机型缩小故障定位。

## 测试范围与预期

|场景|每机覆盖|真实观察/断言|依据|
|---|---|---|---|
|motion_horizontal|7|无输入基线；六机左右相对yaw反号；四旋翼横向世界X位移正/负|官方AircraftEntity.java:130–138；QuadrocopterEntity.java:55–78；Rotorcraft.java:25–30|
|motion_forward|7|固定翼/旋翼机前后改变pitch；飞艇族/四旋翼改变Z位移；正反分列与中性基线比较|AirplaneEntity.java:25–28；AircraftEntity.java:130–138；AirshipEntity.java:49–58；GyrodyneEntity.java:61–96；QuadrocopterEntity.java:76–78|
|motion_vertical|5种非固定翼|升降世界Y位移相对中性基线增加/减少|AirshipEntity.java:49–50；GyrodyneEntity.java:79–82；QuadrocopterEntity.java:52–53|
|nonpilot_control|7|同一夹具的中性驾驶员输入，乘客/机外人额外发左转；五个外部运动量与无攻击基线一致|VehicleEntity.java:720–739、1052–1063；PilotInputMessage.java:44–47|
|cold_boarding_no_input|7，每个两轮|冷机地面登机，无消息与NONE流分别观察20tick；水平位移和速度保持零；不断言引擎保持关闭|EngineVehicle.java:119–121；AirplaneEntity.java:68–105；各旋翼机推进项乘方向输入|
|mount_capacity|7|原生interactWith逐个登机、满员拒绝；每次动作后3个自然tick检查双向关系|VehicleEntity.java:238–255、298–305、951–952、1000–1020|
|nonrider_dismount / pilot_dismount / passenger_dismount|7+7+5，分别独立|机外人命令无效；驾驶员退出但剩余人不自动提拔；乘客退出不踢驾驶员；每个命令后3个自然tick观察|CommandMessage.java:47–56；VehicleEntity.java:259–272、1014–1020|
|seat_request_permissions|7，独立可选能力|多座占位互换、负数/上界座号拒绝、机外人不能换座；不会因Unsupported阻断基本上下机用例|VehicleEntity.java:213–235；SeatChangeMessage.java:39–42|
|container_transfer_conservation|7|真实IInventory、生产Container；玩家→载具合并到64、反向转出、普通点击存取；每tick物品总数含游标守恒|VehicleScreenHandler.java:25–42、49–121；各机型inventorySlots|
|native_nbt_roundtrip|7|原生writeToNBTOptional与EntityList.createEntityFromNBT，销毁旧对象、世界重建生产类；准确槽号、23数量、damage及自定义NBT标记保留，无复制|InventoryVehicleEntity.java:175–187；SparseSimpleInventory.java:27–52|
|client_input_window_visual|7 UNSUPPORTED|无真实客户端，绝不把FakePlayer/容器构造当键盘、窗口或视觉通过|AircraftInput.java:65–78；VehicleEntity.java:694–708|

80 = 19运动 + 7冷机无输入 + 7非驾驶员控制 + 7登机容量 + 19独立下机 + 7换座 + 7容器 + 7NBT。80不是266轨迹契约的完整替代，未覆盖的客户端场景仍待真实驱动。

12tick与epsilon=1e-4是明确的短时**性质测试**选择，不宣称官方精确速度。短时段避免绕±180；同龄新实体、相同起点/初速/动力、相同准备，无输入是对照而非“空中永远静止”。运动期间不写飞机位置/姿态/速度、不每步传送、不替换控制器。动力稳定1与满燃料只在新实体准备阶段设置一次，不是通过证据；通过证据是自然Entity的pos/motion/rotation和其ticksExisted确实推进。

官方现代代码有本地客户端主导物理（VehicleEntity.java:610–643、720–739）。因此 `TARGET_SERVER_PHYSICS_CONTRACT` 是移植目标后台物理的合同边界，不能包装成“官方原版已在服务器这样运行”。绑定若没有可驱动的生产服务端动作入口应抛Unsupported；若有入口而动作不产生预期运动，记录FAIL；不能改成回读内部输入字段。

## 夹具与清理

- 独立空维度默认28194（可用 `-Dia.independent.dimension=<空闲ID>`），独立保存目录 `IA-INDEPENDENT-TESTS-<ID>`，拒绝占用已有维度/Provider ID。不会在用户主世界铺平台或删除未知实体。
- 以Forge NORMAL票据维持坐标-3..3共49个有限区块，按每张票配置深度拆分；每个START/END核对仍有persistent票据且真实loaded。仅本测试维度禁用自然刷怪；地面平台为x/z=-16..16、y63，空中起点y160。飞机超出|x/z|40或y32..240立即FAIL，防止无限飞出测试区。该边界是夹具有效性条件。
- 若测试世界已存在未知实体或平台区非空，拒绝覆盖。逐tick检查实体干扰；只允许本次创建的飞机、FakePlayer和绑定定位的真实座位。只清理本次持有的实体和实际创建的平台方块，不删除未知用户实体。
- `TestPlayer` 明确继承Forge FakePlayer。其原生onUpdate为空，具有真实Entity/IInventory/Container，但不是已连接客户端。提供真实NetHandlerPlayServer子类接收骑乘等原生发送操作，记录包类并丢弃；真实EmbeddedChannel使NetworkManager.channel非空；FML_DISPATCHER保持空，不模拟FML握手，原生PLAYER选择器返回空目标。真实channel处于打开状态，但没有socket、已连接游戏客户端或客户端Mod；不能把此当真实网络已连接。清理时finish并释放所有待处理消息。若生产入口必须真实登录/FML连接，这部分仍可报告Unsupported。
- Context.close在断言窗口结束后关闭容器、解挂并移除测试实体。失败时可能仍有游标栈：清理阶段清空游标以免关闭容器掉落污染下一场景，不回写先前采样或守恒断言。配置租约最终close恢复，方块只移除本次创建且仍为bedrock者，区块和维度请求卸载。
- NBT用例是真实Entity序列化/反序列化逻辑及世界重建，**不是关服再开或磁盘存档端到端验证**。普通容器点击也是直接调用真实Container逻辑，**不是C0E包或真实窗口验证**。

## 结果解释

PASS只限JSON每项scope；FAIL为记录到反例；ERROR为异常/夹具/API/清理失败；UNSUPPORTED为不可驱动边界；CANCELLED/NOT_RUN均非通过。断言带observed/expected/source，运动样本保留服务器tick、世界时间、真实实体类/ID、pos/motion/姿态/骑乘引用；不读内部输入字段。绑定identity只是构建元数据，不作为断言。

首轮应保留原始JSON与日志。主对话可以反馈精确编译/API错误及冻结接口下捕获的外部失败事实；独立作者不读取移植源码或通过旧结果调整预期。夹具修复必须更新CHANGELOG并保留首轮证据；预期变更仍需新增官方依据。

服务端请求允许生产FML handler自然排入主线程队列：动作后等待3个自然tick再断言，覆盖ServerTick START注册顺序导致下一START才处理的情况；不手动drain队列、不主动调用handler第二遍。这个等待只用于受控后台夹具，不是任意延迟网络的SLA。冷机无消息轮完全不调用submitControl，NONE轮不因前者通过而省略。

v1.1仅修复原生后台夹具：FoodStats改用无CLIENT侧别的NBT接口；票据在结束/取消/异常时释放、旧持久票据回调直接释放。票据额度不足或spawn/加载前提失败为ERROR，不绕过forceSpawn，不手动推进世界。首轮原始状态不覆盖。
