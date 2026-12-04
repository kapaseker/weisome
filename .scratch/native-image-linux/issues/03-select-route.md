# 选择 Linux 隔离适配路线与验证通过标准

Type: grilling
Labels: wayfinder:grilling
Status: resolved
Assignee: root
Blocked by: 01, 02

## Question

结合两份研究证据，和用户选定保留 AWT/更换后端、具体工具链、graal-app 边界、是否接受任何必要的现有代码修改，以及相对当前 AOT 路径的启动收益门槛。确定最小验证范围和停止条件，并将明确的安装需求告知用户由其安装。此票通过真实交流解决，不以代理判断代替用户决定。

## Comments

用户已安装 BellSoft，native-image 版本与路径已复核，见 [环境记录](../research/environment.md)。既有约束确定 Linux、新增模块优先、不改现有功能源码；具体性能通过门槛尚未由用户确认。本票保持 claimed，不将用户安装行为解释为对性能门槛的批准。

## Answer

用户回复“OK,继续”，确认先跑通隔离实验，测出相对现有 JDK AOT 的启动到可操作时间和内存差异，再判断收益，不预设加速百分比。仅 Linux；保留 AWT；新增 graal-app 入口/适配优先，共用 UI/业务，不修改现有功能源码。BellSoft NIK 25 已由用户安装；其他安装仍须先告知用户并由其执行。

验证先检查已有产物的 AWT/Skiko 兼容性，再正式建立 module，避免在底层不可行时先改项目配置。任何现有产物实验不等于当前源码全量构建通过。若需 fork Compose/Skiko、改共享 UI 或更换后端，回到用户讨论。
