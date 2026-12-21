# 移植交接 · 2026-12-02

## 用户目标和边界
将 Immersive Aircraft 沉浸式飞机独立移植到 GTNH 2.9.1 / Minecraft 1.7.10，代码、模型、贴图、音效、GUI、操作、飞机和武器等尽可能完整一致。用户要求转到专用开发对话，总控对话不再写此项目代码。用户没有授权发布 GitHub 或 release。不要启动图形 Minecraft 客户端；允许独立后台服。构建/后台服限制 2 个处理器，后台服串行，低优先级。不要修改 HN 的未提交改动。

## 已落盘内容（不是已完成移植）
- 当前目录是独立 Git 仓库，main，没有初始提交或远端，全部新文件未跟踪。
- `upstream/manifest.json` 固定官方 1.21.1 分支 7690eb782e8ca3d652a628c8ef74018722f64b0e；Legacy 1.12.2 分支 55d34fa36c7031b5105e55565d79836bd220015e。
- `upstream/official/{common,fabric,neoforge}` 保留官方源码/素材；`upstream/legacy/src` 保留未修改 Legacy 基线。二者 LICENSE 声明 GPL3，须继续检查素材单独声明/第三方归属并加 NOTICE，尚未做完许可审计。
- `src/main` 从 Legacy 全量复制后开始适配；含7种飞机、武器、OBJ/BBModel、音效/贴图。官方199 Java/51 PNG；Legacy127 Java/46 PNG。两个基线都在本机，继续比较不能称最新版本完全一致。
- GTNH Gradle convention 2.0.33 / RFG 初始化通过，1.7.10 Minecraft 编译通过；Java25构建、目标Java8字节码。`tools/build-local.sh compileJava` 可运行，共享JDK/Gradle缓存路径在忽略的 `.local-env`。
- 最新编译 `verification/compile-pass3.log` **失败，298个错误**。没有可安装jar，没有启动后台服，没有视觉验证。禁止将复制/转换的源码当作已完成功能。
- 新增 backport 数学、DataWatcher、Tessellator、Render、音效/染料适配；改了一些注册和配置。仅为未验证实现，应逐一审查。
- 所有构建任务已结束；总控将不再修改源码。可能有空闲 Gradle daemon，不要终止其他项目进程。

## 编译和实现下一步
1. 读 `../../AGENTS.md` / 项目 AGENTS.md / 经验索引（从本目录相对路径是 ../../）。检查git状态，继续按编译错误逐项适配，不要用空方法删掉原功能来凑编译。
2. `VehicleEntity` 尚未适配多人/移动/同步。1.7.10只有单骑乘，且没有1.12载具移动包。计划用独立SeatEntity承载各座位，保留原座位矩阵和乘客位置；服务端模拟物理，客户端仅发控制输入，客户端插值位置和pitch/roll。只是计划，还没实现。确保骑乘根解析、座位清理、重登/读档、碰撞、权限/包校验、下机、控制超时和服务端燃料消耗。
3. `VehicleEntity.entityInit` 里需要在超类Entity构造时初始化 DataWatcher桥，不能依靠子类字段初始化器。静态DataParameter按继承链分配9..31，验证兄弟类型不互相冲突和数值装箱类型。
4. 避免common实体运行路径引用client类型；把按键轮询/视距判断移到proxy。旧版逻辑只在客户端updateController，改server-authoritative时必须移到正确端，插值输入也在服务端更新，否则不能飞。
5. 1.7库存用null，当前代码仍有许多 `.isEmpty()` / `.copy()` / `.getItem()` 空引用。`backport.Stacks` 已写，需逐处替换并测试容器、NBT、网络同步、掉落、燃料、武器。SparseSimpleInventory需完整重写为1.7 IInventory，清空不改变size，反序shift-click要遵守格过滤/容量。
6. `AircraftItem` 右键返回ItemStack，使用native射线/碰撞；目前还残留ActionResult等。1.7 AxisAlignedBB的expand和addCoord语义不同，迁移grow→expand时要区分原expand（有向延伸），别机械全部替换造成碰撞错乱。
7. 注册生命周期改为显式bootstrap，事件订阅去掉了自动注解但尚未显式注册。注册物品已用GameRegistry，纹理setTextureName；JSON合成表1.7不加载，需转换注册并保持原配方、GTNH缺失原料做明确映射。
8. ClientProxy仍有1.12 ItemColors API需替换为Item染色和多pass图标；渲染桥已写但未验证，GUI/相机/按键/事件/模型加载继续适配。不要用启动客户端验证。可离线解析模型、资源校验和网页预览，但不冒充游戏视觉验证。
9. 旧Mixin仍是1.12选择器，coremod属性目前为空，尚未生效。1.7 EntityPlayer.updateRidden里的sneak会下机，需要正确挂钩，避免降油门就下机。网络反作弊包/渲染模型Mixin都不能照搬字段。使用GTNH兼容的UniMixins初始化和runtime选择器验证，不能留下无效Mixin。
10. 1.12 Legacy自身有未实现banner图案、部分仪表HUD、某些相机位移等。不得以它全部编译为完整移植。官方datapack数据驱动/当前内容要建立差异清单，补齐并逐项记录。

## 机械迁移已知风险（须立即检查）
- 批量world→worldObj曾误改import net.minecraft.world，已修复包名；Minecraft.world仍被改为worldObj，应是theWorld。
- 批量.player→thePlayer曾误改InventoryPlayer.player和NetHandlerPlayServer.player，应分别为player、playerEntity，不要继续笼统替换。
- Items/Blocks大写转小写只在导入vanilla的文件处理，需要核对mod Items与原版同名引用。
- 一些正则插入 `stack != null && stack.getItem() instanceof`，若在取反或复合表达式内应核对括号及语义。
- 不要只把 @Override 去掉掩盖失效接口。
- 原Legacy客户端AutoTest自动启动测试源码已从main移除，仅保留在upstream快照。

## 本地环境
总控 `gtnh-dev`，源码 `projects/immersive-aircraft`。
可执行 `bash tools/build-local.sh compileJava`，必要时build/reobfJar，先看编译日志。请串行构建。
本机环境登记在总控 `projects.local.json`（忽略文件），有旧后台服、sources、tools路径。现有GTNH2.9.1后台服在旧Codex目录，需创建隔离实例再测试；不可污染现有存档，不可硬链接可变文件。
旧环境根目录仅在原机登记。
JDK/Gradle缓存 `work/terminal_port_sources`；服务端 `work/gtnh-2.9.1/server`；HN仓库 `outputs/structure_terminal`（有未提交修复，只读参考）。

## 文档待补
独立README中英双语、NOTICE、PARITY.md、验证报告和状态。总控catalog需更新进度/证据，共享经验只写已验证结论。不需要发消息回总控；落盘更新即可。用户明确要求在新对话继续实际开发，无需重新询问是否开始。
