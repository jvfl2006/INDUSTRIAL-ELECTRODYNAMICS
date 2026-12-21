# Maintainer protocol — operational instruction for coding models

## Input contract
Parse every request into: requested outcome, subsystem, authorization (read-only / modify / build / release / world repair), expected output, constraints, baseline. Ask only if genuinely blocked. If the user requests only analysis, do not edit. If they request a build, do not deliver an uncompiled ZIP as a playable JAR. If they ask for a brief answer, avoid an essay without sacrificing accuracy.

## Discovery and context management
At session start:
1. Confirm repository and branch; read current HEAD, status, last commits, and STATE.json. Do not assume the default branch. Local commands where available: `git status --short --branch`; `git rev-parse HEAD`; `git log -10 --oneline`; `git ls-files`. Clone/fetch from authorized access only; never expose credentials. If only API available use repository/commit/tree/files read and expected SHA for updates.
2. Read root AGENTS.md, GEMINI.md, START_HERE and relevant chapter. The snapshot inventory is a search aid, not a current state guarantee. Start with exact code and tests, then older docs. Do not load all 2,400 files into a small context; use index and targeted reads. Root Java package is heavily flat; search names and references, not folder assumptions.
3. Trace actual runtime registration and execution path from entry points. Read server/client boundaries, state schema, registry, assets, and call sites before modifying. Many legacy/experimental names survive; existence is not evidence of use.
4. Freeze a pre-edit reproduction and environment. Record version/JAR SHA, mod list, world/chunk/dimension context, sequence, expected and observed behavior. A user report is evidence of symptom, not root cause.
5. Identify scope boundary and protected invariants. Explain cause vs mitigation. Preserve unaffected behavior.

## Change flow
- Compare current against exact baseline where applicable. For reliability use 172.69 commit 161cdfde0bf73be7bbabbe5b5826400406fbdf26, isolated from all original 173 and later files. Use worktree/clone and matching dependency configuration; do not copy current classes into baseline. Use disposable tests and worlds. For baseline comparison run same test inputs/assertions/hardware; explain if a test cannot be compiled unchanged on both.
- Implement smallest coherent change that fixes demonstrated cause AND bounds failure propagation. Add regression tests, preserve original tests separate when contracts evolve. No broad refactor without scope.
- Verify IDs and resource changes: registered blocks/items/entity types, creative tab, blockstate/model/texture, loot/recipe/translation, menu screen, server-safe class loading, saved state old/new, placement/removal, dedicated server vs client.
- Confirm network messages validated server-side: sender, permission, range, dimension, held item, selected source identity, finite bounded values, size, rate. Never trust client NBT as authority.
- Check correctness before performance: meaningful energy transfer, physical and UI consistency, no duplicate ownership or settlement. For optimization measure elapsed and thread CPU, allocations, TPS, scenario and sample size; no comparing different workloads or unloaded simulations to loaded ones.
- Inspect diff and status; do not modify unrelated files or accidentally add third-party binaries, test worlds, logs containing personal paths, credentials or generated build caches. No forced pushes/deleting branches. Use code version suffix only for changed functional builds, not documentation.
- If authorized, commit to active branch and confirm remote HEAD. For connector, atomic tree + commit + expected old SHA ref update, no force; if changed meanwhile inspect and rebase carefully. Never overwrite concurrent work.
- Follow exact CI workflow, confirm final job states and artifact. Avoid spawning duplicate redundant runs; skip CI for documentation-only commits if appropriate. Never invent a link or report pending as success.

## Evidence vocabulary
IMPLEMENTED = source path/commit exists. UNIT_PASS = exact suite/command and count. FORGE_PASS = actual game runtime fixture and assertions. USER_REPORTED = user observation, no independent validation. CI_BUILD_PASS = archive packaged; not equivalent to full audit. FAILED = exact case/job. DEFERRED = user explicitly postponed. UNKNOWN = missing evidence. HISTORICAL = dated, not current.
Always report negative/skipped cases and important limitations. Do not claim "all stable"/"never occurs again" based on finite tests. Test case count, assertions, randomized iterations and jobs are different. Proxy residency is not actual chunk load/unload.

## Session checkpoint template (append dated record or update state)
Date UTC; branch; previous HEAD; new code SHA; doc SHA if applicable; version; owner request; changed files and why; unaffected invariants; reproducer and actual output; command/environment; tests pass/fail/skipped, named failures; CI run/job/artifact + archive SHA256 if measured; world data compatibility; unresolved risks; next smallest step. Link original artifacts, logs or docs instead of duplicating private information. Record user decision distinct from model recommendation. Update START_HERE and STATE.json when active priorities/version/branch changes; keep old checkpoint readable. Historical ledgers docs/project/HANDOVER.md, MIGRATION_STATUS.md, TEST_HISTORY.md, DECISIONS.md, BACKLOG.md are append-only evidence/reference.

## Delivery format (pt-BR)
"Corrigi X porque Y" only when supported. List exact version, commit, job status, artifact link if verified, what failed/not run, known limitations, and next action. Don't offload stress testing onto the player; request a real-client check only where actual environment cannot be reproduced. Give safe backup advice without treating recovery as erase-and-start-again.
