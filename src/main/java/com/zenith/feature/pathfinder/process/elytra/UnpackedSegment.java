package com.zenith.feature.pathfinder.process.elytra;

import com.zenith.feature.pathfinder.process.elytra.pathfinder.PathSegment;
import com.zenith.mc.block.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @author Brady
 */
public final class UnpackedSegment {

    private final Stream<BlockPos> path;
    private final boolean finished;

    public UnpackedSegment(Stream<BlockPos> path, boolean finished) {
        this.path = path;
        this.finished = finished;
    }

    public UnpackedSegment append(Stream<BlockPos> other, boolean otherFinished) {
        // The new segment is only finished if the one getting added on is
        return new UnpackedSegment(Stream.concat(this.path, other), otherFinished);
    }

    public UnpackedSegment prepend(Stream<BlockPos> other) {
        return new UnpackedSegment(Stream.concat(other, this.path), this.finished);
    }

    public List<BlockPos> collect() {
        final List<BlockPos> path = this.path.collect(Collectors.toList());

	    // Remove backtracks: coming back to a spot we've been means everything since then was a loop, cut it out
        // this used to remove from the list in place but leave the removed spots in the map with their old index,
        // so A B C B D C came out as A B D. the stale C -> 2 ate the real end of the path. also O(n^2) from remove(i)
        final List<BlockPos> out = new ArrayList<>(path.size());
        final Map<BlockPos, Integer> index = new HashMap<>();
        for (var pos : path) {
            Integer j = index.get(pos);
            if (j == null) {
                index.put(pos, out.size());
                out.add(pos);
                continue;
            }
            while (out.size() > j + 1) {
                index.remove(out.remove(out.size() - 1));
            }
        }
        return out;
    }

    public boolean isFinished() {
        return this.finished;
    }

    public static UnpackedSegment from(final PathSegment segment) {
        return new UnpackedSegment(
                segment.blocks.stream().map(BlockPos::new),
                segment.finished
        );
    }
}
