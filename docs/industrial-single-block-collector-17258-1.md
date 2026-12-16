# Industrial AC collector 172.58: SINGLE native block

## Unambiguous contract

One item `generator_ac_pickup_star_industrial` places ONE `GeneratorElectricalBlock.AcPickup` into ONE Minecraft voxel and creates ONE existing AC_STAR native solver device. The 5m wide, 4m high, 3m deep **visible** structure is rendered by the ONE block entity with an enlarged baked static model. The four remote gallery outlets, cabinet bases, positional installation mini-game and their model/item/loot assets are removed entirely from this branch.

The four A/B/C/N terminal boxes are non-null members of the master terminal collection. No remote topology, proxy source or device connector is created. Terminal centres are 1.25m apart, at approximately y=3.72m. When the shaft axis is X, width is along Z; when shaft axis is Z or Y, width is along X. Top-level geometry and collision outline reflect the enlarged model.

Because Minecraft's ordinary block clipping may ignore geometry far outside an anchor voxel, holding an IED cable triggers an additional client-side ray/AABB pick on the four physically distant lugs at click time. If aimed at a bushing, the ordinary block hit is redirected to the REAL master position with the physical hit location. The unchanged server-side cable selection and `NativeTerminalResolver` verify the native device, actual terminal, position, reach, permission, and persistent electrical identity.

Static body uses one baked model per block entity (221 boxes). The existing AC ring rotor remains animated. Original AC pickups and worlds are not rewritten.

## Technical limitations that MUST be tested before production sign-off

* Forge CI validates build, four built-in terminals, native topology and resource JSON, NOT visual quality in a live client.
* Render checks with Oculus/Embeddium/Complementary Reimagined, correct frustum culling and performance.
* Clicking A/B/C/N outside the anchor voxel in survival and creative on a multiplayer server. Confirm the client->server `BlockHitResult` is accepted by Forge, and A/B/C/N can each connect and measure correctly.
* Save/reload, break/replace, axis X/Y/Z, world chunk borders and collisions with other placed blocks.
* A single placed BlockState does NOT reserve the full visual 5x4x3 volume in Minecraft's world block grid. Neighbouring blocks might still be placed within visual bounds. A robust occupied-volume guard may be necessary to prevent visual interpenetration without spawning a multiblock.

Do not label this a field-validated production model until the above tests pass.

## 172.58.1: functionality recovery and permanent phase identification
- Real front AND rear engraved A/B/C/N plaques beneath the four high-voltage bushings, with physically raised legible lettering. The model now has 317 box elements.
- Custom right-click ray picking in the client for the one 5x4x3 cabinet: empty hand hits its external body to open the same seven-tab GUI; a native IED cable spool ray hit on a specific lug identifies the specific phase.
- A dedicated C2S Forge packet carries the master BlockPos, phase and clicked point. The server validates master registration, line-of-sight, viewing direction, reach <=8 blocks, phase contact geometry, building permissions and item type; then reuses NativeCablePlacement.useResolved and the existing authoritative grid. This avoids relying on a vanilla out-of-voxel BlockHitResult packet.
- A non-placeable, invisible automatically managed **collision entity**, belonging to that single collector BlockState, covers its 5x4x3 envelope, because Forge vanilla does not fully collide with an out-of-voxel Block#getShape. This is not a second world block, not a new inventory item, not an independent electrical node and has no renderer. It is restored automatically on block load via the block entity tick and discarded when master is gone.
- A formal Forge JAR build and simulator tests still do NOT replace a real client/game test. Collision against players and mobs, multiplayer interaction under latency and shader performance remain unverified in game. Keep the older 172.58 archive for rollback.
