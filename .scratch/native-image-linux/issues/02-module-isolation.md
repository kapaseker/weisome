# Linux Native Image 如何以新增模块隔离适配

Type: research
Labels: wayfinder:research
Status: resolved
Assignee: isolation_research
Blocked by:

## Question

在不修改现有功能源码、不复制整套 UI/业务的前提下，新增 graal-app 与专用源码路径能否复用现有模块？检查入口、internal 可见性、Koin、Room 反射构造、Bundled SQLite、DataStore、Compose Resources 及 Kotlin Toolchain 构建；判断哪些能用新增代码/metadata/substitution 解决，哪些存在实际边界。输出候选模块依赖和最小接入点，明确源码排除/替换的工具链支持证据，不编造配置语法。

只阅读本地源码/缓存及外部 primary sources，不安装、不构建、不解析下载。研究报告保存为 `../research/module-isolation.md`，把必要的现有配置修改与功能源码修改分别列出。

## Answer

已完成源码与 primary source 调研。推荐新增 graal-app，调用 public WeiSomeApp/WeiSomeAppRoot 并复用 public uiModule/platformDataModule；internal 仓储不需要暴露。保留 AWT 可以避免修改 shared-ui 的平台 actual。Room 默认反射可通过新增 metadata 注册生成实现；替换窗口后端和任意 src@graal 源码过滤没有现成适配保证。详见[模块隔离研究](../research/module-isolation.md)。

尚未编译验证，未安装依赖。下一步由路线选择票决定工具链与验证标准。
