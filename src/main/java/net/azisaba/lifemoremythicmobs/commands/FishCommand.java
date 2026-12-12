package net.azisaba.lifemoremythicmobs.commands;

import net.azisaba.lifemoremythicmobs.LifeMoreMythicMobs;
import net.azisaba.lifemoremythicmobs.listener.FishingRodListener;
import net.azisaba.lifemoremythicmobs.util.FishingSettings;
import net.azisaba.lifemoremythicmobs.util.LegacyText;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** /lmmm fish debug … 投げるたびに決まった値を出す（本人だけ）／ /lmmm fish buffs [プレイヤー] … 付いている釣りバフ */
public class FishCommand extends SubCommand {
    public FishCommand(LifeMoreMythicMobs plugin) {
    }

    @Override
    public @NotNull String getName() {
        return "fish";
    }

    @Override
    public void execute(@NotNull Player player, @NotNull String[] args) {
        execute((CommandSender) player, args);
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        if (sub.equals("debug")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage(LegacyText.RED + "debug はプレイヤーだけが使えます。");
                return;
            }
            if (FishingRodListener.DEBUG.remove(p.getUniqueId())) {
                p.sendMessage(LegacyText.YELLOW + "[釣り] 表示を OFF にしました。");
            } else {
                FishingRodListener.DEBUG.add(p.getUniqueId());
                p.sendMessage(LegacyText.GREEN + "[釣り] 表示を ON にしました。投げるたびに、効いている物と決まった値を出します。");
            }
            return;
        }
        if (sub.equals("buffs")) {
            Player target = args.length >= 2 ? Bukkit.getPlayerExact(args[1]) : (sender instanceof Player p ? p : null);
            if (target == null) {
                sender.sendMessage(LegacyText.RED + "プレイヤーが見つかりません。/lmmm fish buffs <プレイヤー>");
                return;
            }
            List<FishingSettings.Source> list = FishingSettings.sources(target.getUniqueId());
            if (list.isEmpty()) {
                sender.sendMessage(LegacyText.GRAY + "[釣り] " + target.getName() + " に釣りバフは付いていません。");
                return;
            }
            sender.sendMessage(LegacyText.AQUA + "[釣り] " + target.getName() + " の釣りバフ（" + list.size() + " 個）");
            for (FishingSettings.Source s : list) {
                sender.sendMessage(LegacyText.WHITE + "・" + s.name() + LegacyText.GRAY + "（" + (s.isMul() ? "mul" : "set,p" + s.priority()) + "）"
                        + LegacyText.WHITE + " " + s.describe());
            }
            return;
        }
        sender.sendMessage(LegacyText.YELLOW + "使い方: /lmmm fish debug ・ /lmmm fish buffs [プレイヤー]");
    }

    @Override
    public @NotNull List<String> suggest(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("debug", "buffs").stream().filter(s -> s.startsWith(args[0].toLowerCase())).collect(Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("buffs")) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) names.add(p.getName());
            }
            return names;
        }
        return List.of();
    }
}
