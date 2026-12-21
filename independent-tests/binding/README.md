# 生产接入层（主 agent 维护）

此目录不是独立测试作者的允许输入。独立作者只维护 `../server/` 的 ABI、步骤和断言；本目录只连接生产实现，不能提供测试预期。

`GtnhPortAdapter` 按 ABI 1 实现：

- 从运行时 `EntityList` 创建已注册飞机；从世界查找真实座位实体，读取实际库存，创建生产容器。
- 输入与下机经过现有 FML 编码、服务端解码/处理器，再由自然 ServerTick 执行生产工作队列。不存在真实客户端或网络 socket；不手动清空队列、不写内部输入字段。
- 测试夹具只在观察前设置健康、燃料储量、发动机状态。燃料通过 setup-only 反射写入，故这不是加油流程测试。
- 按独立 ABI 临时关闭风、燃料消耗、自动上客及碰撞损伤。风灵敏度属性仅用于关闭外力；测试结束恢复所有设置。没有更改推力、重力、阻尼或控制权限。
- 0.1.3-dev 已接通生产 SeatChangeMessage；绑定只传递飞机 ID 和座号，乘员权限、座位移动/互换由生产服务端处理。冻结测试不修改。
- 容器创建只证明容器逻辑，不能证明 E 键、GUI 打开、窗口通信。

独立测试与接入层单独打包：

```sh
bash tools/build-local.sh -PindependentBackend independentBackendJar
```

输出 `build/independent-tests/ia-independent-backend-tests-1.jar`，不包含在玩家 jar 内。
后台启动器为 `tools/verify-independent-server.py`，限制 2 处理器、低优先级，运行后停止服务器并恢复 `mods/` 中原来的飞机 jar、移除测试插件。每次使用新的报告目录。
