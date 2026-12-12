package com.zenith.mc;

import com.zenith.feature.player.World;
import com.zenith.mc.block.*;
import com.zenith.mc.block.properties.SlabType;
import com.zenith.mc.block.properties.api.BlockStateProperties;
import com.zenith.mc.block.properties.api.Property;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BlockStatePropertiesTest {
    @Test
    void generatedLiquidLevelsDistinguishSourcesAndFallingFluids() {
        for (var block : new Block[]{BlockRegistry.WATER, BlockRegistry.LAVA}) {
            var water = block == BlockRegistry.WATER;
            var first = block.minStateId();
            assertEquals(new FluidState(water, true, 8, false), World.getFluidState(first));
            assertEquals(new FluidState(water, false, 7, false), World.getFluidState(first + 1));
            assertEquals(new FluidState(water, false, 8, true), World.getFluidState(first + 8));
        }
    }

    @Test
    void generatedPistonReactionsMatchVanilla() {
        assertEquals(PushReaction.NORMAL, BlockRegistry.STONE.pushReaction());
        assertEquals(PushReaction.BLOCK, BlockRegistry.OBSIDIAN.pushReaction());
        assertEquals(PushReaction.DESTROY, BlockRegistry.OAK_SAPLING.pushReaction());
        assertEquals(PushReaction.PUSH_ONLY, BlockRegistry.WHITE_GLAZED_TERRACOTTA.pushReaction());
    }

    @Test
    void jukeboxHasPlaylistMode() {
        var definition = BlockStatePropertyRegistry.STATES.get(BlockRegistry.JUKEBOX.id());
        assertTrue(definition.hasProperty(BlockStateProperties.PLAYLIST_MODE));
        assertEquals(4, definition.getStates().size());
    }

    @Test
    public void testMangrovePropaguleProperties() {
        var stateDefinition = BlockStatePropertyRegistry.STATES.get(BlockRegistry.MANGROVE_PROPAGULE.id());
        assertNotNull(stateDefinition);
        var state = stateDefinition.getStates().get(14);
        assertNotNull(state);
        assertEquals(1, state.get(BlockStateProperties.AGE_4));
        assertEquals(false, state.get(BlockStateProperties.HANGING));
        assertEquals(1, state.get(BlockStateProperties.STAGE));
        assertEquals(true, state.get(BlockStateProperties.WATERLOGGED));
    }

    @Test
    public void testRedstoneTorchBlockProperties() {
        var stateDefinition = BlockStatePropertyRegistry.STATES.get(BlockRegistry.DEEPSLATE_REDSTONE_ORE.id());
        assertNotNull(stateDefinition);
        var state = stateDefinition.getStates().get(0);
        assertNotNull(state);
        assertEquals(true, state.get(BlockStateProperties.LIT));
    }

    @Test
    public void getWorldBlockStatePropertiesMethods() {
        Block block = BlockRegistry.WAXED_OXIDIZED_CUT_COPPER_SLAB;
        int stateId = block.minStateId();
        assertTrue(World.hasBlockStateProperty(stateId, BlockStateProperties.SLAB_TYPE));
        assertTrue(World.hasBlockStateProperty(stateId, BlockStateProperties.WATERLOGGED));
        var slabType = World.getBlockStateProperty(stateId, BlockStateProperties.SLAB_TYPE);
        assertNotNull(slabType);
        assertEquals(SlabType.TOP, slabType);
        var waterlogged = World.getBlockStateProperty(stateId, BlockStateProperties.WATERLOGGED);
        assertNotNull(waterlogged);
        assertEquals(true, waterlogged);
        ReferenceSet<Property<?>> blockStateProperties = World.getBlockStateProperties(stateId);
        assertNotNull(blockStateProperties);
        assertEquals(ReferenceSet.of(BlockStateProperties.SLAB_TYPE, BlockStateProperties.WATERLOGGED), blockStateProperties);

        stateId = block.maxStateId();
        assertTrue(World.hasBlockStateProperty(stateId, BlockStateProperties.SLAB_TYPE));
        assertTrue(World.hasBlockStateProperty(stateId, BlockStateProperties.WATERLOGGED));
        slabType = World.getBlockStateProperty(stateId, BlockStateProperties.SLAB_TYPE);
        assertNotNull(slabType);
        assertEquals(SlabType.DOUBLE, slabType);
        waterlogged = World.getBlockStateProperty(stateId, BlockStateProperties.WATERLOGGED);
        assertNotNull(waterlogged);
        assertEquals(false, waterlogged);
        blockStateProperties = World.getBlockStateProperties(stateId);
        assertNotNull(blockStateProperties);
        assertEquals(ReferenceSet.of(BlockStateProperties.SLAB_TYPE, BlockStateProperties.WATERLOGGED), blockStateProperties);
    }
}
