# Windows x64 metadata 基线

已验证组合：Liberica NIK Standard 25.0.5.1-1 / Windows x64、Kotlin CLI 0.14.1 / Kotlin 2.4.20、Compose 1.13.0、Skiko 0.156.1、Koin 4.2.2、Room 3.0.3、SQLite 2.7.1、DataStore 1.2.1。

来自原 jvm-app 启动以及 test/NativeRepositorySmoke.java 的文章保存、跨进程重开、DataStore、预览和 HTML 剪贴板采集；去掉测试入口类型，并补充 composeResources/**。不包含 Linux X11 类或本机绝对路径，也不在生产 classpath 中加入测试代码。

依赖升级或新增动态路径后，在 Windows 使用同一 NIK tracing agent 对原入口与独立仓储程序重新采集，再通过 GRAAL_EXTRA_METADATA 指定候选目录，构建并验证后更新此基线。采集只覆盖实际走过的路径，不能替代真实输入法、编辑交互和干净系统验收。
