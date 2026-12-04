# Linux Compose Native Image 桌面运行时调查

日期：2026-12-04。状态：资料调查完成；没有安装、解析依赖、构建或运行 Native Image。

## 结论

建议下一步优先验证 **保留当前 AWT 的隔离入口 + JDK 25 系 Native Image 工具链 + 明确的 metadata/初始化/原生库布局**。新入口可以放在 graal-app，先不替换共享 UI 或窗口后端。这是优先实验方向，不是已经证明可运行的技术选型。

Linux AWT 不属于原则性不可支持：GraalVM 官方维护者在 2026-02-24 明确指出它需要 reachability metadata。另一方面，Nucleus 当前文档把其旧 AWT 后端限定为本地 BellSoft Liberica NIK；其自动下载 GraalVM CE 的新路线不能直接套到本项目现有 AWT 窗口。这两个来源处在不同支持边界，不能简单推导“普通 GraalVM 一定不支持”或“Nucleus 插件加上就一定工作”。[Graal 官方讨论](https://github.com/oracle/graal/issues/13032)（fniephaus 的 2026-02-24 评论）；[Nucleus 工具链要求](https://nucleusframework.dev/en/docs/performance/graalvm/)。

**尚未找到 Compose 1.13.0 + Skiko 0.156.1 + 本项目透明 AWT 窗口的完整已通过证据。** 不应把其他版本或 Tao 后端应用的发布成功当作本项目验证。

## 本地代码证据

- `jvm-app/src/com/rocybyte/weisome/Window.kt` 使用 Compose `Window`，且 `undecorated = true`、`transparent = true`，直接操作 AWT window；入口在 `Main.kt`。
- `jvm-app/src/com/rocybyte/weisome/WindowBounds.kt` 使用 GraphicsEnvironment/Toolkit，`shared-ui/src@jvm/.../PlatformWindowDraggableArea.jvm.kt` 使用 LocalAwtWindow。当前应用不是仅有纯 Compose 内容的无平台依赖样例。
- 本地 Skiko 源码 JAR：`~/.cache/JetBrains/Kotlin/.m2.cache/org/jetbrains/skiko/skiko-awt/0.156.1/skiko-awt-0.156.1-sources.jar`。`LibraryLoader.kt:133-180` 先看 `skiko.library.path`，再看 `java.home` 的 lib/bin，最后提取 JAR 资源；`System.load` 位于同文件 50、58 行。动态库及 SHA256 资源需要成套处理，不能只保留某个 .so。
- `SkikoProperties.kt:15` 从 classloader 读取 `skiko.properties`，74 行提供库路径属性。新入口有机会通过设置系统属性来适配，不必立即改 Skiko 源码；是否足以解决 native C++ JAWT 路径仍需实测。
- 已检查打包目录中 Skiko 0.156.1 JAR，未发现内置 `META-INF/native-image`。缺少内置配置不等于不兼容，但应用侧需要准备基线配置。

历史上 Skiko 的 JAWT 加载因 Native Image 没有合适 `java.home` 而失败；上游 issue 描述动态加载 `libjawt.so` 的问题和静态链接建议。该 issue 是 2022 年记录，不能作为 0.156.1 缺陷仍存在或已解决的证明。[Skiko 官方 issue](https://github.com/JetBrains/skiko/issues/580)

## 可借鉴的兼容层及其限制

Nucleus 的作者文档描述三类可分离工作：Graal runtime 提供 AWT/font/X11 substitutions 和初始化；Gradle 插件生成 metadata；应用入口负责初始化顺序。这说明“新增 module + build-time substitutions + 配置”有现实参考，不意味着必须 fork Compose。[运行时职责](https://nucleusframework.dev/en/docs/performance/graalvm/)

其 metadata 文档列出 Compose、Skiko、bundled androidx.sqlite 的覆盖，并为 Linux `sun.awt.X11.*`、字体和 Java2D 生成平台配置，同时包含 Compose 资源路径。但这是 Nucleus 自身兼容基线，精确版本兼容性需要核对；本次没有完整审计该项目每个 substitution 的源码。[元数据机制](https://nucleusframework.dev/en/docs/performance/graalvm/automatic-metadata/)

上游 main README 已示例 Nucleus 3.0.0/Tao，而网页文档导航仍为 2.5。这是实际的版本漂移信号：不能混合 main 源码、旧 AWT 指南和新 Tao 工具链来拼配置。后续若采用其代码，必须固定同一 tag 的 runtime、metadata、插件和许可证说明。[上游仓库](https://github.com/NucleusFramework/Nucleus)

Tao 是备选，不建议现在引入：共享页面可能复用，但 LocalAwtWindow、Toolkit 屏幕信息、HTML 剪贴板、透明窗口以及输入事件的桥接都需要重新处理；更换窗口后端增加了与用户“尽量不改现有代码”偏好的冲突。

## 待验证清单与停止条件

| 能力 | 最小实验证据 | 失败时的判断 |
|---|---|---|
| AWT/Skiko | 原生进程显示窗口、绘制、正常关闭，日志无 JNI/registration 错误 | 先区分 metadata、初始化、动态库问题；不可直接归因 Compose 不支持 |
| 字体 | 中文、英文、等宽代码字体及回退字体正常 | 检查资源与 fontconfig/substitutions，不以英文 Hello World 代替 |
| 中文输入 | 系统输入法预编辑、候选选择、删除及光标移动 | 浏览器原型和 Xvfb 不能代替真实桌面验证 |
| 窗口 | 透明圆角、拖拽、最大化、缩放和多屏恢复 | 不为了通过实验而静默删掉现有功能 |
| 复制到公众号 | AWT HTML Transferable 写入成功并实际粘贴校验 | 可测本地 MIME；最终目标编辑器需要用户实测 |
| 性能 | 相同版本依赖、文章数据、用户目录和操作口径，对比现有 JDK+AOT | 未测前不给加速百分比；启动指标是可操作时间，不是进程出现时间 |

若必须 fork 大量 Compose/Skiko 或引入新窗口后端才能继续，先停止扩大实现，回到路线决策票告知用户具体原因与代价。

## 工具环境与用户安装候选

只读检查：PATH 中没有 `native-image`、`patchelf`、`xvfb-run`、`Xvfb`；已有 gcc、g++、ld、xauth、pkg-config，且 DISPLAY 存在。父任务的完整快照见 [environment.md](environment.md)。PATH 缺失不证明机器其他目录绝无安装，应由用户提供已有工具链路径，避免重复安装。

| 候选 | 用途 | 已核实规模 | 是否现在安装 |
|---|---|---|---|
| BellSoft Liberica NIK Standard 25.0.5.1+1 / Java 25.0.5.1+6，Linux x64 glibc | 保留 AWT 的优先候选，提供 native-image | 官网 DEB 271.29 MB，tar.gz 331.08 MB；解压大小未知 | 先让用户选定/安装；本次未安装，未确定必须使用此发行版 |
| patchelf | 调整 ELF 依赖查找路径，Nucleus 打包流程要求 | 下载/磁盘规模未知，需按用户 apt 模拟结果核实 | 直接构建实验未必立即需要；由具体布局决定 |
| xvfb | 无界面环境下进行 agent 或训练 | 下载/磁盘规模未知 | 当前有 DISPLAY，不是首个可见窗口实验的必要项 |
| C/C++ headers、zlib 等开发库 | Native Image 链接所需 | 尚未完整盘点，不能认定缺失 | 出现明确缺项后列单，由用户安装 |

BellSoft 下载页明确区分 Standard 与含 OpenJFX 的 Full；当前使用 Compose 而非 JavaFX，不建议无理由下载 Full。以上文件大小是读取官网信息，不是本次下载所得。[官方 NIK 下载页](https://bell-sw.com/pages/downloads/native-image-kit/)

**不运行会自动 provisioning 工具链的 Nucleus task、SDKMAN、apt 或 Kotlin 构建来“顺便试一下”。** 先固定工具路径及离线/缺失即失败约束，再由用户安装明确需要的项目。
