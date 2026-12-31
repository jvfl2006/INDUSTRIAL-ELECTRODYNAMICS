package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraftforge.registries.RegistryObject;
import io.github.jvfl2006.industrialelectrodynamics.ics.UniversalLinkChannels;
import static io.github.jvfl2006.industrialelectrodynamics.PanelLayout.*;

final class ModularPanel extends Block implements EntityBlock {
    static final String ID="modular_panel";
    static final RegistryObject<ModularPanel> BLOCK=LabRegistry.BLOCKS.register(ID,ModularPanel::new);
    static final RegistryObject<Item> ITEM=LabRegistry.ITEMS.register(ID,()->new BlockItem(BLOCK.get(),new Item.Properties()));
    static final RegistryObject<BlockEntityType<Tile>> TYPE=LabRegistry.ENTITIES.register(ID,
        ()->BlockEntityType.Builder.of(Tile::new,BLOCK.get()).build(null));
    static void init(){PanelWire.init();}
    private ModularPanel(){
        super(BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.METAL));
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.FACING,Direction.NORTH));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.FACING);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(BlockStateProperties.FACING,c.getClickedFace());
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Tile(p,s);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){
        if(l.isClientSide||t!=TYPE.get())return null;
        return (level,pos,state,entity)->{if(entity instanceof Tile tile)PanelWire.sample((ServerLevel)level,tile);};
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState s,LivingEntity by,ItemStack stack){
        if(!level.isClientSide&&by instanceof Player player&&level.getBlockEntity(pos) instanceof Tile tile){
            tile.owner=player.getUUID();tile.setChanged();
        }
    }
    static Direction right(Direction face){
        return face.getAxis().isVertical()?Direction.EAST:face.getClockWise().getOpposite();
    }
    static Direction down(Direction face){
        return face==Direction.UP?Direction.SOUTH:face==Direction.DOWN?Direction.NORTH:Direction.DOWN;
    }
    static int target(Tile tile,BlockHitResult hit){
        var face=tile.getBlockState().getValue(BlockStateProperties.FACING);
        if(hit.getDirection()!=face)return -1;
        Vec3 d=hit.getLocation().subtract(Vec3.atCenterOf(tile.getBlockPos()));
        return tile.layout.hit(16+32*d.dot(Vec3.atLowerCornerOf(right(face).getNormal())),
                               16+32*d.dot(Vec3.atLowerCornerOf(down(face).getNormal())));
    }
    @Override public InteractionResult use(BlockState s,Level l,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(l.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer sp)||!(l.getBlockEntity(pos) instanceof Tile tile)||!tile.allowed(sp))
            return InteractionResult.FAIL;
        if(player.getItemInHand(hand).getItem() instanceof ReactorMasterKeyItem){
            if(tile.interlockPos!=null){
                tile.interlockPos=null;
                sp.displayClientMessage(Component.literal("ModularPanel Interlock: OFF"),true);
            }else{
                var ms=StartupSequencer.findNearbyMasters(sp.serverLevel(),pos,32);
                if(ms.isEmpty()){
                    sp.displayClientMessage(Component.literal("Nenhum Console Mestre próximo encontrado"),true);
                }else{
                    tile.interlockPos=ms.get(0);
                    sp.displayClientMessage(Component.literal("ModularPanel Interlock: ON ("+tile.interlockPos.toShortString()+")"),true);
                }
            }
            tile.setChanged();
            l.playSound(null,pos,net.minecraft.sounds.SoundEvents.LEVER_CLICK,net.minecraft.sounds.SoundSource.BLOCKS,.4f,1.1f);
            return InteractionResult.CONSUME;
        }
        int i=target(tile,hit);
        if(!player.isShiftKeyDown()&&i>=0&&tile.layout.widgets().get(i).control()){
            if(tile.interlockPos!=null){
                var il=StartupSequencer.checkInterlock(sp.serverLevel(),tile.interlockPos);
                if(!il.released()&&!KeypadSecurity.isUnsafeTestActive(sp.serverLevel(),pos,tile.interlockPos)){
                    l.playSound(null,pos,net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(),net.minecraft.sounds.SoundSource.BLOCKS,.7f,.6f);
                    sp.displayClientMessage(Component.literal("INTERLOCK BLOQUEADO: "+il.blocker()),true);
                    return InteractionResult.CONSUME;
                }
            }
            Widget w=tile.layout.widgets().get(i);
            boolean active=true;
            if(w.kind()==Kind.BUTTON)tile.until.put(w.id(),l.getGameTime()+6);
            else {active=tile.levers.add(w.id());if(!active)tile.levers.remove(w.id());tile.setChanged();}
            if(w.source()==Source.IED&&!w.channel().isEmpty()){
                UUID who=tile.owner!=null?tile.owner:sp.getUUID();
                var res=UniversalLinkChannels.get(sp.serverLevel()).dispatchControl(sp.serverLevel(),who,w.channel(),active?"1":"0");
                if(!res.ok())sp.displayClientMessage(Component.literal(res.message()),true);
            }else if(w.source()==Source.DEVICE&&!w.channel().isEmpty()){
                String dev=PanelLayout.resolveDevice(tile.layout.device(),w.channel());
                String cmd=PanelLayout.resolveMetric(w.channel());
                if(!dev.isEmpty()&&!cmd.isEmpty()){
                    UUID who=tile.owner!=null?tile.owner:sp.getUUID();
                    var res=UniversalLinkChannels.get(sp.serverLevel()).dispatchDeviceControl(sp.serverLevel(),who,dev,cmd,active?"1":"0");
                    if(!res.ok())sp.displayClientMessage(Component.literal(res.message()),true);
                }
            }else if(w.source()==Source.HBM&&!w.channel().isEmpty()&&net.minecraftforge.fml.ModList.get().isLoaded("hbm_m")){
                try{
                    Class<?> net=Class.forName("com.hbm_m.blockentity.network.radio.RTTYNetwork",false,ModularPanel.class.getClassLoader());
                    net.getMethod("broadcast",Level.class,String.class,Object.class).invoke(null,l,w.channel(),active?"1":"0");
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            }
            PanelWire.sampleNow(sp.serverLevel(),tile);
            l.playSound(null,pos,net.minecraft.sounds.SoundEvents.LEVER_CLICK,net.minecraft.sounds.SoundSource.BLOCKS,.35f,.95f);
        }else{
            var ed=KeypadSecurity.canEdit(sp.serverLevel(),pos);
            if(!ed.allowed()){
                l.playSound(null,pos,net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value(),net.minecraft.sounds.SoundSource.BLOCKS,.7f,.6f);
                sp.displayClientMessage(Component.literal(ed.reason()),true);
                return InteractionResult.CONSUME;
            }
            PanelWire.open(sp,tile);
        }
        return InteractionResult.CONSUME;
    }
    static final class Tile extends BlockEntity {
        PanelLayout layout=PanelLayout.initial();
        UUID identity=UUID.randomUUID(), owner;
        BlockPos interlockPos;
        long revision;
        byte[] unsupported;
        final Set<UUID> levers=new HashSet<>();
        final Map<UUID,Long> until=new HashMap<>();
        double[] values=new double[0], prior=new double[0];
        long lastFrame=Long.MIN_VALUE;
        final Map<Integer,ArrayDeque<Double>> traces=new HashMap<>();
        Tile(BlockPos p,BlockState s){super(TYPE.get(),p,s);}
        boolean allowed(ServerPlayer p){
            return unsupported==null&&p.serverLevel()==level&&!p.isSpectator()&&p.getAbilities().mayBuild&&
                p.distanceToSqr(Vec3.atCenterOf(worldPosition))<=64&&p.serverLevel().mayInteract(p,worldPosition)&&
                (owner==null||owner.equals(p.getUUID())||p.hasPermissions(2));
        }
        boolean commit(ServerPlayer p,UUID expected,long rev,PanelLayout next){
            if(!allowed(p)||!identity.equals(expected)||revision!=rev)return false;
            UUID who=owner==null?p.getUUID():owner;
            var ledger=UniversalLinkChannels.get(p.serverLevel());
            if(!next.device().isEmpty()&&ledger.ownedDevice(who,next.device())==null)return false;
            for(var w:next.widgets()){
                if(w.source()==Source.IED){
                    boolean valid=w.control()?ledger.ownedControl(who,w.channel())!=null:ledger.ownedEntry(who,w.channel())!=null;
                    if(!valid)return false;
                }else if(w.source()==Source.DEVICE){
                    String dev=PanelLayout.resolveDevice(next.device(),w.channel());
                    if(dev.isEmpty()||ledger.ownedDevice(who,dev)==null)return false;
                }
            }
            owner=who;layout=next;revision++;until.clear();
            levers.removeIf(id->next.widgets().stream().noneMatch(w->w.kind()==Kind.LEVER&&w.id().equals(id)));
            reset();setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
            return true;
        }
        void reset(){values=new double[0];prior=new double[0];lastFrame=Long.MIN_VALUE;traces.clear();}
        private void writeView(CompoundTag tag){
            tag.putUUID("PanelId",identity);tag.putLong("Revision",revision);
            tag.putByteArray("Layout",unsupported==null?layout.encode():unsupported);
        }
        @Override public CompoundTag getUpdateTag(){var tag=new CompoundTag();writeView(tag);return tag;}
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
        @Override protected void saveAdditional(CompoundTag tag){
            super.saveAdditional(tag);writeView(tag);if(owner!=null)tag.putUUID("Owner",owner);
            if(interlockPos!=null)tag.putLong("InterlockPos",interlockPos.asLong());
            for(UUID id:levers)tag.putBoolean("Switch_"+id,true);
        }
        @Override public void load(CompoundTag tag){
            super.load(tag);reset();levers.clear();until.clear();
            if(tag.hasUUID("PanelId"))identity=tag.getUUID("PanelId");
            owner=tag.hasUUID("Owner")?tag.getUUID("Owner"):null;revision=tag.getLong("Revision");
            interlockPos=tag.contains("InterlockPos")?BlockPos.of(tag.getLong("InterlockPos")):null;
            byte[] bytes=tag.getByteArray("Layout");
            try{layout=PanelLayout.decode(bytes);unsupported=null;}
            catch(IllegalArgumentException bad){unsupported=bytes;layout=new PanelLayout("LAYOUT ?",1,List.of());return;}
            for(var w:layout.widgets())if(w.kind()==Kind.LEVER&&tag.getBoolean("Switch_"+w.id()))levers.add(w.id());
        }
    }
}
