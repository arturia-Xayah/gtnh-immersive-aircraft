# 换座补齐 · 0.1.3-dev

实现依据是固定官方提交 `7690eb782e8ca3d652a628c8ef74018722f64b0e` 的 `VehicleEntity.changeSeat`、`network/c2s/SeatChangeMessage` 和 `mixin/client/KeyboardHandlerMixin`，沿用项目 GPL-3.0 来源与许可；没有新增或修改素材。

已接入骑乘时 Ctrl+1～9 选择座位、空座移动和占用座位互换。客户端在原生快捷栏按键入队前处理组合键，避免一次按键同时换座和切物品；窗口/失焦时不发送，长按不反复换座。服务端通过已有 FML 主线程消息队列处理，核对飞机 ID、当前乘员、存活状态和座号；同座号、越界或非乘员请求不改变状态。

1.7 使用独立 SeatEntity 表达骑乘，换座通过 DataWatcher 同步座号，不临时解挂或生成替身座位。目标有人时交换两个座位实体的逻辑编号，原生 rider/mount 双向关系保持；驾驶席变更时清除原驾驶输入及其平滑值，沿用移植的油门复位策略。客户端在自己座号变化时重新等待操控键归零，避免上一座位的持键延续。

## 验证边界

用户本轮要求：修补者只看独立测试的结果，不查看测试过程。上一轮接入时曾查看过测试源码，无法抹去这段历史；**本轮未打开独立套件源码、步骤或断言**，实现依据为官方与生产代码。只修改主对话维护的 `GtnhPortAdapter.requestSeat`，使其通过生产 SeatChangeMessage 入口发送请求；没有修改独立预期。

独立套件作为黑盒编译/运行。打包前后的 `ia/independent/` 字节码及 `mcmod.info` 共30个条目完全一致：[完整性记录](../../verification/seat-change/frozen-test-integrity.json)。这个检查只读取字节计算哈希，不查看测试内容。完整构建通过：[构建日志](../../verification/seat-change/build-04.log)，16个离线用例通过，237个class均为Java8。

后台已完成：[原始结果](../../verification/seat-change/run-03/results.json)、[进程与产物记录](../../verification/seat-change/run-03/supervisor.json)。**80 PASS、7 UNSUPPORTED（全为客户端边界）、0 FAIL/ERROR**；七机换座项全部PASS，服务端功能不再有“不支持”项。共1916个自然tick，进程退出码0，已关闭并恢复测试实例原有模组文件。当前开发包：`build/libs/immersive-aircraft-gtnh-0.1.3-dev.jar`；SHA256 `3f90495af8fcd30737cbe85a693254fbb3a1aaa4a57e61e69290363dafab4d75`。

图形客户端未启动，组合键实际事件链、多人画面和座号数据包时序未作客户端验收。客户端表增加了20号换座复测项。开发包仅本地生成，没有推送或发布。

## 保留的执行历史

run-01 的首次候选同样为80 PASS；随后按官方座号有效性约束补上当前座位越界/失效拒绝，并统一版本来源为构建生成的 Tags.VERSION。run-02 在测试开始前因版本声明核对主动中止，监督器终止了仍在初始化的服务器（退出码143），模组文件恢复；[说明](../../verification/seat-change/run-02/interpretation.json)。该轮不计为通过或飞机行为失败。最终 run-03 完整重跑通过，使用与 run-01 完全相同的测试 jar；当前产物及结果以上文最终哈希为准。
