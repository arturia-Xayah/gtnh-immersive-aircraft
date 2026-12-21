# 独立测试角色持久记忆

更新日期：2026-12-04。角色：只从获准官方源码与目标原生接口推导行为的独立测试作者。不得读取移植源码、既有实现测试、运行报告、其他对话或外部仓库来调预期。执行限制：不启动任何Minecraft客户端或服务器；不访问网络。本次只在获准隔离目录的 output/ 写入。

## 已固定依据与产物

- 上游提交标识：`7690eb782e8ca3d652a628c8ef74018722f64b0e`。只信任本次提供的 official/ 和 input-manifest.json；本次没有外部git归属核验。
- 目标：GTNH2.9.1、MC1.7.10、Forge10.13.4.1614；target-api/native 为 MCP补丁来源，不能代表所有运行时变换；7依赖jar未打开。版本和SHA在其manifest。
- cases.json：266个逐机型场景，覆盖七种飞机核心操控、上下机、座位、权限、库存/GUI、保存/物品往返；没有飞行算法平行实现。source refs保持 official/...、target-api/... 相对根。
- CONTRACT.md 为中文行为契约；ADAPTER-CONTRACT.md 为目标输入/骑乘/网络/容器/窗口边界；TRACE-FORMAT.md 为驱动协议；verify_trace.py只验证外部采集轨迹，test_verify_trace.py仅合成自测。
- 最终自测数量、执行命令和冻结SHA清单见 SELF-CHECK.json、SHA256SUMS.json。任何游戏场景均未执行，不得把自测通过写成游戏通过。

## 必须保留的判定边界

1. 输入轴、包内容、内部油门目标、自填PASS不是飞机运动证据。控制必须观察真实机体位置/速度/姿态；同前提基线只改变动作。
2. 所给官方 getPilotInput 无飞行调用证据，tickPilot非本地分支归零movement。30tick过期只证明同步状态规则，不能推出服务端物理停止。不能据输入字段验收服务端飞行。
3. MC1.7.10 原生每实体只有单乘客引用，Shift服务端自动下机，E库存键有马特例。官方多人/下降不下机/飞机库存语义要跨相应边界；不猜座位代理设计、类名、包ID或目标方法。
4. 合成轨迹仅测试验证器。game轨迹必须附原始capture索引、构建与依赖哈希、动作边界side/thread/tick；元数据不是防伪证明，需要审计真实来源。只有后台服时键盘、焦点、屏幕、视觉仍未验证。
5. 双击下机测试实体年龄100，19tick通过、20tick不通过；幼龄实体lastTriedToExit初值另有边界，未扩展为新预期。库存距离严格<8，玩家物品总数包含游标栈。
6. 物品打包往返使用明确服务器fixture seam，不假设玩家打包快捷键。槽位检查不代表贴图、命中区域和tooltip已视觉通过。

## 后续更新规则

先读取本记忆、CHANGELOG、冻结清单和相关契约。输入只来自新获准 official/、target-api/ 与其manifest；不要读端口或旧报告以解释失败。核对版本/哈希，记录所有实际读取路径。预期变更必须附官方文件/行号和具体旧新差异；目标API差异优先只更新驱动映射，不修改官方行为。官方无法确定的行为列不确定；目标增强需求单列，不能冒充官方一致性。

先冻结预期，再让另一角色实现驱动。验证器需要新增算子时先加合成正反例和缺失/类型错误例；不复制整个飞行算法。重建cases后审查diff、更新CHANGELOG、自测与新冻结清单。旧版用例/哈希和原始轨迹保留，不能为让某实现通过悄悄更改输入、时序、坐标方向或容差。

实际驱动结果另存执行证据层，不回写固定用例状态；区分未执行/缺驱动/无效轨迹/观察失败/观察满足。若未来用户授权游戏验证，必须在新执行任务重新读取其限制，不能从本档案推定已有授权启动图形客户端。

## 尚缺的独立驱动

客户端真实按键与焦点、窗口和消息采集；服务器真实座位/实体关系；独立旁观客户端和对时；网络入站及事件/tick线程关联；真实容器点击/游标/交易确认；隔离保存重载与物品fixture；完整GTNH运行时变换审计。当前已交付 server/ 的服务端自然tick测试Mod，客户端/网络端到端驱动仍缺；没有游戏执行结论。

