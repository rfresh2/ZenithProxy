package com.zenith.feature.player;

import com.zenith.util.math.MutableVec3d;

final class FluidMovement {
    final Tracker water = new Tracker();
    final Tracker lava = new Tracker();
    private boolean wasUnderwater;
    boolean eyesInWater;
    boolean feetInWater;
    // Piston movement can occur before beginTick. Clear this only after applying fall distance.
    boolean crossedWater;

    void beginTick() {
        water.reset();
        lava.reset();
        wasUnderwater = eyesInWater;
        eyesInWater = false;
        feetInWater = false;
    }

    // LocalPlayer caches underwater state before Entity refreshes current eye contact.
    boolean inShallowWater() {
        return water.deeperThan(0) && !wasUnderwater;
    }

    boolean shouldSwim(boolean swimming, boolean sprinting) {
        return sprinting && (swimming ? water.deeperThan(0) : eyesInWater && feetInWater);
    }

    boolean shouldJumpInFluid(boolean onGround, float eyeHeight) {
        var threshold = onGround ? jumpThreshold(eyeHeight) : 0.0;
        return water.deeperThan(threshold) || lava.deeperThan(threshold);
    }

    static double jumpThreshold(float eyeHeight) {
        return eyeHeight < 0.4 ? 0.0 : 0.4;
    }

    static boolean canJumpOut(boolean jumping, boolean swimming, boolean horizontalCollision) {
        return horizontalCollision && (jumping || swimming);
    }

    double fallDistanceAfterMovement(double distance, double movementY) {
        if (crossedWater || water.deeperThan(0)) return 0;
        distance -= Math.min(0, movementY);
        return lava.deeperThan(0) ? distance * 0.5 : distance;
    }

    void applyCurrents(MutableVec3d velocity, boolean fastLava) {
        var impulse = new MutableVec3d(0, 0, 0);
        water.addImpulse(impulse, 0.014);
        lava.addImpulse(impulse, fastLava ? 0.007 : 0.0023333333333333335);
        applyImpulse(velocity, impulse);
    }

    static void applyImpulse(MutableVec3d velocity, MutableVec3d impulse) {
        var dx = velocity.getX() + impulse.getX();
        var dz = velocity.getZ() + impulse.getZ();
        var length = impulse.length();
        // Vanilla Vec3.normalize uses a smaller cutoff than MutableVec3d.normalize.
        if (dx * dx + dz * dz < 9.0E-6 && length > 1.0E-5F && length < 0.0045000000000000005) {
            impulse.multiply(0.0045000000000000005 / length);
        }
        velocity.add(impulse);
    }

    // Depth and current are accumulated in block traversal order for each fluid.
    static final class Tracker {
        private final MutableVec3d current = new MutableVec3d(0, 0, 0);
        private int count;
        private double height;

        void reset() {
            current.set(0, 0, 0);
            count = 0;
            height = 0;
        }

        void observe(double depth, MutableVec3d flow) {
            height = Math.max(height, depth);
            var scale = height < 0.4 ? height : 1.0;
            current.add(flow.getX() * scale, flow.getY() * scale, flow.getZ() * scale);
            count++;
        }

        boolean deeperThan(double threshold) {
            return height > threshold;
        }

        void addImpulse(MutableVec3d impulse, double scale) {
            if (count == 0 || current.lengthSquared() < 1.0E-5F) return;
            var average = 1.0 / count;
            impulse.add(current.getX() * average * scale, current.getY() * average * scale, current.getZ() * average * scale);
        }
    }
}
