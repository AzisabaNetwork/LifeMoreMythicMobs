package net.azisaba.lifemoremythicmobs.util;

import io.lumine.mythic.bukkit.MythicBukkit;

import java.io.File;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.logging.Logger;

/**
 * スポナーの保存ファイルを消す。
 * MythicMobs は Spawners/&lt;名前&gt;.yml に保存するが、mm spawners remove は spawners/&lt;名前&gt;.yml（小文字）しか消さない。
 * 大文字・小文字を区別する OS（本番の Linux）では Spawners 側が残り、読み直すとスポナーが戻ってくるので、両方を消す。
 */
public final class SpawnerFiles {
    private SpawnerFiles() {
    }

    /**
     * MythicSpawner#getMobLevel() の値を文字列で。戻り値の型が MM の版で違う（5.12.1 は RandomInt、5.14 は PlaceholderInt）ので、
     * 直接呼ぶと版の違うサーバーで NoSuchMethodError になり一覧画面が開けない。リフレクションで呼ぶ。
     */
    public static String mobLevel(Object spawner) {
        try {
            return String.valueOf(spawner.getClass().getMethod("getMobLevel").invoke(spawner));
        } catch (Throwable t) {
            return "?";
        }
    }

    /** Spawners/&lt;name&gt;.yml と spawners/&lt;name&gt;.yml（と MM が使う保存先）を消す。消したファイルの数を返す */
    public static int delete(String name, Logger log) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) {
            return 0;
        }
        MythicBukkit mm = MythicBukkit.inst();
        Set<File> files = new LinkedHashSet<>();
        files.add(new File(new File(mm.getDataFolder(), "Spawners"), name + ".yml"));
        files.add(new File(new File(mm.getDataFolder(), "spawners"), name + ".yml"));
        try {
            files.add(new File(mm.getSpawnerManager().getSpawnerFolder(), name + ".yml"));
        } catch (Throwable ignored) {
            // MM の版で保存先の取り方が変わっていても、上の 2 つは消す
        }
        int n = 0;
        for (File f : files) {
            if (f.isFile()) {
                if (f.delete()) {
                    n++;
                } else if (log != null) {
                    log.warning("[spawner] ファイルを消せませんでした: " + f.getPath());
                }
            }
        }
        return n;
    }
}
