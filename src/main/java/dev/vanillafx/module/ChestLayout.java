package dev.vanillafx.module;

/** Posicion de cada uno de los 27 huecos sobre un bloque de cofre (rejilla 9x3). */
public final class ChestLayout {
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
