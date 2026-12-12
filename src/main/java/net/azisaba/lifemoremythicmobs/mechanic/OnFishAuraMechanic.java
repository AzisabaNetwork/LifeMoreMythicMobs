package net.azisaba.lifemoremythicmobs.mechanic;

import io.lumine.mythic.api.adapters.AbstractEntity;
import io.lumine.mythic.api.config.MythicLineConfig;
import io.lumine.mythic.api.skills.ITargetedEntitySkill;
import io.lumine.mythic.api.skills.Skill;
import io.lumine.mythic.api.skills.SkillMetadata;
import io.lumine.mythic.api.skills.SkillResult;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.skills.SkillExecutor;
import io.lumine.mythic.core.skills.SkillMechanic;
import net.azisaba.lifemoremythicmobs.util.AuraSkillHelper;
import net.azisaba.lifemoremythicmobs.util.CustomAura;
import net.azisaba.lifemoremythicmobs.util.FishingSettings;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/**
 * 釣りを見張るオーラ。オーラが付いているプレイヤーが釣りをすると、場面ごとにスキルを動かす。
 * <pre>
 * onFishAura{n=lucky_fishing;d=1200;ob=FishBiteFx;oc=FishBonus;wm=0.5} @self
 * </pre>
 * 釣れたとき（onCatch）は、釣れた物をスキル変数に入れる:
 * fish-item（MythicMobs のアイテムなら内部名、ほかは素材名）・fish-amount（個数）・fish-exp（経験値）。
 */
public class OnFishAuraMechanic extends SkillMechanic implements ITargetedEntitySkill {
    protected final String auraName;
    protected final String onStartSkill;
    protected final String onTickSkill;
    protected final String onEndSkill;
    protected final String onCastSkill;
    protected final String onBiteSkill;
    protected final String onCatchSkill;
    protected final String onHookSkill;
    protected final String onFailSkill;
    protected final String onReelSkill;
    protected final String onApproachSkill;
    protected final int duration;
    protected final int tickInterval;
    protected final double waitMultiplier;
    protected final double expMultiplier;

    public OnFishAuraMechanic(SkillExecutor executor, MythicLineConfig config) {
        super(executor, config.getLine(), config);
        this.auraName = config.getString(new String[]{"auraName", "aura", "n"}, "fish_aura");
        this.onStartSkill = config.getString(new String[]{"onStart", "oS"}, null);
        this.onTickSkill = config.getString(new String[]{"onTick", "oT"}, null);
        this.onEndSkill = config.getString(new String[]{"onEnd", "oE"}, null);
        this.onCastSkill = config.getString(new String[]{"onCast", "oCa"}, null);
        this.onBiteSkill = config.getString(new String[]{"onBite", "oB"}, null);
        this.onCatchSkill = config.getString(new String[]{"onCatch", "oC"}, null);
        this.onHookSkill = config.getString(new String[]{"onHook", "oH"}, null);
        this.onFailSkill = config.getString(new String[]{"onFail", "oF"}, null);
        this.onReelSkill = config.getString(new String[]{"onReel", "oR"}, null);
        this.onApproachSkill = config.getString(new String[]{"onApproach", "oAp"}, null);
        this.duration = config.getInteger(new String[]{"duration", "d"}, 200);
        this.tickInterval = Math.max(1, config.getInteger(new String[]{"tickInterval", "ti"}, 1));
        this.waitMultiplier = config.getDouble(new String[]{"waitMultiplier", "wm"}, 1.0);
        this.expMultiplier = config.getDouble(new String[]{"expMultiplier", "em"}, 1.0);
    }

    @Override
    public SkillResult castAtEntity(SkillMetadata data, AbstractEntity target) {
        if (!target.isPlayer()) return SkillResult.INVALID_TARGET;
        String id = target.getUniqueId().toString() + ":" + this.auraName;
        CustomAura existing = CustomAura.getActive(id);
        if (existing instanceof FishAura) {
            existing.refresh(this.duration);
            return SkillResult.SUCCESS;
        }
        new FishAura(target, data);
        return SkillResult.SUCCESS;
    }

