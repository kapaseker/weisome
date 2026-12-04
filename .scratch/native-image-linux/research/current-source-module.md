# 当前源码 graal-app 模块验证

日期：2026-12-04。分支：codex/native-image-research。

## 模块边界

新增正式 jvm/app 模块 graal-app，project.yaml 仅增加一行注册。独立入口 com.rocybyte.weisome.graal.MainKt 复用既有 uiModule/platformDataModule、WeiSomeApp 和 WeiSomeAppRoot；不依赖 jvm-app。独立窗口宿主与屏幕范围逻辑从旧入口复制，只改包名，保留原有外观和窗口行为。现有功能源码无修改。

[模块说明](../../../graal-app/README.md)

## 构建环境

已安装的 bubblewrap 用于隔离 CLI 网络，并允许写项目、/tmp 与现有 Kotlin 缓存。KOTLIN_CLI_JAVA_HOME 显式指向现有系统 JDK；默认 JDK 和工具链版本未变。CLI --help 成功，之前的 telemetry 只读问题消除。CLI 从缓存使用 Kotlin 2.4.20 / Compose 1.13.0，不启用网络。

离线包装器后续还为已经存在的 ~/.skiko 提供显式可写挂载，修复检查暴露的 Skiko 缓存问题；该调整后未再次执行 check。

## 当前源码编译与全项目检查

执行 bash graal-app/kotlin-offline.sh check，其内部运行 ./kotlin --shared-cache-dir ... check。

- 输出明确确认 graal-app JVM 编译成功。
- 本轮生成 contracts、data、shared-ui、graal-app 模块 JAR；highlights 无源码变更，使用增量构建保留的 JAR，不使用旧 package/input 中的应用模块 JAR。
- 原 jvm-app 的9个测试全部通过；data JVM 的118个测试、高亮 JVM 的129个测试均通过。
- shared-ui JVM 102个测试中98个通过，4个图形测试失败于 ~/.skiko/.skiko.lock 的只读文件系统，属于环境问题。
- Wasm 检查试图安装 Playwright，但网络隔离阻止了安装，相关检查失败。没有下载/安装成功，不为本次 Linux Native Image 任务安装浏览器依赖。
- 整体 check 退出1，不能表述为全项目检查通过；根据仓库规则记录环境失败后不重复命令式检查。

## 新入口运行时实验

stage-linux.sh 使用断网 CLI 获取 graal-app 的真实依赖图，并沿用现有 package-linux.sh 的JAR收集逻辑，将本轮模块JAR与本地运行时依赖放入 build/graal-app/input。输出144个JAR，约77MiB；其中不含 jvm-app-jvm.jar。

新入口在 NIK JVM 下采集 metadata，启动训练正常结束，退出0；日志无异常。元数据约43KiB。临时数据仅位于 build/graal-app/home。

Native Image 首次编译成功（约1分9秒，约104MiB可执行文件），但运行返回0同时X11事件线程报 NoClassDefFoundError: java/lang/Thread，不能按退出码判为成功。

比较旧实验与新入口采集结果，唯一缺少的JNI类型正是 java.lang.Thread，其方法为 yield()。已将这项精确注册写入 graal-app/native-image/reachability-metadata.json，并与动态采集配置共同输入构建，不修改Compose源码。原失败日志另存 native-run-before-thread-metadata.log。脚本增加了事件线程已知错误的日志判定，避免exit0掩盖错误。

只验证启动路径，不代表完整交互已验收；补齐注册后的结果在实验结束后追加。

## 日志与产物

- [新入口 agent 日志](../../../build/graal-app/agent.log)
- [编译日志](../../../build/graal-app/native-image.log)
- [原生运行日志](../../../build/graal-app/native-run.log)
- [依赖图](../../../build/graal-app/deps.txt)

构建产物和本机metadata保持在忽略的build目录，不提交。正式可重复发布配置、人工交互验收和性能对比仍是后续工作。

## 补齐 JNI 后的结果

重新生成原生镜像的编译日志确认成功（约1分8秒）。期间编辑运行脚本导致正在执行的shell在结束时读到新增日志检查并检查旧失败日志，因此该次外层脚本返回1；不能把这个返回值写成构建命令整体通过。镜像本身已成功生成，随后用最终脚本单独执行 run，退出0，native-run.log为0字节。没有再修改运行中的脚本。

这次完成了当前源码独立入口的原生启动训练，且没有记录到首次出现的X11线程错误。新入口和原OpenJDK入口分别编译，业务/UI模块共用；真实绘制、输入法及公众号粘贴仍需人工验收，不据此宣称全功能通过或性能提升。
