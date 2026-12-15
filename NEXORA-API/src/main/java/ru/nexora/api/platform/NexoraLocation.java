package ru.nexora.api.platform;

/** Immutable block/world coordinates, independent of Nukkit classes. */
public record NexoraLocation(String worldName, double x, double y, double z) {
    public NexoraLocation {
        if (worldName == null || worldName.isBlank()) {
            throw new IllegalArgumentException("worldName cannot be blank");
        }
    }

    public int blockX() { return floor(x); }
    public int blockY() { return floor(y); }
    public int blockZ() { return floor(z); }

    private static int floor(double value) {
        int truncated = (int) value;
        return value < truncated ? truncated - 1 : truncated;
    }
}