    /** wm・em は「mul の釣りバフ」として FishingSettings の重ね方に入る */
    private class FishAura extends CustomAura implements FishingSettings.Source {
        private final java.util.UUID player;
        private final FishingSettings.Values mulValues = new FishingSettings.Values();
        private final long order = FishingSettings.nextOrder();

        FishAura(AbstractEntity target, SkillMetadata data) {
            super(target, data, OnFishAuraMechanic.this.auraName, duration, OnFishAuraMechanic.this.tickInterval);
            this.player = target.getUniqueId();
            if (waitMultiplier != 1.0) {
                mulValues.waitMul = Math.max(0.0, waitMultiplier);
                mulValues.approachMul = Math.max(0.0, waitMultiplier);
            }
            if (expMultiplier != 1.0) mulValues.exp = Math.max(0.0, expMultiplier);
            if (!mulValues.isEmpty()) FishingSettings.add(player, this);
            AuraSkillHelper.executeSkill(onStartSkill, data, target);
        }

        @Override
        public String name() {
            return OnFishAuraMechanic.this.auraName;
        }

        @Override
        public boolean isMul() {
            return true;
        }

        @Override
        public int priority() {
            return 0;
        }

        @Override
        public long order() {
            return order;
        }

        @Override
        public FishingSettings.Values values() {
            return mulValues;
        }

        @Override
        public String describe() {
            return "残り " + (ticksRemaining + 19) / 20 + " 秒";
        }

        @Override
        protected void onTick() {
            if (onTickSkill != null && ticksRemaining % tickInterval == 0) {
                AuraSkillHelper.executeSkill(onTickSkill, data, target);
            }
        }

        @Override
        protected void onEnd(boolean timeOut) {
            FishingSettings.remove(player, this);
            if (timeOut) AuraSkillHelper.executeSkill(onEndSkill, data, target);
        }

        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        public void onFish(PlayerFishEvent event) {
            if (!event.getPlayer().getUniqueId().equals(target.getUniqueId())) return;
            switch (event.getState()) {
                case FISHING:
                    run(onCastSkill, target, null);
                    break;
                case LURED:
                    run(onApproachSkill, target, null);
                    break;
                case BITE:
                    run(onBiteSkill, target, null);
                    break;
                case CAUGHT_FISH: {
                    // 経験値・大漁は FishingRodListener（LOW）が先に入れている
                    ItemStack caught = event.getCaught() instanceof Item item ? item.getItemStack() : null;
                    run(onCatchSkill, target, meta -> {
                        meta.getVariables().putString("fish-item", itemId(caught));
                        meta.getVariables().putInt("fish-amount", caught == null ? 0 : caught.getAmount());
                        meta.getVariables().putInt("fish-exp", event.getExpToDrop());
                    });
                    break;
                }
                case CAUGHT_ENTITY: {
                    Entity hooked = event.getCaught();
                    run(onHookSkill, hooked == null ? target : BukkitAdapter.adapt(hooked), null);
                    break;
                }
                case FAILED_ATTEMPT:
                    run(onFailSkill, target, null);
                    break;
                case REEL_IN:
                case IN_GROUND:
                    run(onReelSkill, target, null);
                    break;
                default:
                    break;
            }
        }

        /** trigger を @trigger / @target にしてスキルを動かす。@self は Aura を付けたプレイヤー */
        private void run(String skillName, AbstractEntity trigger, java.util.function.Consumer<SkillMetadata> vars) {
            if (skillName == null || skillName.isEmpty()) return;
            Optional<Skill> skill = MythicBukkit.inst().getSkillManager().getSkill(skillName);
            if (skill.isEmpty()) return;
            SkillMetadata meta = data.deepClone();
            AuraSkillHelper.setMeta(meta, trigger);
            if (vars != null) vars.accept(meta);
            skill.get().execute(meta);
        }
    }

    private static String itemId(ItemStack item) {
        if (item == null) return "";
        try {
            String mm = MythicBukkit.inst().getItemManager().getMythicTypeFromItem(item);
            if (mm != null && !mm.isEmpty()) return mm;
        } catch (Throwable ignored) {
            // MythicMobs のアイテムでなければ素材名
        }
        return item.getType().name();
    }
}
