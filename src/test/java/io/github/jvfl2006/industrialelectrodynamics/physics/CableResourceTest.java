package io.github.jvfl2006.industrialelectrodynamics.physics;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Keep the compatibility registry and the authoritative IED profile consistent. */
class CableResourceTest {
    private JsonObject json(String path)throws Exception{
        try(var stream=getClass().getClassLoader().getResourceAsStream(path)){
            assertNotNull(stream,path);
            try(var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)){
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }
    @Test void everyProfileHasMatchingWireDataAndItemModel()throws Exception{
        for(var p:CableProfile.values()){
            var j=json("data/industrialelectrodynamics/powergrid/wire_types/"+p.id+".json");
            double items=j.get("itemsPerMeter").getAsDouble();
            assertTrue(items>0,p.id);
            assertEquals(p.resistance(1,20),j.get("resistancePerItem").getAsDouble()*items,1e-9,p.id);
            assertEquals(p.thermalCapacity(1),j.get("thermalMass").getAsDouble()*items,1e-6,p.id);
            assertEquals(p.nominalAmps,j.get("maximumCurrent").getAsDouble(),0,p.id);
            assertEquals(p.maxSpan,j.get("maximumLength").getAsDouble(),0,p.id);
            assertEquals(p.insulated,j.get("insulated").getAsBoolean(),p.id);
            var model=json("assets/industrialelectrodynamics/models/item/"+p.id+".json");
            String parent=model.get("parent").getAsString().split(":")[1];
            json("assets/industrialelectrodynamics/models/"+parent+".json");
        }
    }
}
