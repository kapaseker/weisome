# Linux Native Image 隔离适配调研地图

Labels: wayfinder:map

## Destination

在已验证的Linux Native Image路线基础上，交付独立模块、同源性能证据和可搬移的Linux x64运行目录、tar.xz及DEB；保留OpenJDK入口与发布流程。

## Notes

- 分支：`codex/native-image-research`。用户已确认继续；仅 Linux，Windows 不在范围内。
- 优先新增 `graal-app` 或专用源码路径，复用 `contracts`、`highlights`、`shared-ui` 和可复用的数据实现。两套入口及适配代码，共用业务和 UI，避免复制整个应用。
- 不修改现有功能源码。允许规划最少量的模块注册/构建配置；若必须修改现有代码，先记录证据、影响和替代路径，交由用户决定。
- 不安装任何工具或依赖。需要安装时先告知用户用途、来源、版本和预计下载/磁盘规模，由用户安装；禁止工具链隐式下载。源码资料阅读不等于安装。
- 用户于2026-12-05明确要求保存并提交必要代码；本次允许本地Git提交，不推送。保留调研记录和可复用源码，排除build产物。GitHub Actions接入留到后续。
- 后续会话读取 wayfinder、research、grilling、domain-modeling 及仓库 issue-tracker 规则。研究并行；决策票按 frontier 推进。
- 首要收益指标是启动到可操作时间，与现有 JDK AOT 发布路径比较；同时守住中文输入、文章持久化、复制到公众号、窗口交互和内存表现。用户已确认先测量，再决定是否值得继续，不预设收益百分比。
- 用户已确认继续隔离实验：允许在 task 中运行最小兼容性验证并新增实验代码，用户现已要求继续完成工作，执行范围扩展至Linux运行目录及安装包的本地生成与验证。每会话最多解决一个非 research 决策票；实验票可记录阶段证据并在后续会话收敛。

## Decisions so far

- [Linux 原生发布产物能否独立于本机 JDK 和源码运行](issues/07-linux-release.md)：运行目录、tar.xz和独立DEB已交付，六项搬移/隐藏依赖检查通过；本地实现范围完成。

- [原生路线相对同源 JDK AOT 是否有实际启动和内存收益](issues/06-performance.md)：实测启动耗时减少55.6%、空闲RSS减少21.1%，用户认可并要求继续完成原生发布产物。

- [原生界面是否保留 Linux 写作与复制关键交互](issues/05-native-interactions.md)：用户确认交互无问题，资源及输入法JNI配置已补齐，可以进入性能比较。

- [最小运行时实验能否保留现有 AWT 和 Skiko](issues/04-runtime-probe.md)：正式graal-app已注册并编译，补充一项JNI注册后原生启动训练退出0且日志为空；全项目检查仍有环境失败。

- [选择 Linux 隔离适配路线与验证通过标准](issues/03-select-route.md)：用户确认先跑通保留 AWT 的隔离实验，再比较启动与内存，不预设收益百分比。

- [Linux Compose Native Image 应选择什么运行时与兼容层](issues/01-desktop-runtime.md)：优先验证保留 AWT 的隔离入口；NIK 25 是候选，精确版本组合和兼容补丁仍需实测，采用社区代码前固定 tag。
- [Linux Native Image 如何以新增模块隔离适配](issues/02-module-isolation.md)：候选 graal-app 可复用公开 UI/DI，新增窗口宿主与 metadata；保留 AWT，尚未确认任意 src@graal 过滤能力。

## Not yet specified

当前本地交付范围无未决项。后续GitHub Actions接入、跨发行版验证或依赖升级由新的工作范围推进。

## Out of scope

- Windows/macOS、自动安装到用户系统、上传/对外发布和发布CI；不替换原有OpenJDK发布渠道。
- 全项目 Gradle 迁移、复制业务/UI、无关重构和未经用户同意的现有功能源码修改。
