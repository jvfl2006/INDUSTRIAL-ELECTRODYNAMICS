package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.client.model.data.ModelData;
import java.util.function.Function;

/** Dedicated servers retain the empty provider. Installed only by client model code. */
public final class LeviathanTerrainData {
 private LeviathanTerrainData(){}
 public static volatile Function<BlockEntity,ModelData> provider=e->ModelData.EMPTY;
 public static ModelData get(BlockEntity entity){return provider.apply(entity);}
}
