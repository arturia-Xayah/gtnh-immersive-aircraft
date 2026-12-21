# 独立契约变更记录

## v1 — 2026-12-04

首次仅依据获准官方快照固定266个七机型行为场景，附机器可读前提/时间线/断言/源行号。加入标准库轨迹验证器、契约逐case哈希、缺失观察/错误schema/未知case拒绝、合成轨迹正反例自测。未执行游戏。

用户追加允许阅读目标原生API后，补充ADAPTER-CONTRACT：原生输入包、单乘客关系、Shift下机、FML线程边界、GUI两侧、容器事务与窗口观察；未查看移植实现，未打开运行依赖jar。给game轨迹增加原始capture与动作边界索引要求；官方行为预期不因目标API更改。

补充持久MEMORY、实际read-log和文件冻结清单；重建/自测支持显式来源根及持久目录布局。所有输入来源校验及自测结果见SELF-CHECK.json。后续预期变化须引用新增官方证据并重新冻结，禁止按移植结果调参。


## v2 — 2026-12-04：独立后台服 Java 测试 Mod

用户纠正交付要求后新增实际可运行代码：@Mod入口、管理员命令、ServerTick START/END状态机、JSON采样和结果、独立空维度/有限区块/地空夹具/清理、FakePlayer与本地Netty通道。冻结BackendAdapter ABI1，接入方只映射生产动作与对象，不拥有预期。

80服务端场景+7客户端UNSUPPORTED；无输入/正反运动采用原生Entity外部位置/速度/姿态，中性基线不是读取轴。加冷机地面无消息及NONE流两轮，采用官方方向输入乘推进项的水平零输入性质。容器双向quickMove/普通点击含游标守恒，NBT真实序列化与世界重建。

运行前纯目标API夹具复核：可选换座和基本登机/三类下机拆分；请求后3自然tick观察以兼容主线程队列注册顺序；NetworkManager用EmbeddedChannel初始化真实channel，FML dispatcher保持空、无握手/客户端。清理只删除自建方块与持有实体，关闭通道/配置租约，未知实体干扰不清除。未根据生产实现/运行失败改变预期。

收到主对话build-03编译与SRG重混淆成功回执，6个Java文件无API错误；独立角色未启动游戏。源/资源/说明/记忆/读取清单由SERVER-FREEZE与总SHA清单冻结。首版266轨迹预期保持不变，旧冻结清单与自检信息保存在archive/。


## v2.1 — 2026-12-04：服务端v1.1，仅修复夹具

保留v1首轮原始外部回执：4ERROR（FoodStats客户端setter缺失）+76FAIL（spawn rejected）+7客户端UNSUPPORTED，88自然tick。修复native侧别API，改以FoodStats原生NBT准备食物；加入有限49区块Forge NORMAL票据，逐START/END保持/核验且终止释放；把spawn/加载/绑定前提失效分类为ERROR，会话未运行用例记NOT_RUN。未修改行为表达式、阈值、窗口、数量、座位、ABI，未设forceSpawn或手动tick。

原v1源码/冻结清单在archive/server-v1-abi1。主对话build-04确认v1.1编译和SRG重混淆成功；新轮结果未收到，不报告游戏通过。源码、依据、长期记忆、读取记录重新冻结。
