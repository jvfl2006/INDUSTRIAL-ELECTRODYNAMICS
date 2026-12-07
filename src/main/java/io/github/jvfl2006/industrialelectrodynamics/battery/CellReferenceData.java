package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Short educational provenance labels. A manufacturer datum, standards scope,
 * and certificate for a particular product are deliberately different claims. */
public record CellReferenceData(String form,String referenceEvidence,String standard,String certificateScope) {
    public static CellReferenceData of(BatteryChemistry c){
        return switch(c){
            case LI_ION -> new CellReferenceData("Cylindrical 21700","Samsung specification v0.2","IEC 62133-2 (portable lithium)","No independent certificate verified");
            case NMC -> new CellReferenceData("Prismatic","NGE manufacturer catalogue","IEC 62619 (industrial lithium)","No independent certificate verified");
            case LFP -> new CellReferenceData("Prismatic","EVE specification version B","IEC 62619:2017 / 2022 reference","2021 CB certificate JPTUV-120529, LF280K");
            case LTO -> new CellReferenceData("Prismatic","Toshiba SCiB 23Ah catalogue","IEC 62619 (industrial lithium)","Toshiba module-level standard listing");
            case NICD -> new CellReferenceData("Vented industrial NiCd","Saft SBM catalogue, 2024","IEC 60623 (vented NiCd)","No model-specific certificate verified");
            case NIMH -> new CellReferenceData("Cylindrical AA","Panasonic BK-3MCC datasheet","IEC 61951-2 (portable NiMH)","Manufacturer cycle-test standard only");
            case SODIUM_ION -> new CellReferenceData("Cylindrical 32140","HiNa test-data report, 2023","Sodium-ion: distinct standard scope","No independent certificate verified");
            default -> throw new IllegalArgumentException("Use lead battery reference");
        };
    }
}
