# Linux 调研环境快照

日期：2026-12-04。仅只读检查，未安装、构建或触发依赖解析。

- 系统：Linux Mint 22.3，Ubuntu noble 基础，x86_64。
- 当前 PATH 的 Java：OpenJDK 25.0.5.1；不是已验证的 Native Image 工具链。
- PATH 已有：gcc、g++、ld、make、pkg-config、xauth、dpkg-deb。
- PATH 未找到：native-image、patchelf、xvfb-run。未做全盘搜索，不据此断言机器从未安装。
- 检查 `/usr/lib/jvm`、`/opt`、`~/.jdks`、`~/.konan/jdk` 的可访问文件路径，发现系统 Java/jpackage 及已安装 WeiSome 的 runtime，未发现 native-image。
- 内存总量约 30 GiB，检查时 available 约 20 GiB；工作目录所在卷空闲约 541 GiB。资源数值是瞬时快照，不代表构建峰值已验证。
- 安装清单需等待运行时路线选定后明确；缺失命令不代表全部必须安装。图形环境中的手动验证不必因此安装 Xvfb。

## 检查方法

使用 `uname -m`、读取 `/etc/os-release`、`java -version`、`command -v`、`free -h`、`df -h` 及限定目录的文件列表；未运行 kotlin/Gradle 包装器或下载器。

## 用户安装后的复核

用户告知已安装 BellSoft；只读复核确认：

- 路径：`/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25`。
- `bin/native-image --version`：Liberica-NIK-25.0.5.1-1，Substrate VM 25.0.5.1。
- `bin/java -version`：OpenJDK 25.0.5.1+6-LTS，Liberica NIK。
- 安装目录占用约 731 MiB（du -sh）。
- 当前 JAVA_HOME 及默认 java 仍指向系统 OpenJDK；Graal 实验应使用独立绝对路径，不需要切换全局默认 JDK。
- 本次仅运行版本查询；未构建、安装或下载。
