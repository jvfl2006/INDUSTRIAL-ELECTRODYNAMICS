# Integração Universal Linking Tool ↔ HBM ROR / RBMK (`rbmk-ror.1`)

**Versão:** `0.5.0-alpha.8-integrated-collector-ror.173-renewed.2-candidate.6.1-ror-registry.1-linktool.2-multipanel.1-linktool.3-hbm-native.1-modular.2-rbmk-ror.1`
**Base:** `dev/ied-173-renewed-2` (`f75dcdd0274590ff3ad4239f15f566d344ab7a50`)
**Referência de bytecode HBM:** `hbm_m-0.3.0-beta.2+1.20.1-forge.jar` (SHA-256 `3f0c77f4881ed842ad286b8ead890e908b98ea3d54d6d816c993192a48c47543`) e `hbm_m-0.3.0-beta.3+1.20.1-forge.jar` (SHA-256 `c594bfeff50f96e455732810e99c4e479b5e1fcb33480a3209f61a5499be1384`).

## 1. Diagnóstico das causas raiz corrigidas

1. **Erro `"No compatible telemetry source here"` em colunas RBMK e multiblocos:**
   - Colunas RBMK possuem `RBMKColumnFillerBlock` (sem `BlockEntity`) acima da base (`RBMKColumnBlockEntity`), e multiblocos HBM possuem partes `IMultiblockPart` apontando para `getControllerPos()`.
   - `HbmTargetResolver` agora resolve `RBMKColumnFillerBlock.findBase(...)`, `IMultiblockPart.getControllerPos()` e `IRORInfo.resolve(...)` para a `BlockPos` canônica do `BlockEntity` alvo, sem force-load de chunks.
2. **Colunas RBMK sem `IRORValueProvider` nativo:**
   - `IcsHbmRbmkTelemetry` foi expandido para ler com segurança campos públicos verificados de todas as colunas `RBMKColumnBlockEntity` (`rbmk_heat`, `rbmk_max_heat`, `rbmk_heat_pct`, `rbmk_lid`, `rbmk_reasim_water`, `rbmk_reasim_steam`) e métricas específicas de `RBMKControl*`, `RBMKBoiler`, `RBMKCooler`, `RBMKOutgasser`, `RBMKAutoloader`, `RBMKCraneConsole`, `RBMKPanel` e `MachineRbmkConsoleBlockEntity`.
3. **Ausência de controle remoto (`IRORInteractive` / `FUN:`):**
   - `IcsRorControl` descobre e executa funções `FUN:` de qualquer `IRORInteractive` (HBM e IED nativo), além de comandos seguros do `MachineRbmkConsoleBlockEntity` (`rbmk_az5`, `rbmk_rods_all`), bloqueando `selfdestruct`.
   - `UniversalLinkChannels` persiste canais de controle virtuais (`controls` em `ied_universal_link_v1`, retrocompatível com saves antigos) com aliases reservados `iedc.<hash24>`.
   - `HbmVirtualRttyMixin` intercepta `RTTYNetwork.broadcast(...)` apenas para `iedc.*`.
   - `HbmNativePanelLink.bindControl(...)` vincula `RBMKKeyPadBlockEntity` (4 botões), `RBMKLeverBlockEntity` (2 alavancas) e `RadioTorchSenderBlockEntity` (1 slot) diretamente a canais de controle virtuais sem tochas transmissoras físicas.
   - `ModularPanel` / `PanelLayout` / `PanelWire` permitem vincular widgets `BUTTON` e `LEVER` a canais de controle virtuais (`Source.IED`) ou RTTY nativo (`Source.HBM`).

## 2. Inventário de componentes RBMK (HBM 0.3.0-beta.2 / beta.3)

