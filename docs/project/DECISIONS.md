# Decision record
1. Realism and education over generic FE-only simulation; FE interoperability remains a boundary.
2. HBM excluded initially; focus on PG/IE and native electricity.
3. User authorized GitHub development; preserve experimental versions and tested behavior.
4. Own API/solver/topology required due to chunk residency, long lines, physical cable control, numerical control and autonomy. License reviewed by owner for mathematical engine reuse; maintain attribution and verify actual license obligations before redistribution.
5. 129.3 official functional baseline; 129.14 implementation base; 130-native limited prototype; consolidation preserves full mod.
6. Automatic engine activation, no manual flags required for normal operation, no silent fallback; do not claim complete independence prematurely.
7. Lead-acid first complete chemistry before adding others; large industrial battery sizes; practical UI and measurement without unnecessary wear.
8. Physical consequences universal, not Tesla-only; floating single wire not automatically a shock.
9. Documentation is durable project memory; record uncertainties, failed tests and rationale, not just successes.

### Consolidated migration execution
Group by shared dependency boundaries and equipment families, with a single comparative regression checkpoint per coherent batch. User requests no early no-PG boot; retain mandatory dependency until the documented preflight gate. Track implementation, executed tests and actual gameplay separately. See MIGRATION_EXECUTION_PLAN.md; do not treat direct-reference count as functional completion.

### UHV laboratory geometry

The rated divider uses separated terminal bays and the existing game arc
model, as validated against the physical world in run 48202860819.
Existing compact dividers retain their state and solver behavior. The
wide-span lab source shares the programmable source's model, settings and
protection. See the [UHV expansion checkpoint](../uhv-expansion-checkpoint.md).
