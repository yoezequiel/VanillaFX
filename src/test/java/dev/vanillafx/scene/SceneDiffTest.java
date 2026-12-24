package dev.vanillafx.scene;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SceneDiffTest {
    private static Spec at(String key, double x) {
        return Spec.display(key, "item", x, 0, 0, Vec.all(1), Quat.IDENTITY, 0);
    }

    @Test
    void capKeepsTheNearest() {
        var out = SceneDiff.limit(List.of(at("far", 30), at("near", 1), at("mid", 10)), 2, 0, 0, 0);
        assertEquals(List.of("near", "mid"), List.copyOf(out.keySet()));
    }

    @Test
    void unchangedSpecsSendNothing() {
        var same = Map.of("a", at("a", 1));
        var diff = SceneDiff.diff(same, Map.of("a", at("a", 1)));
        assertTrue(diff.spawn().isEmpty() && diff.update().isEmpty() && diff.remove().isEmpty());
    }

    @Test
    void detectsSpawnUpdateAndRemove() {
        var diff = SceneDiff.diff(Map.of("a", at("a", 1), "b", at("b", 1)),
                Map.of("a", at("a", 2), "c", at("c", 1)));
        assertEquals("c", diff.spawn().get(0).key());
        assertEquals("a", diff.update().get(0).key());
        assertEquals(List.of("b"), diff.remove());
    }

    @Test
    void changingKindRespawns() {
        var diff = SceneDiff.diff(Map.of("a", at("a", 1)), Map.of("a", Spec.hitbox("a", 1, 0, 0, 1, 1)));
        assertEquals(List.of("a"), diff.remove());
        assertEquals(1, diff.spawn().size());
    }

    @Test
    void metadataShiftsAfter1_20_2() {
        assertEquals(22, new MetadataLayout(false).item());
        assertEquals(23, new MetadataLayout(true).item());
        assertEquals(10, new MetadataLayout(false).translation());
        assertEquals(11, new MetadataLayout(true).translation());
    }

    @Test
    void quaternionComposition() {
        Quat q = Quat.rotY(90).mul(Quat.rotY(90));
        assertEquals(Quat.rotY(180).y(), q.y(), 1e-5);
        assertEquals(Quat.rotY(180).w(), q.w(), 1e-5);
    }
}
