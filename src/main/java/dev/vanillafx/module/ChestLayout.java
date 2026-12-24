package dev.vanillafx.module;

/** Posicion de cada uno de los 27 huecos sobre un bloque de cofre (rejilla 9x3). */
public final class ChestLayout {
    /**
     * El cliente sigue usando la caja cerrada del cofre (hasta 0.875) para apuntar, aunque la tapa
     * este abierta. Las hitboxes deben quedar por encima o el click siempre daria en el bloque.
     */
    public static final double BLOCK_TOP = 0.875;
    public static final float HITBOX_WIDTH = 0.08f;
    public static final float HITBOX_HEIGHT = 0.12f;
    public static final double HITBOX_Y = 0.88;
    /** Altura del item: el centro de su hitbox, para que apuntar al dibujo sea apuntar al hueco. */
    public static final double ITEM_Y = HITBOX_Y + HITBOX_HEIGHT / 2;

    private ChestLayout() {
    }

    /**
     * @param slot    0..26
     * @param facingX componente X del frente del cofre
     * @param facingZ componente Z del frente del cofre
     * @return desplazamiento {x, z} respecto al centro del bloque
     */
    public static double[] offset(int slot, int facingX, int facingZ) {
        double across = (slot % 9 - 4) * 0.082; // columnas, de izquierda a derecha visto de frente
        double depth = (slot / 9 - 1) * 0.2;    // fila 0 al fondo
        double rightX = facingZ, rightZ = -facingX;
        return new double[]{across * rightX + depth * facingX, across * rightZ + depth * facingZ};
    }
}