## 持久目录

计划：`independent-tests/.inputs/{official,target-api}` 为只读输入，`independent-tests/contract/` 保存本次output全部文件。build_contract.py 支持 --input-root；自测支持 IA_CONTRACT_INPUT_ROOT 并自动寻找同级 .inputs。不得把临时绝对路径写进可移植脚本。此记忆只记事实与限制，不授予读取移植或其他对话的权限。


## v2 补充：可直接运行的后台服测试代码

用户明确要求实际服务端测试代码，轨迹契约不是充分交付。现提供 server/src/main/java/ia/independent/server/ 下6个Java8/Forge1.7.10源文件、资源、接入ABI、说明与构建辅助脚本。80服务端场景（含中性/正向/反向实际运动、冷机无消息/NONE、容量、独立下机权限、可选换座、真实Container交易、原生Entity NBT）+7客户端UNSUPPORTED。用 /ia_independent run all 或 run <机型>；JSON写服务器工作目录 ia-independent-results/<run-id>.json，约2010自然tick。

BackendAdapter ABI1只准绑定生产入口与真实对象，不准写预期、改物理、读内部轴证明运动或代跑控制器。prepareFixture一次性准备稳定动力可用setter；submitControl必须走生产服务器动作入口与原身份权限。未提供入口抛Unsupported。场景不会每步复位飞机或手动更新实体。真实Entity/World/Container/IInventory读取由独立测试代码完成。

纯原生夹具review导致：换座与基本上下机分场景，避免可选Unsupported掩盖下机；命令后3自然tick等待允许FML主线程队列监听顺序；FakePlayer提供真实EmbeddedChannel使FML PLAYER路由不空引用，FML_DISPATCHER仍空，不做握手/客户端，不认证真实包传输；地面冷机的无消息与NONE流各观察20tick水平位移及速度。该冷机性质允许旋翼发动机自动启动，不断言内部engine目标不变。

主对话回执：build-02首稿、build-03夹具修订稿，6个Java文件编译+SRG重混淆成功（未向独立作者提供实现源码/旧测试/运行结果）。这是外部构建回执，不是独立游戏实测。冻结时所有游戏仍未执行。后续只接收精确API/夹具错误及固定接口下实际外部反例；预期变化仍要官方证据。NBT测试只是原生序列化/对象重建，Container为直接逻辑，不得称磁盘重启、真实GUI或C0E端到端。

持久server冻结清单：server/SERVER-FREEZE.json；其sha256由交接回执给出。原266轨迹cases.json未因后台套件而修改；archive/trace-v1-*保留首版冻结与自检信息。服务器运行时报告另存证据层，不回写固定预期。


## v2.1：首轮后台夹具错误及原生修复

主对话提供纯外部事实：v1首轮4个FoodStats缺失方法ERROR，随后76个spawn rejected FAIL，7客户端UNSUPPORTED，88自然tick，完整关服退出0；原始报告与历史由主对话保留。本角色未读取其生产实现或原始报告，也不把这些夹具失败当飞机功能结论。

native FoodStats.setFoodLevel(int)被@SideOnly(CLIENT)修饰，专用服剥离；现以原生readNBT/writeNBT一次性设置食物夹具。49格从一次load改为Forge NORMAL票据会话租约，按每票允许深度拆分，逐START/END核对persistent+loaded，终止释放；不得用forceSpawn或手动tick绕过。spawn/加载/绑定前提无效为ERROR，行为断言仍保留FAIL；首轮旧JSON绝不覆盖。新轮若ticket不足应报告fixture ERROR，不能降低49范围或改运动预期迎合运行。

v1.1收到主对话build-04编译/重混淆成功回执。新冻结见server/SERVER-FREEZE.json；原v1代码整份在archive/server-v1-abi1。BackendAdapter ABI1与全部运动/座位/库存行为预期不变，case check()/eq()表达式经独立比对相同。等待新运行事实；允许接收精确API错误或外部观察，不授权读取移植源码/旧测试。
