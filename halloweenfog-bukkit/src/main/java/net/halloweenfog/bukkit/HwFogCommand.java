package net.halloweenfog.bukkit;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Locale;

/** 管理者向けの状態確認と、実機確認用の手動送信。 */
public final class HwFogCommand implements CommandExecutor, TabCompleter {
    private final HalloweenFogPlugin plugin;

    public HwFogCommand(HalloweenFogPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("halloweenfog.admin")) {
            sender.sendMessage("権限がありません。");
            return true;
        }
        if (args.length == 0) return false;
        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("status") && args.length == 1) {
            sender.sendMessage(plugin.status());
        } else if (action.equals("reload") && args.length == 1) {
            plugin.reloadConfig();
            try {
                plugin.configure();
                sender.sendMessage("HalloweenFog の設定を再読込しました。");
            } catch (IllegalArgumentException ex) {
                sender.sendMessage("再読込できません。従来の監視を継続します: " + ex.getMessage());
            }
        } else if ((action.equals("on") || action.equals("off")) && args.length == 2) {
            var player = plugin.getServer().getPlayerExact(args[1]);
            if (player == null) {
                sender.sendMessage("オンラインのプレイヤーが見つかりません: " + args[1]);
                return true;
            }
            plugin.sendFog(player, action.equals("on"));
            sender.sendMessage(player.getName() + " に霧の " + action + " を送信しました。");
        } else {
            return false;
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("halloweenfog.admin")) return List.of();
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            return List.of("status", "reload", "on", "off").stream()
                    .filter(value -> value.startsWith(prefix)).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("on") || args[0].equalsIgnoreCase("off"))) {
            return plugin.getServer().getOnlinePlayers().stream().map(player -> player.getName())
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        return List.of();
    }
}
