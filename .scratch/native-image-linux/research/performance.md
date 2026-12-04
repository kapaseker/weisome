# Linux Native Image 性能比较

日期：2026-12-04。比较当前同源 graal-app 的三种运行方式，不比较旧版已安装包。

## 结论

相对同源 JDK+AOT，Native Image O2 的首页就绪代理指标中位数减少 55.6%（节省 244.4 ms），就绪后5秒的RSS中位数减少 21.1%。本机结果支持继续保留原生发布路线，JVM继续作为开发与回退路径。

这不证明长文编辑、滚动或导出吞吐更快，也不等于已经完成可分发安装包。

## 最终批次结果

各预热2次，再轮换采样7次；下列均为7次正式样本的中位数。

| 模式 | 就绪中位数 | 就绪最小–最大 | 就绪后5秒RSS | 就绪后5秒PSS |
|---|---:|---:|---:|---:|
| OpenJDK 25 + CDS | 1363.9 ms | 1273.4–1500.4 ms | 313.2 MiB | 245.0 MiB |
| OpenJDK 25 + CDS + AOT | 439.5 ms | 415.7–550.5 ms | 249.4 MiB | 181.1 MiB |
| Native Image O2 | 195.1 ms | 187.8–203.8 ms | 196.7 MiB | 129.2 MiB |

Native相对AOT节省约52.7 MiB RSS、51.9 MiB PSS。RSS包括共享页；PSS按共享比例分摊，数值受桌面其他进程影响。

## 方法与公平性

- 系统：本机Linux Mint 22.3 x86_64的正常X11桌面会话，没有独占硬件或固定CPU频率。
- 同一graal-app入口、同一组144个JAR、同一个含1篇中文文章的SQLite快照与布局偏好；每次恢复数据库及偏好，保留本地原生库提取缓存。文章正文7262字符，但首页测试不打开编辑页或渲染全文。
- OpenJDK为25.0.5.1；使用已有系统JDK按现有package-linux.sh模块列表生成jlink运行时，并用同样native-access参数dump CDS。AOT由当前探针版本重新训练，缓存55.88 MiB；不是使用旧安装包缓存。
- AOT采用-XX:AOTMode=on强制使用，首个预热日志确认Opened AOT cache及Using AOT-linked classes: true；正式样本不启用AOT日志。
- Native使用已安装Liberica NIK 25.0.5.1-1，-O2 -march=compatibility，无PGO；编译日志约1分19秒。
- 三种运行方式统一-Xms16m -Xmx512m。JDK默认G1，Native默认Serial；该结果不是未经限制的默认安装包内存比较。
- 就绪信号等待页面实际使用的ArticleHomeViewModel加载完成、2次Compose frame tick、1次AWT事件队列调度。父进程从Popen前计时到标记可读，2ms轮询；要求文章数正确且X11中存在对应PID的窗口。
- 这是首页可操作状态的代理指标，不是GPU呈现完成或真实点击响应的直接测量。探针给两条路线都增加了同一组观测逻辑，既有shared-ui源码不改。
- 采集就绪时与其后5秒的/proc/PID/smaps_rollup；结束后向隔离子进程发SIGTERM，只在采样完成后清理，不测关闭性能。
- 文件系统页缓存和原生库提取缓存已热，每个样本仍是新进程；未清系统页缓存，不应称为机器重启后的冷启动。

## 初始批次中止

首轮以wmctrl正常关闭窗口，一次普通JVM进程在10秒内未结束，当时日志只有DataStore弃用警告，原因未确定。该批次全部保留在initial-close-attempt并排除，随后改为测量完成后统一终止隔离子进程，重新取得完整27次运行。没有把正常关闭超时当成启动失败，也没有混用两批数据。

## 当前产物载荷

| 载荷口径 | 未压缩文件大小 |
|---|---:|
| JDK运行时71.07 + JAR76.16 + AOT55.88 | 203.11 MiB |
| 原生可执行文件100.56 + 所需JDK/JAWT动态库4.66 | 105.22 MiB |

这是当前运行载荷文件大小相加，不是最终DEB压缩体积；未包括用户数据库、首次运行提取缓存、安装器及桌面集成。原生载荷没有做进一步资源/重复库裁剪。

## 验证及剩余范围

- graal-app的离线check通过。优化镜像的文章跨进程保存/重开、布局恢复、预览和同进程HTML剪贴板断言通过；此前用户已确认原生交互无问题。
- 所有原有功能源码保持不动；新增就绪探针和构建/基准脚本均放在graal-app。没有安装或下载新依赖，也没有提交或推送。
- 输入法/完整交互验收发生在前序快速镜像；优化镜像目前追加自动回归和窗口开关验证，不将其扩大为新的全面人工验收。
- 未测编辑吞吐、长文滚动帧率、大数据库、冷文件缓存、其他Linux发行版或Windows。
- 正式安装包、从干净机器启动及持续维护/发布策略属于后续实施范围。

## 可复核证据

- [原始样本](../../../build/graal-app/benchmark/samples.json)
- [统计摘要](../../../build/graal-app/benchmark/summary.json)
- [JAR SHA256与JDK版本](../../../build/graal-app/benchmark/manifest.json)
- [AOT实际生效日志](../../../build/graal-app/benchmark/00-jdk-aot.log)
- [首次中止批次](../../../build/graal-app/benchmark/initial-close-attempt/)
- [优化镜像编译日志](../../../build/graal-app/optimized/native-image.log)
- [基准脚本](../../../graal-app/benchmark-linux.py)
- [运行说明](../../../graal-app/README.md)
