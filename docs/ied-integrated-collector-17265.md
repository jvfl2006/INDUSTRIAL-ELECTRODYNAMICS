# 172.65 — integrated industrial collector and multichannel ROR

Base: 172.63 (6aae0adc8339a8652f6f7ed320b138ec04d05f39), which already contains the 172.59 steam fix, 172.60 audit, 172.61 reload fix, and the 172.62/63 radio changes. The branch named 17264 points at an older ancestor, not a newer completed fix. Restore all collector source/asset changes from 172.58.1 (59598026d0e452d6a9e0ef666530dcafa67dc8f9), retaining both network registrations. No change to the native electrical solver, radio protocol, or Leviathan code.

## Regression gate
- One industrial collector BlockState and four named native ports, no split outlet/gallery assets.
- Collision-only entity, client picking, authenticated server packet, persistent cable endpoints, GUI routing, labeled model.
- Repeat the collector fixture, whole native test suite, HBM radio ABI check and final JAR inventory checks in one workflow.
- Version and artifact uniquely identify this combined branch. Do not branch later updates from the pre-integration branches.

## In-game acceptance remains mandatory
Creative and survival: place on each axis, walk against all sides, open GUI from each side with empty hand, connect A/B/C/N independently, confirm normal voltage/current measurements and native topology. Save/reload, break/replace, chunk boundary, multiplayer and shader tests. Confirm radio multiple channels and Leviathan reload/steam loop separately. CI cannot prove live collision or shader behavior. The single block doesn't reserve all neighboring voxels.
