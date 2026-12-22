# Architecture — MineralVault (KMP)

- **Platform:** Kotlin Multiplatform (Android + iOS + Compose Multiplatform)
- **Package:** `com.mineralvault`
- **State Management:** `mvvm`
- **Networking Layer:** `ktor`
- **Optional Modules:** 

## Directory Structure

- `shared/src/commonMain/kotlin/com/mineralvault/` — Shared UI (`App.kt`), theme, state store, and Ktor client
- `shared/src/commonTest/kotlin/com/mineralvault/` — Cross-platform unit tests
- `docs/` — Project documentation
