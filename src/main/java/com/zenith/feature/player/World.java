package com.zenith.feature.player;

import com.zenith.cache.data.chunk.Chunk;
import com.zenith.cache.data.entity.Entity;
import com.zenith.cache.data.entity.EntityLiving;
import com.zenith.feature.player.tickable.block_entity.TickableBlockEntity;
import com.zenith.mc.biome.Biome;
import com.zenith.mc.biome.BiomeRegistry;
import com.zenith.mc.block.*;
import com.zenith.mc.block.properties.api.BlockStateProperties;
import com.zenith.mc.block.properties.api.Property;
import com.zenith.mc.dimension.DimensionData;
import com.zenith.mc.dimension.DimensionRegistry;
import com.zenith.util.math.MathHelper;
import com.zenith.util.math.MutableVec3d;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import it.unimi.dsi.fastutil.objects.ReferenceSets;
import lombok.experimental.UtilityClass;
import org.geysermc.mcprotocollib.protocol.data.game.chunk.ChunkSection;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static com.zenith.Globals.*;

@NullMarked
@UtilityClass
public class World {
    public @Nullable ChunkSection getChunkSection(final int x, final int y, final int z) {
        try {
            return CACHE.getChunkCache().getChunkSection(x, y, z);
        } catch (final Exception e) {
            CLIENT_LOG.error("error finding chunk section for pos: {}, {}, {}", x, y, z, e);
        }
        return null;
    }

    public @Nullable Chunk getChunk(final int chunkX, final int chunkZ) {
        return CACHE.getChunkCache().get(chunkX, chunkZ);
    }

    // falls back to overworld if current dimension is null
    public DimensionData getCurrentDimension() {
        DimensionData currentDimension = CACHE.getChunkCache().getCurrentDimension();
        if (currentDimension == null) return DimensionRegistry.OVERWORLD.get();
        return currentDimension;
    }

    public boolean isChunkLoadedBlockPos(final int blockX, final int blockZ) {
        return CACHE.getChunkCache().isChunkLoaded(blockX >> 4, blockZ >> 4);
    }

    public boolean isChunkLoadedChunkPos(final int chunkX, final int chunkZ) {
        return CACHE.getChunkCache().isChunkLoaded(chunkX, chunkZ);
    }

    public @Nullable Biome getBiome(final int x, final int y, final int z) {
        var section = getChunkSection(x, y, z);
        if (section == null) return null;
        var biomeData = section.getBiome(x & 15, y & 15, z & 15);
        return BiomeRegistry.REGISTRY.get(biomeData);
    }

    public int getSurfaceHeight(int x, int z) {
        var dimension = getCurrentDimension();
        if (!isChunkLoadedBlockPos(x, z)) {
            return dimension.buildHeight();
        }
        for (int y = dimension.buildHeight() - 1; y >= dimension.minY(); y--) {
            var b = getBlock(x, y, z);
            if (!b.isAir()) {
                return y + 1;
            }
        }
        return dimension.minY();
    }

    public boolean isInWorldBounds(final int x, final int y, final int z) {
        var dim = getCurrentDimension();
        if (y < dim.minY() || y > dim.buildHeight()) return false;
        return x >= -30_000_000 && x <= 30_000_000 && z >= -30_000_000 && z <= 30_000_000;
    }

    public int getBlockStateId(final BlockPos blockPos) {
        return getBlockStateId(blockPos.x(), blockPos.y(), blockPos.z());
    }

    public int getBlockStateId(final int x, final int y, final int z) {
        final ChunkSection chunk = getChunkSection(x, y, z);
        if (chunk == null) return 0;
        return chunk.getBlock(x & 15, y & 15, z & 15);
    }

    public BlockState getBlockState(final BlockPos blockPos) {
        return getBlockState(blockPos.x(), blockPos.y(), blockPos.z());
    }

    public BlockState getBlockState(final long blockPos) {
        return getBlockState(BlockPos.getX(blockPos), BlockPos.getY(blockPos), BlockPos.getZ(blockPos));
    }

    public BlockState getBlockState(final int x, final int y, final int z) {
        return new BlockState(getBlock(x, y, z), getBlockStateId(x, y, z), x, y, z);
    }

    public void setBlockState(final int x, final int y, final int z, final int blockStateId) {
        CACHE.getChunkCache().updateBlock(x, y, z, blockStateId);
    }

    public void setBlockState(final BlockState blockState) {
        setBlockState(blockState.x(), blockState.y(), blockState.z(), blockState.id());
    }

