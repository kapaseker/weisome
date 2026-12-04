# 最小运行时实验能否保留现有 AWT 和 Skiko

Type: task
Labels: wayfinder:task
Status: resolved
Assignee: root
Blocked by: 03

## Question

使用用户安装的 NIK 和已有本地依赖完成最小 agent/Native Image 兼容实验，为是否继续新增正式 graal-app 模块提供证据。只写隔离实验目录及 build/graal-probe，不能安装、下载或改现有功能源码。已有 JAR 的实验必须注明非当前源码重新构建；中文输入及目标编辑器粘贴仍需人工验证。

## Comments

本会话已解决路线选择票；本票只收集阶段证据，后续会话再收敛结论。

### 阶段证据

已有产物完成 Native Image 编译；补齐 JAWT 定位后原生启动训练退出 0。见 [首次运行实验](../research/runtime-probe.md)。尚未验证当前源码正式模块与人工交互，本票保持 claimed；本会话仅解决路线选择票。

## Answer

最小证据已取得：现有JAR原生化后，进一步新增正式graal-app模块，当前源码JVM编译成功；新入口采集及Native Image生成成功。补齐Thread.yield精确JNI注册后，最终原生启动脚本退出0、日志为空，无需改动既有功能源码或安装依赖。全项目check因Skiko缓存权限及缺少离线Playwright而失败，不能算全项目通过。完整证据见[当前源码模块验证](../research/current-source-module.md)。后续完整人工交互与性能判断由下一票处理。
