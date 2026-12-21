# 独立测试角色与长期记忆

用户要求：独立 subagent 依据官方源码写测试，并可读取 GTNH 目标接口；以后能继续维护测试。首版使用不继承开发聊天历史的 `official_only_tests` 角色。

已增加实际 Java 后台测试 Mod：[执行套件](server/README.md)、[源码入口](server/src/main/java/ia/independent/server/SuiteRunner.java)、[运行前冻结清单](server/SERVER-FREEZE.json)。主 agent 只负责 [生产绑定与构建](binding/README.md)。运行报告位于 `../verification/independent-backend/`，应与原有验证器自测区分。

已实跑七机：73 个后台场景通过，换座入口缺失与客户端边界共14项不支持。同一测试 jar 在控制失效副本上检出19个新增运动失败；详见 [执行回执记忆](server/EXECUTION-MEMORY.md) 和 [完整执行记录](../docs/development/INDEPENDENT-BACKEND-2026-12-04.md)。这不代表真实客户端按键或GUI验收通过。

## 输入边界

- `.inputs/official/`：固定官方源码，只读快照。
- `.inputs/target-api/`：Minecraft 1.7.10、Forge 10.13.4.1614 原生源码，以及选定 GTNH 2.9.1 依赖原始 jar；不包含本移植代码。
- `inputs.lock.json`：提交、版本、来源哈希与允许输入。
- 禁止读取本项目移植源码、旧测试、旧通过报告及开发聊天来推导预期。

这是新上下文、资料副本与读取规则形成的隔离；共享文件系统没有额外 OS 权限沙箱。目标源码是构建期 API，不等于已验证所有 GTNH 运行时转换后的行为。

## 长期维护

先读 [角色规则](AGENTS.md)、MEMORY.md、CHANGELOG.md，再读 `contract/` 中的契约、接口适配说明、实际读取清单和冻结哈希。核心记忆由独立作者维护；不依赖同一个子 agent 运行实例永久存在。

以后可续用可用的测试 agent；需要重建时，用不继承开发历史的新 agent，仅提供本目录允许的输入和记忆。更新官方版本或 API 时记录版本差异、预期改变的来源和未验证事项。不能用“移植现在就是这样”作为修改预期的理由。

## 证据层次

1. 验证器自测：只证明合成轨迹的接受/拒绝逻辑。
2. 目标驱动器实测：按契约执行动作并采集外部观察，再交给验证器。
3. 玩家客户端验收：真实输入、窗口、渲染、网络等用户路径。

三者分别记录。没有真实观察或缺少驱动器，标记未执行；不得用前一级通过替代后一级。运行命令以 `contract/` 中作者给出的协议和说明为准。

`.inputs/` 不纳入 Git 或发行物；不要分发 Minecraft 原生源码。正式模组 jar 与这里的测试契约分开管理。
