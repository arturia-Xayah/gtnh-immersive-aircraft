package ia.independent.server;

import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderFlat;

/** Dedicated empty dimension, never the user's overworld. */
public final class TestWorldProvider extends WorldProvider {
    @Override protected void registerWorldChunkManager() {
        this.worldChunkMgr=new WorldChunkManagerHell(BiomeGenBase.plains,0.5F);
        this.hasNoSky=false;
    }
    @Override public IChunkProvider createChunkGenerator() {
        // MC 1.7.10 flat format: version 2, a single air layer, plains, no features.
        return new ChunkProviderFlat(worldObj,17L,false,"2;0;1;");
    }
    @Override public String getDimensionName() {return "IA independent server tests";}
    @Override public String getSaveFolder() {return "IA-INDEPENDENT-TESTS-"+dimensionId;}
    @Override public boolean canRespawnHere() {return false;}
    @Override public boolean canCoordinateBeSpawn(int x,int z) {return false;}
}
