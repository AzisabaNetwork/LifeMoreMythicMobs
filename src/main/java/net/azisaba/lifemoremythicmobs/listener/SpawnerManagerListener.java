package net.azisaba.lifemoremythicmobs.listener;

import io.lumine.mythic.api.adapters.AbstractLocation;
import io.lumine.mythic.bukkit.BukkitAdapter;
import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.spawning.spawners.MythicSpawner;
import net.azisaba.lifemoremythicmobs.LifeMoreMythicMobs;
import net.azisaba.lifemoremythicmobs.gui.SpawnerManagerGUI;
import net.azisaba.lifemoremythicmobs.util.LegacyText;
import net.azisaba.lifemoremythicmobs.util.SpawnerFiles;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SpawnerManagerListener implements Listener {

    private final LifeMoreMythicMobs plugin;
    private final Map<UUID, String> currentFilterType = new HashMap<>();
    private final Map<UUID, String> currentFilterValue = new HashMap<>();
    private final Map<UUID, Integer> currentPage = new HashMap<>();
    private final Map<UUID, String> pendingGroupEditSetting = new HashMap<>();
    private final Map<UUID, String> pendingIndividualSpawner = new HashMap<>();
    private final Map<UUID, String> pendingIndividualEditSetting = new HashMap<>();
    private final Map<UUID, Map<String, String>> originalIndividualSettings = new HashMap<>();
    // Multi-select state
    private final Map<UUID, java.util.Set<String>> selectedSpawners = new HashMap<>();
    private final Map<UUID, Boolean> selectionMode = new HashMap<>();
    private final Map<UUID, String> pendingSelectedEditSetting = new HashMap<>();

    public SpawnerManagerListener(LifeMoreMythicMobs plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        String title = LegacyText.plain(event.getView().title());
        if (!title.startsWith("スポナー管理") &&
            !title.startsWith(SpawnerManagerGUI.SPAWNER_LIST_TITLE_PREFIX) &&
            !title.startsWith(SpawnerManagerGUI.DETAIL_TITLE_PREFIX) &&
            !title.startsWith(SpawnerManagerGUI.GROUP_EDIT_TITLE_PREFIX) &&
            !title.startsWith(SpawnerManagerGUI.INDIVIDUAL_EDIT_TITLE_PREFIX) &&
            !title.startsWith(SpawnerManagerGUI.CONFIRM_DELETE_TITLE_PREFIX) &&
            !title.equals(SpawnerManagerGUI.SELECT_EDIT_TITLE) &&
            !title.equals(SpawnerManagerGUI.CONFIRM_DELETE_SELECTED_TITLE)) {
            return;
        }

        event.setCancelled(true);
        Player player = (Player) event.getWhoClicked();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;
        if (clicked.getType() == Material.GRAY_STAINED_GLASS_PANE) return;   // 飾り
        int slot = event.getRawSlot();
        if (slot >= event.getView().getTopInventory().getSize()) return;    // 自分の持ち物

        UUID id = player.getUniqueId();

        if (title.equals(SpawnerManagerGUI.MAIN_TITLE)) {
            if (slot == 11) {
                clearSelection(player);
                currentPage.put(id, 0);
                SpawnerManagerGUI.openWorldList(player, 0);
            } else if (slot == 15) {
                clearSelection(player);
                currentPage.put(id, 0);
                SpawnerManagerGUI.openGroupList(player, 0);
            } else if (slot == 22) {
                player.closeInventory();
            }
        }
        else if (title.equals(SpawnerManagerGUI.WORLD_LIST_TITLE) || title.equals(SpawnerManagerGUI.GROUP_LIST_TITLE)) {
            boolean world = title.equals(SpawnerManagerGUI.WORLD_LIST_TITLE);
            if (slot < 45) {
                if (!SpawnerManagerGUI.hasValue(clicked)) return;
                String value = SpawnerManagerGUI.valueOf(clicked);
                currentFilterType.put(id, world ? "world" : "group");
                currentFilterValue.put(id, value);
                currentPage.put(id, 0);
                clearSelection(player);
                openList(player);
            } else if (slot == SpawnerManagerGUI.SLOT_PREV || slot == SpawnerManagerGUI.SLOT_NEXT) {
                int page = Math.max(0, currentPage.getOrDefault(id, 0) + (slot == SpawnerManagerGUI.SLOT_NEXT ? 1 : -1));
                currentPage.put(id, page);
                if (world) SpawnerManagerGUI.openWorldList(player, page);
                else SpawnerManagerGUI.openGroupList(player, page);
            } else if (slot == SpawnerManagerGUI.SLOT_BACK_LIST) {
                clearSelection(player);
                SpawnerManagerGUI.openMain(player);
            }
        }
        else if (title.startsWith(SpawnerManagerGUI.SPAWNER_LIST_TITLE_PREFIX)) {
            if (slot < 45) {
                if (!SpawnerManagerGUI.hasValue(clicked)) return;
                String spawnerName = SpawnerManagerGUI.valueOf(clicked);
                if (isSelectionMode(player)) {
                    Set<String> set = getSelected(player);
                    if (!set.remove(spawnerName)) set.add(spawnerName);
                    openList(player);
                } else if (event.getClick() == ClickType.RIGHT) {
                    visualizeSpawner(player, spawnerName);
                } else if (event.getClick() == ClickType.SHIFT_LEFT) {
                    saveOriginalSettings(player, spawnerName);
                    SpawnerManagerGUI.openIndividualEdit(player, spawnerName);
                } else {
                    SpawnerManagerGUI.openDetail(player, spawnerName);
                }
            } else if (slot == SpawnerManagerGUI.SLOT_GROUP_EDIT && "group".equals(currentFilterType.get(id))) {
                SpawnerManagerGUI.openGroupEdit(player, currentFilterValue.get(id));
            } else if (slot == SpawnerManagerGUI.SLOT_SELECT_MODE) {
                selectionMode.put(id, !isSelectionMode(player));
                openList(player);
            } else if (slot == SpawnerManagerGUI.SLOT_SELECTED_EDIT) {
                Set<String> set = getSelected(player);
                if (set.isEmpty()) {
                    player.sendMessage(LegacyText.RED + "まだ何も選んでいません。スポナーをクリックして選んでください。");
                    return;
                }
                SpawnerManagerGUI.openSelectedEdit(player, set);
            } else if (slot == SpawnerManagerGUI.SLOT_SELECTED_DELETE) {
                Set<String> set = getSelected(player);
                if (set.isEmpty()) {
                    player.sendMessage(LegacyText.RED + "まだ何も選んでいません。スポナーをクリックして選んでください。");
                    return;
                }
                SpawnerManagerGUI.openConfirmBulkDeleteSelected(player, set);
            } else if (slot == SpawnerManagerGUI.SLOT_PREV || slot == SpawnerManagerGUI.SLOT_NEXT) {
                int page = Math.max(0, currentPage.getOrDefault(id, 0) + (slot == SpawnerManagerGUI.SLOT_NEXT ? 1 : -1));
                currentPage.put(id, page);
                openList(player);
            } else if (slot == SpawnerManagerGUI.SLOT_BACK_LIST) {
                clearSelection(player);
                if ("group".equals(currentFilterType.get(id))) SpawnerManagerGUI.openGroupList(player, 0);
                else SpawnerManagerGUI.openWorldList(player, 0);
            }
        }
        else if (title.startsWith(SpawnerManagerGUI.DETAIL_TITLE_PREFIX)) {
            String spawnerName = title.substring(SpawnerManagerGUI.DETAIL_TITLE_PREFIX.length());
            if (slot == SpawnerManagerGUI.SLOT_DETAIL_EDIT) {
                saveOriginalSettings(player, spawnerName);
                SpawnerManagerGUI.openIndividualEdit(player, spawnerName);
            } else if (slot == SpawnerManagerGUI.SLOT_DETAIL_TELEPORT) {
                MythicSpawner s = MythicBukkit.inst().getSpawnerManager().getSpawnerByName(spawnerName);
                if (s != null) {
                    player.teleport(BukkitAdapter.adapt(s.getLocation()).add(0.5, 1, 0.5));
                    player.sendMessage(LegacyText.GREEN + "スポナーへ飛びました: " + spawnerName);
                }
            } else if (slot == SpawnerManagerGUI.SLOT_DETAIL_VISUALIZE) {
                visualizeSpawner(player, spawnerName);
            } else if (slot == SpawnerManagerGUI.SLOT_DETAIL_DELETE) {
                SpawnerManagerGUI.openConfirmDelete(player, spawnerName);
            } else if (slot == SpawnerManagerGUI.SLOT_DETAIL_BACK) {
                openList(player);
            }
        }
        else if (title.startsWith(SpawnerManagerGUI.CONFIRM_DELETE_TITLE_PREFIX)) {
            String spawnerName = title.substring(SpawnerManagerGUI.CONFIRM_DELETE_TITLE_PREFIX.length());
            if (slot == SpawnerManagerGUI.SLOT_CONFIRM_YES) {
                deleteSpawner(spawnerName);
                if (MythicBukkit.inst().getSpawnerManager().getSpawnerByName(spawnerName) == null) {
                    player.sendMessage(LegacyText.RED + "スポナーを削除しました: " + spawnerName);
                } else {
                    player.sendMessage(LegacyText.RED + "削除できませんでした: " + spawnerName + "（コンソールを見てください）");
                }
                getSelected(player).remove(spawnerName);
                openList(player);
            } else if (slot == SpawnerManagerGUI.SLOT_CONFIRM_NO || slot == SpawnerManagerGUI.SLOT_CONFIRM_BACK) {
                SpawnerManagerGUI.openDetail(player, spawnerName);
            }
        }
        else if (title.equals(SpawnerManagerGUI.CONFIRM_DELETE_SELECTED_TITLE)) {
            if (slot == SpawnerManagerGUI.SLOT_CONFIRM_YES) {
                Set<String> set = getSelected(player);
                if (set.isEmpty()) {
                    player.sendMessage(LegacyText.RED + "選ばれていません。");
                    openList(player);
                    return;
                }
                int n = 0;
                for (String name : new java.util.ArrayList<>(set)) {
                    deleteSpawner(name);
                    if (MythicBukkit.inst().getSpawnerManager().getSpawnerByName(name) == null) n++;
                }
                player.sendMessage(LegacyText.RED + "選んだ " + n + " 個のスポナーを削除しました。"
                        + (n < set.size() ? LegacyText.GRAY + "（" + (set.size() - n) + " 個は消せませんでした）" : ""));
                clearSelection(player);
                openList(player);
            } else if (slot == SpawnerManagerGUI.SLOT_CONFIRM_NO || slot == SpawnerManagerGUI.SLOT_CONFIRM_BACK) {
                openList(player);
            }
        }
        else if (title.startsWith(SpawnerManagerGUI.INDIVIDUAL_EDIT_TITLE_PREFIX)) {
            String spawnerName = title.substring(SpawnerManagerGUI.INDIVIDUAL_EDIT_TITLE_PREFIX.length());
            if (slot == SpawnerManagerGUI.SLOT_EDIT_BACK) {
                SpawnerManagerGUI.openDetail(player, spawnerName);
                return;
            }
            SpawnerManagerGUI.Setting setting = SpawnerManagerGUI.Setting.bySlot(slot);
            if (setting == null) return;
            if (event.getClick() == ClickType.RIGHT) {
                Map<String, String> original = originalIndividualSettings.get(id);
                if (original != null && original.containsKey(setting.key)) {
                    String originalValue = original.get(setting.key);
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mm s set " + spawnerName + " " + setting.key + " " + originalValue);
                    player.sendMessage(LegacyText.GREEN + spawnerName + " の「" + setting.label + "」を編集前の値 (" + originalValue + ") に戻しました。");
                    SpawnerManagerGUI.openIndividualEdit(player, spawnerName);
                } else {
                    player.sendMessage(LegacyText.RED + "編集前の値が見つかりません。");
                }
                return;
            }
            pendingIndividualSpawner.put(id, spawnerName);
            pendingIndividualEditSetting.put(id, setting.key);
            askValue(player, setting, "スポナー「" + spawnerName + "」");
        }
        else if (title.startsWith(SpawnerManagerGUI.GROUP_EDIT_TITLE_PREFIX)) {
            if (slot == SpawnerManagerGUI.SLOT_EDIT_BACK) {
                openList(player);
                return;
            }
            SpawnerManagerGUI.Setting setting = SpawnerManagerGUI.Setting.bySlot(slot);
            if (setting == null) return;
            pendingGroupEditSetting.put(id, setting.key);
            askValue(player, setting, "グループ「" + currentFilterValue.get(id) + "」のすべてのスポナー");
        }
        else if (title.equals(SpawnerManagerGUI.SELECT_EDIT_TITLE)) {
            if (slot == SpawnerManagerGUI.SLOT_EDIT_BACK) {
                openList(player);
                return;
            }
            SpawnerManagerGUI.Setting setting = SpawnerManagerGUI.Setting.bySlot(slot);
            if (setting == null) return;
            pendingSelectedEditSetting.put(id, setting.key);
            askValue(player, setting, "選んだ " + getSelected(player).size() + " 個のスポナー");
        }
    }

    private void openList(Player player) {
        UUID id = player.getUniqueId();
        SpawnerManagerGUI.openSpawnerList(player, currentFilterType.get(id), currentFilterValue.get(id),
                currentPage.getOrDefault(id, 0), getSelected(player), isSelectionMode(player));
    }

    /** mm spawners remove は spawners/（小文字）しか消さないので、Spawners/ の yml も消す */
    private void deleteSpawner(String name) {
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mm spawners remove " + name);
        SpawnerFiles.delete(name, plugin.getLogger());
    }

    private void askValue(Player player, SpawnerManagerGUI.Setting setting, String target) {
        player.closeInventory();
        player.sendMessage(LegacyText.YELLOW + target + " の「" + setting.label + "」を変えます。");
        player.sendMessage(LegacyText.YELLOW + "新しい値をチャットに入力してください。" + LegacyText.GRAY + "（" + setting.example + "）");
        player.sendMessage(LegacyText.GRAY + "やめるときは cancel と入力します。");
    }

    private static String label(String key) {
        SpawnerManagerGUI.Setting s = SpawnerManagerGUI.Setting.byKey(key);
        return s == null ? key : s.label;
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        // レガシーなチャットイベント（1.15系〜）
        Player player = event.getPlayer();
        String message = event.getMessage();
        boolean handled = handleChatInput(player, message);
        if (handled) {
            event.setCancelled(true);
        }
    }

    // 共通のチャット入力処理。処理した場合 true を返す（元のチャット送信はキャンセルされるべき）。
    // チャットは別スレッドで届くので、mm コマンドと画面はメインスレッドで動かす。
    private boolean handleChatInput(Player player, String rawMessage) {
        UUID id = player.getUniqueId();
        boolean waitingIndividual = pendingIndividualEditSetting.containsKey(id);
        boolean waitingSelected = pendingSelectedEditSetting.containsKey(id);
        boolean waitingGroup = pendingGroupEditSetting.containsKey(id);
        if (!waitingIndividual && !waitingSelected && !waitingGroup) return false;

        String value = rawMessage.trim();
        boolean cancel = value.equalsIgnoreCase("cancel");

        if (waitingIndividual) {
            String spawnerName = pendingIndividualSpawner.remove(id);
            String setting = pendingIndividualEditSetting.remove(id);
            runSync(() -> {
                if (cancel) {
                    player.sendMessage(LegacyText.RED + "変更をやめました。");
                } else {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mm s set " + spawnerName + " " + setting + " " + value);
                    player.sendMessage(LegacyText.GREEN + spawnerName + " の「" + label(setting) + "」を " + value + " にしました。");
                }
                SpawnerManagerGUI.openIndividualEdit(player, spawnerName);
            });
            return true;
        }

        if (waitingSelected) {
            String setting = pendingSelectedEditSetting.remove(id);
            Set<String> set = new java.util.HashSet<>(getSelected(player));
            runSync(() -> {
                if (cancel) {
                    player.sendMessage(LegacyText.RED + "変更をやめました。");
                } else if (set.isEmpty()) {
                    player.sendMessage(LegacyText.RED + "選ばれていません。");
                } else {
                    for (String name : set) {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mm s set " + name + " " + setting + " " + value);
                    }
                    player.sendMessage(LegacyText.GREEN + "選んだ " + set.size() + " 個の「" + label(setting) + "」を " + value + " にしました。");
                }
                SpawnerManagerGUI.openSelectedEdit(player, getSelected(player));
            });
            return true;
        }

        String setting = pendingGroupEditSetting.remove(id);
        String group = currentFilterValue.get(id);
        runSync(() -> {
            if (cancel) {
                player.sendMessage(LegacyText.RED + "変更をやめました。");
            } else {
                java.util.List<MythicSpawner> spawners = SpawnerManagerGUI.filtered("group", group);
                if (spawners.isEmpty()) {
                    player.sendMessage(LegacyText.RED + "対象のスポナーが見つかりませんでした。");
                } else {
                    for (MythicSpawner s : spawners) {
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "mm s set " + s.getInternalName() + " " + setting + " " + value);
                    }
                    player.sendMessage(LegacyText.GREEN + "グループ「" + group + "」の " + spawners.size() + " 個の「" + label(setting) + "」を " + value + " にしました。");
                }
            }
            SpawnerManagerGUI.openGroupEdit(player, group);
        });
        return true;
    }

    private void runSync(Runnable r) {
        new BukkitRunnable() {
            @Override
            public void run() {
                r.run();
            }
        }.runTask(plugin);
    }

    @EventHandler
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        Entity entity = event.getRightClicked();
        if (entity.hasMetadata("LMMM_VISUALIZE_SPAWNER")) {
            event.setCancelled(true);
            String spawnerName = entity.getMetadata("LMMM_VISUALIZE_SPAWNER").get(0).asString();
            SpawnerManagerGUI.openDetail(event.getPlayer(), spawnerName);
        }
    }

    private void visualizeSpawner(Player player, String spawnerName) {
        MythicSpawner s = MythicBukkit.inst().getSpawnerManager().getSpawnerByName(spawnerName);
        if (s == null) return;

        AbstractLocation aloc = s.getLocation();
        Location loc = BukkitAdapter.adapt(aloc).add(0.5, 0, 0.5);
        
        player.sendMessage(LegacyText.GREEN + "スポナー '" + spawnerName + "' の位置を可視化しています (10秒間)");

        org.bukkit.entity.FallingBlock fb = loc.getWorld().spawnFallingBlock(loc, org.bukkit.Material.SPAWNER.createBlockData());
        fb.setGravity(false);
        fb.setGlowing(true);
        fb.setDropItem(false);
        fb.setInvulnerable(true);
        fb.setMetadata("LMMM_VISUALIZE_SPAWNER", new FixedMetadataValue(plugin, spawnerName));

        new BukkitRunnable() {
            @Override
            public void run() {
                if (fb.isValid()) {
                    fb.remove();
                }
            }
        }.runTaskLater(plugin, 200L);
    }

    private void saveOriginalSettings(Player player, String spawnerName) {
        MythicSpawner s = MythicBukkit.inst().getSpawnerManager().getSpawnerByName(spawnerName);
        if (s == null) return;

        Map<String, String> settings = new HashMap<>();
        for (SpawnerManagerGUI.Setting st : SpawnerManagerGUI.Setting.values()) {
            String v = st.valueOf(s);
            if (!"???".equals(v)) settings.put(st.key, v);
        }

        originalIndividualSettings.put(player.getUniqueId(), settings);
    }

    private java.util.Set<String> getSelected(Player player) {
        return selectedSpawners.computeIfAbsent(player.getUniqueId(), k -> new java.util.HashSet<>());
    }

    private boolean isSelectionMode(Player player) {
        return selectionMode.getOrDefault(player.getUniqueId(), false);
    }

    private void clearSelection(Player player) {
        java.util.Set<String> set = selectedSpawners.get(player.getUniqueId());
        if (set != null) set.clear();
        selectionMode.put(player.getUniqueId(), false);
    }
}
