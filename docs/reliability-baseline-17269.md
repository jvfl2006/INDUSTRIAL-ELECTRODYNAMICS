# Original 172.69 reliability baseline

Production snapshot: 161cdfde0bf73be7bbabbe5b5826400406fbdf26. Only the external JUnit harness and CI workflow were added; the production-tree equality check passed. No 173 production source, assets, or libraries were imported. No JAR was edited or packaged. Tests compile the original source, not byte-for-byte execute the archived JAR.

Evidence: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50516994086
Historical comparison: https://github.com/jvfl2006/INDUSTRIAL-ELECTRODYNAMICS/actions/runs/50514758489

The exact same 15 applicable fault observations returned the same outcomes and independent energy measurements as 173.fodase.2; 9 UNSAFE and 6 SAFE. Two old 173 DC-DC variants are N/A (not present in 172.69); counting those as safe would be misleading.

| Case | 172.69 | 173.fodase.2 |
|---|---|---|
| 01 unregistered type | SAFE | SAFE |
| 01 DC-DC COMPACT | N/A | UNSAFE |
| 01 DC-DC INDUSTRIAL | N/A | UNSAFE |
| 02 panel | UNSAFE | UNSAFE |
| 03 server publication | UNSAFE | UNSAFE |
| 04 numerical fault | UNSAFE | UNSAFE |
| 05 join | UNSAFE | UNSAFE |
| 06 unexpected worker | UNSAFE | UNSAFE |
| 07 bounded worker stall | UNSAFE | UNSAFE |
| 08 saturated mailbox | SAFE | SAFE |
| 09 removal pending | SAFE | SAFE |
| 10 component lease lifecycle | SAFE | SAFE |
| 11 component cable transactions | SAFE | SAFE |
| 12 malformed footprint parser | SAFE | SAFE |
| 13 FE mismatch | UNSAFE | UNSAFE |
| 14 invalid checkpoint | UNSAFE | UNSAFE |
| 15 persisted failure | UNSAFE | UNSAFE |

Case 16: identical 64-island workload (128 devices, 128 cables, 128 substeps, 20 samples): 172.69 median 9.689ms, p95 16.885ms, max 18.841ms; AC/DC energy test passed. Earlier 172.69 run median 14.382ms; 173.fodase.2 median 10.243ms. Separate virtual runners vary, so no performance ranking follows.

Actual Forge lifecycle job used the correct expected disposable world name and started successfully, but stopped at NativeFreshAuthorityFixture.java:147 with NoSuchElementException when looking up the newly placed modular controller (grid.deviceAt returned empty). No later unload/merge/multiblock milestones were reached; those full game scenarios are inconclusive. This is an additional observed integration-fixture failure, not classified as global quarantine or a matched fault-matrix defect. Previous 173 real-world lifecycle run timed out without fixture milestones because the configured name did not match the fixture guard. No client GPU test was performed. Do not interpret component tests as full gameplay acceptance.
