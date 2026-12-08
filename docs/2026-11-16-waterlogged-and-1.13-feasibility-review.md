# Waterlogged and 1.13 Feasibility Review

Date: 2026-11-16

Updated the analysis document at `C:/Users/57052/Downloads/Waterlogged 水浸机制分析：兜底方案与 1.13 路线评估.md` and completed the API rendering gap.

The Waterlogged section now reflects the current code for contained-fluid writes, host snapshots, chunk load restoration, fluid type fallback, client replay, and the separate API surface. It distinguishes implemented source paths from behaviors that still need fresh in-game lifecycle verification. It also calls out that sequential writes across the host state and two side tables are not a transactional atomic update.

The 1.13-format section is now an investigation plan rather than a recommendation. Inspection of the cached Outlands 2026.11.14 mapped sources confirms its runtime `BlockStateContainer` uses palette plus `BitArray` and palette-based packet serialization, while `getDataForNBT` / `setDataFromNBT` and `AnvilChunkLoader` still translate sections to legacy `Blocks`, `Data`, and optional `Add` arrays. The report lists the runtime storage, NBT, network, migration, ecosystem compatibility, performance, and test questions required before deciding whether a prototype is viable.

Added `WaterloggedApi.extendedProperties()` and `getExtendedState(...)`, with provider defaults for compatibility and runtime forwarding to the existing implementation. Bumped `API_VERSION` to `1.2.0` and the project/artifact version to `0.1.2-beta`; updated API integration documentation.

Verification: reviewed the API/provider, `WaterloggedBlockApi`, `WorldMixin`, `BlockStateContainerMixin`, and `FFDStoredFluidStates` source, plus Outlands 2026.11.14 mapped source for `BlockStateContainer`, `ExtendedBlockStorage`, and `AnvilChunkLoader`. `gradlew.bat :api:compileJava compileJava --rerun-tasks --console=plain` and `gradlew.bat :api:build --console=plain` passed; the latter produced the `0.1.2-beta` remapped jar. No `runClient` lifecycle test was performed; gameplay acceptance remains pending.

REID conclusion: these API rendering forwarders do not modify chunk serialization. If Outlands later owns a 1.13-style palette NBT format, Waterlogged should integrate with that loader rather than add competing section NBT transforms; its fluid level/type side-state still needs a defined migration and authority policy.
