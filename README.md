# 回响 · Echo

回响是一个 Minecraft Java 版 Forge 生存辅助模组。挖矿、种植、潜水、探索下界和末地时，你会收集到不同的回响，用它们制作寻矿、催熟、潜水、施工和寻路工具。小型遗迹会随新区块生成。

## 安装

1. 为你的 Minecraft 版本安装下表所列的 Forge，并使用对应的 Java 版本。
2. 在 **Releases** 的 **Assets** 中下载对应游戏版本的 `Echo-<Minecraft 版本>-<Echo 版本>.jar`，放进该实例的 `mods` 目录。多人游戏在客户端和服务端安装同一份 JAR。
3. 进入生存世界。拿到《旧旅札记》后，手持右键阅读，潜行右键翻页。札记会提示当前步骤，成功使用工具后会记录完成。

| Minecraft | 验证使用的 Forge | 游戏 Java | 源码目录 |
| --- | --- | --- | --- |
| 1.7.10 | 10.13.4.1614 | 8 | [echo-legacy](echo-legacy/) |
| 1.12.2 | 14.23.5.2864 | 8 | [echo-classic](echo-classic/) |
| 1.16.5 | 36.2.42 | 8 | [echo-bridge16](echo-bridge16/) |
| 1.20.1 | 47.4.0 | 17 | [echo-bridge20](echo-bridge20/) |
| 26.3 | 66.1.9 | 25 | [echo-modern](echo-modern/) |

内置简体中文和英文，跟随游戏语言切换。

## 1.12.2 可选联动

- **暮色森林。** 首次击败一位暮色森林首领会开启额外的札记章节。完成这条路线可以制作暮影灯，短暂照出附近敌对生物的轮廓。
- **JEI。** 在物品信息页查看回响获取线索和工具使用提示。

基础玩法只依赖 Forge。

## 从源码构建

每个版本是一个独立的 Gradle 工程。进入上表对应的源码目录，在 Windows 运行 `.\gradlew.bat build`，在 Linux 或 macOS 运行 `./gradlew build`。构建产物位于该工程的 `build/libs/`。

| 工程 | 启动 Gradle 的 JDK | Gradle Wrapper |
| --- | --- | --- |
| `echo-legacy` | 8 | 2.0 |
| `echo-classic` | 8 | 5.6.4 |
| `echo-bridge16` | 17 | 8.4 |
| `echo-bridge20` | 17 | 8.8 |
| `echo-modern` | 25 | 9.7.1 |

`echo-bridge16` 还需要 JDK 8 作为编译工具链。如果 Gradle 未自动找到它，构建时传入 `-Porg.gradle.java.installations.paths=<JDK 8 路径>`。两个中间版工程从 [echo-shared](echo-shared/) 共用章节标识和奖励门槛。Gradle 会下载相应版本的 Forge；1.12.2 工程还会下载 JEI 的编译 API。

## 版本兼容性

从 2.0.0 起，模组 ID 和资源命名空间统一为 `echo`。旧版本的物品注册名、进度、配方和札记数据没有自动迁移；建议使用新存档，升级已有存档前请完整备份，并保留旧版 JAR。

## 发布新版本

执行 `python3 scripts/bump-version.py <版本号>` 同步各版本的模组元数据，然后将变更提交并推送到 `main`。GitHub Actions 会构建全部五个 Forge 版本，检查 JAR 内的模组名称及资源命名空间，并在全部成功后创建对应的 GitHub Release。也可推送与 VERSION 一致的 `v<版本号>` 标签，或在 Actions 中手动运行。

## 反馈

在 **Issues** 提交问题时，请附上 Minecraft、Forge 和回响版本，说明如何复现。整合包相关问题可附上模组列表和相关日志片段。

## 许可证

回响源码与自制资源采用 [MIT 许可证](LICENSE)。[Gradle Wrapper](licenses/Gradle-Wrapper.txt) 与所依赖的 Minecraft、Forge、JEI 各自适用其原有许可。
