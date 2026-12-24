package dev.vanillafx.scene;

/** Cuaternion minimo para las rotaciones de los displays. */
public record Quat(float x, float y, float z, float w) {
    public static final Quat IDENTITY = new Quat(0, 0, 0, 1);

    public static Quat rotX(double degrees) {
        double h = Math.toRadians(degrees) / 2;
        return new Quat((float) Math.sin(h), 0, 0, (float) Math.cos(h));
    }

    public static Quat rotY(double degrees) {
        double h = Math.toRadians(degrees) / 2;
        return new Quat(0, (float) Math.sin(h), 0, (float) Math.cos(h));
    }

    public static Quat rotZ(double degrees) {
        double h = Math.toRadians(degrees) / 2;
        return new Quat(0, 0, (float) Math.sin(h), (float) Math.cos(h));
    }

    /** Aplica primero {@code o} y despues {@code this}. */
    public Quat mul(Quat o) {
        return new Quat(
                w * o.x + x * o.w + y * o.z - z * o.y,
                w * o.y - x * o.z + y * o.w + z * o.x,
                w * o.z + x * o.y - y * o.x + z * o.w,
                w * o.w - x * o.x - y * o.y - z * o.z);
    }
}
