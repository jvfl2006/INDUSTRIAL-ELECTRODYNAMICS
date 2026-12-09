package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Unpowered actual Forge fixture: four transverse faces on middle primary
 * sections, nested corners and three faces on ends. End ports remain clear. */
final class WindingGraphicalFixture {
    private WindingGraphicalFixture(){}
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException("winding graphical: "+reason);}
    private static void put(ServerLevel level,BlockPos pos,BlockState s){
        require(NativeLoadedWorld.loaded(level,pos)&&level.isEmptyBlock(pos)&&level.setBlock(pos,s,3),"place "+pos);
    }
    private static void extension(ServerLevel level,BlockPos parent,Direction side){
        put(level,parent.relative(side),LabRegistry.PARTS.get("uhv_winding_extension").get().defaultBlockState()
            .setValue(UhvCorePackBlock.FACING,side.getOpposite()));
    }
    static void place(ServerLevel level,BlockPos m){
        put(level,m,LabRegistry.HV_INDUSTRIAL_SUPERVISOR.get().defaultBlockState());
        for(int x=1;x<=5;x++)for(int y=0;y<=5;y++){
            if(x!=1&&x!=5&&y!=0&&y!=5)continue;
            boolean coil=y>0&&y<5;
            var block=coil?(x==1?LabRegistry.LINKED_PRIMARY.get():LabRegistry.LINKED_SECONDARY.get()):LabRegistry.PARTS.get("module_core_straight").get();
            var s=block.defaultBlockState();
            if(coil)s=s.setValue(CoilGeometry.AXIS_DIRECTION,Direction.UP).setValue(CoilGeometry.PORT_ROTATION,0)
                .setValue(CoilGeometry.START,y==1).setValue(CoilGeometry.END,y==4);
            put(level,m.offset(x,y,0),s);
        }
        put(level,m.offset(3,0,-1),LabRegistry.PARTS.get("uhv_core_pack").get().defaultBlockState().setValue(UhvCorePackBlock.FACING,Direction.SOUTH));
        for(int y=1;y<=4;y++){
            var p=m.offset(1,y,0);
            for(var side:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST})extension(level,p,side);
            if(y==2||y==3){
                extension(level,p,Direction.EAST);
                extension(level,p.west(),Direction.SOUTH);
                extension(level,p.west().south(),Direction.WEST);
            }
            var s=m.offset(5,y,0);
            for(var side:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST})extension(level,s,side);
        }
    }
    static void fullTurns(ServerLevel level,BlockPos m,EmbeddedPermanentGrid grid){
        var panel=grid.livePanel(grid.deviceAt(m.asLong()).orElseThrow());
        var c=new CompoundTag();
        for(var tag:panel.getList("coils",10)){
            var coil=(CompoundTag)tag;c.putInt(coil.getBoolean("secondary")?"s":"p",coil.getInt("capacity"));
        }
        require(c.getInt("p")>3200&&c.getInt("s")>3200,"volume capacity");
        require(NativeAuthorityRuntime.configureFamily(level,(IedDeviceBlockEntity)level.getBlockEntity(m),c),"supervisor full-turn edit");
    }
    static void camera(ServerLevel level,BlockPos m,int index){
        var p=level.players().get(0);p.getInventory().clearContent();
        p.getAbilities().flying=true;p.onUpdateAbilities();
        switch(index){
            case 0->p.teleportTo(level,m.getX()+3.5,m.getY()+2,m.getZ()+10.5,180,0);
            case 1->p.teleportTo(level,m.getX()+11.5,m.getY()+3,m.getZ()+10.5,142,4);
            default->p.teleportTo(level,m.getX()+3.5,m.getY()+2,m.getZ()-10.5,0,0);
        }
    }
}
