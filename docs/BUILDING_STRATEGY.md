# Building Strategy — MineralVault (KMP)

Every feature and change in **MineralVault** follows a strict 4-phase engineering workflow.

```mermaid
flowchart LR
    P1["1. Planning & Design<br/>(Architecture, Diagrams, File Tree)"] --> P2["2. Implementation<br/>(Shared & Platform Code)"]
    P2 --> P3["3. Testing<br/>(commonTest & Edge Cases)"]
    P3 --> P4{"4. Go / No-Go Gate<br/>(Commit & Push to GitHub)"}
    P4 -- "NO-GO" --> P2
    P4 -- "GO" --> GH["Commit & Push to GitHub"]
```

---

## Phase 1 — Planning & Design
Before writing production code:
1. **Plan:** Define goals, acceptance criteria, constraints, and edge cases.
2. **Architecture:** Document `commonMain` vs platform-specific (`androidMain`/`iosMain`) boundaries, state flow (`mvvm`), and networking (`ktor`).
3. **Diagrams:** Add/update Mermaid architecture or sequence diagrams in `docs/ARCHITECTURE.md`.
4. **File System Structure:** Map out every new/modified file path before implementation starts.

## Phase 2 — Implementation
1. Implement strictly according to the approved file structure and architecture.
2. Keep shared logic platform-agnostic and aligned with `.editorconfig` / ktlint rules.
3. Update `docs/` and `README.md` alongside code changes.

## Phase 3 — Testing
1. Write unit tests in `shared/src/commonTest/` covering normal flows, boundary values, and failure states.
2. Run the full verification suite:
   ```bash
   ./gradlew ktlintCheck
   ./gradlew :shared:testDebugUnitTest
   ```

## Phase 4 — Go / No-Go Gate (Commit & Push to GitHub)
Proceed with `git commit` and `git push` **only** when every item below is **GO**:

- [ ] **Plan & Architecture:** Design matches `docs/ARCHITECTURE.md` and file structure is clean.
- [ ] **Lint & Formatting:** `./gradlew ktlintCheck` passes with zero errors.
- [ ] **Unit Tests:** `./gradlew :shared:testDebugUnitTest` passes 100%.
- [ ] **Security & Hygiene:** No secrets or untracked junk files staged.
- [ ] **Docs:** `README.md` / `docs/` updated if public behavior or architecture changed.
