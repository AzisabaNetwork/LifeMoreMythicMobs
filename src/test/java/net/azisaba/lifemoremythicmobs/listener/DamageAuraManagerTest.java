package net.azisaba.lifemoremythicmobs.listener;

import net.azisaba.lifemoremythicmobs.util.DamageAuraType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageAuraManagerTest {
    private final DamageAuraManager manager = DamageAuraManager.getInstance();

    @Test
    void noAuraIsOne() {
        assertEquals(1.0, manager.getCombinedMultiplier(UUID.randomUUID(), DamageAuraType.SKILL));
    }

    @Test
    void differentNamesMultiplyAndSameNameReplaces() {
        UUID id = UUID.randomUUID();
        manager.applyAura(id, "a", 1.1, 60000L);
        manager.applyAura(id, "b", 1.2, 60000L);
        assertEquals(1.32, manager.getCombinedMultiplier(id, DamageAuraType.MELEE), 1e-9);
        manager.applyAura(id, "a", 1.5, 60000L);
        assertEquals(1.8, manager.getCombinedMultiplier(id, DamageAuraType.PROJECTILE), 1e-9);
    }

    @Test
    void typeLimitsTheAura() {
        UUID id = UUID.randomUUID();
        manager.applyAura(id, "a", 2.0, 60000L, EnumSet.of(DamageAuraType.MELEE));
        assertEquals(2.0, manager.getCombinedMultiplier(id, DamageAuraType.MELEE));
        assertEquals(1.0, manager.getCombinedMultiplier(id, DamageAuraType.PROJECTILE));
        assertEquals(1.0, manager.getCombinedMultiplier(id, DamageAuraType.SKILL));
    }

    @Test
    void auraWithoutAnyTypeChangesNothing() {
        UUID id = UUID.randomUUID();
        manager.applyAura(id, "a", 2.0, 60000L, EnumSet.noneOf(DamageAuraType.class));
        for (DamageAuraType type : DamageAuraType.values()) {
            assertEquals(1.0, manager.getCombinedMultiplier(id, type));
        }
    }

    @Test
    void expiredAuraIsIgnored() {
        UUID id = UUID.randomUUID();
        manager.applyAura(id, "a", 2.0, -1L);
        assertEquals(1.0, manager.getCombinedMultiplier(id, DamageAuraType.MELEE));
    }

    @Test
    void expiredRecordsAreForgottenWithoutALookup() {
        UUID gone = UUID.randomUUID();
        UUID active = UUID.randomUUID();
        manager.applyAura(gone, "a", 2.0, 1000L);
        manager.applyAura(active, "a", 2.0, 600000L);
        manager.removeExpired(System.currentTimeMillis() + 5000L);
        assertFalse(manager.hasAura(gone));
        assertTrue(manager.hasAura(active));
    }

    @Test
    void unusableMultipliersNeverReachTheDamage() {
        UUID negative = UUID.randomUUID();
        manager.applyAura(negative, "a", -2.0, 60000L);
        assertEquals(0.0, manager.getCombinedMultiplier(negative, DamageAuraType.MELEE));
        UUID broken = UUID.randomUUID();
        manager.applyAura(broken, "a", Double.NaN, 60000L);
        assertEquals(1.0, manager.getCombinedMultiplier(broken, DamageAuraType.MELEE));
    }

    @Test
    void missingArgumentsAreIgnored() {
        UUID id = UUID.randomUUID();
        manager.applyAura(null, "a", 2.0, 60000L);
        manager.applyAura(id, null, 2.0, 60000L);
        assertFalse(manager.hasAura(id));
        manager.applyAura(id, "a", 2.0, 60000L, null);
        assertEquals(2.0, manager.getCombinedMultiplier(id, DamageAuraType.SKILL));
    }

    @Test
    void parsesTypes() {
        List<String> unknown = new ArrayList<>();
        Set<DamageAuraType> all = EnumSet.allOf(DamageAuraType.class);
        assertEquals(all, DamageAuraType.parse(null, unknown));
        assertEquals(all, DamageAuraType.parse("", unknown));
        assertEquals(all, DamageAuraType.parse("\"\"", unknown));
        assertEquals(all, DamageAuraType.parse("all", unknown));
        assertEquals(EnumSet.of(DamageAuraType.SKILL, DamageAuraType.PROJECTILE), DamageAuraType.parse("\"skill, projectile\"", unknown));
        assertEquals(EnumSet.of(DamageAuraType.MELEE, DamageAuraType.SKILL), DamageAuraType.parse("MELEE|SKILL", unknown));
        assertTrue(unknown.isEmpty());
    }

    @Test
    void misspelledTypeNeverWidensTheAura() {
        List<String> unknown = new ArrayList<>();
        assertEquals(EnumSet.of(DamageAuraType.MELEE), DamageAuraType.parse("MELEE,GUN", unknown));
        assertEquals(List.of("GUN"), unknown);
        assertTrue(DamageAuraType.parse("MELE", new ArrayList<>()).isEmpty());
    }
}
