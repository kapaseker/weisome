# Linux Compose Native Image 应选择什么运行时与兼容层

Type: research
Labels: wayfinder:research
Status: resolved
Assignee: desktop_research
Blocked by:

## Question

针对 Compose 1.13.0、Skiko 0.156.1 和现有 AWT 窗口，Linux Native Image 是否存在可验证、可维护的方案？比较保留 AWT 的 GraalVM/NIK 路径与替换窗口后端的必要性，核对版本、JNI、字体、透明窗口、输入法、剪贴板、所需补丁及 primary source。不要将其他版本/后端的成功当作本项目已通过。

只读调查当前已安装环境，列出缺失工具和预计安装规模（无法确认写未知），不安装、不触发构建或依赖解析下载。研究报告保存为 `../research/desktop-runtime.md`，区分事实、推断与待验证项。

## Answer

资料层面支持优先尝试保留 Linux AWT，使用独立入口承担 metadata、初始化和原生库适配。Graal 官方与 Nucleus 的支持边界不能混为一谈；NIK 25 是候选，精确 Compose/Skiko 组合尚未实测。Nucleus 文档与 main 存在版本漂移，采用前需固定 tag。报告包含依赖安装候选和现有环境；未安装任何东西。

详见 [Linux Compose Native Image 桌面运行时调查](../research/desktop-runtime.md)。最终工具链与是否接受窗口后端更换交由路线决策票处理。