    public @Nullable TickableBlockEntity getTickableBlockEntity(final BlockPos blockPos) {
        return getTickableBlockEntity(blockPos.x(), blockPos.y(), blockPos.z());
    }

    public @Nullable TickableBlockEntity getTickableBlockEntity(final int x, final int y, final int z) {
        return CACHE.getChunkCache().getTickableBlockEntity(x, y, z);
    }

    public void setTickableBlockEntity(final TickableBlockEntity blockEntity) {
        CACHE.getChunkCache().setTickableBlockEntity(blockEntity);
    }

    public void removeTickableBlockEntity(final BlockPos blockPos) {
        removeTickableBlockEntity(blockPos.x(), blockPos.y(), blockPos.z());
    }

    public void removeTickableBlockEntity(final int x, final int y, final int z) {
        CACHE.getChunkCache().removeTickableBlockEntity(x, y, z);
    }

    /** Available properties: {@link BlockStateProperties} **/
    public @Nullable <T extends Comparable<T>> T getBlockStateProperty(int blockStateId, Property<T> property) {
        return getBlockStateProperty(getBlock(blockStateId), blockStateId, property);
    }

    /** Available properties: {@link BlockStateProperties} **/
    public @Nullable <T extends Comparable<T>> T getBlockStateProperty(Block block, int blockStateId, Property<T> property) {
        var stateDefinition = BlockStatePropertyRegistry.STATES.get(block.id());
        if (stateDefinition == null) return null;
        if (!stateDefinition.hasProperty(property)) return null;
        return stateDefinition.getValue(property, blockStateId - block.minStateId());
    }

    /** Available properties: {@link BlockStateProperties} **/
    public boolean hasBlockStateProperty(int blockStateId, Property<?> property) {
        return hasBlockStateProperty(getBlock(blockStateId), property);
    }

    /** Available properties: {@link BlockStateProperties} **/
    public boolean hasBlockStateProperty(Block block, Property<?> property) {
        return getBlockStateProperties(block).contains(property);
    }

    /** Available properties: {@link BlockStateProperties} **/
    public ReferenceSet<Property<?>> getBlockStateProperties(int blockStateId) {
        return getBlockStateProperties(getBlock(blockStateId));
    }

    /** Available properties: {@link BlockStateProperties} **/
    public ReferenceSet<Property<?>> getBlockStateProperties(Block block) {
        var stateDefinition = BlockStatePropertyRegistry.STATES.get(block.id());
        if (stateDefinition == null) return ReferenceSets.emptySet();
        return stateDefinition.getProperties();
    }

    public Block getBlock(final BlockPos blockPos) {
        return getBlock(blockPos.x(), blockPos.y(), blockPos.z());
    }

    public Block getBlock(final long blockPos) {
        return getBlock(BlockPos.getX(blockPos), BlockPos.getY(blockPos), BlockPos.getZ(blockPos));
    }

    public Block getBlock(final int x, final int y, final int z) {
        Block blockData = BLOCK_DATA.getBlockDataFromBlockStateId(getBlockStateId(x, y, z));
        if (blockData == null)
            return BlockRegistry.AIR;
        return blockData;
    }

    public Block getBlock(final int blockStateId) {
        Block blockData = BLOCK_DATA.getBlockDataFromBlockStateId(blockStateId);
        if (blockData == null)
            return BlockRegistry.AIR;
        return blockData;
    }

    public List<LocalizedCollisionBox> getIntersectingCollisionBoxes(final LocalizedCollisionBox cb) {
        final List<LocalizedCollisionBox> boundingBoxList = new ArrayList<>();
        getSolidBlockCollisionBoxes(cb, boundingBoxList);
        getEntityBlockCollisionBoxes(cb, boundingBoxList);
        return boundingBoxList;
    }

    public void getSolidBlockCollisionBoxes(final LocalizedCollisionBox cb, final List<LocalizedCollisionBox> results) {
        LongList blockPosList = getBlockPosLongListInCollisionBox(cb);
        for (int i = 0; i < blockPosList.size(); i++) {
            var blockPos = blockPosList.getLong(i);
            final BlockState blockState = getBlockState(blockPos);
            var collisionBoxes = blockState.getLocalizedCollisionBoxes();
            results.addAll(collisionBoxes);
        }
    }

    public void getEntityBlockCollisionBoxes(final LocalizedCollisionBox cb, final List<LocalizedCollisionBox> results) {
        getEntityCollisionBoxes(cb, results, entity -> {
            EntityType entityType = entity.getEntityType();
            if (!(isBoat(entityType) || entityType == EntityType.SHULKER))
                return false;
            if (entity.getPassengerIds().contains(CACHE.getPlayerCache().getThePlayer().getEntityId()))
                return false;
            return true;
        });
    }

