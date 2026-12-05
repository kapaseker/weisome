# 已验证的 Linux x64 metadata 基线

来自本项目启动、文章保存/跨进程重开、DataStore、预览及HTML剪贴板的agent采集，不含本机绝对路径。与上一级的Compose资源及X11输入法手工补充共同使用，避免发布构建依赖build目录历史状态。

已验证组合：Kotlin Toolchain 0.14.1 / Kotlin 2.4.20、Compose 1.13.0、Skiko 0.156.1、Koin 4.2.2、Room 3.0.3、SQLite 2.7.1、DataStore 1.2.1，以及Liberica NIK 25.0.5.1-1 / Linux x64。

升级依赖或增加动态路径后用NIK tracing agent对原jvm-app入口及test下的独立仓储验证程序重新采集；通过GRAAL_EXTRA_METADATA指定候选目录，执行build-linux.py和隔离测试验证，检查类型、资源和环境路径后再更新此基线。采集仅覆盖走过的路径，不代表自动完整兼容。
