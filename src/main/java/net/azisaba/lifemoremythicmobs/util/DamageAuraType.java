package net.azisaba.lifemoremythicmobs.util;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** The kinds of damage a {@code setDamageModifierAura} multiplier can apply to. */
public enum DamageAuraType {
    /** A direct hit by the entity itself, and damage another plugin deals in the entity's name. */
    MELEE,
    /** A hit by a projectile the entity shot (bow, crossbow, trident...). */
    PROJECTILE,
    /** MythicMobs skill damage (damage, tDamage, mobTDamage...), including the hits of skill projectiles. */
    SKILL;

    private static final Set<DamageAuraType> ALL = Collections.unmodifiableSet(EnumSet.allOf(DamageAuraType.class));

    /**
     * Reads {@code type=MELEE,SKILL}. Nothing written, or {@code ALL}, means every kind.
     *
     * <p>A name that is not a kind is added to {@code unknown} and left out, so a misspelled list never reaches
     * more damage than was meant: {@code MELE} alone gives an empty set (an aura that changes nothing).</p>
     */
    public static Set<DamageAuraType> parse(String text, Collection<String> unknown) {
        if (text == null) return ALL;
        EnumSet<DamageAuraType> types = EnumSet.noneOf(DamageAuraType.class);
        boolean all = false;
        boolean named = false;
        for (String part : text.replace("\"", "").replace("'", "").split("[,|]")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) continue;
            named = true;
            if (name.equals("ALL")) {
                all = true;
                continue;
            }
            try {
                types.add(valueOf(name));
            } catch (IllegalArgumentException e) {
                unknown.add(name);
            }
        }
        return all || !named ? ALL : Collections.unmodifiableSet(types);
    }

    public static Set<DamageAuraType> all() {
        return ALL;
    }
}
