package net.azisaba.lifemoremythicmobs.listener;

import net.azisaba.lifemoremythicmobs.LifeMoreMythicMobs;
import net.azisaba.lifemoremythicmobs.util.FishingSettings;
import net.azisaba.lifemoremythicmobs.util.LegacyText;
import org.bukkit.Bukkit;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 竿の LMMMFishing と釣りバフを、投げた浮きに当てはめる。
 * <ul>
 *   <li>投げた（FISHING）: 待ち・寄り・ルアー・天気を浮きに入れる。onFishAura の onCast（HIGH）で付いたバフも効くよう HIGHEST</li>
 *   <li>かかった（BITE）: 巻ける猶予を変える。バニラは合図の後で nibble を決めるので 1 tick 後に書き換える</li>
 *   <li>釣れた（CAUGHT_FISH）: 大漁・経験値。onFishAura の onCatch（HIGH）が結果を見られるよう LOW</li>
 * </ul>
 */
public class FishingRodListener implements Listener {

    /** /lmmm fish debug を ON にしている人 */
    public static final Set<UUID> DEBUG = ConcurrentHashMap.newKeySet();

    private final LifeMoreMythicMobs plugin;
    /** プレイヤーごとの、いま投げている浮きの決めた値 */
    private final Map<UUID, Cast> casts = new ConcurrentHashMap<>();

    /**
     * いま投げている浮きと、決めた値。
     * 竿・バフで決めていない項目は、浮きの今の値（Paper の既定や mcMMO の Master Angler が入れた値）を土台にする。
     * ほかのプラグインが後から浮きの値を変えたら、それを新しい土台にして決め直す（mul のバフは mcMMO の後の値にかかる）。
     */
    private static final class Cast {
        final FishHook hook;
        final long castMillis;
        final String rodId;
        final FishingSettings.Values rodValues;
        final UUID player;
        FishingSettings.Resolved values;
        FishingSettings.Range lastWait, lastApproach;

        Cast(FishHook hook, String rodId, FishingSettings.Values rodValues, UUID player) {
            this.hook = hook;
            this.castMillis = System.currentTimeMillis();
            this.rodId = rodId;
            this.rodValues = rodValues;
            this.player = player;
        }

        FishingSettings.Resolved values() {
            return values;
        }

        long castMillis() {
            return castMillis;
        }

        boolean managed() {
            return rodValues != null || !FishingSettings.sources(player).isEmpty();
        }

        /** 浮きへ入れる。ほかのプラグインが値を変えていたら true */
        boolean apply() {
            if (!managed()) return false;
            FishingSettings.Range nowWait = new FishingSettings.Range(hook.getMinWaitTime(), hook.getMaxWaitTime());
            FishingSettings.Range nowAp = new FishingSettings.Range(hook.getMinLureTime(), hook.getMaxLureTime());
            boolean foreign = values != null && (!same(nowWait, lastWait) || !same(nowAp, lastApproach));
            if (values == null || foreign) {
                FishingSettings.Resolved base = new FishingSettings.Resolved();
                base.wait = nowWait;
                base.approach = nowAp;
                base.applyLure = hook.getApplyLure();
                base.rain = hook.isRainInfluenced();
                base.sky = hook.isSkyInfluenced();
                values = FishingSettings.resolve(base, rodId, rodValues, player);
            }
            hook.setWaitTime(values.wait.min, values.wait.max);
            hook.setLureTime(values.approach.min, values.approach.max);
            hook.setApplyLure(values.applyLure);
            hook.setRainInfluenced(values.rain);
            hook.setSkyInfluenced(values.sky);
            lastWait = values.wait;
            lastApproach = values.approach;
            return foreign;
        }

        private static boolean same(FishingSettings.Range a, FishingSettings.Range b) {
            return b != null && a.min == b.min && a.max == b.max;
        }
    }

    public FishingRodListener(LifeMoreMythicMobs plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCast(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.FISHING) return;
        Player player = event.getPlayer();
        FishHook hook = event.getHook();
        String rodId = FishingSettings.rodId(rodInHand(player, event.getHand()));
        Cast c = new Cast(hook, rodId, FishingSettings.rodValues(rodId), player.getUniqueId());
        casts.put(player.getUniqueId(), c);
        if (!c.managed()) {
            debug(player, "バニラ（設定もバフもなし）  待ち " + hook.getMinWaitTime() + "to" + hook.getMaxWaitTime()
                    + " ・寄り " + hook.getMinLureTime() + "to" + hook.getMaxLureTime());
            return;
        }
        c.apply();
        debugValues(player, c.values, "");
        // mcMMO の Master Angler は投げた 1 tick 後に待ち時間を書き換えるので、その後にもう一度入れる
        Bukkit.getScheduler().runTaskLater(plugin, () -> reapply(player, c, "あとから変えられた"), 2L);
    }

