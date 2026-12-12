package net.azisaba.lifemoremythicmobs.gui;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.spawning.spawners.MythicSpawner;
import net.azisaba.lifemoremythicmobs.util.LegacyText;
import net.azisaba.lifemoremythicmobs.util.SpawnerFiles;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.stream.Collectors;

/**
 * /lmmm spawner list の画面。
 * 画面の種類はタイトルで見分ける（SpawnerManagerListener がタイトルの頭で振り分ける）。
 * どのスポナー・ワールド・グループの札かは、表示名ではなく札に埋めた値（VALUE_KEY）で見分ける。
 */
public class SpawnerManagerGUI {

    public static final String MAIN_TITLE = "スポナー管理 - カテゴリ選択";
    public static final String WORLD_LIST_TITLE = "スポナー管理 - ワールド別";
    public static final String GROUP_LIST_TITLE = "スポナー管理 - グループ別";
    public static final String SPAWNER_LIST_TITLE_PREFIX = "一覧: ";
    public static final String DETAIL_TITLE_PREFIX = "詳細: ";
    public static final String GROUP_EDIT_TITLE_PREFIX = "一括編集: ";
    public static final String INDIVIDUAL_EDIT_TITLE_PREFIX = "個別編集: ";
    public static final String SELECT_EDIT_TITLE = "一括編集(選択)";
    public static final String CONFIRM_DELETE_SELECTED_TITLE = "選択削除の確認";
    public static final String CONFIRM_DELETE_TITLE_PREFIX = "削除の確認: ";

    /** 札に埋める値（スポナー名・ワールド名・グループ名） */
    private static final NamespacedKey VALUE_KEY = Objects.requireNonNull(NamespacedKey.fromString("lifemoremythicmobs:spawner_gui_value"));

    // 一覧の下の段（45〜53）
    public static final int SLOT_PREV = 45;
    public static final int SLOT_SELECT_MODE = 46;
    public static final int SLOT_GROUP_EDIT = 47;
    public static final int SLOT_SELECTED_EDIT = 48;
    public static final int SLOT_BACK_LIST = 49;
    public static final int SLOT_SELECTED_DELETE = 50;
    public static final int SLOT_NEXT = 53;

    // 詳細（27 枠）
    public static final int SLOT_DETAIL_EDIT = 10;
    public static final int SLOT_DETAIL_TELEPORT = 12;
    public static final int SLOT_DETAIL_VISUALIZE = 14;
    public static final int SLOT_DETAIL_DELETE = 16;
    public static final int SLOT_DETAIL_BACK = 22;

    // 編集（36 枠）・確認（27 枠）
    public static final int SLOT_EDIT_BACK = 31;
    public static final int SLOT_CONFIRM_YES = 11;
    public static final int SLOT_CONFIRM_NO = 15;
    public static final int SLOT_CONFIRM_BACK = 22;

    /** スポナーの設定。key は mm spawners set に渡す名前 */
    public enum Setting {
        MOB_TYPE("mobtype", 10, Material.ZOMBIE_SPAWN_EGG, "湧く Mob", "MobType", "このスポナーから湧く MythicMobs の Mob の名前", "例: dbg_dummy"),
        MOB_LEVEL("moblevel", 11, Material.EXPERIENCE_BOTTLE, "Mob のレベル", "MobLevel", "湧いた Mob のレベル", "例: 1 ・ 1to5"),
        AMOUNT("amount", 12, Material.SLIME_BALL, "1 回に湧く数", "Amount", "1 回の湧きで出す数", "例: 1"),
        MAX_MOBS("maxmobs", 13, Material.IRON_INGOT, "同時に居られる数", "MaxMobs", "この数まで湧くと、減るまで湧かない", "例: 5"),
        COOLDOWN("cooldown", 15, Material.CLOCK, "湧く間隔（秒）", "Cooldown", "1 回湧いてから、次に湧くまでの秒数", "例: 30"),
        WARMUP("warmup", 16, Material.CAMPFIRE, "再開までの待ち（秒）", "Warmup", "上限から減ったあと、湧き始めるまでの秒数", "例: 0"),
        RADIUS("radius", 20, Material.COMPASS, "湧く範囲（半径）", "Radius", "スポナーからこのブロック数の中に湧く", "例: 3"),
        ACTIVATION_RANGE("activationrange", 22, Material.BEACON, "動き出す距離", "ActivationRange", "プレイヤーがこの距離の中に居るときだけ湧く", "例: 32"),
        LEASH_RANGE("leashrange", 24, Material.LEAD, "連れ戻す距離", "LeashRange", "Mob がこれより離れるとスポナーへ戻す（0 で戻さない）", "例: 32");

