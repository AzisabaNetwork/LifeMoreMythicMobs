package net.azisaba.lifemoremythicmobs.mechanic;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.api.skills.placeholders.PlaceholderDouble;
import io.lumine.mythic.api.skills.placeholders.PlaceholderInt;
import io.lumine.mythic.api.skills.placeholders.PlaceholderString;
import io.lumine.mythic.core.skills.SkillExecutor;
import io.lumine.mythic.core.skills.SkillMechanic;
import net.azisaba.lifemoremythicmobs.listener.DamageAuraManager;
import net.azisaba.lifemoremythicmobs.util.DamageAuraType;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class SetDamageModifierAuraMechanic extends SkillMechanic implements ITargetedEntitySkill {
   private final PlaceholderString auraName;
   private final PlaceholderDouble multiplier;
   private final PlaceholderInt durationTicks;
   private final Set<DamageAuraType> types;

   public SetDamageModifierAuraMechanic(SkillExecutor executor, MythicLineConfig config) { super(executor, config.getLine(), config);
      this.auraName = PlaceholderString.of(config.getString(new String[]{"auraName"}, "default", new String[0]));
      this.multiplier = PlaceholderDouble.of(config.getString(new String[]{"multiplier", "m"}, "1.0", new String[0]));
      this.durationTicks = PlaceholderInt.of(config.getString(new String[]{"duration", "d"}, "100", new String[0]));
      this.types = parseTypes(config);
   }

   private static Set<DamageAuraType> parseTypes(MythicLineConfig config) {
      List<String> unknown = new ArrayList<>();
      Set<DamageAuraType> types = DamageAuraType.parse(config.getString(new String[]{"type"}, null, new String[0]), unknown);
      if (!unknown.isEmpty()) {
         Bukkit.getLogger().warning("[LifeMoreMythicMobs] setDamageModifierAura: type の " + unknown
               + " は使えません (MELEE / PROJECTILE / SKILL / ALL)。その分は効きません: " + config.getLine());
      }
      return types;
   }

   public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
      if (!target.isLiving()) {
         return SkillResult.ERROR;
      }

      if (this.types.isEmpty()) {
         return SkillResult.INVALID_CONFIG; // every name in type= was wrong: warned about when the line was read
      }

      LivingEntity entity = (LivingEntity)target.getBukkitEntity();
      String name = this.auraName.get(data);
      double mult = this.multiplier.get(data);
      long durationMs = this.durationTicks.get(data) * 50L;
      DamageAuraManager.getInstance().applyAura(entity.getUniqueId(), name, mult, durationMs, this.types);
      return SkillResult.SUCCESS;
   }
}


