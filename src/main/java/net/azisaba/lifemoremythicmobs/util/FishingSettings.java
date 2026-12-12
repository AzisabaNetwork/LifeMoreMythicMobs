package net.azisaba.lifemoremythicmobs.util;

import io.lumine.mythic.api.config.MythicConfig;
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.items.MythicItem;
import net.azisaba.lifemoremythicmobs.LifeMoreMythicMobs;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 釣りの数字（待ち・寄り・巻ける猶予・大漁・経験値）を、竿の設定と釣りバフから決める。
 * <p>
 * 決める順番: Paper の既定 → 竿の LMMMFishing → set のバフ（priority の低い順・同じなら付いた順に上書き）
 * → mul のバフ（掛け算）→ 1〜72000 tick に収める。大漁の数は足し算、確率は一番高い値、経験値は掛け算。
 */
public final class FishingSettings {
    private FishingSettings() {
    }

    public static final int MIN_TICKS = 1;
    public static final int MAX_TICKS = 72000;
    /** バニラの巻ける猶予（FishingHook の nibble = 20〜40） */
    public static final Range VANILLA_BITE = new Range(20, 40);

    // ------------------------------------------------------------------ 値

    /** min〜max の tick。毎回この中からランダムに選ぶ */
    public static final class Range {
        public final int min;
        public final int max;

        public Range(int min, int max) {
            this.min = min;
            this.max = max;
        }

        public int roll() {
            return min >= max ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
        }

        Range times(double m) {
            return new Range((int) Math.round(min * m), (int) Math.round(max * m));
        }

        Range clamp() {
            int a = Math.max(MIN_TICKS, Math.min(MAX_TICKS, min));
            int b = Math.max(MIN_TICKS, Math.min(MAX_TICKS, max));
            return new Range(Math.min(a, b), Math.max(a, b));
        }

        @Override
        public String toString() {
            return min == max ? String.valueOf(min) : min + "to" + max;
        }
    }

    /** 1 つの竿・1 つのバフが決める値。書いていない項目は null */
    public static final class Values {
        public Range wait, approach, bite;          // set のとき
        public Double waitMul, approachMul, biteMul; // mul のとき
        public Range extra;
        public Double extraChance;
        public Double exp;
        public Boolean ignoreLure;
        public Boolean ignoreWeather;

        public boolean isEmpty() {
            return wait == null && approach == null && bite == null && waitMul == null && approachMul == null
                    && biteMul == null && extra == null && extraChance == null && exp == null
                    && ignoreLure == null && ignoreWeather == null;
        }
    }

    /** 釣りバフ・onFishAura など、時間つきで効く物 */
    public interface Source {
        String name();

        boolean isMul();

        int priority();

        long order();

        Values values();

        /** 釣れたときに呼ばれる（回数で切れるバフ用） */
        default void onCaught() {
        }

        /** 表示用（残り時間など）。無ければ空 */
        default String describe() {
            return "";
        }
    }

    // ------------------------------------------------------------------ いま効いているバフ

    private static final Map<UUID, List<Source>> SOURCES = new ConcurrentHashMap<>();
    private static final AtomicLong ORDER = new AtomicLong();

    public static long nextOrder() {
        return ORDER.incrementAndGet();
    }

    public static void add(UUID player, Source s) {
        SOURCES.computeIfAbsent(player, k -> new java.util.concurrent.CopyOnWriteArrayList<>()).add(s);
    }

    public static void remove(UUID player, Source s) {
        List<Source> list = SOURCES.get(player);
        if (list == null) return;
        list.remove(s);
        if (list.isEmpty()) SOURCES.remove(player, list);
    }

    public static List<Source> sources(UUID player) {
        List<Source> list = SOURCES.get(player);
        return list == null ? List.of() : new ArrayList<>(list);
    }

