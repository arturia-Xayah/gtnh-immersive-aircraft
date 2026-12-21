# Windows 协同开发 · Immersive Aircraft

本项目对应 GTNH 2.9.1 / Minecraft 1.7.10，当前版本为 0.1.4-dev。HN 的目标版本为 2.9.3。两套游戏实例、存档、配置和构建目录分开维护。

## 获取代码

在 PowerShell 中使用 Git for Windows 和 GitHub CLI，以能访问两个私有仓库的账号执行 `gh auth login --web --git-protocol https` 和 `gh auth setup-git`。已登录可直接使用。以下以 C:\gtdev 为例。

```powershell
# 已有 gtnh-dev 时跳过第一行，在现有根目录执行 git pull --ff-only
gh repo clone arturia-Xayah/gtnh-dev C:\gtdev
Set-Location C:\gtdev
gh repo clone arturia-Xayah/gtnh-immersive-aircraft projects/immersive-aircraft
Set-Location projects/immersive-aircraft
git status -sb
git remote -v
```

若已有模组克隆，先确认指向正确的 origin 和分支，保留未提交改动，使用 git fetch origin 同步远端引用。不要在已有目录上重复克隆。可单独克隆模组进行构建。

## 编译玩家包

安装完整的 JDK 25、17 和 8，JAVA_HOME 指向 JDK 25，PATH 优先使用其 bin。未自动发现的 JDK 路径可按本机实际目录追加到用户的 `%USERPROFILE%\.gradle\gradle.properties` 中，例如 `org.gradle.java.installations.paths=C:/Java/jdk25,C:/Java/jdk17,C:/Java/jdk8`。首次运行需要联网。Wrapper 固定 Gradle 9.7.1，输出 Java 8 字节码。

```powershell
& "$env:JAVA_HOME\bin\javac.exe" -version
$env:JAVA_TOOL_OPTIONS = "$env:JAVA_TOOL_OPTIONS -XX:ActiveProcessorCount=2"
.\gradlew.bat reobfJar --max-workers=2 --no-daemon --no-configuration-cache --console=plain
if ($LASTEXITCODE -ne 0) { throw "Gradle failed" }
Get-FileHash .\build\libs\immersive-aircraft-gtnh-0.1.4-dev.jar -Algorithm SHA256
```

玩家包以 `0.1.4-dev.jar` 结尾。带有额外 `-dev` 后缀的开发映射包和 sources 包不用于游戏。版本号以 gradle.properties 中的 modVersion 为准。macOS / Linux 使用相同 Gradle 参数和 `./gradlew`。原机的 tools/build-local.sh 需要本机私有路径表，新电脑使用 Wrapper。构建不需要复制原机 JDK、.local-env、游戏世界或 Gradle 缓存。验证报告对应当时的构建环境。

## 分支和验证

先读 [交接](HANDOFF.md)、[功能差异](PARITY.md)、[客户端反馈表](CLIENT-TEST.md) 和项目根目录的 AGENTS.md。共享仓库的 knowledge/aircraft-client-controls.md 记录过往输入和挂载问题。切换任务前对齐修改范围，按任务取名。

```powershell
git fetch origin
git switch -c codex/win-flight-input origin/main
```

Mac 端采用 codex/mac-主题。完成后只提交任务相关文件，获得授权后推送分支，用草稿 PR 交接提交、构建和未验证项。两仓库分别提交。上游快照和冻结测试按原字节保存，修补生产代码时只看独立测试结果。独立测试执行交给隔离的测试角色，.inputs 和后台服需本机单独准备。

0.1.4-dev 仅有打包证据。0.1.3-dev 的 80 项后台通过记录不适用于新包。双翼机登机、七机按键、下机、换座、GUI 和多人同步仍待实际客户端验收。未经明确授权禁止启动图形客户端。后台实例串行且最多 2 个处理器。不要将凭据、本机路径、游戏目录或打包产物提交到 Git。
