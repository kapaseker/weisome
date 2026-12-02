# WeiSome architecture

The desktop product starts in `jvm-app`, which owns the native window and
selects the JVM data services. The browser prototype starts in `web-preview`,
which selects in-memory article and settings repositories and supplies browser
clipboard access. Both hosts mount `WeiSomeApp` from `shared-ui` and use the
same Compose pages, navigation and ViewModels.

`contracts` defines the domain models and repository and storage interfaces.
The shared sources in `data` implement Markdown parsing, syntax highlighting,
and WeChat HTML export. Its JVM sources provide Room, DataStore and AWT
clipboard integration. The preview controls live outside the Compose app.
