# 本地验证方式

2026-12-04 测试有效性审计：删除客户端事件类的故障副本仍通过全部 508 条后台断言，已证实端到端盲区。历史结果仅是受限服务端夹具回归，不能代表七机玩家流程通过。独立测试角色只看官方源码与目标 API；见 [审计](TEST-AUDIT-2026-12-04.md)。

目标为 GTNH 2.9.1 / Minecraft 1.7.10。所有工作都在解析后的本项目目录执行；不启动图形客户端。

当前独立作者的 Java 后台套件入口与复跑命令见 [独立后台验证](INDEPENDENT-BACKEND-2026-12-04.md)。它单独打包，使用自然 tick 与外部运动/骑乘/容器观察；原 `ia_verify` 留作有限局部回归，不替代独立测试或客户端验收。

## 构建与单元测试

```bash
bash tools/build-local.sh spotlessApply build > verification/build-pass48.log 2>&1
python3 tools/check-runtime-assets.py
python3 tools/audit-resources.py
```

`.local-env`（忽略文件）提供 Java 25 / Java 8 / Java 17 与共享 Gradle 缓存的本机路径。Gradle 使用 Java 25，产物 `--release 8`；脚本设置 `ActiveProcessorCount=2`，最多 2 workers，`taskpolicy -b nice -n 10`。

当前共 16 个离线用例（含输入解锁/失焦与下机手势回归）：固定槽位与空栈、减堆与关闭取物、反向合并过滤/容量、NBT 标签隔离、DataWatcher 类型/继承、11 个官方 BBModel 的解析和动画坐标、骨骼枢轴、表达式变量隔离、七机/升级 JSON、77 项官方资产逐字节比较、HUD 向量值比较。测试使用实际代码；不把这些称为游戏内测试。

库存 NBT 往返需要 Forge 已初始化的物品注册表，所以由后台服检查；直接在普通 JUnit 类加载器里调用 Minecraft Bootstrap 会因 FML 需要 LaunchClassLoader 而失败，不能把该环境问题当作业务测试结果。

## 独立后台服

实例路径由总控 `projects.local.json` 中的 GTNH 2.9.1 基线创建，当前为 `../../runtime/immersive-aircraft-2.9.1`。`mods` 和依赖 jar 使用只读用途的符号链接；配置、存档、缓存、日志分别保留在独立实例中，不共享正在写入的文件。测试只监听 `127.0.0.1:25581`，`allow-flight=false`，最多 2 逻辑处理器，低后台优先级。

2026-12-02 用户在本对话明确确认同意 Minecraft EULA，并授权将这个实例设为 `eula=true`。脚本只检查现有设置，不自行接受条款。

```bash
source .local-env
python3 tools/verify-server.py --java "$IA_JDK25/bin/java" --runtime ../../runtime/immersive-aircraft-2.9.1
python3 tools/report-validation.py --build-log build-pass48.log
```

脚本复制当前重混淆 jar，启动服务端，等待 `Done` 后执行 `ia_verify`，取得结果后发送 `stop` 并等待进程退出。禁止与另一后台服并行执行。测试命令仅在 `-Dimmersive_aircraft.verify=true` 时注册，权限等级 4。

检查使用 Forge FakePlayer。测试夹具安装了丢弃发往玩家数据包的网络处理器，仅用于运行原版骑乘路径；这不模拟真实网络客户端。因此结果可证明实体/服务端控制/NBT 等逻辑，不能证明客户端收到包、渲染、多人网络延迟、UI 操作或重登恢复。

结果文件记录被测试 jar 的 SHA256、检查列表、异常、端口、处理器限制及进程退出状态。`verification/server-checks.json` 是最新一次结果，失败历史另存 `*-passN.*`。首次启动因 EULA 为 false 没有运行检查；之后两次分别发现测试夹具缺少网络处理器，以及服务端被剥离的 `Entity.setRotationYawHead` 调用，均不得当作整体通过。后续又发现夹具未递增世界 tick，以及燃料 NBT 直接引用可变数组；分别修复夹具与生产代码后，第五轮 55 项检查通过。第六轮追加固定座位回归后共 57 项检查通过；对应 jar 哈希见结果文件。

## 资源与发行边界

`runtime-assets.json` 检查运行时路径；`resource-audit.json` 比较官方与 Legacy 快照逐文件 SHA256。新版本与 Legacy 的差异仍然存在，见 PARITY。运行路径可用不代表模型视觉与原版相同。

开发 jar 为 `build/libs/immersive-aircraft-gtnh-0.1.2-dev.jar`，包含 LICENSE、NOTICE、Mixin 配置和生成的 refmap。`-dev.jar` 是开发命名，`-dev-dev.jar` 是开发映射包，不能混淆。没有发行、推送或兼容性保证。

