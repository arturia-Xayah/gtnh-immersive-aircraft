# 独立后台测试 · 2026-12-04

后续更新：0.1.3-dev 已补齐换座并用同一冻结套件验证，80项服务端检查PASS，仅7项客户端边界UNSUPPORTED；见 [换座实现与结果](SEAT-CHANGE-2026-12-04.md)。下文保留套件首次接入和故障敏感性实验的历史。

独立角色 `official_only_tests` 已编写实际 Forge 1.7.10 Java 测试 Mod，主对话负责生产绑定、构建和隔离 GTNH 2.9.1 执行。角色只读取固定官方源码及目标原生 API；没有读取移植实现、旧测试或旧通过报告。读取约束与独立上下文不等于 OS 文件权限隔离。

- [执行套件与范围](../../independent-tests/server/README.md)
- [Java 测试步骤与断言](../../independent-tests/server/src/main/java/ia/independent/server/SuiteRunner.java)
- [当前冻结清单](../../independent-tests/server/SERVER-FREEZE.json)
- [作者长期记忆](../../independent-tests/server/MEMORY.md)、[夹具修订依据](../../independent-tests/server/FIXTURE-REVISIONS.md)
- [生产绑定说明](../../independent-tests/binding/README.md)

覆盖七机的实际运动正反响应、冷机地面登机无输入、多座容量/权限、独立上下机、容器交易守恒和原生实体 NBT 往返。正常服务器 tick 推进，不手动调用 onUpdate，不在观察过程中重设飞机位置、速度或控制器。消息经已注册 FML 编解码/处理器进入生产工作队列；这里只有进程内通道与 FakePlayer，没有真实客户端连接。

共 80 个服务端场景，另有 7 个客户端边界项明确列为 UNSUPPORTED。场景数不是验收比例；服务端换座没有入口也会明确报告不支持。容器测试不证明 E 键/窗口，NBT 往返不证明关服再开，飞行性质不证明官方轨迹逐帧一致。

## 执行记录

首轮 v1：正常候选包运行，但夹具失败，未形成有效飞机行为结论。[原始结果](../../verification/independent-backend/run-01/results.json)、[进程与产物记录](../../verification/independent-backend/run-01/supervisor.json)、[解释](../../verification/independent-backend/run-01/interpretation.json)。原始 4 ERROR、76 FAIL、7 UNSUPPORTED 保留；不得把这些生成前提失败归为 76 个飞机功能缺陷。

独立作者按原生 API 修正：FoodStats.setFoodLevel 是客户端专用方法，改用服务器可用 NBT 初始化；以 Forge NORMAL 票据保持有限 49 个测试区块，结束释放；夹具前提与行为失败分开。行为断言不变，v1 与 v1.1 历史均保留。v1.1 冻结清单 SHA256：`83c6cdac54ae1c9fadef48d1ea4f9248837e8d3e2f56cc63a2ea5e17d89f2611`。

第二轮 v1.1：[原始结果](../../verification/independent-backend/run-02/results.json)、[运行记录](../../verification/independent-backend/run-02/supervisor.json)。七机共 **73 PASS，14 UNSUPPORTED，0 FAIL/ERROR**，1819 个自然服务器 tick；其中不支持项为 7 个生产换座入口缺失、7 个客户端边界。进程退出码 0，服务器关闭，运行实例模组已恢复。测试 jar SHA256 `02243721122acd50c5a81b2c1b69fa4931ae3509c08b08cd61b16eedc70192d6`，Java8；[构建输入与产物](../../verification/independent-backend/build-04.json)。

故障注入对照：[证据汇总](../../verification/independent-backend/control-mutation.json)、[故障副本原始结果](../../verification/independent-backend/mutation-no-controls/results.json)、[运行记录](../../verification/independent-backend/mutation-no-controls/supervisor.json)。只把副本的 `ControlMessage.receive` 改成立即返回，其他 jar 条目逐字节一致。使用与正常轮次**相同 SHA256 的测试 jar**，得到 **54 PASS、19 FAIL、14 UNSUPPORTED、0 ERROR**；新失败恰为七机全部19个运动响应场景，正常轮次这些场景均通过。断言读到动作相对基线的位移/姿态响应为零，从而失败。此实验说明套件能检出这类控制失效，不表示总体覆盖率或客户端功能已验收。

两轮测试结束均正常关服，正式 jar 已恢复，测试插件已移除。故障副本只保留在 DO-NOT-INSTALL 审计目录。正式候选包保持 0.1.2-dev，SHA256 `73f0e14b6d98f4850af915fe67ce44b37e3910b27dd45a1df34a1bf87ac87873`；未修改生产代码、未启动图形客户端、未发布。

## 复跑

```sh
bash tools/build-local.sh -PindependentBackend independentBackendJar
source .local-env
python3 tools/verify-independent-server.py --java "$IA_JDK25/bin/java" \
  --runtime ../../runtime/immersive-aircraft-2.9.1 \
  --reports verification/independent-backend/新的运行编号
```

独立测试 jar 单独打包，不在玩家 jar 中。每次使用新的报告目录；监督脚本等待独立 JSON 的 running=false，停止本次服务端并恢复运行实例原有模组文件。限制 2 个处理器、低优先级、后台串行。用户已接受此实例的 EULA，无需重复确认。
