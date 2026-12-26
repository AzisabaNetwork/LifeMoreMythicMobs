package net.azisaba.lifemoremythicmobs.listener;

import net.azisaba.lifemoremythicmobs.util.DamageAuraType;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Outgoing damage multipliers given by {@code setDamageModifierAura}, applied by {@link DamageModifierAuraListener}. */
public class DamageAuraManager {
   private static final long SWEEP_INTERVAL_MS = 60000L;
   private static final DamageAuraManager instance = new DamageAuraManager();
   private final Map<UUID, Map<String, DamageAuraManager.AuraData>> activeAuras = new ConcurrentHashMap<>();
   private volatile long nextSweep;

   public static DamageAuraManager getInstance() {
      return instance;
   }

   public void applyAura(UUID uuid, String auraName, double multiplier, long durationMs) {
      this.applyAura(uuid, auraName, multiplier, durationMs, DamageAuraType.all());
   }

   /** Gives the aura, replacing one of the same name. {@code types} are the kinds of damage it multiplies. */
   public void applyAura(UUID uuid, String auraName, double multiplier, long durationMs, Set<DamageAuraType> types) {
      if (uuid == null || auraName == null) {
         return;
      }

      long now = System.currentTimeMillis();
      DamageAuraManager.AuraData aura = new DamageAuraManager.AuraData(now + durationMs, multiplier, types == null ? DamageAuraType.all() : types);
      this.activeAuras.compute(uuid, (id, auras) -> {
         Map<String, DamageAuraManager.AuraData> map = auras == null ? new ConcurrentHashMap<>() : auras;
         map.put(auraName, aura);
         return map;
      });
      if (now >= this.nextSweep) {
         this.nextSweep = now + SWEEP_INTERVAL_MS;
         this.removeExpired(now);
      }
   }

   /** Whether anything is recorded for the entity (it may have expired): the cheap check for every hit. */
   public boolean hasAura(UUID uuid) {
      return this.activeAuras.containsKey(uuid);
   }

   /** The product of the entity's active multipliers for this kind of damage (1.0 without any). */
   public double getCombinedMultiplier(UUID uuid, DamageAuraType type) {
      if (!this.activeAuras.containsKey(uuid)) {
         return 1.0;
      }

      Map<String, DamageAuraManager.AuraData> auras = this.dropExpired(uuid, System.currentTimeMillis());
      if (auras == null) {
         return 1.0;
      }

      double totalMultiply = 1.0;
      for (DamageAuraManager.AuraData aura : auras.values()) {
         if (aura.types.contains(type)) {
            totalMultiply *= aura.multiplier;
         }
      }

      return Double.isFinite(totalMultiply) ? Math.max(0.0, totalMultiply) : 1.0;
   }

   /**
    * Forgets expired auras of every entity. An entity that never deals damage again (a dead mob, a player who left)
    * is not looked up any more, so its record would stay for good otherwise.
    */
   void removeExpired(long now) {
      for (UUID uuid : this.activeAuras.keySet()) {
         this.dropExpired(uuid, now);
      }
   }

   private Map<String, DamageAuraManager.AuraData> dropExpired(UUID uuid, long now) {
      return this.activeAuras.computeIfPresent(uuid, (id, map) -> {
         map.values().removeIf(aura -> now > aura.expireTime);
         return map.isEmpty() ? null : map;
      });
   }

   private static class AuraData {
      final long expireTime;
      final double multiplier;
      final Set<DamageAuraType> types;

      AuraData(long expireTime, double multiplier, Set<DamageAuraType> types) {
         this.expireTime = expireTime;
         this.multiplier = multiplier;
         this.types = types;
      }
   }
}
