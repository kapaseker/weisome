# Linux Native Image 首次运行实验

日期：2026-12-04。工具链：用户安装的 BellSoft Liberica NIK 25.0.5.1-1。

## 结论

本地现有 Compose/Skiko 应用 JAR 已编译为 Native Image，并在补齐 JAWT 位置后完成启动训练、退出码为 0。无需修改现有功能源码，也没有引入第三方兼容层或安装额外工具。这是当前已有产物的实际证据，不是当前源码与新模块的完整验证。

## 实验步骤与结果

1. 对 build/package/input 中已有 JAR 使用 NIK java 运行 MainKt，启用 native-image-agent、独立 user.home 和 weisome.startup.training。沙箱不能连接 DISPLAY=:0；通过审批的桌面访问运行后正常退出，采集约 42 KB metadata。临时文章/设置均位于 build/graal-probe/home。
2. 使用 --no-fallback、-Ob、--parallelism=4、-J-Xmx8g 和采集的 metadata 编译 MainKt。退出码 0，约 1 分 10 秒，峰值 RSS 3.94 GB，生成约 103 MiB 可执行文件及 AWT/font 等动态库。此数值仅代表单次实验构建，不能代表最终包体积。
3. 首次原生启动退出 -6，错误：Cannot open (null)/lib/libjawt.so。
4. 只从现有 NIK 复制 libjawt.so 到 build/graal-probe/lib，设置 -Djava.home 为 build/graal-probe，LD_LIBRARY_PATH 指向该输出根目录及 lib/。保留 native-image 自己生成的 libjava.so/libjvm.so shim，没有复制完整 JVM。再次运行启动训练退出码 0；日志仍有 restricted native access 警告。

## 证据位置

- [agent 日志](../../../build/graal-probe/agent.log)
- [metadata](../../../build/graal-probe/metadata/reachability-metadata.json)
- [编译日志](../../../build/graal-probe/native-image.log)
- [修复后的原生运行日志](../../../build/graal-probe/native-run.log)
- [新增实验夹具](../../../graal-app/README.md)

所有构建产物位于忽略目录 build/graal-probe；不提交二进制或本机 agent 噪声。失败日志在重试时被替换，上述错误是当次工具输出记录，不声称失败日志仍在磁盘。

## 验证限制

- 没有截图/人工确认绘制或交互，正常退出仅表明启动训练路径完成。中文输入、菜单、窗口拖动/缩放、文章保存/重开、迁移及实际公众号粘贴均未实测。
- -Ob 是快速构建，不能用于最终性能比较；未测启动加速或内存优势。
- 没有核验已有 staged JAR 与当前工作区源码逐文件一致；不将历史产物成功等同于当前源码构建成功。
- graal-app 当前是独立实验目录，还没有 module.yaml 或 project.yaml 注册；正式 module 需要新入口/宿主及当前源码构建验证。
- ./kotlin check 已尝试，但 CLI 在创建 ~/.cache/JetBrains/Kotlin/telemetry 目录时因只读文件系统失败，尚未进入源码检查；按仓库规则记录并停止进一步命令式检查。早先 bash -n 通过；新增 run 分支后没有再次执行脚本验证。
- 没有安装/下载依赖，没有修改全局 JDK 或项目既有功能源码。

## 下一步决策依据

现有证据支持继续新增 graal-app 正式 JVM 模块，而不是先替换 AWT 或 fork Compose。后续应先解决工具链缓存写入与禁止隐式下载的执行方式，再复用 shared-ui/data 入口，采集覆盖实际交互的元数据，最后用优化镜像比较现有 AOT 基线。当前不需要请求用户安装 patchelf/Xvfb。
