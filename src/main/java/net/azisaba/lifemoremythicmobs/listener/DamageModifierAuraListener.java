package net.azisaba.lifemoremythicmobs.listener;

import io.lumine.mythic.api.skills.SkillCaster;
import io.lumine.mythic.api.skills.damage.DamageMetadata;
import io.lumine.mythic.bukkit.events.MythicDamageEvent;
import net.azisaba.lifemoremythicmobs.util.DamageAuraType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.UUID;

/**
 * Multiplies the damage an entity deals by its {@code setDamageModifierAura} auras.
 *
 * <p>Skill damage is multiplied in {@link MythicDamageEvent}. MythicMobs then deals it through an ordinary
 * {@link EntityDamageByEntityEvent} with the target flagged {@code skill-damage}, so those hits are skipped there;
 * otherwise the multiplier would apply twice. Damage an entity deals to itself (skill costs) and amounts of zero or
 * less (MythicMobs heals with negative damage) are left alone.</p>
 *
 * <p>Both handlers run for every hit on the server, so they return on one map lookup when the attacker has no
 * aura, before anything else is read.</p>
 */
public final class DamageModifierAuraListener implements Listener {
    // before MythicMobs applies the hit at HIGH (and before HoroloCore caps armor-ignoring damage at NORMAL)
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSkillDamage(MythicDamageEvent event) {
        DamageMetadata damage = event.getDamageMetadata();
        if (damage == null) return;
        SkillCaster caster = damage.getDamager();
        if (caster == null || caster.getEntity() == null) return;
        UUID attacker = caster.getEntity().getUniqueId();
        DamageAuraManager auras = DamageAuraManager.getInstance();
        if (!auras.hasAura(attacker)) return;
        if (event.getTarget() == null || attacker.equals(event.getTarget().getUniqueId())) return;
        double amount = damage.getAmount();
        if (!(amount > 0.0D)) return;
        double multiplier = auras.getCombinedMultiplier(attacker, DamageAuraType.SKILL);
        if (multiplier != 1.0D) damage.setAmount(amount * multiplier);
    }

    // registered before MeleeElementListener: the attacker's side comes before the target's defense
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Entity attacker = event.getDamager();
        DamageAuraType type = DamageAuraType.MELEE;
        if (attacker instanceof Projectile projectile) {
            if (!(projectile.getShooter() instanceof Entity shooter)) return;
            attacker = shooter;
            type = DamageAuraType.PROJECTILE;
        }
        UUID attackerId = attacker.getUniqueId();
        DamageAuraManager auras = DamageAuraManager.getInstance();
        if (!auras.hasAura(attackerId)) return;
        if (event.getCause() == EntityDamageEvent.DamageCause.THORNS) return;
        if (attackerId.equals(event.getEntity().getUniqueId())) return;
        if (event.getEntity().hasMetadata("skill-damage")) return;
        double amount = event.getDamage();
        if (!(amount > 0.0D)) return;
        double multiplier = auras.getCombinedMultiplier(attackerId, type);
        if (multiplier != 1.0D) event.setDamage(amount * multiplier);
    }
}
