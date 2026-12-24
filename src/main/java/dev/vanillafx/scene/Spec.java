package dev.vanillafx.scene;

import java.util.Objects;

/**
 * Estado deseado de una entidad virtual. Es inmutable y comparable: si no cambia, no se envia nada.
 *
 * @param key           identificador estable ("item:uuid", "chest:x,y,z:slot"...)
 * @param hitbox        true = Interaction (clicable), false = ItemDisplay
 * @param item          ItemStack a mostrar (null en hitboxes)
 * @param scale         escala del display; en hitboxes: ancho, alto, sin uso
 * @param interpolation ticks que el cliente tarda en animar hacia este estado
 */
public record Spec(String key, boolean hitbox, Object item,
                   double x, double y, double z,
                   Vec translation, Vec scale, Quat rotation, int interpolation) {

    public static Spec display(String key, Object item, double x, double y, double z,
                               Vec scale, Quat rotation, int interpolation) {
        return new Spec(key, false, Objects.requireNonNull(item), x, y, z,
                Vec.ZERO, scale, rotation, interpolation);
    }

    public static Spec hitbox(String key, double x, double y, double z, float width, float height) {
        return new Spec(key, true, null, x, y, z,
                Vec.ZERO, new Vec(width, height, 0), Quat.IDENTITY, 0);
    }

    public Spec withTranslation(Vec t) {
        return new Spec(key, hitbox, item, x, y, z, t, scale, rotation, interpolation);
    }

    public boolean samePosition(Spec o) {
        return x == o.x && y == o.y && z == o.z;
    }

    public double distanceSquared(double px, double py, double pz) {
        double dx = x - px, dy = y - py, dz = z - pz;
        return dx * dx + dy * dy + dz * dz;
    }
}