        public final String key;
        public final int slot;
        final Material icon;
        public final String label;
        final String mmName;
        final String help;
        public final String example;

        Setting(String key, int slot, Material icon, String label, String mmName, String help, String example) {
            this.key = key;
            this.slot = slot;
            this.icon = icon;
            this.label = label;
            this.mmName = mmName;
            this.help = help;
            this.example = example;
        }

        public static Setting bySlot(int slot) {
            for (Setting s : values()) {
                if (s.slot == slot) return s;
            }
            return null;
        }

        public static Setting byKey(String key) {
            for (Setting s : values()) {
                if (s.key.equalsIgnoreCase(key)) return s;
            }
            return null;
        }

        /** 今の値（取れなければ ???） */
        public String valueOf(MythicSpawner s) {
            if (s == null) return "???";
            try {
                switch (this) {
                    case MOB_TYPE: return s.getTypeName();
                    case MOB_LEVEL: return SpawnerFiles.mobLevel(s);
                    case AMOUNT: return String.valueOf(s.getClass().getMethod("getMobsPerSpawn").invoke(s));
                    case MAX_MOBS: return String.valueOf(s.getClass().getMethod("getMaxMobs").invoke(s));
                    case COOLDOWN: return String.valueOf(s.getCooldownSeconds());
                    case WARMUP: return String.valueOf(s.getWarmupSeconds());
                    case RADIUS: return String.valueOf(s.getSpawnRadius());
                    case ACTIVATION_RANGE: return trim(s.getActivationRange());
                    case LEASH_RANGE: return trim(s.getLeashRange());
                    default: return "???";
                }
            } catch (Throwable t) {
                return "???";
            }
        }
    }

    // ------------------------------------------------------------------ 入口

    public static void openMain(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, LegacyText.component(MAIN_TITLE));
        fill(inv, 0, 27);
        List<MythicSpawner> all = allSpawners();
        long worlds = all.stream().map(SpawnerManagerGUI::worldOf).filter(Objects::nonNull).distinct().count();
        long groups = all.stream().map(MythicSpawner::getGroup).filter(g -> g != null && !g.isEmpty()).distinct().count();

