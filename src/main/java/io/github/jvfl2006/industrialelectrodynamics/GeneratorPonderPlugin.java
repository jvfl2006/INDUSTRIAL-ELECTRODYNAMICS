package io.github.jvfl2006.industrialelectrodynamics;
import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
/** Native illustrative scene; no live electrical network is created in Ponder. */
final class GeneratorPonderPlugin implements PonderPlugin{
    static void registerOptional(){net.createmod.ponder.foundation.PonderIndex.addPlugin(new GeneratorPonderPlugin());}
    @Override public String getModId(){return IndustrialElectrodynamics.MOD_ID;}
    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> h){
        for(String id:new String[]{"generator_clutch","generator_heavy_clutch","generator_induction_rotor","generator_large_induction_rotor","generator_commutator","generator_vertical_commutator","generator_winding","generator_copper_coil","generator_rheostat","generator_carbon_pile_coil","generator_carbon_pile","generator_housing","vertical_generator_housing","generator_device_connector"})
            h.addStoryBoard(new ResourceLocation(getModId(),id),"generator/native_assembly",GeneratorPonderPlugin::assembly);
    }
    @Override public void registerTags(PonderTagRegistrationHelper<ResourceLocation> h){}
    @Override public void registerSharedText(SharedTextRegistrationHelper h){}
    private static void assembly(SceneBuilder scene,SceneBuildingUtil u){
        scene.title("ied_native_generator","Modular DC generator");scene.configureBasePlate(0,0,5);scene.showBasePlate();
        scene.world().showSection(u.select().fromTo(0,1,2,3,1,2),Direction.DOWN);scene.idle(15);
        scene.overlay().showText(85).text("Connect a native shaft or a Create kinetic adapter to the clutch. The rotor transmits mechanical torque to the commutator.").pointAt(u.vector().topOf(1,1,2)).placeNearTarget().attachKeyFrame();scene.idle(95);
        scene.world().showSection(u.select().position(2,2,2),Direction.DOWN);scene.world().showSection(u.select().position(2,1,1),Direction.SOUTH);scene.idle(10);
        scene.overlay().showText(100).text("Excitation windings must face the rotor magnetically. Connected sections form one series circuit.").pointAt(u.vector().topOf(2,2,2)).placeNearTarget().attachKeyFrame();scene.idle(110);
        scene.overlay().showText(90).text("Build a winding between two parallel native shafts. Attach a Generator Device Connector with normal right click for A and sneak-right-click for B. Connect DC between A and B.").pointAt(u.vector().topOf(2,1,1)).placeNearTarget();scene.idle(120);
        scene.overlay().showText(90).text("Measure the commutator output with IED instruments. Load current produces reaction torque on the shaft.").pointAt(u.vector().topOf(3,1,2)).placeNearTarget();scene.idle(100);
        scene.world().showSection(u.select().fromTo(1,1,4,3,2,4),Direction.DOWN);scene.idle(10);
        scene.overlay().showText(100).text("The rheostat adjusts excitation. A carbon-pile regulator uses a sensing coil and stack of carbon sections.").pointAt(u.vector().topOf(3,2,4)).placeNearTarget().attachKeyFrame();scene.idle(110);scene.markAsFinished();
    }
}
