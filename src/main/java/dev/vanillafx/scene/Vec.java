package dev.vanillafx.scene;

public record Vec(float x, float y, float z) {
    public static final Vec ZERO = new Vec(0, 0, 0);

    public static Vec all(float v) {
        return new Vec(v, v, v);
    }
}
