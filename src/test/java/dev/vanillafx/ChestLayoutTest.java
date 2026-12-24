package dev.vanillafx;

import dev.vanillafx.module.ChestLayout;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChestLayoutTest {
    @Test
    void allSlotsDistinctAndInsideTheChest() {
        for (int[] f : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
            Set<String> seen = new HashSet<>();
            for (int slot = 0; slot < 27; slot++) {
                double[] o = ChestLayout.offset(slot, f[0], f[1]);
                assertTrue(Math.abs(o[0]) <= 0.4 && Math.abs(o[1]) <= 0.4);
                seen.add(Math.round(o[0] * 1000) + "," + Math.round(o[1] * 1000));
            }
            assertEquals(27, seen.size());
        }
    }

    @Test
    void hitboxesStickOutOfTheChestAndSurroundTheItem() {
        assertTrue(ChestLayout.HITBOX_Y >= ChestLayout.BLOCK_TOP);
        assertEquals(ChestLayout.HITBOX_Y + ChestLayout.HITBOX_HEIGHT / 2, ChestLayout.ITEM_Y, 1e-6);
    }

    @Test
    void firstSlotIsBackLeftSeenFromTheFront() {
        // Frente al sur (+Z): quien mira hacia el norte tiene el oeste (-X) a su izquierda.
        double[] o = ChestLayout.offset(0, 0, 1);
        assertTrue(o[0] < 0 && o[1] < 0);
    }
}
