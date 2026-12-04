package io.github.jvfl2006.industrialelectrodynamics.client;

/** Presentation-only horizontal range test against the whole cable AABB.
 * A chunk column spans the full world height. Frustum culling handles the Y axis.
 * This does not change the server's entity tracking or load any chunks. */
public final class CableVisibility {
    private CableVisibility() {}

    public static boolean withinChunkRange(double cameraX, double cameraZ,
            double minX, double minZ, double maxX, double maxZ, int chunks) {
        if (chunks <= 0 || !Double.isFinite(cameraX) || !Double.isFinite(cameraZ)
                || !Double.isFinite(minX) || !Double.isFinite(minZ)
                || !Double.isFinite(maxX) || !Double.isFinite(maxZ)
                || minX > maxX || minZ > maxZ) return false;
        double range = 16.0 * chunks;
        double dx = Math.max(0, Math.max(minX - cameraX, cameraX - maxX));
        double dz = Math.max(0, Math.max(minZ - cameraZ, cameraZ - maxZ));
        return dx <= range && dz <= range;
    }
}
