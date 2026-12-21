# 轨迹协议与运行方法

Python 3 标准库。无需游戏依赖，不导入移植代码。用例先固定，再写未知驱动器。

```sh
python3 -m unittest discover -s output -p 'test_*.py' -v
python3 output/verify_trace.py --list
python3 output/verify_trace.py --case-hash biplane.control_left
python3 output/verify_trace.py output/synthetic_example.json
```

退出码：0=所提交轨迹满足此 case 的断言；1=观察违反断言；2=轨迹、schema、case、哈希或必要观察无效。`evidence=synthetic` 的0永远只代表验证器接受合成轨迹；`evidence=game` 的0也只限已捕获断言，不是完整游戏认证。

顶层结构见 `synthetic_example.json`：schema=1、case_id、model、case_sha256、evidence、runs。game 另须 provenance(driver_version/build_sha256/capture_id/runtime_manifest_sha256)，字符串不能为空。哈希规范为 JSON ensure_ascii=False、sort_keys=True、separators=(逗号,冒号) 的 UTF-8 SHA256；直接用 `--case-hash` 获取，避免另一语言编码差异。

每个 run 必须原样记录固定 fixture 和 actions，以及 0..duration 每tick恰好一个有序 sample。t时刻先采样，再执行该tick动作、推进一个模拟tick。tick是同步驱动时钟；如官方方法在tick外收包，原始时间和相位写在 boundary_events。未要求字段不能用 null冒充已观察：只要断言引用不存在就判无效。可附原始输入轴，但验证表达式只允许 cases.json 的 observation_roots；轴从不参与判断飞行正确。

sample 的约定：position/velocity 为真实机体世界向量，单位 block 与 block/tick；yaw/pitch/roll 为 Minecraft 度数；riders 是玩家逻辑 ID 到座号的映射；inventory 是十进制槽号到 `{item,count}` 或 null 的映射；player_items 是注册名到玩家库存及游标栈总数量的映射；totals.vehicle 按相同物品累计。gui.open 是真实客户端屏幕的打开状态，vehicle_slots 是实际菜单槽的 index/type/x/y，player_slot_count 不包含载具槽。messages 保留接收顺序，记录翻译 key（若只能观察文本则由驱动提供固定语言的可审计映射）。health 用0..1规范化，alive 来自世界实体存活状态。

fixture 中 position/velocity/yaw/pitch/health/riders 会与第0tick真实观察严格核对；其他准备项由驱动提供可审计的 setup attestation，本验证器不能凭JSON证明世界准备正确。不得从 fixture、按键请求或期望断言反向生成样本。初始状态中的引擎准备允许独立fixture seam，测试动作本身必须经过真实入口。

game 每个 run 还须：

- `captures`：满足 case.capture_requirements 中各边界的 `{boundary,instrumentation,artifact}`。artifact指原始采集记录，可为相对档案路径。四旋翼输入仍采驾驶端世界结果。
- `boundary_events`：每个action至少一个 `{action_index,tick,phase,side,thread,artifact}`；phase 限 input/event/network/container/window/driver_seam，side限client/server，tick在动作发生后至run截止范围。测试玩家输入应用input/event，真实包用network，容器点击用container/window；准备/物品往返才可用driver_seam。

这些元数据是证据索引，不是防伪认证。验证器能拒绝缺少边界，无法证明驱动没有伪造、没有调被测内部setter、或线程名称真实。报告必须提供原始记录供审计。输入→事件→网络→服务器状态→客户端窗口的完整对应关系由 `ADAPTER-CONTRACT.md` 规定，当前没有实现该驱动器。

`server_relationships` 记录规范化的玩家/载具/座位关系，不强制1.7.10采用何种座位代理实现；`pilot_client_relationships` 单独记录客户端可见关系。`server_container` 与 `client_window` 分别保留windowId、槽快照及交易确认/回滚。快照不能只取服务端内容并重命名为客户端内容。

空中的yaw符号测试使用短窗口，避免跨 ±180；驱动不可擅自绕360使方向通过。将来需要跨界姿态场景，应先加角度包装断言及验证器自测，再冻结新版本。

迁移后默认布局为 `independent-tests/.inputs/{official,target-api}` 与 `independent-tests/contract/`。重建：`python3 independent-tests/contract/build_contract.py --input-root independent-tests/.inputs`。自测：`python3 -m unittest discover -s independent-tests/contract -p 'test_*.py' -v`；也可通过 `IA_CONTRACT_INPUT_ROOT` 指定来源根目录。验证器不读取来源树，默认 cases.json 与脚本同目录。重建会重写用例；须先保存冻结清单，审查差异后方可重新冻结。