    public static boolean has(UUID player, String name) {
        for (Source s : sources(player)) {
            if (s.name().equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    public static void onCaught(UUID player) {
        for (Source s : sources(player)) s.onCaught();
    }

    // ------------------------------------------------------------------ 決めた結果

    public static final class Resolved {
        public Range wait;
        public Range approach;
        /** null ならバニラのまま（書き換えない） */
        public Range bite;
        public boolean applyLure;
        public boolean rain;
        public boolean sky;
        public Range extra = new Range(0, 0);
        public double extraChance = 1.0;
        public double exp = 1.0;
        public final List<String> parts = new ArrayList<>();

        public String summary() {
            return String.join(" ＋ ", parts.isEmpty() ? List.of("バニラ") : parts);
        }
    }

    /**
     * @param base     いまの浮きの値（Paper の既定）
     * @param rodId    竿の MM アイテム名（無ければ null）
     * @param rod      竿の LMMMFishing（無ければ null）
     */
    public static Resolved resolve(Resolved base, String rodId, Values rod, UUID player) {
        Resolved r = base;
        boolean waitWritten = false;
        Boolean ignoreLure = null;
        Boolean ignoreWeather = null;
        int extraMin = 0, extraMax = 0;
        Double chance = null;
        double exp = 1.0;

        List<Values> setLayers = new ArrayList<>();
        if (rod != null) {
            setLayers.add(rod);
            r.parts.add("竿 " + rodId);
        }
        List<Source> all = sources(player);
        List<Source> sets = new ArrayList<>();
        List<Source> muls = new ArrayList<>();
        for (Source s : all) (s.isMul() ? muls : sets).add(s);
        sets.sort(Comparator.comparingInt(Source::priority).thenComparingLong(Source::order));
        for (Source s : sets) {
            setLayers.add(s.values());
            r.parts.add(s.name() + "(set,p" + s.priority() + ")");
        }
        for (Source s : muls) r.parts.add(s.name() + "(mul)");

        for (Values v : setLayers) {
            if (v.wait != null) {
                r.wait = v.wait;
                waitWritten = true;
            }
            if (v.approach != null) r.approach = v.approach;
            if (v.bite != null) r.bite = v.bite;
            if (v.ignoreLure != null) ignoreLure = v.ignoreLure;
            if (v.ignoreWeather != null) ignoreWeather = v.ignoreWeather;
        }
        for (Source s : muls) {
            Values v = s.values();
            if (v.waitMul != null) r.wait = r.wait.times(v.waitMul);
            if (v.approachMul != null) r.approach = r.approach.times(v.approachMul);
            if (v.biteMul != null) r.bite = (r.bite == null ? VANILLA_BITE : r.bite).times(v.biteMul);
            if (v.ignoreLure != null) ignoreLure = v.ignoreLure;
            if (v.ignoreWeather != null) ignoreWeather = v.ignoreWeather;
        }
        List<Values> everything = new ArrayList<>(setLayers);
        for (Source s : muls) everything.add(s.values());
        for (Values v : everything) {
            if (v.extra != null) {
                extraMin += v.extra.min;
                extraMax += v.extra.max;
            }
            if (v.extraChance != null) chance = chance == null ? v.extraChance : Math.max(chance, v.extraChance);
            if (v.exp != null) exp *= v.exp;
        }

        r.wait = r.wait.clamp();
        r.approach = r.approach.clamp();
        if (r.bite != null) r.bite = r.bite.clamp();
        // Wait を書いたら、ルアーは既定で無視する（LURE:5 だと 500 tick 引かれて書いた数字が効かないため）
        if (ignoreLure != null) r.applyLure = !ignoreLure;
        else if (waitWritten) r.applyLure = false;
        if (Boolean.TRUE.equals(ignoreWeather)) {
            r.rain = false;
            r.sky = false;
        }
        r.extra = new Range(Math.max(0, extraMin), Math.max(0, extraMax));
        r.extraChance = chance == null ? 1.0 : Math.max(0, Math.min(1, chance));
        r.exp = Math.max(0, exp);
        return r;
    }

    // ------------------------------------------------------------------ 竿の設定

    /** 竿が MM アイテムなら、その名前。違えば null */
    public static String rodId(ItemStack rod) {
        if (rod == null) return null;
        try {
            String id = MythicBukkit.inst().getItemManager().getMythicTypeFromItem(rod);
            return id == null || id.isEmpty() ? null : id;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 竿の LMMMFishing。書いていなければ null */
    public static Values rodValues(String rodId) {
        if (rodId == null) return null;
        Optional<MythicItem> item = MythicBukkit.inst().getItemManager().getItem(rodId);
        if (item.isEmpty()) return null;
        MythicConfig cfg = item.get().getConfig();
        if (cfg == null || !cfg.isSet("LMMMFishing")) return null;
        String where = "アイテム " + rodId + " の LMMMFishing";
        Values v = new Values();
        v.wait = parseRange(cfg.getString("LMMMFishing.Wait"), where + ".Wait");
        v.approach = parseRange(cfg.getString("LMMMFishing.Approach"), where + ".Approach");
        v.bite = parseRange(cfg.getString("LMMMFishing.BiteWindow"), where + ".BiteWindow");
        v.extra = parseCount(cfg.getString("LMMMFishing.ExtraCatch"), where + ".ExtraCatch");
        v.extraChance = parseChance(cfg.getString("LMMMFishing.ExtraChance"), where + ".ExtraChance");
        v.exp = parseFactor(cfg.getString("LMMMFishing.ExpMultiplier"), where + ".ExpMultiplier");
        v.ignoreLure = parseSwitch(cfg.getString("LMMMFishing.Lure"), where + ".Lure");
        v.ignoreWeather = parseSwitch(cfg.getString("LMMMFishing.Weather"), where + ".Weather");
        return v.isEmpty() ? null : v;
    }

    // ------------------------------------------------------------------ 読み方（間違いは 1 回だけ警告して既定に戻す）

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    /** 使えない値: 既定の値に戻す */
    private static void warn(String where, String raw, String why) {
        log(where, raw, "は使えません（" + why + "）。既定の値で動かします。");
    }

    /** 直せる値: 直して使う */
    private static void fixed(String where, String raw, String how) {
        log(where, raw, "を直して使います（" + how + "）。");
    }

    private static void log(String where, String raw, String text) {
        if (WARNED.add(where + "=" + raw)) {
            LifeMoreMythicMobs.inst().getLogger().warning("[釣り] " + where + " の値 \"" + raw + "\" " + text);
        }
    }

    /** 30・20to60・1.5s・1.5sto3s */
    public static Range parseRange(String raw, String where) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        String[] parts = s.split("to", -1);
        if (parts.length > 2) {
            warn(where, raw, "20to60 の形で書いてください");
            return null;
        }
        Integer a = ticks(parts[0]);
        Integer b = parts.length == 2 ? ticks(parts[1]) : a;
        if (a == null || b == null) {
            warn(where, raw, "数字か、20to60・1.5s の形で書いてください");
            return null;
        }
        if (a > b) {
            fixed(where, raw, "小さい方を先に書いてください。入れ替えました");
            int t = a;
            a = b;
            b = t;
        }
        if (a < MIN_TICKS || b > MAX_TICKS) {
            fixed(where, raw, MIN_TICKS + "〜" + MAX_TICKS + " tick に収めました");
        }
        return new Range(a, b).clamp();
    }

    private static Integer ticks(String s) {
        s = s.trim();
        try {
            if (s.endsWith("s")) return (int) Math.round(Double.parseDouble(s.substring(0, s.length() - 1)) * 20);
            if (s.endsWith("t")) s = s.substring(0, s.length() - 1);
            return (int) Math.round(Double.parseDouble(s));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 大漁の数: 1・0to2 */
    public static Range parseCount(String raw, String where) {
        if (raw == null || raw.isBlank()) return null;
        String[] parts = raw.trim().toLowerCase(Locale.ROOT).split("to", -1);
        try {
            int a = Integer.parseInt(parts[0].trim());
            int b = parts.length == 2 ? Integer.parseInt(parts[1].trim()) : a;
            if (parts.length > 2 || a < 0 || b < 0) throw new NumberFormatException();
            return new Range(Math.min(a, b), Math.max(a, b));
        } catch (NumberFormatException e) {
            warn(where, raw, "0 以上の整数か 0to2 の形で書いてください");
            return null;
        }
    }

    public static Double parseChance(String raw, String where) {
        Double d = parseDouble(raw, where);
        if (d == null) return null;
        if (d < 0 || d > 1) {
            fixed(where, raw, "0〜1 に収めました");
            return Math.max(0, Math.min(1, d));
        }
        return d;
    }

    public static Double parseFactor(String raw, String where) {
        Double d = parseDouble(raw, where);
        if (d == null) return null;
        if (d < 0) {
            warn(where, raw, "0 以上で書いてください");
            return null;
        }
        return d;
    }

    private static Double parseDouble(String raw, String where) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            warn(where, raw, "数字で書いてください");
            return null;
        }
    }

    /** ignore → true（無視する）・vanilla → false。どちらでもなければ null */
    public static Boolean parseSwitch(String raw, String where) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.equals("ignore") || s.equals("false") || s.equals("off")) return true;
        if (s.equals("vanilla") || s.equals("true") || s.equals("on")) return false;
        warn(where, raw, "ignore か vanilla で書いてください");
        return null;
    }
}
