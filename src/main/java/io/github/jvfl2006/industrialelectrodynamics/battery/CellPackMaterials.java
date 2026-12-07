package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Manufactured cells are distinct material units; a casing cannot generate energy or
 * synthesize cells. Quantities are gameplay bundles, not fabrication instructions. */
public record CellPackMaterials(int cells,int copperBundles,int insulationBundles,int supportBundles) {
    public CellPackMaterials {
        if(cells<0||copperBundles<0||insulationBundles<0||supportBundles<0)throw new IllegalArgumentException("Negative material stock");
    }
    public static CellPackMaterials requirements(CellPackDesign d){
        var p=d.compile();var s=CellPackDesign.cellSize(d.chemistry());
        double area=2*(s.x()*s.y()+s.x()*s.z()+s.y()*s.z())*p.cells();
        return new CellPackMaterials(p.cells(),(int)Math.ceil(p.copperKg()/10),
            (int)Math.ceil(area/5),(int)Math.ceil((double)p.cells()*s.x()*s.z()/2));
    }
    public CellPackMaterials consume(CellPackMaterials n){
        if(cells<n.cells||copperBundles<n.copperBundles||insulationBundles<n.insulationBundles||supportBundles<n.supportBundles)
            throw new IllegalArgumentException("Insufficient cell pack materials");
        return new CellPackMaterials(cells-n.cells,copperBundles-n.copperBundles,insulationBundles-n.insulationBundles,supportBundles-n.supportBundles);
    }
}
