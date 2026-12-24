package dev.vanillafx;

import java.util.Locale;

/** Efectos que cada jugador puede apagar por separado. */
public enum Feature {
    COFRES, ITEMS, LUCES, ESTACIONES, FOGATAS;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Feature byId(String id) {
        for (Feature f : values()) {
            if (f.id().equalsIgnoreCase(id)) {
                return f;
            }
        }
        return null;
    }
}
