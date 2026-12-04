# 原生关键交互验证记录

日期：2026-12-04。当前票仍需人工验收，不能按自动断言代替输入法和公众号目标编辑器。

## 已完成的自动验证

- 新增Graal专用NativeSmoke入口，只通过生产仓储接口访问文章及布局偏好；只有标记了.graal-smoke的独立测试目录才能运行。
- 离线执行check -m graal-app通过，没有安装依赖。
- JVM agent与原生镜像分别通过write/read两个独立进程验证：7,262字符中文Markdown写入、全文精确读回、文章列表包含该记录、布局偏好保存与恢复。
- 预览解析及HTML复制通过；同进程HTML flavor可读，含中文、代码空格实体及换行编码。clipboard验证结束尝试恢复原内容；没有验证跨进程粘贴或公众号消毒结果。
- 原生镜像编译约1分8秒，smoke native退出0。仅DataStore protobuf使用Unsafe的弃用警告，没有把这些警告当成性能数据。
- 原生窗口在X11中注册，wmctrl按PID与可执行文件限定操作，xprop确认最大化标志出现及移除。只证明窗口管理器状态切换，不证明标题栏按钮/拖动或绘制全部正常。

## 发现的问题与处理

人工持续窗口的composition日志出现ic_article_back.svg缺失；该文件实际存在于shared-ui-jvm.jar。启动采集未覆盖文章页资源，不属于原UI源码错误。静态Native Image metadata补充composeResources/**，保留所有生成资源，随后重建镜像。

已正常关闭测试窗口以重建，保留manual-home。用户反馈“没看到窗口”；下一次打开需要将窗口置前并验证X11可见状态，再等待用户确认，而不是宣称人工验收通过。

## 证据

- build/graal-app/smoke-agent-write.log、smoke-agent-read.log
- build/graal-app/smoke-native-write.log、smoke-native-read.log
- build/graal-app/window-state-check.log
- build/graal-app/manual-before-resources.log

## 未完成

资源修复后的文章页导航；人工中文输入法/选区/编辑/保存重开；复制到公众号的实际效果；标题栏拖动及按钮；性能对比。所有测试数据保留在build目录，与真实用户文章隔离。

## 资源修复后的可见窗口复核

原生镜像已重新生成并以持续会话运行。将匹配PID的测试窗口移至当前工作区并置前，标题设为“WeiSome — Native Image 测试”。xwininfo确认1280×720、位置48/48、Map State为IsViewable；根窗口_NET_ACTIVE_WINDOW指向同一窗口。日志目前只有DataStore Unsafe弃用警告，没有MissingResourceException。该检查仅证明窗口可见及活动状态，仍等待用户确认编辑页/输入法/公众号粘贴。

## 用户反馈与输入法修复

用户已看到窗口并反馈“中文无法输入，其他没有测出问题”。日志确认NoSuchMethodError: sun.awt.X11.XInputMethod.dispatchCommittedText(String,long)。读取用户安装NIK的javap结果及libawt_xawt.so方法符号，补充实际声明类的dispatchCommittedText、dispatchComposedText、flushText及getCurrentParentWindow的精确JNI配置。正常关闭窗口、保留测试数据并重建。修复效果仍需用户重试，不将“其他没有测出问题”解释为所有验收项通过。

输入法补丁后的镜像编译成功，测试窗口已重开并置前，仍使用原manual-home。重开后的初始及短时观察日志只有DataStore弃用警告，暂无输入法异常；已请用户重试预编辑、选词与提交，人工结果待反馈。

## 用户确认

用户重试后明确反馈“中文输入正常”，确认X11输入法补丁有效。此前反馈“其他没有测出问题”按原话记录，不推断为公众号编辑器消毒结果已经逐项验收。自动化仓储/预览/本地剪贴板/窗口状态检查通过；公众号实际粘贴和性能对比未单独确认。测试窗口继续保留，用户可正常关闭。
