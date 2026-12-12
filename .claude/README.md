# Claude Code setup

A trimmed pick from [Everything Claude Code](https://github.com/affaan-m/everything-claude-code) (MIT, see `ECC-LICENSE`), commit `4adeee6`. Only the parts that fit our stack are here; a few cross-references to ECC pieces we did not copy were edited out.

| Type | What | When it's used |
|---|---|---|
| Agents | `planner`, `code-explorer`, `tdd-guide`, `code-reviewer`, `java-reviewer`, `kotlin-reviewer`, `typescript-reviewer`, `build-error-resolver` | Ask for them by name, e.g. "use the kotlin-reviewer on my changes" |
| Commands | `/plan`, `/feature-dev`, `/build-fix`, `/gradle-build`, `/kotlin-review` | Type them in Claude Code |
| Skills | `springboot-patterns`, `springboot-tdd`, `springboot-security`, `jpa-patterns`, `android-clean-architecture`, `kotlin-coroutines-flows`, `kotlin-testing`, `react-patterns` | Loaded automatically when relevant |
| Rules | `common/` (always on), `java/`, `kotlin/`, `typescript/`, `react/` | Language rules load only when Claude touches matching files |
| MCP | `maestro` (from `.mcp.json` at the repo root) | Drives the Android emulator; see CLAUDE.md |

Left out on purpose: ECC hooks and scripts, ECC's MCP configs, and anything outside Java/Spring, Kotlin/Android and TypeScript/React.

Personal settings go in `.claude/settings.local.json` (gitignored).
