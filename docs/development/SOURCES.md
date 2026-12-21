# 代码、资源与许可来源

固定基准见 `upstream/manifest.json`。本文件是本地来源登记，不是逐作者权利调查或发布许可。

| 内容 | 来源与处理 | 许可及署名证据 |
|---|---|---|
| 初始实体、库存、武器、兼容数学与渲染框架 | Legacy `55d34fa36c7031b5105e55565d79836bd220015e`，随后适配 Forge 1.7 | `upstream/legacy/LICENSE`，GPL-3.0；原文件署名保留 |
| 健康、官方物理、数据定义、HUD、鼠标飞行、动画及配置规则 | 官方 `7690eb782e8ca3d652a628c8ef74018722f64b0e`，现代 API 替换为原生 1.7 接口 | `upstream/official/LICENSE`，GPL-3.0；修改声明见根 NOTICE |
| 50 PNG、16 OGG、11 BBModel | 全部复制官方固定快照，77 项逐字节一致 | `verification/resource-audit.json` 提供每项路径和 SHA256；官方 README 署名 stohun（实体纹理）、김작업（图标） |
| 27 配方、7 飞机、11 升级 JSON | 官方固定快照；运行时做原生注册表及 GTNH 材料映射 | 保留原始数据，实际映射见后台报告 `recipe_mappings` |
| 语言 | 官方 JSON 转为 1.7 `.lang`；保留原 JSON 与 Legacy 需要的键 | 官方 README 对 Crowdin 翻译贡献者的署名保留 |
| 染色逻辑 | Legacy 的 Cibernet 署名逻辑及官方染色行为 | NOTICE 明确保留 Cibernet 署名 |
| OBJ 解析器 | Legacy 所含 Sean R. Owens oObjLoader | 原文件头保留作者的公共领域及可选许可声明；不声称此部分由本项目原创 |
| 新增适配 | 固定座位、包同步、原生流体、碰撞桥、表达式解析器及验证工具 | 本仓库沿用 GPL-3.0；不包含 mXparser 二进制或代码 |
| 运行依赖 | Forge、UniMixins、GTNH Et Futurum | 使用安装环境 API；没有打包 Minecraft、ETF 纹理或上述依赖二进制 |

官方 README 另署名 Favouriteless（数据包支持和崩毁配置），已加入产物 NOTICE。没有发现上游为上述资产另附独立许可文件；因此按固定仓库所附 GPL-3.0 保留，但不能据此确认每一素材的个人创作链。原始快照保持不变、没有推送或发布。

核对命令：`python3 tools/audit-resources.py`。资源完全相同仅证明文件内容相同，不证明渲染、光照、动画与现代 Minecraft 画面相同。
