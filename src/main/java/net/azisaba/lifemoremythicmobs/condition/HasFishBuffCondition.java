package net.azisaba.lifemoremythicmobs.condition;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.conditions.IEntityCondition;
import io.lumine.mythic.core.skills.SkillCondition;
import net.azisaba.lifemoremythicmobs.util.FishingSettings;

import java.util.List;

/**
 * 釣りバフ（fishingBuff・onFishAura の wm/em）が付いているか。
 * hasFishBuff{n=入れ食い} … 名前を , で並べるとどれか 1 つ。名前を書かなければ何か 1 つでも付いていれば true。
 */
public class HasFishBuffCondition extends SkillCondition implements IEntityCondition {
    private final List<String> names;

    public HasFishBuffCondition(MythicLineConfig config) {
        super(config.getLine());
        this.names = ConditionMatchUtil.parseCommaSeparated(config.getString(
                new String[]{"name", "n", "aura", "buff"}, this.getConditionVar(), new String[0]));
    }

    @Override
    public boolean check(AbstractEntity target) {
        if (target == null || !target.isPlayer()) return false;
        if (names.isEmpty()) return !FishingSettings.sources(target.getUniqueId()).isEmpty();
        for (String n : names) {
            if (FishingSettings.has(target.getUniqueId(), n)) return true;
        }
        return false;
    }
}