| Componente HBM | Classe BlockEntity | Leituras (`VAL:` / RBMK / Capability) | Controles (`FUN:` / Console) | Limitações da API HBM |
|---|---|---|---|---|
| Fuel Rod (`rbmk_element*`) | `RBMKRodBlockEntity` | `VAL:columnheat`, `rodheat`, `depletion`, `xenon`, `fastflux`, `slowflux`, `flux` + `rbmk_heat`, `rbmk_max_heat`, `rbmk_heat_pct`, `rbmk_lid`, `rbmk_reasim_water`, `rbmk_reasim_steam` | Nenhum | Valores `VAL:` inteiros no HBM |
| Manual Control Rod (`rbmk_control*`) | `RBMKControlManualBlockEntity` | `VAL:extraction` + `rbmk_heat`, `rbmk_max_heat`, `rbmk_heat_pct`, `rbmk_target_level`, `rbmk_power`, `rbmk_has_power`, `rbmk_lid` | `FUN:setrods!percent` (0–100), `FUN:extendrods!percent` (-100..100) | `setrods` aceita inteiro 0..100 |
| Auto Control Rod (`rbmk_control*auto`) | `RBMKControlAutoBlockEntity` | `VAL:extraction` + `rbmk_heat`, `rbmk_max_heat`, `rbmk_heat_pct`, `rbmk_target_level`, `rbmk_power`, `rbmk_has_power` | Nenhum (automático pelo HBM) | Sem `IRORInteractive` |
| Steam Boiler (`rbmk_boiler`) | `RBMKBoilerBlockEntity` | `VAL:feed`, `steam`, `consumption` + `rbmk_heat`, `rbmk_steam_grade`, `rbmk_steam_output`, `FLUID_HANDLER` | Nenhum | Grau de vapor somente leitura |
| Heater (`rbmk_heater`) | `RBMKHeaterBlockEntity` | `VAL:in`, `out` + `rbmk_heat`, `rbmk_max_heat`, `FLUID_HANDLER` | Nenhum | Sem `IRORInteractive` |
| Cooler (`rbmk_cooler`) | `RBMKCoolerBlockEntity` | `rbmk_heat`, `rbmk_max_heat`, `rbmk_cooled`, `FLUID_HANDLER` | Nenhum | Sem `IRORValueProvider` nativo |
| Outgasser (`rbmk_outgasser`) | `RBMKOutgasserBlockEntity` | `rbmk_heat`, `rbmk_progress`, `rbmk_used_flux`, `FLUID_HANDLER`, `ITEM_HANDLER` | Nenhum | Sem `IRORValueProvider` nativo |
| Storage / Autoloader | `RBMKStorageBlockEntity` / `RBMKAutoloaderBlockEntity` | `rbmk_heat`, `rbmk_has_fuel`, `rbmk_has_space`, `rbmk_cycle`, `ITEM_HANDLER` | Nenhum | Sem `IRORInteractive` |
| Absorber / Moderator / Reflector / Blank | `RBMK*BlockEntity` | `rbmk_heat`, `rbmk_max_heat`, `rbmk_heat_pct`, `rbmk_lid`, `rbmk_reasim_water`, `rbmk_reasim_steam` | Nenhum | Colunas passivas |
| Crane Console (`rbmk_crane_console`) | `RBMKCraneConsoleBlockEntity` | `rbmk_crane_ready`, `rbmk_crane_loaded`, `rbmk_crane_progress`, `rbmk_loaded_heat`, `rbmk_loaded_enrichment` | Nenhum via ROR | Controle manual pela GUI/teclado do HBM |
| RBMK Console (`rbmk_console`) | `MachineRbmkConsoleBlockEntity` | `hbm_console_columns`, `control_rods`, `overheat`, `max_heat`, `mean_heat`, `flux` | `rbmk_az5`, `rbmk_rods_all!percent` | Requer `reactorOrigin` vinculado |
| RBMK Terminal (`rbmk_terminal`) | `RBMKTerminalBlockEntity` | — | `FUN:clear`, `write!text`, `set<line#>!text`, `submit!command` | Sem leitura numérica |
| Painéis Nativos (`rbmk_gauge`, `graph`, `numitron`, `indicator`, `key_pad`, `lever`) | `RBMK*BlockEntity` | `button_1..4` (KeyPad), `lever_1..2` (Lever) | Bind de leitura (`iedv.*`) e controle (`iedc.*`) direto pela Universal Linking Tool | `rbmk_display` (mapa 15×15) continua usando `RBMKToolItem` |

## 3. Validação e limitações

- **Testes unitários e de integração executados (Gradle + JUnit 5):**
  - `HbmVirtualChannelIdTest`, `IcsRorControlTest`, `UniversalLinkChannelsTest`, `IcsSignalBusTest`, `IcsRorSamplesTest`, `IedRorBridgeTest`, `PanelLayoutTest`, `PanelWallTest`, `CreativeCatalogTest`, `RorMultiStateTest`.
  - Regressão do solver elétrico: `DcDcSaveRescueTest`, `Renewed5MixedRecoveryTest`, `NativeSaveRecordRecoveryTest`, `EmbeddedPermanentGridTest.remoteElectrodesCompleteFiniteEarthReturnAndRestore`.
  - Guarda de pré-lançamento: `scripts/verify_hbm_mixin_prelaunch.py`.
- **Não executado neste ambiente:** Cliente gráfico do Minecraft e servidor dedicado Forge rodando `hbm_m-0.3.0-beta.2`/`beta.3` em tempo real (requer validação final em jogo).
