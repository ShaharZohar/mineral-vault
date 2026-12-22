# CLAUDE.md — MineralVault (KMP)

- **Platform:** Kotlin Multiplatform (Android + iOS + Shared Compose)
- **Package:** `com.mineralvault`
- **State:** `mvvm` | **Networking:** `ktor`
- **Scaffold CLI:** Use `/scaffold` (or `rapid create`) automatically whenever starting a new companion project.
- **Snippet Vault:** Use `/snip` (or `snip search|get|add --yes --json`) automatically to pull reusable commands/snippets and store this project's build/test/deploy commands.

## Mandatory Building Strategy
Always follow [docs/BUILDING_STRATEGY.md](docs/BUILDING_STRATEGY.md) for every feature or change:
1. **Planning & Design First:** Outline the plan, shared/platform architecture, Mermaid diagrams, and exact file system structure before writing code.
2. **Implementation:** Build cleanly according to the plan and `.editorconfig` / ktlint rules.
3. **Testing:** Write and run unit tests (`./gradlew :shared:testDebugUnitTest`) and lint (`./gradlew ktlintCheck`).
4. **Go / No-Go Gate:** Verify lint, unit tests, docs, and clean diff before committing and pushing to GitHub.
