"""Audit all catalog item descriptions, names, category colors and language coverage."""
import json, pathlib, re
root=pathlib.Path(__file__).resolve().parents[1]
ns="industrialelectrodynamics"
java=root/f"src/main/java/io/github/jvfl2006/{ns}"
source=(java/"CreativeCatalog.java").read_text()
items=[]
for line in source.splitlines():
    if line.strip().startswith('family("'):
        items.extend(re.findall(r'"([^"]+)"',line)[1:])
assert len(items)==len(set(items)), "Duplicate creative assignment"
for locale in ("en_us","pt_br"):
    data=json.loads((root/f"src/main/resources/assets/{ns}/lang/{locale}.json").read_text())
    for id_ in items:
        for kind in ("item","block"):
            assert data.get(f"{kind}.{ns}.{id_}"),(locale,id_,kind)
        assert len(data.get(f"ied.catalog.{id_}.description",""))>=20,(locale,id_,"description")
    for section in re.findall(r'\b[A-Z_]+\("([^"]+)", "[^"]+", 0x[0-9a-fA-F]+\)',source):
        assert data.get(f"itemGroup.{ns}.{section}"),(locale,section)
    tooltips=(java/"ItemCatalogTooltips.java").read_text()
    for k in re.findall(r'line\(out,"([a-z_]+)"',tooltips):
        assert data.get("ied.catalog."+k),(locale,k)
print(f"Catalog: {len(items)} items, complete bilingual names and descriptions.")
