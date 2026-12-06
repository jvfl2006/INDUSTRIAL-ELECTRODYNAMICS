# Batch E1 independent runtime audit

Baseline: 0c6837e7efb76dcf2658e37e4c62167c893729d8 (D accepted).
This isolated branch is intentionally not a release. D and original branches are untouched.
The opt-in build removes PG from the development runtime, uses PG only as a transitional compiler/test oracle, packages the pinned EJML 0.44.0 libraries, and strips PG dependency metadata and legacy mixins from generated audit resources only. The existing disposable native fresh/restart fixtures assert PG is absent from the Forge mod list. The static gate lists remaining bytecode and data dependencies and fails until they are gone. No JAR is published by this workflow.
Remaining gates: resolve linkage and source/data references, remove compile/test PG dependency or isolate comparative tests, validate packaged reobfuscated artifact in actual Forge without PG, normal-world native activation (including integrated server), all existing test identities, client interaction and visual parity. Do not use this audit branch in user worlds.
