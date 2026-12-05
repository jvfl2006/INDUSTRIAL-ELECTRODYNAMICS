"""Structural regression against the owner's last pre-migration baseline.
This does not establish gameplay/electrical parity. Intentional asset or registry
changes must update the recorded baseline exceptions, not silently skip checks."""
import argparse
import json
from collections import Counter
import pathlib
import subprocess
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
BASE = "f4672ab62da3ae3c7b5cd8a9f94511d7bb1c0b5c"
PKG = "io/github/jvfl2006/industrialelectrodynamics/"
parser = argparse.ArgumentParser()
parser.add_argument("jar", type=pathlib.Path)
parser.add_argument("--require-no-pg", action="store_true")
args = parser.parse_args()

subprocess.run(["git", "-C", str(ROOT), "diff", "--exit-code", BASE, "HEAD", "--",
                "src/main/resources/assets", "src/main/resources/data"], check=True)
# Exact allowlist for the registry factory/identity substitutions. All
# remaining registrations, item IDs, menu ordering and geometry stay unchanged.
registry_path = "src/main/java/" + PKG + "LabRegistry.java"
original = subprocess.check_output(["git", "-C", str(ROOT), "show", BASE + ":" + registry_path]).decode()
expected = original
for before, after in [["()->new org.patryk3211.powergrid.electricity.wire.WireItem(new Item.Properties())","()->IedCableItemFactories.legacy(new Item.Properties(),id)"],["()->new IndustrialCableItem(new Item.Properties(),profile)","()->IedCableItemFactories.industrial(new Item.Properties(),profile)"],["      if(s.getItem() instanceof IndustrialCableItem)return true;","      for(var profile:io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.values()){var item=GRID_ITEMS.get(profile.id);if(item.isPresent()&&s.is(item.get()))return true;}"],["public static final RegistryObject<ProgrammableSourceBlock> SOURCE = BLOCKS.register(\"programmable_source\",\n            () -> new ProgrammableSourceBlock(BlockBehaviour.Properties.of().strength(2).noOcclusion()));","public static final RegistryObject<IedDeviceBlock> SOURCE = BLOCKS.register(\"programmable_source\",\n            () -> SourceViewFactory.block(BlockBehaviour.Properties.of().strength(2).noOcclusion()));"],["public static final RegistryObject<BlockEntityType<ProgrammableSourceEntity>> SOURCE_ENTITY = ENTITIES.register(\"programmable_source\",\n            () -> BlockEntityType.Builder.of(ProgrammableSourceEntity::new, SOURCE.get()).build(null));","public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> SOURCE_ENTITY = ENTITIES.register(\"programmable_source\",\n            () -> BlockEntityType.Builder.of(SourceViewFactory::entity, SOURCE.get()).build(null));"],["RegistryObject<LargeEquipmentSection>> LARGE_SECTIONS","RegistryObject<IedLargeEquipmentSection>> LARGE_SECTIONS"],["()->LargeEquipmentSection.create(BlockBehaviour.Properties.of().strength(4).noOcclusion().noLootTable(),k)","()->IedLargeEquipmentSection.createRegistered(BlockBehaviour.Properties.of().strength(4).noOcclusion().noLootTable(),k)"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["public static final RegistryObject<LeadChargerBlock> LEAD_CHARGER=BLOCKS.register(\"lead_acid_charger\",()->new LeadChargerBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion()));","public static final RegistryObject<IedDeviceBlock> LEAD_CHARGER=BLOCKS.register(\"lead_acid_charger\",()->LeadChargerViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion()));"],["public static final RegistryObject<BlockEntityType<LeadChargerEntity>> LEAD_CHARGER_ENTITY=ENTITIES.register(\"lead_acid_charger\",()->BlockEntityType.Builder.of(LeadChargerEntity::new,LEAD_CHARGER.get()).build(null));","public static final RegistryObject<BlockEntityType<IedDeviceBlockEntity>> LEAD_CHARGER_ENTITY=ENTITIES.register(\"lead_acid_charger\",()->BlockEntityType.Builder.of(LeadChargerViewFactory::entity,LEAD_CHARGER.get()).build(null));"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["java.util.Map<LabKind, RegistryObject<LabDeviceBlock>> DEVICES","java.util.Map<LabKind, RegistryObject<IedDeviceBlock>> DEVICES"],["kind.resistive()?new ResistorBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion().lightLevel(s->s.getValue(ResistorBlock.HOT)?7:0),kind):kind.leadBattery()?new BatteryCaseBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),kind):new LabDeviceBlock(BlockBehaviour.Properties.of().strength(2).noOcclusion(), kind)","LabDeviceViewFactory.block(kind)"],["RegistryObject<BlockEntityType<LabDeviceEntity>> DEVICE_ENTITY = ENTITIES.register(\"laboratory_device\",\n            () -> BlockEntityType.Builder.of(LabDeviceEntity::new,","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> DEVICE_ENTITY = ENTITIES.register(\"laboratory_device\",\n            () -> BlockEntityType.Builder.of(LabDeviceViewFactory::entity,"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["RegistryObject<PhaseBlock>> PHASE","RegistryObject<IedDeviceBlock>> PHASE"],["new PhaseBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),k)","CabinetViewFactory.block(k,BlockBehaviour.Properties.of().strength(4).noOcclusion())"],["RegistryObject<BlockEntityType<PhaseEntity>> PHASE_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> PHASE_ENTITY"],["BlockEntityType.Builder.of(PhaseEntity::new,PHASE","BlockEntityType.Builder.of(CabinetViewFactory::phaseEntity,PHASE"],["RegistryObject<ConverterBlock>> CONVERTERS","RegistryObject<IedDeviceBlock>> CONVERTERS"],["new ConverterBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),k)","CabinetViewFactory.block(k,BlockBehaviour.Properties.of().strength(4).noOcclusion())"],["RegistryObject<BlockEntityType<ConverterEntity>> CONVERTER_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> CONVERTER_ENTITY"],["BlockEntityType.Builder.of(ConverterEntity::new,CONVERTERS","BlockEntityType.Builder.of(CabinetViewFactory::converterEntity,CONVERTERS"],["RegistryObject<ProtectionBlock>> PROTECTIONS","RegistryObject<IedDeviceBlock>> PROTECTIONS"],["new ProtectionBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),k)","CabinetViewFactory.block(k,BlockBehaviour.Properties.of().strength(3).noOcclusion())"],["RegistryObject<BlockEntityType<ProtectionEntity>> PROTECTION_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> PROTECTION_ENTITY"],["BlockEntityType.Builder.of(ProtectionEntity::new,PROTECTIONS","BlockEntityType.Builder.of(CabinetViewFactory::protectionEntity,PROTECTIONS"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["RegistryObject<GridBlock>> GRID","RegistryObject<IedDeviceBlock>> GRID"],["new GridBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion(),k)","GridViewFactory.block(BlockBehaviour.Properties.of().strength(4).noOcclusion(),k)"],["RegistryObject<BlockEntityType<GridEntity>> GRID_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> GRID_ENTITY"],["BlockEntityType.Builder.of(GridEntity::new,GRID.values()","BlockEntityType.Builder.of(GridViewFactory::entity,GRID.values()"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["RegistryObject<TransformerBlock> TRANSFORMER","RegistryObject<IedDeviceBlock> TRANSFORMER"],["RegistryObject<TransformerBlock> CONTROLLER","RegistryObject<IedDeviceBlock> CONTROLLER"],["new TransformerBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(), false)","TransformerViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion(), false)"],["new TransformerBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(), true)","TransformerViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion(), true)"],["RegistryObject<BlockEntityType<TransformerEntity>> TRANSFORMER_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> TRANSFORMER_ENTITY"],["BlockEntityType.Builder.of(TransformerEntity::new, TRANSFORMER.get()","BlockEntityType.Builder.of(TransformerViewFactory::entity, TRANSFORMER.get()"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["RegistryObject<TeslaBlock> TESLA","RegistryObject<IedDeviceBlock> TESLA"],["new TeslaBlock(BlockBehaviour.Properties.of().strength(4).noOcclusion())","TeslaViewFactory.block(BlockBehaviour.Properties.of().strength(4).noOcclusion())"],["RegistryObject<BlockEntityType<TeslaEntity>> TESLA_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> TESLA_ENTITY"],["BlockEntityType.Builder.of(TeslaEntity::new,TESLA.get())","BlockEntityType.Builder.of(TeslaViewFactory::entity,TESLA.get())"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["new TransformerConductorBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id.equals(\"module_bushing\"))","TransformerConductorViewFactory.block(BlockBehaviour.Properties.of().strength(3).noOcclusion(),id.equals(\"module_bushing\"))"],["RegistryObject<BlockEntityType<TransformerConductorEntity>> TRANSFORMER_CONDUCTOR_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> TRANSFORMER_CONDUCTOR_ENTITY"],["BlockEntityType.Builder.of(TransformerConductorEntity::new,","BlockEntityType.Builder.of(TransformerConductorViewFactory::entity,"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
for before, after in [["RegistryObject<LinkedCoilBlock> LINKED_PRIMARY","RegistryObject<IedDeviceBlock> LINKED_PRIMARY"],["RegistryObject<LinkedCoilBlock> LINKED_SECONDARY","RegistryObject<IedDeviceBlock> LINKED_SECONDARY"],["new LinkedCoilBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),false)","WindingViewFactory.coil(BlockBehaviour.Properties.of().strength(3).noOcclusion(),false)"],["new LinkedCoilBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion(),true)","WindingViewFactory.coil(BlockBehaviour.Properties.of().strength(3).noOcclusion(),true)"],["RegistryObject<SupervisorBlock> SUPERVISOR","RegistryObject<IedDeviceBlock> SUPERVISOR"],["new SupervisorBlock(BlockBehaviour.Properties.of().strength(3).noOcclusion())","WindingViewFactory.supervisor(BlockBehaviour.Properties.of().strength(3).noOcclusion())"],["RegistryObject<BlockEntityType<LinkedCoilEntity>> COIL_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> COIL_ENTITY"],["BlockEntityType.Builder.of(LinkedCoilEntity::new,","BlockEntityType.Builder.of(WindingViewFactory::coilEntity,"],["RegistryObject<BlockEntityType<SupervisorEntity>> SUPERVISOR_ENTITY","RegistryObject<BlockEntityType<IedDeviceBlockEntity>> SUPERVISOR_ENTITY"],["BlockEntityType.Builder.of(SupervisorEntity::new,","BlockEntityType.Builder.of(WindingViewFactory::supervisorEntity,"]]:
    assert expected.count(before) == 1, before
    expected = expected.replace(before, after)
before = "            GRID_ITEMS.put(profile.id,ITEMS.register(profile.id,()->IedCableItemFactories.industrial(new Item.Properties(),profile)));"
assert expected.count(before)==1
expected=expected.replace(before,"            if(!profile.legacy())GRID_ITEMS.put(profile.id,ITEMS.register(profile.id,()->IedCableItemFactories.industrial(new Item.Properties(),profile)));")
assert (ROOT / registry_path).read_text() == expected, "unapproved LabRegistry delta"
print("129.3 structural parity: tracked assets/data unchanged; only exact approved registry factory substitutions.")
with zipfile.ZipFile(args.jar) as jar:
    names = jar.namelist()
    classes = sorted(n for n in names if n.startswith(PKG) and n.endswith(".class"))
    legacy = [n for n in classes if b"org/patryk3211/powergrid" in jar.read(n)]
    for required in ("IedElectricBlock", "IedHorizontalElectricBlock", "IedElectricBlockEntity",
                     "EmbeddedPermanentGrid", "PhysicalCableSnapshot"):
        assert PKG + required + ".class" in names, required
    print(f"IED classes with direct PG bytecode references: {len(legacy)}/{len(classes)}")
    for name in legacy:
        print("PG reference:", name)
    # Track shared migration workstreams, not misleading percentages of features.
    plan = json.loads((ROOT / "docs/project/PG_DEPENDENCY_INVENTORY.json").read_text())
    groups = {}
    for batch in plan["batches"]:
        for root in batch["roots"]:
            assert root not in groups, f"duplicate migration root: {root}"
            groups[root] = batch["id"]
    def source_root(name):
        return name[len(PKG):-len(".class")].split("$", 1)[0]
    counts = Counter(groups.get(source_root(name), "UNCLASSIFIED") for name in legacy)
    for batch in plan["batches"]:
        print(f'Migration batch {batch["id"]}: {counts[batch["id"]]} direct references '
              f'(snapshot: {len(batch["baseline_classes"])}) — {batch["title"]}')
    print(f'Unclassified PG references: {counts["UNCLASSIFIED"]}')
    for name in legacy:
        if source_root(name) not in groups:
            print("UNCLASSIFIED PG reference:", name)
    # Report new dependencies explicitly; do not weaken the existing strict no-PG gate.
    assert sum(counts.values()) == len(legacy)
    metadata = jar.read("META-INF/mods.toml").decode()
    if args.require_no_pg:
        assert not legacy, "remaining direct PG class references"
        import tomllib
        parsed = tomllib.loads(metadata)
        for dependencies in parsed.get("dependencies", {}).values():
            for dependency in dependencies:
                assert dependency.get("modId") != "powergrid" or not dependency.get("mandatory", True), "PG still mandatory"
        print("Static no-PG gate passed; actual Forge startup still required.")
    else:
        print("PG dependency audit only; no independence or live regression certification.")