    /** 浮きが水に入った（この次の tick にバニラが待ち時間を引く）。最後にもう一度入れる */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBobbing(io.papermc.paper.event.entity.FishHookStateChangeEvent event) {
        if (event.getNewHookState() != FishHook.HookState.BOBBING) return;
        if (!(event.getEntity().getShooter() instanceof Player player)) return;
        Cast c = casts.get(player.getUniqueId());
        if (c == null || c.hook != event.getEntity()) return;
        reapply(player, c, "水に入る前に変えられた");
        if (DEBUG.contains(player.getUniqueId())) {
            String at = secs(c);
            FishHook hook = c.hook;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (hook.isValid()) debug(player, "水に入った（投げてから " + at + " 秒）  待ち " + hook.getWaitTime() + "t"
                        + "（範囲 " + hook.getMinWaitTime() + "to" + hook.getMaxWaitTime() + (hook.getApplyLure() ? "・ルアーあり" : "") + "）");
            }, 1L);
        }
    }

    private void reapply(Player player, Cast c, String why) {
        if (!c.hook.isValid() || casts.get(player.getUniqueId()) != c) return;
        if (!c.apply()) return;
        // 待ち時間をもう引き終わっていたら（水に入るのが速かった）、決めた範囲で引き直す
        if (c.hook.getState() == FishHook.HookState.BOBBING && c.hook.getWaitTime() > 0 && c.hook.getTimeUntilBite() <= 0) {
            c.hook.setWaitTime(c.values.wait.roll());
        }
        debugValues(player, c.values, "（" + why + "ので入れ直した）");
    }

    private static void debugValues(Player player, FishingSettings.Resolved r, String note) {
        debug(player, r.summary() + "  待ち " + r.wait + " ・寄り " + r.approach + " ・猶予 " + (r.bite == null ? "バニラ" : r.bite)
                + (r.applyLure ? "" : " ・ルアー無視") + (r.rain || r.sky ? "" : " ・天気無視")
                + (r.extra.max > 0 ? " ・大漁 +" + r.extra + "（" + pct(r.extraChance) + "）" : "")
                + (r.exp != 1.0 ? " ・経験値 ×" + trim(r.exp) : "") + note);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLured(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.LURED) return;
        Cast c = casts.get(event.getPlayer().getUniqueId());
        if (c == null) return;
        debug(event.getPlayer(), "魚が寄ってきた（投げてから " + secs(c) + " 秒）  寄り " + event.getHook().getTimeUntilBite() + "t");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBite(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.BITE) return;
        Player player = event.getPlayer();
        Cast c = casts.get(player.getUniqueId());
        if (c == null) return;
        FishHook hook = event.getHook();
        if (c.values() == null || c.values().bite == null) {
            debug(player, "かかった（投げてから " + secs(c) + " 秒）  猶予 バニラ 20to40t");
            return;
        }
        int window = c.values().bite.roll();
        // バニラは BITE の合図の後で nibble を 20〜40 に決めるので、次の tick の頭で書き換える（その tick に 1 減る分を引く）
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!hook.isValid()) return;
            Integer now = Nibble.get(hook);
            if (now == null || now <= 0) return;
            Nibble.set(hook, Math.max(1, window - 1));
        });
        debug(player, "かかった（投げてから " + secs(c) + " 秒）  猶予 " + window + "t（" + trim(window / 20.0) + " 秒）");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCatch(PlayerFishEvent event) {
        PlayerFishEvent.State state = event.getState();
        Player player = event.getPlayer();
        if (state == PlayerFishEvent.State.FAILED_ATTEMPT) {
            debug(player, "逃げられた");
            return;
        }
        if (state != PlayerFishEvent.State.CAUGHT_FISH) {
            if (state == PlayerFishEvent.State.REEL_IN || state == PlayerFishEvent.State.IN_GROUND
                    || state == PlayerFishEvent.State.CAUGHT_ENTITY) {
                casts.remove(player.getUniqueId());
            }
            return;
        }
        Cast c = casts.remove(player.getUniqueId());
        FishingSettings.Resolved r = c == null ? null : c.values();
        int extra = 0;
        if (r != null) {
            if (r.exp != 1.0) {
                event.setExpToDrop((int) Math.round(event.getExpToDrop() * r.exp));
            }
            if (r.extra.max > 0 && ThreadLocalRandom.current().nextDouble() < r.extraChance
                    && event.getCaught() instanceof Item item) {
                extra = r.extra.roll();
                if (extra > 0) addCatch(item, extra);
            }
        }
        FishingSettings.onCaught(player.getUniqueId());
        if (c != null) {
            debug(player, "釣れた（投げてから " + secs(c) + " 秒）" + (extra > 0 ? "  大漁 +" + extra : "")
                    + "  経験値 " + event.getExpToDrop());
        }
    }

    /** debug: 釣れた結果が、ほかのプラグインに取り消されたり変えられたりしていないか */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onCatchResult(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !DEBUG.contains(event.getPlayer().getUniqueId())) return;
        if (event.isCancelled()) {
            debug(event.getPlayer(), "（釣れた結果は、ほかのプラグインに取り消されました）");
        } else if (event.getCaught() instanceof Item item) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> debug(event.getPlayer(), "釣れた物 " + item.getItemStack().getType()
                    + " ×" + item.getItemStack().getAmount() + (item.isValid() ? "" : "（1 tick 後には消えていた）")), 1L);
        }
    }

    /** 大漁: 重ねられる物は数を増やし、重ねられない物は同じ物を同じ速さで飛ばす */
    private static void addCatch(Item item, int extra) {
        ItemStack stack = item.getItemStack();
        int room = stack.getMaxStackSize() - stack.getAmount();
        int add = Math.min(room, extra);
        if (add > 0) {
            stack.setAmount(stack.getAmount() + add);
            item.setItemStack(stack);
        }
        for (int i = add; i < extra; i++) {
            ItemStack one = stack.clone();
            one.setAmount(1);
            Item copy = item.getWorld().dropItem(item.getLocation(), one);
            copy.setVelocity(item.getVelocity());
            copy.setPickupDelay(item.getPickupDelay());
            copy.setOwner(item.getOwner());
        }
    }

    private static ItemStack rodInHand(Player player, EquipmentSlot hand) {
        if (hand == EquipmentSlot.OFF_HAND) return player.getInventory().getItemInOffHand();
        if (hand == EquipmentSlot.HAND) return player.getInventory().getItemInMainHand();
        ItemStack main = player.getInventory().getItemInMainHand();
        return main.getType() == org.bukkit.Material.FISHING_ROD ? main : player.getInventory().getItemInOffHand();
    }

    private static void debug(Player player, String msg) {
        if (DEBUG.contains(player.getUniqueId())) {
            player.sendMessage(LegacyText.AQUA + "[釣り] " + LegacyText.WHITE + msg);
        }
    }

    private static String secs(Cast c) {
        return trim(Math.round((System.currentTimeMillis() - c.castMillis()) / 100.0) / 10.0);
    }

    private static String pct(double d) {
        return Math.round(d * 100) + "%";
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(Math.round(d * 100) / 100.0);
    }

    /** 巻ける猶予（サーバー本体の FishingHook.nibble）。Paper に API が無いのでリフレクションで触る */
    static final class Nibble {
        private static Method getHandle;
        private static Field field;
        private static boolean broken;

        static Integer get(FishHook hook) {
            Field f = field(hook);
            if (f == null) return null;
            try {
                return f.getInt(getHandle.invoke(hook));
            } catch (Throwable t) {
                fail(t);
                return null;
            }
        }

        static void set(FishHook hook, int ticks) {
            Field f = field(hook);
            if (f == null) return;
            try {
                f.setInt(getHandle.invoke(hook), ticks);
            } catch (Throwable t) {
                fail(t);
            }
        }

        private static Field field(FishHook hook) {
            if (broken) return null;
            if (field != null) return field;
            try {
                getHandle = hook.getClass().getMethod("getHandle");
                Class<?> c = getHandle.invoke(hook).getClass();
                while (c != null) {
                    try {
                        Field f = c.getDeclaredField("nibble");
                        f.setAccessible(true);
                        field = f;
                        return f;
                    } catch (NoSuchFieldException e) {
                        c = c.getSuperclass();
                    }
                }
                throw new NoSuchFieldException("nibble");
            } catch (Throwable t) {
                fail(t);
                return null;
            }
        }

        private static void fail(Throwable t) {
            if (!broken) {
                broken = true;
                LifeMoreMythicMobs.inst().getLogger().warning("[釣り] 巻ける猶予（BiteWindow）を変えられませんでした。この版の Paper では猶予だけバニラのままになります: " + t);
            }
        }
    }
}
