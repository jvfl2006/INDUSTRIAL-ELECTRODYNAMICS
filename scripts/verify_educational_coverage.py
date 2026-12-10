"""Validate authored education and generated handbook art; rendering requires client testing."""
import json,re,pathlib,sys,zipfile
root=pathlib.Path(__file__).resolve().parents[1]
ns="industrialelectrodynamics"
a=root/"src/main/resources/assets"/ns
j=root/"src/main/java/io/github/jvfl2006"/ns
lines=(j/"CreativeCatalog.java").read_text().splitlines()
ids=[x for l in lines if l.strip().startswith('family("') for x in re.findall(r'"([^"]+)"',l)[1:]]
assert len(ids)==len(set(ids)), "duplicate catalog ID"
manifest=json.loads((root/"gradle/educational_guide_manifest.json").read_text())
assert set(manifest)=={x for x in ids if not x.startswith("handbook_")}
books=[x for x in ids if x.startswith("handbook_")]
assert len(books)==10
def no_duplicates(pairs):
    result={}
    for key,value in pairs:
        assert key not in result, ("duplicate translation",key)
        result[key]=value
    return result
locales={}
for locale in ("en_us","pt_br"):
    d=json.loads((a/f"lang/{locale}.json").read_text(),object_pairs_hook=no_duplicates)
    locales[locale]=d
    assert d.get("ied.education.operation"), (locale,"operation heading")
    for id_ in ids:
        assert d.get("item."+ns+"."+id_), (locale,id_,"name")
        assert d.get("ied.catalog."+id_+".description"),(locale,id_,"summary")
    for id_,key in manifest.items():
        for field in ("purpose","operation","install","configure","principle","caution"):
            assert isinstance(d.get(key+field),str) and len(d[key+field])>12,(locale,id_,field)
    for book in books:
        key="ied.handbook."+book.removeprefix("handbook_")+"."
        for i in range(13):assert d.get(key+str(i)),(locale,book,i)
assert set(locales["en_us"])==set(locales["pt_br"]), ("language key disparity",set(locales["en_us"])^set(locales["pt_br"]))
if len(sys.argv)>1:
    with zipfile.ZipFile(sys.argv[1]) as z:
        for book in books:
            assert z.read("assets/"+ns+"/textures/item/handbook/"+book.removeprefix("handbook_")+".png")[:8]==b"\x89PNG\r\n\x1a\n"
            assert z.read("assets/"+ns+"/models/item/"+book+".json")
print(f"{len(ids)} catalog IDs, {len(manifest)} equipment guides, {len(books)} localized handbooks with 13 chapters each verified.")