## 官方健康机制适配

默认健康 1.0，伤害按耐久及 `damagePerHealthPoint=30` 换算；外部右键维修默认每次 0.025，消耗 0.5 饥饿耗竭值。健康持久化并同步，摇晃停止不会自动治愈。可配置维修需 Shift、自动回复间隔、飞机/货物/装备掉落、崩毁爆炸半径/起火/方块破坏。默认允许爆炸但不破坏方块或起火，旋翼机 Gyrodyne 不崩毁爆炸，与固定官方提交一致。旧 Legacy 的 `onlyPlayerCanDestroyAircraft` 已被官方健康/掉落策略取代，旧配置项不再生效。

健康图标及六条维修音效逐字节取自官方快照。1.7 没有相同的 actionbar/composter API，使用普通聊天消息和 happyVillager 粒子；不能声称提示效果与现代版完全相同。官方火抗属性已接入；固定版本的 nether_engine 仅影响动力与燃耗，不能根据名称假定其提供火抗。

## 追加验证与失败记录

pass17 起接入官方模型、数据和 HUD。全量 build 还包含格式与 Checkstyle；仅生成 jar 不等于全量检查通过。pass8 暴露 1.7 方块射线原地修改起点导致机炮漏判，修复后 pass9 的 77 项后台检查通过。

pass10/11 的液体夹具错误地将 ItemFluidContainer 单参数当作容量，已改成 setCapacity 并检查实际填充量。pass12 通过流体排出、13298 字节配置包往返与染色检查，随后因错误假定 nether_engine 有火抗而失败；测试已改为显式配置火抗，不修改官方升级数值。后续覆盖原生火焰、浮力、父机运行 ID 改变后的座位恢复、维度迁移与安全下机。

最新结果以 server-checks.json 为准。脚本在启动前写入 starting 状态，启动失败也覆盖报告，避免残留旧 PASS；结束记录进程退出和被测 jar 哈希。

pass13–15 的浮力断言没有建立有效水环境；pass15 增加诊断后确认读取到 BlockAir。夹具改为显式加载 Chunk，并从活动 FluidRegistry 取得水方块；pass16 实际读取 CoFH BlockWater，浸水深度 0.6378889、向上加速度 0.025515556，99 项检查通过。不得把前三轮失败解释为已证明生产浮力错误。

pass17 的 110 项后台检查通过，增加重弩、机炮、炸弹舱实际发射/耗弹、非操作者拒绝、服务器冷却、箭归属及引信持久化/Watcher；服务器退出码 0。模型、望远镜、相机和物品提示仍没有图形客户端实测。build-pass42 另修复小炸弹中心点适配和闪光基础纹理绘制，最新产物证据以 status/artifact 报告为准。

report-validation.py 从实际 jar 读取 class 版本和许可条目，从 JUnit XML 汇总结果，比较后台被测 SHA256，并检查源码修改时间是否晚于产物。工具不会因为有旧 PASS 就将新 jar 标为已测；源码时间检查也不替代版本控制。

历史基准 build-pass42 全量通过，pass18 对该同一 jar 的 110 项后台检查全部通过，退出码 0、进程已停止。SHA256 为 e0c76354d98032c34189d33dd2a9ccab5934afc96df40604a5feb483407fd8bf；229 个 class 全部 major 52。仍无真实网络客户端或视觉验证。


## 2026-12-03 输入故障修复候选

最新候选验证：build-pass48 全量通过，14 项离线测试通过；pass23 的 118 项后台检查通过，被测 jar 与产物哈希一致，退出码 0，测试进程已关闭。234 个 class 均为 Java8 major 52。SHA256：`b8773b1a7b1a929dc5a52d1da892fbd588720958af37cc5a4a5e8e4864de2abf`。未启动图形客户端，完整用户症状仍待复测。

pass21 未登记夹具玩家，被网络处理器拒绝；pass22 旧 Netty 不接受空处理器通道。两轮失败已分别保存，pass23 修正夹具后通过。详细现象与候选改动见 [阻断记录](CLIENT-BLOCKER-2026-12-03.md)。


## 七机控制与 GUI 后台矩阵

最新候选 0.1.2-dev：build-pass53 全量通过；16 项离线测试、pass28 的 508 项后台检查通过，七机 × 创造/生存共 14 组全部完成。235 个 class 均为 Java8 major 52；被测哈希与产物一致，退出码 0、测试进程已关闭。SHA256：`73f0e14b6d98f4850af915fe67ce44b37e3910b27dd45a1df34a1bf87ac87873`。未启动图形客户端，完整用户症状仍待复测。

条件、失败轮次及客户端边界见 [七机排查记录](ALL-AIRCRAFT-CONTROLS-2026-12-03.md)。
