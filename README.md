# Immersive Aircraft GTNH / 沉浸式飞机

面向 **GTNH 2.9.1 / Minecraft 1.7.10** 的非官方独立移植。包含七种飞机、货舱、武器、升级、维修、鼠标飞行和仪表，并接入固定官方版本的模型、贴图与音效。

[Windows 协作与构建](docs/development/WINDOWS.md) · [开发交接](docs/development/HANDOFF.md)

**当前为 0.1.4-dev 开发版，尚未完成完整一致性验收，也未发布。** 已确认后台测试存在客户端覆盖盲区，玩家操作流程未验收。后台服检查不代表真实联机和客户端画面已验证。进度与已知差异见 [功能差异表](docs/development/PARITY.md)。

已收到双翼机登机后失控、操作无响应的实测反馈；0.1.3-dev 在七种机型修复候选基础上补齐换座，仍待客户端复测。见 [七机复测表](docs/development/ALL-AIRCRAFT-CONTROLS-2026-12-03.md)。

默认按键：W/S 前后或俯仰，A/D 转向，空格/Shift 升降或油门，B 烟花助推，E 机舱库存。R 下机；空中需一秒内连按两次。反引号（`）切换鼠标飞行，按住左 Alt 自由观察。四旋翼 A/D 为横移，朝向跟随视线；旋翼机需先持续 W 预转。可以在控制设置中改键。

0.1.3-dev 新增骑乘时 **Ctrl+1～9 选择座位**（按飞机实际座位数）；目标座位有人时互换，数字键不会同时切换快捷栏。换到驾驶席后先松开方向/油门键，再开始操控。

从外部右键维修受损飞机；满健康时潜行右键操作库存。飞艇、货运飞艇与战舰可以和染料合成染色，保留名称和设备。燃料、弹药和科技配方采用 GTNH 可用材料，部分现代原料存在替代。

## English

An unofficial, independent **GTNH 2.9.1 / Minecraft 1.7.10** port. It includes seven aircraft, cargo inventories, weapons, upgrades, repairs, mouse flight and instruments, using models, textures and sounds from the pinned official version.

[Windows setup and builds (Chinese)](docs/development/WINDOWS.md) · [Development handoff (Chinese)](docs/development/HANDOFF.md)

**Version 0.1.4-dev is a development build. Full parity remains unverified and no release has been published.** The backend tests have confirmed client coverage gaps; player workflows are not accepted. Dedicated-server checks do not establish real multiplayer or visual correctness. See the [parity tracker](docs/development/PARITY.md).

A user reported uncontrolled biplane flight and unresponsive controls after boarding. Version 0.1.3-dev adds seat changing to the seven-aircraft repair candidate and awaits client retesting; see the [seven-aircraft retest sheet](docs/development/ALL-AIRCRAFT-CONTROLS-2026-12-03.md).

Default controls: W/S forward/back or pitch; A/D steering; Space/Shift altitude or throttle; B firework boost; E aircraft inventory. R dismounts; press twice within one second when airborne. Grave (`) toggles mouse flight; hold Left Alt to look freely. On the quadrocopter, A/D strafe and heading follows your view. Hold W to spin up the gyrodyne first. Controls can be rebound.

Version 0.1.3-dev adds **Ctrl+1–9 to select a seat while riding**, limited to the aircraft's seat count. An occupied seat swaps with yours; the shortcut does not also select a hotbar slot. Release direction/throttle keys before taking control after moving to the pilot seat.

Right-click a damaged aircraft from outside to repair it; sneak-right-click a healthy aircraft to access its inventory. Airships, cargo airships and warships can be crafted with dyes while preserving names and equipment. Recipes use available GTNH ingredients, with substitutions for some modern items.

## Credits / 致谢

Original: [Luke100000 / conczin, Immersive Aircraft](https://github.com/Luke100000/ImmersiveAircraft). Legacy: [Vendetta1871 / CelestialD, ImmersiveAircraft-1.12.2](https://github.com/Vendetta1871/ImmersiveAircraft-1.12.2).

GPL-3.0; retain [LICENSE](LICENSE), [NOTICE](NOTICE), and upstream attribution. Runtime integrations use GTNH's Forge, UniMixins and Et Futurum. Development evidence is in [docs/development](docs/development/HANDOFF.md).
