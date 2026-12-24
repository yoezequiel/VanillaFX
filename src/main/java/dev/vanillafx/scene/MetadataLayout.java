package dev.vanillafx.scene;

/**
 * Indices de los metadatos de las entidades Display. 1.20.2 inserto "teleport duration"
 * en el indice 10 y desplazo todo lo posterior una posicion.
 */
public record MetadataLayout(boolean teleportDuration) {
    public int interpolationDelay() { return 8; }
    public int interpolationDuration() { return 9; }
    public int teleportDurationIndex() { return 10; }
    private int shift() { return teleportDuration ? 1 : 0; }
    public int translation() { return 10 + shift(); }
    public int scale() { return 11 + shift(); }
    public int leftRotation() { return 12 + shift(); }
    public int item() { return 22 + shift(); }
    public int itemDisplayContext() { return 23 + shift(); }
    public int hitboxWidth() { return 8; }
    public int hitboxHeight() { return 9; }
    public int hitboxResponse() { return 10; }
}
