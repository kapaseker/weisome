# Project Rules

- Before changing behavior, read the relevant local code.
- Keep changes scoped; avoid unrelated refactors and formatting-only noise.
- Unless the user explicitly requests it, do not revert or overwrite existing user changes.
- Do not create Git commits unless the user explicitly asks for a commit.
- Prefer existing project patterns over new abstractions.
- When editing files containing Chinese or other non-ASCII text, use an explicit UTF-8 read/write path. After writing, read the affected text back as UTF-8 and verify it contains no `?` substitutions or mojibake.
- Keep tests in the package/directory structure of the code they cover.
- Share code by proximity first: put a new component or helper with its feature initially; when it is reused by two or more features, promote it to the appropriate shared package. Do not make feature packages depend on each other.
- Add a KDoc comment (`/** ... */`) to every newly introduced function or method, including private helpers and overrides. Comments must follow KDoc syntax and describe the callable's behavior or contract rather than merely restating its name.

## Compose UI and Navigation

- This project supports JVM Desktop only.
- `jvm-app` owns desktop window setup; `shared-ui` owns composable UI.
- Keep `WeiSomeApp` as the shared UI entry point.
- Use Material 3 components and Compose resources already present in the project.
- Navigation uses Navigation 3. Register routes and compose destinations centrally in `WeiSomeApp`.
- Organize UI by responsibility:
  - `XxxPage` is a direct Navigation 3 destination and has its own file.
  - `XxxScreen` is a substantial, independently logical region within a Page, such as a tab, pager content, bottom-sheet content, or loading state, and has its own file.
  - Widgets are reusable UI components. Cross-Page widgets go in a separate file and should normally be `internal`; widgets used by only one Page or Screen stay in that file and are `private`.
- Start Koin in `jvm-app`; keep UI ViewModel bindings in `shared-ui/src/com/rocybyte/weisome/di/` and platform data bindings in `data/src@jvm/`.
- Group each feature under `shared-ui/src/com/rocybyte/weisome/page/<feature>/`: place its Navigation destination in the feature root, ViewModels and UI state in `biz/`, substantial regions in `screen/`, and feature-local reusable controls in `widget/`.
- Add `util/` only for feature-specific helpers; promote code to `shared-ui/src/com/rocybyte/weisome/widget/` or another shared package only after it serves two or more features.
- Follow UI → ViewModel → Repository separation: composables render state and forward user events, ViewModels own UI state and business logic, and repositories encapsulate data access and platform integrations.
- Callers depend on repository interfaces from `contracts` rather than implementation classes. Bind or construct implementations only at Koin or application composition boundaries.
- Name repository interfaces `XxxRepo` and their concrete implementations `XxxRepository`; bind the implementation to the interface at the Koin or application composition boundary.
- Name local data-store interfaces `XxxStore` and their concrete implementations `XxxStorage`; repositories depend on the store interface, and the concrete storage implementation is bound only at the Koin or application composition boundary.
- Keep UI state focused and cohesive. Do not put unrelated state into one large `UiState` class. When fields change for different reasons, split state by responsibility, feature area, or update flow to avoid unnecessary full-state copies and broad recomposition.
- Any UI/visual change (colors, typography, spacing, shapes, components) must first read `DESIGN.md` at the repo root and follow its tokens and component specs.

## WeChat Article Export

- Exported HTML is consumed by paste targets — currently the WeChat MP (公众号) editor — not rendered directly in a browser; paste targets re-sanitize pasted HTML instead of rendering it as-is. Design each export feature against its target editor's constraints, not browser rendering. When adding a new export target (another blog platform), treat its sanitization rules as a separate contract to investigate, not a copy of WeChat's.
- Only inline styles survive pasting. Do not rely on `<style>` blocks, classes, pseudo-elements, or combinator-dependent rules; express all styling with per-element inline CSS (see `WechatArticleStyles.kt`).
- Code blocks must render as **visual snapshots of the editor's content**: preserving line breaks, indentation, and exact spacing; never auto-wrapping long lines; scrolling horizontally when content exceeds the container width. The serialization strategy is dictated by the paste target, not by browser conventions.

- Implementation: follow the doocs/md serialization proven to survive the WeChat editor — keep the `<pre>` frame, encode spaces as `&nbsp;`, newlines as `<br/>`, tabs as four `&nbsp;`, and set `white-space: nowrap` + `font-family: monospace` on the `<code>` element. Do not switch to `<section>` per line — that loses the code-block treatment and causes spaces to collapse.
- The renderer produces byte-exact text by construction. When the paste target shows lost or mangled characters, first decode and inspect the exported HTML string before suspecting the renderer; pasted-output defects usually come from the editor's sanitization.

## Verification

- After changing code, run the platform-appropriate check command:
  - Windows: `.\\kotlin.bat check`
  - Linux/macOS/other Unix-like systems: `./kotlin check`
- If verification fails because of code compilation or source errors, fix the code and rerun the command.
- If verification fails because of the command/runtime/tooling itself, record the failure and skip further command-based verification for that task.
- For documentation-only changes, review the diff for correctness and formatting; a project check is not required.
- For UI changes with meaningful interaction risk, validate the affected flow in the desktop application or Compose Preview when available.
- `kotlin run -m jvm-app --no-compose-hot-reload` launches the desktop app and blocks until it exits. The bare `kotlin run` fails because the project has two runnable application modules (`jvm-app`, `web-preview`); the default Compose Hot Reload mode additionally hangs forever without spawning the app JVM (Amper 0.14.1 is incompatible with Compose 1.13.0), so `--no-compose-hot-reload` is required until the toolchain ships a fix. Run it in the background: inspect the captured output for compile errors/warnings, then stop the process. Never wait on the running app in the foreground.
- Use `kotlin check` instead of `kotlin run` when only compilation errors/warnings need to be inspected.
- Add focused tests for new behavior and keep build output out of version control.

## Agent skills

### Issue tracker

Issues are tracked as local Markdown files under `.scratch/<feature>/`. See `docs/agents/issue-tracker.md`.

### Triage labels

The default five canonical triage labels are used. See `docs/agents/triage-labels.md`.

### Domain docs

This repository uses a single-context domain documentation layout. See `docs/agents/domain.md`.
