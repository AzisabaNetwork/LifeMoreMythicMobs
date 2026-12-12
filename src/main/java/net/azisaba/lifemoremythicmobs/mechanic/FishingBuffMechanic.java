package net.azisaba.lifemoremythicmobs.mechanic;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.core.skills.SkillExecutor;
import io.lumine.mythic.core.skills.SkillMechanic;
import net.azisaba.lifemoremythicmobs.util.AuraSkillHelper;
import net.azisaba.lifemoremythicmobs.util.CustomAura;
import net.azisaba.lifemoremythicmobs.util.FishingSettings;
import net.azisaba.lifemoremythicmobs.util.LegacyText;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;

/**
 * 釣りバフ。付いている間、釣りの数字（待ち・寄り・巻ける猶予・大漁・経験値）を変える。
 * <pre>
 * fishingBuff{n=入れ食い;d=1200;wait=1to20;approach=5to15;bite=40to60;bar=true} @self
 * fishingBuff{n=雨;d=200;mode=mul;wait=0.5;approach=0.5} @self
 * </pre>
 * 重なり方は {@link FishingSettings} を見る。removeCustomAura{n=...} で外せる。
 */
public class FishingBuffMechanic extends SkillMechanic implements ITargetedEntitySkill {
    protected final String auraName;
    protected final int duration;
    protected final boolean mul;
    protected final int priority;
    protected final int uses;
    protected final boolean bar;
    protected final String onStartSkill;
    protected final String onEndSkill;
    protected final FishingSettings.Values values;

    public FishingBuffMechanic(SkillExecutor executor, MythicLineConfig config) {
        super(executor, config.getLine(), config);
        this.auraName = config.getString(new String[]{"auraName", "aura", "n"}, "fish_buff");
        this.duration = config.getInteger(new String[]{"duration", "d"}, 200);
        String mode = config.getString(new String[]{"mode", "m"}, "set").toLowerCase(Locale.ROOT);
        this.mul = mode.startsWith("mul");
        this.priority = config.getInteger(new String[]{"priority", "p"}, 0);
        this.uses = Math.max(0, config.getInteger(new String[]{"uses", "u"}, 0));
        this.bar = config.getBoolean(new String[]{"bar"}, false);
        this.onStartSkill = config.getString(new String[]{"onStart", "oS"}, null);
        this.onEndSkill = config.getString(new String[]{"onEnd", "oE"}, null);

        String where = "fishingBuff{n=" + auraName + "}";
        FishingSettings.Values v = new FishingSettings.Values();
        String wait = config.getString(new String[]{"wait", "w"}, null);
        String approach = config.getString(new String[]{"approach", "ap"}, null);
        String bite = config.getString(new String[]{"bite", "biteWindow", "bw"}, null);
        if (mul) {
            v.waitMul = FishingSettings.parseFactor(wait, where + " の wait");
            v.approachMul = FishingSettings.parseFactor(approach, where + " の approach");
            v.biteMul = FishingSettings.parseFactor(bite, where + " の bite");
        } else {
            v.wait = FishingSettings.parseRange(wait, where + " の wait");
            v.approach = FishingSettings.parseRange(approach, where + " の approach");
            v.bite = FishingSettings.parseRange(bite, where + " の bite");
        }
        v.extra = FishingSettings.parseCount(config.getString(new String[]{"extra", "extraCatch", "ex"}, null), where + " の extra");
        v.extraChance = FishingSettings.parseChance(config.getString(new String[]{"extraChance", "ec"}, null), where + " の extraChance");
        v.exp = FishingSettings.parseFactor(config.getString(new String[]{"exp", "expMultiplier", "em"}, null), where + " の exp");
        v.ignoreLure = FishingSettings.parseSwitch(config.getString(new String[]{"lure"}, null), where + " の lure");
        v.ignoreWeather = FishingSettings.parseSwitch(config.getString(new String[]{"weather"}, null), where + " の weather");
        this.values = v;
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        if (!target.isPlayer()) return SkillResult.INVALID_TARGET;
        String id = target.getUniqueId().toString() + ":" + this.auraName;
        CustomAura existing = CustomAura.getActive(id);
        if (existing instanceof FishBuff buff) {
            buff.reapply();
            return SkillResult.SUCCESS;
        }
        if (existing != null) existing.stop(false);   // 同じ名前の別の Aura は置き換える
        new FishBuff(target, data);
        return SkillResult.SUCCESS;
    }

    private class FishBuff extends CustomAura implements FishingSettings.Source {
        private final UUID player;
        private long order;
        private int usesLeft;

        FishBuff(AbstractEntity target, SkillMetadata data) {
            super(target, data, FishingBuffMechanic.this.auraName, duration, 1);
            this.player = target.getUniqueId();
            this.order = FishingSettings.nextOrder();
            this.usesLeft = uses;
            FishingSettings.add(player, this);
            AuraSkillHelper.executeSkill(onStartSkill, data, target);
        }

        /** 付け直し: 効果時間と回数を戻し、「後から付いた」扱いにする */
        void reapply() {
            refresh(duration);
            this.order = FishingSettings.nextOrder();
            this.usesLeft = uses;
        }

        @Override
        protected void onTick() {
            if (bar && ticksRemaining % 20 == 0 && BukkitAdapter.adapt(target) instanceof Player p) {
                p.sendActionBar(LegacyText.component(LegacyText.AQUA + "釣りバフ「" + auraName + "」 " + LegacyText.WHITE + describe()));
            }
        }

        @Override
        protected void onEnd(boolean timeOut) {
            FishingSettings.remove(player, this);
            if (timeOut) AuraSkillHelper.executeSkill(onEndSkill, data, target);
        }

        @Override
        public void onCaught() {
            if (uses <= 0 || ended) return;
            usesLeft--;
            if (usesLeft <= 0) stop(true);
        }

        @Override
        public String name() {
            return auraName;
        }

        @Override
        public boolean isMul() {
            return mul;
        }

        @Override
        public int priority() {
            return priority;
        }

        @Override
        public long order() {
            return order;
        }

        @Override
        public FishingSettings.Values values() {
            return values;
        }

        @Override
        public String describe() {
            String s = "残り " + (ticksRemaining + 19) / 20 + " 秒";
            if (uses > 0) s += "・あと " + usesLeft + " 匹";
            return s;
        }
    }
}
