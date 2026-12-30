package kr.kimholo8.simplehome;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class SimpleHome extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private static final int MAX_HOMES = 3;
    private final Map<UUID, LinkedHashMap<String, Location>> homes = new HashMap<>();
    private File dataFile;
    private YamlConfiguration data;

    @Override public void onEnable() {
        dataFile = new File(getDataFolder(), "homes.yml");
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        data = YamlConfiguration.loadConfiguration(dataFile);
        loadHomes();
        for (String name : List.of("sethome", "home", "homes", "delhome")) {
            Objects.requireNonNull(getCommand(name)).setExecutor(this);
            Objects.requireNonNull(getCommand(name)).setTabCompleter(this);
        }
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("SimpleHome 1.0.0 활성화 완료");
    }

    @Override public void onDisable() { saveHomes(); }

    private void loadHomes() {
        ConfigurationSection root = data.getConfigurationSection("players");
        if (root == null) return;
        for (String uuidText : root.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(uuidText);
                ConfigurationSection section = root.getConfigurationSection(uuidText);
                LinkedHashMap<String, Location> playerHomes = new LinkedHashMap<>();
                if (section != null) for (String name : section.getKeys(false)) {
                    String path = uuidText + "." + name;
                    String worldName = data.getString("players." + path + ".world");
                    World world = worldName == null ? null : Bukkit.getWorld(worldName);
                    if (world == null) continue;
                    playerHomes.put(name, new Location(world,
                        data.getDouble("players." + path + ".x"),
                        data.getDouble("players." + path + ".y"),
                        data.getDouble("players." + path + ".z"),
                        (float) data.getDouble("players." + path + ".yaw"),
                        (float) data.getDouble("players." + path + ".pitch")));
                }
                homes.put(uuid, playerHomes);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void saveHomes() {
        data.set("players", null);
        for (var entry : homes.entrySet()) for (var home : entry.getValue().entrySet()) {
            String path = "players." + entry.getKey() + "." + home.getKey();
            Location loc = home.getValue();
            data.set(path + ".world", loc.getWorld().getName());
            data.set(path + ".x", loc.getX()); data.set(path + ".y", loc.getY()); data.set(path + ".z", loc.getZ());
            data.set(path + ".yaw", loc.getYaw()); data.set(path + ".pitch", loc.getPitch());
        }
        try { data.save(dataFile); } catch (IOException e) { getLogger().severe("홈 데이터 저장 실패: " + e.getMessage()); }
    }

    private LinkedHashMap<String, Location> getHomes(Player player) {
        return homes.computeIfAbsent(player.getUniqueId(), ignored -> new LinkedHashMap<>());
    }
    private String color(String s) { return ChatColor.translateAlternateColorCodes('&', s); }
    private boolean validName(String name) { return name.matches("[가-힣a-zA-Z0-9_-]{1,16}"); }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("플레이어만 사용할 수 있는 명령어입니다."); return true; }
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        if (cmd.equals("homes") || (cmd.equals("home") && args.length == 0)) { openHomeGui(player); return true; }
        if (cmd.equals("sethome")) {
            if (args.length != 1) { player.sendMessage(color("&e사용법: /sethome <홈이름>")); return true; }
            String name = args[0];
            if (!validName(name)) { player.sendMessage(color("&c홈 이름은 한글, 영문, 숫자, _, -로 1~16자 입력해 주세요.")); return true; }
            var map = getHomes(player);
            if (!map.containsKey(name) && map.size() >= MAX_HOMES) { player.sendMessage(color("&c홈은 최대 3개까지 설정할 수 있습니다. 기존 홈을 삭제해 주세요.")); return true; }
            map.put(name, player.getLocation().clone()); saveHomes();
            player.sendMessage(color("&a홈 '&f" + name + "&a'을(를) 현재 위치에 저장했습니다."));
            return true;
        }
        if (cmd.equals("home")) {
            if (args.length != 1) { player.sendMessage(color("&e사용법: /home <홈이름>")); return true; }
            Location loc = getHomes(player).get(args[0]);
            if (loc == null) { player.sendMessage(color("&c해당 이름의 홈이 없습니다.")); return true; }
            player.teleportAsync(loc.clone());
            player.sendMessage(color("&a홈 '&f" + args[0] + "&a'(으)로 이동합니다."));
            return true;
        }
        if (cmd.equals("delhome")) {
            if (args.length != 1) { player.sendMessage(color("&e사용법: /delhome <홈이름>")); return true; }
            if (getHomes(player).remove(args[0]) == null) { player.sendMessage(color("&c해당 이름의 홈이 없습니다.")); return true; }
            saveHomes(); player.sendMessage(color("&a홈 '&f" + args[0] + "&a'을(를) 삭제했습니다.")); return true;
        }
        return true;
    }

    private void openHomeGui(Player player) {
        Inventory inv = Bukkit.createInventory(new HomeHolder(), 27, color("&8내 홈 목록"));
        var map = getHomes(player);
        int[] slots = {11, 13, 15};
        int i = 0;
        for (var entry : map.entrySet()) {
            Location loc = entry.getValue();
            ItemStack item = new ItemStack(Material.RECOVERY_COMPASS);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(color("&a" + entry.getKey()));
            meta.setLore(List.of(color("&7월드: &f" + loc.getWorld().getName()),
                color("&7좌클릭: &a이동하기"), color("&7우클릭: &c삭제하기")));
            item.setItemMeta(meta); inv.setItem(slots[i++], item);
        }
        if (map.isEmpty()) {
            ItemStack empty = new ItemStack(Material.BARRIER);
            ItemMeta meta = empty.getItemMeta(); meta.setDisplayName(color("&c저장된 홈이 없습니다."));
            meta.setLore(List.of(color("&7/sethome <홈이름> 으로 홈을 설정하세요.")));
            empty.setItemMeta(meta); inv.setItem(13, empty);
        }
        player.openInventory(inv);
    }

    @EventHandler public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !(event.getView().getTopInventory().getHolder(false) instanceof HomeHolder)) return;
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        ItemStack item = event.getCurrentItem();
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasDisplayName()) return;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        var map = getHomes(player);
        Location loc = map.get(name);
        if (loc == null) return;
        if (event.getClick().isLeftClick()) {
            player.closeInventory(); player.teleportAsync(loc.clone());
            player.sendMessage(color("&a홈 '&f" + name + "&a'(으)로 이동합니다."));
        } else if (event.getClick().isRightClick()) {
            map.remove(name); saveHomes(); openHomeGui(player);
            player.sendMessage(color("&a홈 '&f" + name + "&a'을(를) 삭제했습니다."));
        }
    }

    @EventHandler public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof HomeHolder) event.setCancelled(true);
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player) || args.length != 1) return Collections.emptyList();
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        if (cmd.equals("home") || cmd.equals("delhome")) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return getHomes(player).keySet().stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        return Collections.emptyList();
    }

    private static final class HomeHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }
}