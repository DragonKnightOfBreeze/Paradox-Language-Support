# CI 偶发抖动治理：AWS Runner 访问 Maven Central 限流与 `:buildSrc:compileKotlin` 解析失败

> - 模块：构建
> - 版本：`v3.1.1`
> - 日期：2026.12.15

- **[现象]** 在 `dev/3.1.1-dev` 分支上，GitHub Actions 运行 `49314580404`（`Verify plugin` job）与 `49351638208`（`Test` job）均在 `:buildSrc:compileKotlin` 阶段解析 `org.jetbrains:markdown-jvm:0.7.18` 时失败：
  - `49314580404`（`Verify plugin`，`Cloud: AWS` / `us-west-2`）直接报错 `Received status code 429 from server: Too Many Requests`（来自 `repo.maven.apache.org`）。
  - `49351638208`（`Test`，`Cloud: AWS` / `us-east-1`）报错 `Could not find org.jetbrains:markdown-jvm:0.7.18`（先后查询 `repo.maven.apache.org` 与 `plugins.gradle.org`）。
  - 同一批次中调度到 `Cloud: Azure` 的其余 job 均正常通过。
- **[根因]**
  - `dev/3.1.1-dev` 在 commit `08b596088d` 中将 `buildSrc/build.gradle.kts` 的 `org.jetbrains:markdown-jvm` 升级至 `0.7.18`（`master` 仍为 `0.7.16`），而 `gradle/actions/setup-gradle` 在非默认分支上为只读缓存（且 `test`/`verify`/`benchmark` 显式配置了 `cache-read-only: true`），恢复的依赖缓存来自 `master`，不包含 `0.7.18`，因此每次 CI 都会回源下载。
  - `gradlePluginPortal()`（`https://plugins.gradle.org/m2/`）对普通 Maven Central 工件并不提供独立托管，而是返回 `303 See Other` 重定向到 `https://repo.maven.apache.org/maven2/`，因此两条仓库链路最终都会落到 `repo.maven.apache.org`。
  - `repo.maven.apache.org`（前置 Cloudflare）会对 GitHub Actions 的部分 AWS Runner IP 段触发 `429` 限流或异常响应；且在 Gradle 中，遇到 `429` 传输错误会立即中止，不会继续回退到后续仓库。
  - 同时，`buildSrc/build.gradle.kts` 重复声明了 `repositories`，覆盖了 `buildSrc/settings.gradle.kts` 中的 `dependencyResolutionManagement.repositories`，且 `.github/workflows/build.yml` 的 `paths` 过滤条件遗漏了 `buildSrc/**` 与 `settings.gradle.kts`。
- **[治理]**
  - 清理 `buildSrc/build.gradle.kts` 中的冗余 `repositories` 块，并在 `buildSrc/settings.gradle.kts` 中设置 `RepositoriesMode.FAIL_ON_PROJECT_REPOS`，由 settings 统一管理仓库。
  - 在 `buildSrc/settings.gradle.kts`、`settings.gradle.kts` 与 `build.gradle.kts` 中，当环境变量 `CI=true` 时，在 `mavenCentral()` 之前优先配置 Google 官方 Maven Central 镜像（`https://maven-central.storage-download.googleapis.com/maven2/`）；若镜像返回 `404`，Gradle 仍会自然回退至 `mavenCentral()` 与 `gradlePluginPortal()` / `intellijPlatform`，同时不影响本地开发者的默认仓库行为。
  - 在 `.github/workflows/build.yml` 的 `push.paths` 与 `pull_request.paths` 中补充 `buildSrc/**` 与 `settings.gradle.kts`。
