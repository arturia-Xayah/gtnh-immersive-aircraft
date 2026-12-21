# 后台服独立测试接入 ABI 1

立即可接入的接口是 `src/main/java/ia/independent/server/BackendAdapter.java`。此接口由独立测试角色固定；接入方只写一个绑定类，不写测试预期。绑定类实现 public 无参构造，在启动参数加 `-Dia.independent.adapter=你的完整类名`，测试 Mod 会反射实例化。也可在测试 Mod 初始化后、运行命令前调用 `IndependentAircraftTests.install(adapter)`。

绑定只负责生产实体构造、一次性fixture准备、生产服务端动作入口、真实座位实体与IInventory/Container定位。不能调用测试Runner、修改断言或为测试造控制器。`submitControl`不能直接写内部输入字段；必须走当前生产服务端处理入口并保留FakePlayer身份/权限。没有该入口应抛`BackendAdapter.Unsupported`，不能把“收到输入”视为飞行通过。server物理是目标移植合同；官方现代客户端主导部分不自动成为官方服务端一致性证明。

测试方负责 `EntityPlayer.interactWith` 的正常登机交互、原生Entity运动/骑乘关系观察、固定官方槽位、真实Container交易及NBT往返。客户端物理/键盘/双击R确认/失焦/窗口全部报告UNSUPPORTED；FakePlayer无真实网络连接。

`seatEntity`仅定位生产现有座位实体，不能创建或补挂载；测试会读取原生骑乘双向引用和世界实体身份。若实现不能通过原生Entity关系表达真实乘客，应抛Unsupported而不是返回伪造实体。`beginSession`是配置恢复租约，异常也必须能恢复。

接口SHA256由独立角色在交接时提供；如果编译遇到1.7.10 API差异，可反馈准确编译错误，不提供移植实现细节来改变预期。接口若确需改动须独立角色升级ABI并记录变更。