        inv.setItem(4, createItem(Material.SPAWNER, LegacyText.GOLD + "スポナー管理",
                LegacyText.GRAY + "MythicMobs のスポナーを探して、",
                LegacyText.GRAY + "見る・飛ぶ・設定を変える・消すができます。",
                "",
                LegacyText.YELLOW + "スポナーの数: " + LegacyText.WHITE + all.size()));
        inv.setItem(11, createItem(Material.GRASS_BLOCK, LegacyText.GREEN + "ワールドから探す",
                LegacyText.GRAY + "スポナーがあるワールド: " + LegacyText.WHITE + worlds,
                "",
                LegacyText.YELLOW + "クリックで開く"));
        inv.setItem(15, createItem(Material.CHEST, LegacyText.GOLD + "グループから探す",
                LegacyText.GRAY + "グループの数: " + LegacyText.WHITE + groups,
                LegacyText.GRAY + "グループごとに設定をまとめて変えられます",
                "",
                LegacyText.YELLOW + "クリックで開く"));
        inv.setItem(22, createItem(Material.OAK_DOOR, LegacyText.GRAY + "閉じる"));
        player.openInventory(inv);
    }

    public static void openWorldList(Player player, int page) {
        Map<String, Long> counts = allSpawners().stream()
                .map(SpawnerManagerGUI::worldOf).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(w -> w.toLowerCase(Locale.ROOT), Collectors.counting()));
        // スポナーが多いワールドを先に、無いワールドは後ろへ
        List<World> worlds = new ArrayList<>(Bukkit.getWorlds());
        worlds.sort(Comparator.<World>comparingLong(w -> -counts.getOrDefault(w.getName().toLowerCase(Locale.ROOT), 0L))
                .thenComparing(World::getName));

        int pages = pageCount(worlds.size());
        page = clampPage(page, pages);
        Inventory inv = Bukkit.createInventory(null, 54, LegacyText.component(WORLD_LIST_TITLE));
        int start = page * 45;
        for (int i = 0; i < 45 && (start + i) < worlds.size(); i++) {
            World world = worlds.get(start + i);
            long count = counts.getOrDefault(world.getName().toLowerCase(Locale.ROOT), 0L);
            ItemStack item = count > 0
                    ? createItem(Material.FILLED_MAP, LegacyText.AQUA + world.getName(),
                        LegacyText.GRAY + "スポナー: " + LegacyText.WHITE + count + " 個",
                        "",
                        LegacyText.YELLOW + "クリックで一覧を開く")
                    : createItem(Material.MAP, LegacyText.DARK_GRAY + world.getName(),
                        LegacyText.DARK_GRAY + "スポナーはありません");
            item.setAmount((int) Math.max(1, Math.min(64, count)));
            inv.setItem(i, tag(item, world.getName()));
        }
        bottomBar(inv, page, pages);
        player.openInventory(inv);
    }

    public static void openGroupList(Player player, int page) {
        Map<String, Long> counts = allSpawners().stream()
                .map(MythicSpawner::getGroup).filter(g -> g != null && !g.isEmpty())
                .collect(Collectors.groupingBy(g -> g, TreeMap::new, Collectors.counting()));
        List<String> groups = new ArrayList<>(counts.keySet());

        int pages = pageCount(groups.size());
        page = clampPage(page, pages);
        Inventory inv = Bukkit.createInventory(null, 54, LegacyText.component(GROUP_LIST_TITLE));
        int start = page * 45;
        for (int i = 0; i < 45 && (start + i) < groups.size(); i++) {
            String group = groups.get(start + i);
            long count = counts.get(group);
            ItemStack item = createItem(Material.CHEST, LegacyText.GOLD + group,
                    LegacyText.GRAY + "スポナー: " + LegacyText.WHITE + count + " 個",
                    "",
                    LegacyText.YELLOW + "クリックで一覧を開く");
            item.setAmount((int) Math.max(1, Math.min(64, count)));
            inv.setItem(i, tag(item, group));
        }
        if (groups.isEmpty()) {
            inv.setItem(22, createItem(Material.BARRIER, LegacyText.GRAY + "グループのあるスポナーがありません",
                    LegacyText.DARK_GRAY + "グループは「編集」か /mm spawners set <名前> group <グループ> で付けます"));
        }
        bottomBar(inv, page, pages);
        player.openInventory(inv);
    }

    // ------------------------------------------------------------------ 一覧

    public static void openSpawnerList(Player player, String filterType, String filterValue, int page, Set<String> selected, boolean selectionMode) {
        if (filterType == null || filterValue == null) {
            openMain(player);
            return;
        }
        List<MythicSpawner> spawners = filtered(filterType, filterValue);
        int pages = pageCount(spawners.size());
        page = clampPage(page, pages);
        int selectedCount = selected == null ? 0 : selected.size();

        String title = SPAWNER_LIST_TITLE_PREFIX + filterValue + (pages > 1 ? " (" + (page + 1) + "/" + pages + ")" : "");
        Inventory inv = Bukkit.createInventory(null, 54, LegacyText.component(title));
        int start = page * 45;
        for (int i = 0; i < 45 && (start + i) < spawners.size(); i++) {
            MythicSpawner s = spawners.get(start + i);
            boolean isSelected = selected != null && selected.contains(s.getInternalName());
            inv.setItem(i, createSpawnerItemWithSelectState(s, isSelected, selectionMode));
        }
        if (spawners.isEmpty()) {
            inv.setItem(22, createItem(Material.BARRIER, LegacyText.GRAY + "スポナーはありません"));
        }

        bottomBar(inv, page, pages);

        if (selectionMode) {
            inv.setItem(SLOT_SELECT_MODE, glow(createItem(Material.LIME_DYE, LegacyText.GREEN + "選択モード: ON",
                    LegacyText.GRAY + "スポナーをクリックすると選ぶ／外す。",
                    LegacyText.GRAY + "選んだ物をまとめて変更・削除できます。",
                    "",
                    LegacyText.YELLOW + "クリックで OFF")));
        } else {
            inv.setItem(SLOT_SELECT_MODE, createItem(Material.GRAY_DYE, LegacyText.AQUA + "選択モード: OFF",
                    LegacyText.GRAY + "ON にすると、いくつか選んで",
                    LegacyText.GRAY + "まとめて変更・削除できます。",
                    "",
                    LegacyText.YELLOW + "クリックで ON"));
        }
        if (selectionMode || selectedCount > 0) {
            String countLine = LegacyText.GRAY + "選んだ数: " + LegacyText.WHITE + selectedCount;
            inv.setItem(SLOT_SELECTED_EDIT, selectedCount > 0
                    ? createItem(Material.WRITABLE_BOOK, LegacyText.YELLOW + "選んだ物をまとめて変更", countLine, "", LegacyText.YELLOW + "クリックで開く")
                    : createItem(Material.BOOK, LegacyText.DARK_GRAY + "選んだ物をまとめて変更", countLine, LegacyText.DARK_GRAY + "先にスポナーをクリックして選んでください"));
            inv.setItem(SLOT_SELECTED_DELETE, selectedCount > 0
                    ? createItem(Material.LAVA_BUCKET, LegacyText.RED + "選んだ物を削除", countLine, "", LegacyText.YELLOW + "クリックで確認画面へ")
                    : createItem(Material.BUCKET, LegacyText.DARK_GRAY + "選んだ物を削除", countLine, LegacyText.DARK_GRAY + "先にスポナーをクリックして選んでください"));
        }
        if ("group".equals(filterType)) {
            inv.setItem(SLOT_GROUP_EDIT, createItem(Material.CHEST, LegacyText.GOLD + "このグループをまとめて変更",
                    LegacyText.GRAY + "グループ「" + filterValue + "」の " + spawners.size() + " 個すべてに効きます",
                    "",
                    LegacyText.YELLOW + "クリックで開く"));
        }
        inv.setItem(52, createItem(Material.KNOWLEDGE_BOOK, LegacyText.AQUA + "使い方",
                LegacyText.WHITE + "左クリック" + LegacyText.GRAY + ": 詳細（飛ぶ・削除など）",
                LegacyText.WHITE + "シフト＋左クリック" + LegacyText.GRAY + ": 設定を変える",
                LegacyText.WHITE + "右クリック" + LegacyText.GRAY + ": 場所を光らせる（10 秒）",
                "",
                LegacyText.GRAY + "まとめて変える・消すときは",
                LegacyText.GRAY + "左下の「選択モード」を ON にします"));
        player.openInventory(inv);
    }

    // ------------------------------------------------------------------ 詳細

    public static void openDetail(Player player, String spawnerName) {
        MythicSpawner s = MythicBukkit.inst().getSpawnerManager().getSpawnerByName(spawnerName);
        if (s == null) {
            player.sendMessage(LegacyText.RED + "スポナーが見つかりませんでした（消されたかもしれません）: " + spawnerName);
            return;
        }
        Inventory inv = Bukkit.createInventory(null, 27, LegacyText.component(DETAIL_TITLE_PREFIX + spawnerName));
        fill(inv, 0, 27);
        inv.setItem(4, createSpawnerItem(s, false));
        inv.setItem(SLOT_DETAIL_EDIT, createItem(Material.WRITABLE_BOOK, LegacyText.YELLOW + "設定を変える",
                LegacyText.GRAY + "湧く Mob・数・間隔・範囲など"));
        inv.setItem(SLOT_DETAIL_TELEPORT, createItem(Material.ENDER_PEARL, LegacyText.AQUA + "スポナーへ飛ぶ",
                LegacyText.GRAY + locationText(s)));
        inv.setItem(SLOT_DETAIL_VISUALIZE, createItem(Material.GLOWSTONE_DUST, LegacyText.YELLOW + "場所を光らせる",
                LegacyText.GRAY + "スポナーの位置に光るブロックを 10 秒出します"));
        inv.setItem(SLOT_DETAIL_DELETE, createItem(Material.TNT, LegacyText.RED + "削除する",
                LegacyText.GRAY + "確認画面が出ます"));
        inv.setItem(SLOT_DETAIL_BACK, backItem("一覧へ戻る"));
        player.openInventory(inv);
    }

    public static void openConfirmDelete(Player player, String spawnerName) {
        Inventory inv = Bukkit.createInventory(null, 27, LegacyText.component(CONFIRM_DELETE_TITLE_PREFIX + spawnerName));
        fill(inv, 0, 27);
        MythicSpawner s = MythicBukkit.inst().getSpawnerManager().getSpawnerByName(spawnerName);
        if (s != null) inv.setItem(4, createSpawnerItem(s, false));
        inv.setItem(SLOT_CONFIRM_YES, createItem(Material.RED_CONCRETE, LegacyText.RED + "削除する",
                LegacyText.GRAY + "スポナー「" + spawnerName + "」を消します。",
                LegacyText.GRAY + "Spawners/" + spawnerName + ".yml も消えます。",
                LegacyText.RED + "元に戻せません。"));
        inv.setItem(SLOT_CONFIRM_NO, createItem(Material.LIME_CONCRETE, LegacyText.GREEN + "やめる",
                LegacyText.GRAY + "詳細へ戻ります"));
        player.openInventory(inv);
    }

    public static void openConfirmBulkDeleteSelected(Player player, Set<String> names) {
        Inventory inv = Bukkit.createInventory(null, 27, LegacyText.component(CONFIRM_DELETE_SELECTED_TITLE));
        fill(inv, 0, 27);
        List<String> lore = new ArrayList<>();
        lore.add(LegacyText.GRAY + "選んだ " + LegacyText.WHITE + names.size() + LegacyText.GRAY + " 個のスポナーを消します。");
        lore.add(LegacyText.GRAY + "Spawners/ の yml も消えます。");
        lore.add(LegacyText.RED + "元に戻せません。");
        lore.add("");
        List<String> sorted = new ArrayList<>(names);
        Collections.sort(sorted);
        for (int i = 0; i < Math.min(10, sorted.size()); i++) {
            lore.add(LegacyText.DARK_GRAY + "・" + sorted.get(i));
        }
        if (sorted.size() > 10) lore.add(LegacyText.DARK_GRAY + "ほか " + (sorted.size() - 10) + " 個");
        inv.setItem(SLOT_CONFIRM_YES, createItem(Material.RED_CONCRETE, LegacyText.RED + "まとめて削除する", lore.toArray(new String[0])));
        inv.setItem(SLOT_CONFIRM_NO, createItem(Material.LIME_CONCRETE, LegacyText.GREEN + "やめる", LegacyText.GRAY + "一覧へ戻ります"));
        player.openInventory(inv);
    }

    // ------------------------------------------------------------------ 編集

    public static void openIndividualEdit(Player player, String spawnerName) {
        MythicSpawner s = MythicBukkit.inst().getSpawnerManager().getSpawnerByName(spawnerName);
        if (s == null) {
            player.sendMessage(LegacyText.RED + "スポナーが見つかりませんでした（消されたかもしれません）: " + spawnerName);
            return;
        }
        Inventory inv = Bukkit.createInventory(null, 36, LegacyText.component(INDIVIDUAL_EDIT_TITLE_PREFIX + spawnerName));
        fill(inv, 0, 36);
        inv.setItem(4, createSpawnerItem(s, false));
        for (Setting st : Setting.values()) {
            inv.setItem(st.slot, settingItem(st, "今の値", st.valueOf(s), true));
        }
        inv.setItem(SLOT_EDIT_BACK, backItem("詳細へ戻る"));
        player.openInventory(inv);
    }

    public static void openGroupEdit(Player player, String groupName) {
        List<MythicSpawner> spawners = filtered("group", groupName);
        MythicSpawner rep = spawners.isEmpty() ? null : spawners.get(0);
        Inventory inv = Bukkit.createInventory(null, 36, LegacyText.component(GROUP_EDIT_TITLE_PREFIX + groupName));
        fill(inv, 0, 36);
        inv.setItem(4, createItem(Material.CHEST, LegacyText.GOLD + "グループ: " + groupName,
                LegacyText.GRAY + "変えると " + LegacyText.WHITE + spawners.size() + " 個" + LegacyText.GRAY + " すべてに効きます"));
        for (Setting st : Setting.values()) {
            inv.setItem(st.slot, settingItem(st, "1 個目の値", st.valueOf(rep), false));
        }
        inv.setItem(SLOT_EDIT_BACK, backItem("一覧へ戻る"));
        player.openInventory(inv);
    }

    public static void openSelectedEdit(Player player, Set<String> selectedNames) {
        MythicSpawner rep = null;
        for (String name : selectedNames) {
            rep = MythicBukkit.inst().getSpawnerManager().getSpawnerByName(name);
            if (rep != null) break;
        }
        Inventory inv = Bukkit.createInventory(null, 36, LegacyText.component(SELECT_EDIT_TITLE));
        fill(inv, 0, 36);
        inv.setItem(4, createItem(Material.WRITABLE_BOOK, LegacyText.YELLOW + "選んだスポナー",
                LegacyText.GRAY + "変えると " + LegacyText.WHITE + selectedNames.size() + " 個" + LegacyText.GRAY + " すべてに効きます"));
        for (Setting st : Setting.values()) {
            inv.setItem(st.slot, settingItem(st, "1 個目の値", st.valueOf(rep), false));
        }
        inv.setItem(SLOT_EDIT_BACK, backItem("一覧へ戻る"));
        player.openInventory(inv);
    }

    private static ItemStack settingItem(Setting st, String valueLabel, String value, boolean canRevert) {
        List<String> lore = new ArrayList<>();
        lore.add(LegacyText.GRAY + valueLabel + ": " + LegacyText.WHITE + value);
        lore.add(LegacyText.DARK_GRAY + st.help);
        lore.add("");
        lore.add(LegacyText.YELLOW + "クリック" + LegacyText.GRAY + ": チャットで新しい値を入れる");
        if (canRevert) lore.add(LegacyText.YELLOW + "右クリック" + LegacyText.GRAY + ": 編集を始める前の値に戻す");
        return createItem(st.icon, LegacyText.YELLOW + st.label + LegacyText.DARK_GRAY + " (" + st.mmName + ")", lore.toArray(new String[0]));
    }

    // ------------------------------------------------------------------ スポナーの札

    private static ItemStack createSpawnerItem(MythicSpawner s, boolean withHowTo) {
        List<String> lore = new ArrayList<>();
        lore.add(LegacyText.GRAY + "湧く Mob: " + LegacyText.WHITE + s.getTypeName());
        lore.add(LegacyText.GRAY + "状態: " + statusText(s));
        lore.add(LegacyText.GRAY + "場所: " + LegacyText.WHITE + locationText(s));
        lore.add(LegacyText.GRAY + "グループ: " + LegacyText.WHITE + (s.getGroup() == null || s.getGroup().isEmpty() ? "なし" : s.getGroup()));
        lore.add("");
        lore.add(LegacyText.DARK_GRAY + "同時 " + Setting.MAX_MOBS.valueOf(s) + " 体・1 回 " + Setting.AMOUNT.valueOf(s)
                + " 体・Lv " + Setting.MOB_LEVEL.valueOf(s));
        lore.add(LegacyText.DARK_GRAY + "間隔 " + Setting.COOLDOWN.valueOf(s) + " 秒・待ち " + Setting.WARMUP.valueOf(s)
                + " 秒・範囲 " + Setting.RADIUS.valueOf(s));
        lore.add(LegacyText.DARK_GRAY + "動き出す " + Setting.ACTIVATION_RANGE.valueOf(s) + "・連れ戻す " + Setting.LEASH_RANGE.valueOf(s));
        if (withHowTo) {
            lore.add("");
            lore.add(LegacyText.YELLOW + "左クリック" + LegacyText.GRAY + ": 詳細");
            lore.add(LegacyText.YELLOW + "シフト＋左クリック" + LegacyText.GRAY + ": 設定を変える");
            lore.add(LegacyText.YELLOW + "右クリック" + LegacyText.GRAY + ": 場所を光らせる");
        }
        ItemStack item = createItem(Material.SPAWNER, LegacyText.GOLD + s.getInternalName(), lore.toArray(new String[0]));
        return tag(item, s.getInternalName());
    }

    private static ItemStack createSpawnerItemWithSelectState(MythicSpawner s, boolean selected, boolean selectionMode) {
        if (!selectionMode) return createSpawnerItem(s, true);
        ItemStack item = createSpawnerItem(s, false);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(noItalic(LegacyText.component(
                (selected ? LegacyText.GREEN + "✔ " : LegacyText.DARK_GRAY + "□ ") + LegacyText.GOLD + s.getInternalName())));
        List<Component> lore = new ArrayList<>(meta.lore() == null ? List.of() : meta.lore());
        lore.add(0, noItalic(LegacyText.component(selected ? LegacyText.GREEN + "選んでいます" : LegacyText.GRAY + "選んでいません")));
        lore.add(noItalic(Component.empty()));
        lore.add(noItalic(LegacyText.component(LegacyText.YELLOW + "クリック" + LegacyText.GRAY + ": " + (selected ? "外す" : "選ぶ"))));
        meta.lore(lore);
        if (selected) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        item.setItemMeta(meta);
        return item;
    }

    private static String statusText(MythicSpawner s) {
        try {
            int n = s.getNumberOfMobs();
            String max = Setting.MAX_MOBS.valueOf(s);
            String mobs = LegacyText.WHITE + n + "/" + max + " 体";
            if (s.isOnWarmup()) return mobs + LegacyText.GRAY + "・再開まで " + s.getRemainingWarmupSeconds() + " 秒";
            if (s.isOnCooldown()) return mobs + LegacyText.GRAY + "・次まで " + s.getRemainingCooldownSeconds() + " 秒";
            return mobs;
        } catch (Throwable t) {
            return LegacyText.DARK_GRAY + "取れません";
        }
    }

    private static String locationText(MythicSpawner s) {
        try {
            return s.getLocation().getWorld().getName() + "  " + String.format("%.0f, %.0f, %.0f",
                    s.getLocation().getX(), s.getLocation().getY(), s.getLocation().getZ());
        } catch (Throwable t) {
            return "???";
        }
    }

    // ------------------------------------------------------------------ 部品

    /** 札に埋めた値（無ければ表示名） */
    public static String valueOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        ItemMeta meta = item.getItemMeta();
        String v = meta.getPersistentDataContainer().get(VALUE_KEY, PersistentDataType.STRING);
        if (v != null) return v;
        return meta.displayName() == null ? null : LegacyText.plain(meta.displayName());
    }

    /** 値を埋めた札か（飾りのガラスなどは false） */
    public static boolean hasValue(ItemStack item) {
        return item != null && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(VALUE_KEY, PersistentDataType.STRING);
    }

    private static ItemStack tag(ItemStack item, String value) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(VALUE_KEY, PersistentDataType.STRING, value);
        item.setItemMeta(meta);
        return item;
    }

    private static void bottomBar(Inventory inv, int page, int pages) {
        fill(inv, 45, 54);
        if (page > 0) {
            inv.setItem(SLOT_PREV, createItem(Material.ARROW, LegacyText.YELLOW + "前のページ", LegacyText.GRAY + page + " / " + pages + " ページへ"));
        }
        if (page + 1 < pages) {
            inv.setItem(SLOT_NEXT, createItem(Material.ARROW, LegacyText.YELLOW + "次のページ", LegacyText.GRAY + (page + 2) + " / " + pages + " ページへ"));
        }
        inv.setItem(SLOT_BACK_LIST, backItem("戻る"));
    }

    private static void fill(Inventory inv, int from, int to) {
        ItemStack pane = createItem(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = from; i < to; i++) inv.setItem(i, pane);
    }

    private static ItemStack backItem(String label) {
        return createItem(Material.OAK_DOOR, LegacyText.GRAY + label);
    }

    private static ItemStack glow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.addEnchant(Enchantment.UNBREAKING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack createItem(Material mat, String name, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(noItalic(LegacyText.component(name)));
        if (lore.length > 0) {
            List<Component> lines = new ArrayList<>();
            for (String l : lore) lines.add(noItalic(LegacyText.component(l)));
            meta.lore(lines);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        item.setItemMeta(meta);
        return item;
    }

    private static Component noItalic(Component c) {
        return c.decoration(TextDecoration.ITALIC, false);
    }

    private static List<MythicSpawner> allSpawners() {
        return new ArrayList<>(MythicBukkit.inst().getSpawnerManager().getSpawners());
    }

    private static String worldOf(MythicSpawner s) {
        try {
            return s.getLocation().getWorld().getName();
        } catch (Throwable t) {
            return null;
        }
    }

    public static List<MythicSpawner> filtered(String filterType, String filterValue) {
        return allSpawners().stream()
                .filter(s -> {
                    String v = "world".equals(filterType) ? worldOf(s) : s.getGroup();
                    return v != null && v.equalsIgnoreCase(filterValue);
                })
                .sorted(Comparator.comparing(MythicSpawner::getInternalName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    private static int pageCount(int size) {
        return Math.max(1, (size + 44) / 45);
    }

    private static int clampPage(int page, int pages) {
        return Math.max(0, Math.min(page, pages - 1));
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