    public boolean containsLiquid(final LocalizedCollisionBox cb) {
        var minX = MathHelper.floorI(cb.minX());
        var maxX = MathHelper.ceilI(cb.maxX());
        var minY = MathHelper.floorI(cb.minY());
        var maxY = MathHelper.ceilI(cb.maxY());
        var minZ = MathHelper.floorI(cb.minZ());
        var maxZ = MathHelper.ceilI(cb.maxZ());
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    if (getFluidState(getBlockStateId(x, y, z)) != null) return true;
                }
            }
        }
        return false;
    }

    public void getEntityCollisionBoxes(final LocalizedCollisionBox cb, final List<LocalizedCollisionBox> results, Predicate<Entity> filter) {
        for (var entity : CACHE.getEntityCache().getEntities().values()) {
            if (!filter.test(entity)) continue;
            var x = entity.getX();
            var y = entity.getY();
            var z = entity.getZ();
            var dimensions = entity.dimensions();
            double halfW = dimensions.getX() / 2.0;
            double minX = x - halfW;
            double minY = y;
            double minZ = z - halfW;
            double maxX = x + halfW;
            double maxY = y + dimensions.getY();
            double maxZ = z + halfW;
            if (cb.intersects(minX, maxX, minY, maxY, minZ, maxZ)) {
                results.add(new LocalizedCollisionBox(minX, maxX, minY, maxY, minZ, maxZ, x, y, z));
            }
        }
    }

    public boolean isBoat(EntityType entityType) {
        return entityType.name().contains("_BOAT") || entityType.name().contains("_RAFT");
    }

    @Deprecated
    public boolean isWater(Block block) {
        return block == BlockRegistry.WATER
            || block == BlockRegistry.BUBBLE_COLUMN;
    }

    public boolean isWater(int blockStateId) {
        var fluidState = getFluidState(blockStateId);
        if (fluidState == null) return false;
        return fluidState.water();
    }

    @Deprecated
    public boolean isFluid(Block block) {
        return isWater(block) || block == BlockRegistry.LAVA;
    }

    public boolean isFluid(int blockStateId) {
        return getFluidState(blockStateId) != null;
    }

    public @Nullable FluidState getFluidState(int blockStateId) {
        return BLOCK_DATA.getFluidState(blockStateId);
    }

    public LongList getBlockPosLongListInCollisionBox(final LocalizedCollisionBox cb) {
        int minX = MathHelper.floorI(cb.minX()) - 1;
        int maxX = MathHelper.ceilI(cb.maxX()) + 1;
        int minY = MathHelper.floorI(cb.minY()) - 1;
        int maxY = MathHelper.ceilI(cb.maxY()) + 1;
        int minZ = MathHelper.floorI(cb.minZ()) - 1;
        int maxZ = MathHelper.ceilI(cb.maxZ()) + 1;
        final LongArrayList blockPosList = new LongArrayList((maxX - minX) * (maxY - minY) * (maxZ - minZ));
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    blockPosList.add(BlockPos.asLong(x, y, z));
                }
            }
        }
        return blockPosList;
    }

    public LongList getBlockPosLongListInCollisionBoxInside(final LocalizedCollisionBox cb) {
        int minX = MathHelper.floorI(cb.minX());
        int maxX = MathHelper.ceilI(cb.maxX());
        int minY = MathHelper.floorI(cb.minY());
        int maxY = MathHelper.ceilI(cb.maxY());
        int minZ = MathHelper.floorI(cb.minZ());
        int maxZ = MathHelper.ceilI(cb.maxZ());
        final LongArrayList blockPosList = new LongArrayList((maxX - minX) * (maxY - minY) * (maxZ - minZ));
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    blockPosList.add(BlockPos.asLong(x, y, z));
                }
            }
        }
        return blockPosList;
    }

    public List<BlockState> getCollidingBlockStates(final LocalizedCollisionBox cb) {
        final List<BlockState> blockStates = new ArrayList<>(4);
        LongList blockPosList = getBlockPosLongListInCollisionBox(cb);
        for (int i = 0; i < blockPosList.size(); i++) {
            var blockPos = blockPosList.getLong(i);
            var blockState = getBlockState(blockPos);
            if (blockState.block().isAir()) continue; // air
            List<LocalizedCollisionBox> blockStateCBs = blockState.getLocalizedCollisionBoxes();
            for (int j = 0; j < blockStateCBs.size(); j++) {
                if (blockStateCBs.get(j).intersects(cb)) {
                    blockStates.add(blockState);
                    break;
                }
            }
        }
        return blockStates;
    }

    /**
     * with collision box intersect check
      */
    public List<BlockState> getCollidingBlockStatesInside(final LocalizedCollisionBox cb) {
        final List<BlockState> blockStates = new ArrayList<>(4);
        LongList blockPosList = getBlockPosLongListInCollisionBoxInside(cb);
        for (int i = 0; i < blockPosList.size(); i++) {
            var blockPos = blockPosList.getLong(i);
            var blockState = getBlockState(blockPos);
            if (blockState.block().isAir()) continue; // air
            var blockStateCbs = blockState.getLocalizedCollisionBoxes();
            for (int j = 0; j < blockStateCbs.size(); j++) {
                if (blockStateCbs.get(j).intersects(cb)) {
                    blockStates.add(blockState);
                    break;
                }
            }
        }
        return blockStates;
    }

    /**
     * no collision box clip check
     */
    public List<BlockState> getBlockStatesInside(final LocalizedCollisionBox cb) {
        final List<BlockState> blockStates = new ArrayList<>(4);
        LongList blockPosList = getBlockPosLongListInCollisionBoxInside(cb);
        for (int i = 0; i < blockPosList.size(); i++) {
            var blockPos = blockPosList.getLong(i);
            var blockState = getBlockState(blockPos);
            if (blockState.block().isAir()) continue; // air
            blockStates.add(blockState);
        }
        return blockStates;
    }

    public boolean isSpaceEmpty(final LocalizedCollisionBox cb) {
        LongList blockPosList = getBlockPosLongListInCollisionBox(cb);
        for (int i = 0; i < blockPosList.size(); i++) {
            var blockPos = blockPosList.getLong(i);
            var blockStateCBs = getBlockState(blockPos).getLocalizedCollisionBoxes();
            for (int j = 0; j < blockStateCBs.size(); j++) {
                if (blockStateCBs.get(j).intersects(cb)) return false;
            }
        }
        return true;
    }

    public Optional<BlockPos> findSupportingBlockPos(final LocalizedCollisionBox cb) {
        BlockPos supportingBlock = null;
        double dist = Double.MAX_VALUE;
        LongList blockPosList = getBlockPosLongListInCollisionBox(cb);
        for (int i = 0; i < blockPosList.size(); i++) {
            var blockPos2 = blockPosList.getLong(i);
            var blockState = getBlockState(blockPos2);
            var x = blockState.x();
            var y = blockState.y();
            var z = blockState.z();
            var blockStateCBs = getBlockState(blockPos2).getLocalizedCollisionBoxes();
            for (int j = 0; j < blockStateCBs.size(); j++) {
                if (blockStateCBs.get(j).intersects(cb)) {
                    final double curDist = MathHelper.distanceSq3d(x + 0.5, y + 0.5, z + 0.5, cb.x(), cb.y(), cb.z());
                    if (curDist < dist || curDist == dist && (supportingBlock == null || BlockPos.compare(supportingBlock.x(), supportingBlock.y(), supportingBlock.z(), x, y, z) < 0)) {
                        supportingBlock = new BlockPos(x, y, z);
                        dist = curDist;
                    }
                    break;
                }
            }
        }
        return Optional.ofNullable(supportingBlock);
    }

    public MutableVec3d getFluidFlow(int x, int y, int z) {
        return getFluidFlow(x, y, z, getFluidState(x, y, z));
    }

    public MutableVec3d getFluidFlow(BlockState state) {
        return getFluidFlow(state.x(), state.y(), state.z(), getFluidState(state.id()));
    }

    public MutableVec3d getFluidFlow(int blockX, int blockY, int blockZ, @Nullable FluidState fluidState) {
        if (fluidState == null) return new MutableVec3d(0, 0, 0);
        // Flow uses each cell's own height, even when the same fluid is stacked above it.
        float fluidHeight = fluidState.amount() / 9.0F;
        if (fluidHeight == 0) return new MutableVec3d(0, 0, 0);
        double flowX = 0;
        double flowZ = 0;
        for (var dir : Direction.HORIZONTALS) {
            int x = blockX + dir.x();
            int y = blockY;
            int z = blockZ + dir.z();
            var adjacentBlockstateId = getBlockStateId(x, y, z);
            FluidState adjacentFluidState = getFluidState(adjacentBlockstateId);
            if (affectsFlow(fluidState, adjacentFluidState)) {
                float fluidHDiffMult = 0.0F;
                float offsetFluidHeight = adjacentFluidState == null ? 0 : adjacentFluidState.amount() / 9.0F;
                if (offsetFluidHeight == 0) {
                    if (!getBlock(adjacentBlockstateId).blockTags().contains(BlockTags.BLOCKS_FLUID_FLOW)) {
                        FluidState adjacentBelowFluidState = getFluidState(getBlockStateId(x, y - 1, z));
                        if (affectsFlow(fluidState, adjacentBelowFluidState)) {
                            offsetFluidHeight = adjacentBelowFluidState == null ? 0 : adjacentBelowFluidState.amount() / 9.0F;
                            if (offsetFluidHeight > 0) {
                                fluidHDiffMult = fluidHeight - (offsetFluidHeight - 0.8888889F);
                            }
                        }
                    }
                } else if (offsetFluidHeight > 0) {
                    fluidHDiffMult = fluidHeight - offsetFluidHeight;
                }

                if (fluidHDiffMult != 0) {
                    flowX += (float) dir.x() * fluidHDiffMult;
                    flowZ += (float) dir.z() * fluidHDiffMult;
                }
            }
        }
        var flowVec = new MutableVec3d(flowX, 0, flowZ);

        if (fluidState.falling()) {
            for (var dir : Direction.HORIZONTALS) {
                var blockState = getBlockState(blockX + dir.x(), blockY, blockZ + dir.z());
                var blockStateAbove = getBlockState(blockX + dir.x(), blockY + 1, blockZ + dir.z());
                if (blockState.isSolidBlock() || blockStateAbove.isSolidBlock()) {
                    flowVec.normalize();
                    flowVec.add(0, -6, 0);
                    break;
                }
            }
        }
        flowVec.normalize();
        return flowVec;
    }

    public boolean blocksMotion(Block block) {
        return block != BlockRegistry.COBWEB && block != BlockRegistry.BAMBOO_SAPLING && block.solidBlock();
    }

    public boolean hasFullBottomFace(int x, int y, int z) {
        for (var box : getBlockState(x, y, z).getCollisionBoxes()) {
            if (box.minY() == 0 && box.minX() == 0 && box.maxX() == 1 && box.minZ() == 0 && box.maxZ() == 1) {
                return true;
            }
        }
        return false;
    }

    public float getFluidHeight(final @Nullable FluidState fluidState, int x, int y, int z) {
        if (fluidState == null) return 0;
        var above = getFluidState(x, y + 1, z);
        if (above != null && above.water() == fluidState.water()) return 1.0F;
        return fluidState.amount() / 9.0F;
    }

    public boolean affectsFlow(FluidState inType, @Nullable FluidState fluidState) {
        if (fluidState == null) return true;
        if (inType.water() && fluidState.water()) return true;
        if (inType.lava() && fluidState.lava()) return true;
        return false;
    }

    public @Nullable FluidState getFluidState(final int x, final int y, final int z) {
        return getFluidState(getBlockStateId(x, y, z));
    }

    public boolean onClimbable(EntityLiving entity) {
        Block inBlock = getBlock(MathHelper.floorI(entity.getX()), MathHelper.floorI(entity.getY()), MathHelper.floorI(entity.getZ()));
        if (inBlock.blockTags().contains(BlockTags.CLIMBABLE)) {
            return true;
        } else if (inBlock.blockTags().contains(BlockTags.TRAPDOORS)) {
            Block belowBlock = getBlock(MathHelper.floorI(entity.getX()), MathHelper.floorI(entity.getY()) - 1, MathHelper.floorI(entity.getZ()));
            if (belowBlock.blockTags().contains(BlockTags.CLIMBABLE)) {
                return true;
            }
        }
        return false;
    }

    public Position blockInteractionCenter(int x, int y, int z) {
        var blockState = getBlockState(x, y, z);
        var cbs = blockState.getLocalizedInteractionBoxes();
        if (cbs.isEmpty()) {
            return new Position(x + 0.5, y + 0.5, z + 0.5);
        }
        double avgX = 0;
        double avgY = 0;
        double avgZ = 0;
        for (var cb : cbs) {
            avgX += cb.centerX();
            avgY += cb.centerY();
            avgZ += cb.centerZ();
        }
        avgX /= cbs.size();
        avgY /= cbs.size();
        avgZ /= cbs.size();
        return new Position(avgX, avgY, avgZ);
    }

    public double getCurrentPlayerX() {
        return MathHelper.round(CACHE.getPlayerCache().getX(), 5);
    }

    public double getCurrentPlayerY() {
        return MathHelper.round(CACHE.getPlayerCache().getY(), 5);
    }

    public double getCurrentPlayerZ() {
        return MathHelper.round(CACHE.getPlayerCache().getZ(), 5);
    }
}
