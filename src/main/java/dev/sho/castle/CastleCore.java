package dev.sho.castle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.material.Bed;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/**
 * Mini Castle test server core for Minecraft 1.8.9 (Paper 1.8.8).
 * Map generation, teams, beds, generators, streak points, scoreboard,
 * and a strict built-in anticheat for local testing.
 */
public class CastleCore extends JavaPlugin implements Listener {
    private static final int FLOOR_Y = 64;
    private final Map<UUID, String> teams = new HashMap<UUID, String>();
    private final Map<String, Boolean> beds = new HashMap<String, Boolean>();
    private final Map<String, Location> bedLocations = new HashMap<String, Location>();
    private final Map<UUID, Integer> violations = new HashMap<UUID, Integer>();
    private final Map<UUID, List<Long>> clicks = new HashMap<UUID, List<Long>>();
    private final Map<UUID, List<Long>> chats = new HashMap<UUID, List<Long>>();
    private final Map<UUID, Location> lastGround = new HashMap<UUID, Location>();
    private int streakRed;
    private int streakBlue;
    private boolean strict = true;
    private int joinCounter;

    @Override
    public void onEnable() {
        for (String team : new String[] {"red", "blue"}) {
            for (String bed : new String[] {"heart", "star", "square"}) {
                beds.put(team + ":" + bed, true);
            }
        }
        World world = Bukkit.getWorlds().get(0);
        buildMap(world);
        Bukkit.getPluginManager().registerEvents(this, this);
        startGenerators(world);
        startScoreboard();
        getLogger().info("Mini Castle ready. Connect with Minecraft 1.8.9.");
    }

    // ---------- Map ----------
    private void set(World world, int x, int y, int z, Material material) {
        world.getBlockAt(x, y, z).setType(material, false);
    }

    private void fill(World world, int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    set(world, x, y, z, m);
                }
            }
        }
    }

    private void placeBed(World world, String team, String name, int x, int z, BlockFace facing) {
        Block foot = world.getBlockAt(x, FLOOR_Y + 1, z);
        foot.setType(Material.BED_BLOCK, false);
        Bed bedData = new Bed(Material.BED_BLOCK);
        bedData.setFacingDirection(facing);
        bedData.setHeadOfBed(false);
        foot.setData(bedData.getData(), false);
        Block head = foot.getRelative(facing);
        head.setType(Material.BED_BLOCK, false);
        Bed headData = new Bed(Material.BED_BLOCK);
        headData.setFacingDirection(facing);
        headData.setHeadOfBed(true);
        head.setData(headData.getData(), false);
        bedLocations.put(team + ":" + name, foot.getLocation());
    }

    private void buildCastle(World world, String team, int centerX, Material wool) {
        int dir = centerX < 0 ? 1 : -1;
        // Keep tower
        fill(world, centerX - 3, FLOOR_Y + 1, -3, centerX + 3, FLOOR_Y + 6, 3, Material.SMOOTH_BRICK);
        fill(world, centerX - 2, FLOOR_Y + 1, -2, centerX + 2, FLOOR_Y + 5, 2, Material.AIR);
        fill(world, centerX - 3, FLOOR_Y + 7, -3, centerX + 3, FLOOR_Y + 7, 3, wool);
        // Door opening toward center
        fill(world, centerX + dir * 3, FLOOR_Y + 1, 0, centerX + dir * 3, FLOOR_Y + 2, 0, Material.AIR);
        // Beds: heart inside, star north, square south
        placeBed(world, team, "heart", centerX, 0, dir > 0 ? BlockFace.EAST : BlockFace.WEST);
        fill(world, centerX, FLOOR_Y + 1, -10, centerX + 2, FLOOR_Y + 1, -8, wool);
        placeBed(world, team, "star", centerX + 1, -9, BlockFace.NORTH);
        fill(world, centerX, FLOOR_Y + 1, 8, centerX + 2, FLOOR_Y + 1, 10, wool);
        placeBed(world, team, "square", centerX + 1, 9, BlockFace.SOUTH);
        // Resource bank / shop markers
        set(world, centerX - dir * 2, FLOOR_Y + 1, -2, Material.ENDER_CHEST);
        set(world, centerX - dir * 2, FLOOR_Y + 1, 2, Material.CHEST);
        set(world, centerX, FLOOR_Y + 8, 0, Material.BEACON);
    }

    private void buildMap(World world) {
        world.setSpawnLocation(0, FLOOR_Y + 2, 0);
        world.setTime(6000);
        world.setStorm(false);
        // Arena floor 64x64
        for (int x = -32; x < 32; x++) {
            for (int z = -32; z < 32; z++) {
                Material m = x < 0 ? Material.WOOL : Material.WOOL;
                Block block = world.getBlockAt(x, FLOOR_Y, z);
                block.setType(m, false);
                block.setData((byte) (x < 0 ? 14 : 11), false); // red / blue wool
                set(world, x, FLOOR_Y - 1, z, Material.BEDROCK);
            }
        }
        // Outer walls
        fill(world, -32, FLOOR_Y + 1, -32, 31, FLOOR_Y + 4, -32, Material.GLASS);
        fill(world, -32, FLOOR_Y + 1, 31, 31, FLOOR_Y + 4, 31, Material.GLASS);
        fill(world, -32, FLOOR_Y + 1, -32, -32, FLOOR_Y + 4, 31, Material.GLASS);
        fill(world, 31, FLOOR_Y + 1, -32, 31, FLOOR_Y + 4, 31, Material.GLASS);
        // Center wall with tunnel
        fill(world, 0, FLOOR_Y + 1, -20, 0, FLOOR_Y + 5, 20, Material.COBBLESTONE);
        fill(world, 0, FLOOR_Y + 1, -1, 0, FLOOR_Y + 2, 1, Material.AIR);
        buildCastle(world, "red", -24, Material.WOOL);
        buildCastle(world, "blue", 24, Material.WOOL);
        // Generators
        int[][] diamonds = {{-12, -14}, {-12, 14}, {12, -14}, {12, 14}, {0, -24}, {0, 24}};
        for (int[] pos : diamonds) {
            set(world, pos[0], FLOOR_Y + 1, pos[1], Material.DIAMOND_BLOCK);
        }
        int[][] emeralds = {{0, -8}, {0, 0}, {0, 8}};
        for (int[] pos : emeralds) {
            set(world, pos[0], FLOOR_Y + 3, pos[1], Material.EMERALD_BLOCK);
            set(world, pos[0], FLOOR_Y + 1, pos[1], Material.GOLD_BLOCK);
            set(world, pos[0], FLOOR_Y + 2, pos[1], Material.AIR);
        }
        // Launch pads and trees
        set(world, -6, FLOOR_Y + 1, 0, Material.SLIME_BLOCK);
        set(world, 6, FLOOR_Y + 1, 0, Material.SLIME_BLOCK);
        int[][] trees = {{-16, -20}, {-16, 20}, {16, -20}, {16, 20}};
        for (int[] pos : trees) {
            fill(world, pos[0], FLOOR_Y + 1, pos[1], pos[0], FLOOR_Y + 4, pos[1], Material.LOG);
            fill(world, pos[0] - 1, FLOOR_Y + 5, pos[1] - 1, pos[0] + 1, FLOOR_Y + 6, pos[1] + 1, Material.LEAVES);
        }
    }

    private Location spawnFor(String team) {
        World world = Bukkit.getWorlds().get(0);
        return new Location(world, "red".equals(team) ? -20.5 : 20.5, FLOOR_Y + 2, 0.5,
                "red".equals(team) ? -90 : 90, 0);
    }

    // ---------- Generators / scoreboard ----------
    private void startGenerators(final World world) {
        Bukkit.getScheduler().runTaskTimer(this, new Runnable() {
            public void run() {
                int[][] diamonds = {{-12, -14}, {-12, 14}, {12, -14}, {12, 14}, {0, -24}, {0, 24}};
                for (int[] pos : diamonds) {
                    world.dropItemNaturally(new Location(world, pos[0] + 0.5, FLOOR_Y + 2.5, pos[1] + 0.5),
                            new ItemStack(Material.DIAMOND));
                }
                int[][] emeralds = {{0, -8}, {0, 0}, {0, 8}};
                for (int[] pos : emeralds) {
                    world.dropItemNaturally(new Location(world, pos[0] + 0.5, FLOOR_Y + 4.5, pos[1] + 0.5),
                            new ItemStack(Material.EMERALD));
                }
                for (String team : new String[] {"red", "blue"}) {
                    Location bank = spawnFor(team);
                    world.dropItemNaturally(bank.clone().add(0, 1, 2), new ItemStack(Material.IRON_INGOT, 2));
                    world.dropItemNaturally(bank.clone().add(0, 1, -2), new ItemStack(Material.GOLD_INGOT));
                }
            }
        }, 200L, 200L);
    }

    private String bedSymbol(String team, String bed) {
        return Boolean.TRUE.equals(beds.get(team + ":" + bed)) ? ChatColor.GREEN + "✔" : ChatColor.RED + "✘";
    }

    private void startScoreboard() {
        Bukkit.getScheduler().runTaskTimer(this, new Runnable() {
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
                    Objective objective = board.registerNewObjective("castle", "dummy");
                    objective.setDisplaySlot(DisplaySlot.SIDEBAR);
                    objective.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Mini Castle");
                    objective.getScore(ChatColor.RED + "Red  ♥" + bedSymbol("red", "heart")
                            + ChatColor.RED + " ★" + bedSymbol("red", "star")
                            + ChatColor.RED + " ■" + bedSymbol("red", "square")).setScore(5);
                    objective.getScore(ChatColor.BLUE + "Blue ♥" + bedSymbol("blue", "heart")
                            + ChatColor.BLUE + " ★" + bedSymbol("blue", "star")
                            + ChatColor.BLUE + " ■" + bedSymbol("blue", "square")).setScore(4);
                    objective.getScore(ChatColor.YELLOW + "Streak R:" + streakRed + " B:" + streakBlue).setScore(3);
                    objective.getScore(ChatColor.GRAY + "Players: " + Bukkit.getOnlinePlayers().size()).setScore(2);
                    objective.getScore(ChatColor.DARK_GRAY + "1.8.9 test server").setScore(1);
                    player.setScoreboard(board);
                }
            }
        }, 20L, 20L);
    }

    // ---------- Events ----------
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String team = (joinCounter++ % 2 == 0) ? "red" : "blue";
        teams.put(player.getUniqueId(), team);
        player.teleport(spawnFor(team));
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().clear();
        player.getInventory().addItem(new ItemStack(Material.WOOD_SWORD));
        player.getInventory().addItem(new ItemStack(Material.WOOL, 64, (short) ("red".equals(team) ? 14 : 11)));
        player.getInventory().addItem(new ItemStack(Material.COOKED_BEEF, 16));
        event.setJoinMessage(ChatColor.YELLOW + player.getName() + " has joined ("
                + Bukkit.getOnlinePlayers().size() + "/80)!");
        player.sendMessage(ChatColor.GOLD + "[Castle] " + ChatColor.WHITE + "You are on "
                + ("red".equals(team) ? ChatColor.RED + "RED" : ChatColor.BLUE + "BLUE")
                + ChatColor.WHITE + ". Break the enemy beds: ♥ ★ ■");
        player.sendMessage(ChatColor.GRAY + "Commands: /castle /ac /simlag /nicktest");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        teams.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onBedBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.BED_BLOCK) return;
        Location broken = event.getBlock().getLocation();
        for (Map.Entry<String, Location> entry : bedLocations.entrySet()) {
            if (entry.getValue().distanceSquared(broken) <= 2.0) {
                String[] parts = entry.getKey().split(":");
                String team = parts[0];
                String bed = parts[1];
                if (team.equals(teams.get(event.getPlayer().getUniqueId()))) {
                    event.setCancelled(true);
                    event.getPlayer().sendMessage(ChatColor.RED + "You cannot break your own bed!");
                    return;
                }
                beds.put(entry.getKey(), false);
                String symbol = "heart".equals(bed) ? "♥" : "star".equals(bed) ? "★" : "■";
                Bukkit.broadcastMessage(ChatColor.RED + "The " + team + " " + symbol
                        + " bed was destroyed by " + event.getPlayer().getName() + "!");
                addStreak(teams.get(event.getPlayer().getUniqueId()), 10);
                return;
            }
        }
    }

    private void addStreak(String team, int points) {
        if ("red".equals(team)) streakRed += points;
        if ("blue".equals(team)) streakBlue += points;
        int total = "red".equals(team) ? streakRed : streakBlue;
        Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "Your team gained " + points
                + " streak points! (" + total + ")");
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            addStreak(teams.get(killer.getUniqueId()), 1);
        }
        final Player dead = event.getEntity();
        Bukkit.getScheduler().runTaskLater(this, new Runnable() {
            public void run() {
                if (dead.isOnline()) {
                    dead.spigot().respawn();
                    dead.teleport(spawnFor(teams.get(dead.getUniqueId())));
                }
            }
        }, 20L);
    }

    // ---------- Anticheat (strict, for local testing) ----------
    private void flag(Player player, String check, String detail) {
        int vl = violations.containsKey(player.getUniqueId()) ? violations.get(player.getUniqueId()) + 1 : 1;
        violations.put(player.getUniqueId(), vl);
        Bukkit.broadcastMessage(ChatColor.DARK_RED + "[AC] " + ChatColor.RED + player.getName()
                + " failed " + check + " (VL " + vl + ") " + ChatColor.GRAY + detail);
        if (vl >= 50) {
            player.kickPlayer(ChatColor.RED + "Kicked by anticheat: " + check);
        } else if (vl >= 15) {
            Location ground = lastGround.get(player.getUniqueId());
            player.teleport(ground != null ? ground : spawnFor(teams.get(player.getUniqueId())));
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!strict || player.getGameMode() == GameMode.CREATIVE || player.isFlying()) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (player.isOnGround()) {
            lastGround.put(player.getUniqueId(), to.clone());
        }
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double limit = player.isSprinting() ? 0.75 : 0.55;
        if (horizontal > limit && player.isOnGround()) {
            flag(player, "Speed", String.format("%.2f b/t", horizontal));
            event.setTo(from);
            return;
        }
        double dy = to.getY() - from.getY();
        if (dy > 0.6 && !player.isOnGround()) {
            flag(player, "Fly", String.format("dy=%.2f", dy));
            event.setTo(from);
        }
        if (Math.abs(to.getPitch()) > 90.0f) {
            flag(player, "InvalidRotation", "pitch=" + to.getPitch());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (!strict) return;
        if (!event.getAction().name().contains("LEFT")) return;
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        List<Long> list = clicks.get(player.getUniqueId());
        if (list == null) {
            list = new ArrayList<Long>();
            clicks.put(player.getUniqueId(), list);
        }
        list.add(now);
        while (!list.isEmpty() && now - list.get(0) > 1000) list.remove(0);
        if (list.size() > 20) {
            flag(player, "AutoClicker", list.size() + " CPS");
            list.clear();
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!strict) return;
        if (!(event.getDamager() instanceof Player)) return;
        Player attacker = (Player) event.getDamager();
        double distance = attacker.getLocation().distance(event.getEntity().getLocation());
        if (distance > 4.5) {
            flag(attacker, "Reach", String.format("%.2f blocks", distance));
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        if (!strict) return;
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        List<Long> list = chats.get(player.getUniqueId());
        if (list == null) {
            list = new ArrayList<Long>();
            chats.put(player.getUniqueId(), list);
        }
        list.add(now);
        while (!list.isEmpty() && now - list.get(0) > 3000) list.remove(0);
        if (list.size() > 5) {
            event.setCancelled(true);
            final Player spammer = player;
            Bukkit.getScheduler().runTask(this, new Runnable() {
                public void run() {
                    flag(spammer, "ChatSpam", "too many messages");
                }
            });
        }
    }

    // ---------- Commands ----------
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase();
        if (name.equals("castle")) {
            sender.sendMessage(ChatColor.GOLD + "[Castle] " + ChatColor.WHITE
                    + "Red beds ♥" + bedSymbol("red", "heart") + " ★" + bedSymbol("red", "star")
                    + " ■" + bedSymbol("red", "square")
                    + ChatColor.WHITE + " | Blue beds ♥" + bedSymbol("blue", "heart")
                    + " ★" + bedSymbol("blue", "star") + " ■" + bedSymbol("blue", "square"));
            sender.sendMessage(ChatColor.YELLOW + "Streak points: Red " + streakRed + " / Blue " + streakBlue
                    + ChatColor.GRAY + " (Tier1=30, Tier2=60)");
            return true;
        }
        if (name.equals("ac")) {
            if (args.length >= 2 && args[0].equalsIgnoreCase("strict")) {
                strict = args[1].equalsIgnoreCase("on");
                sender.sendMessage(ChatColor.DARK_RED + "[AC] strict=" + strict);
                return true;
            }
            if (args.length >= 1 && args[0].equalsIgnoreCase("reset")) {
                violations.clear();
                sender.sendMessage(ChatColor.DARK_RED + "[AC] violations reset");
                return true;
            }
            sender.sendMessage(ChatColor.DARK_RED + "[AC] strict=" + strict + " checks: Speed Fly "
                    + "AutoClicker Reach ChatSpam InvalidRotation (setback VL15, kick VL50)");
            for (Map.Entry<UUID, Integer> entry : violations.entrySet()) {
                Player player = Bukkit.getPlayer(entry.getKey());
                sender.sendMessage(ChatColor.RED + "  " + (player != null ? player.getName() : entry.getKey())
                        + " VL " + entry.getValue());
            }
            return true;
        }
        if (name.equals("simlag")) {
            final int seconds = args.length >= 1 ? parseInt(args[0], 3) : 3;
            Bukkit.broadcastMessage(ChatColor.YELLOW + "[SimLag] freezing main thread for " + seconds + "s...");
            Bukkit.getScheduler().runTaskLater(this, new Runnable() {
                public void run() {
                    try {
                        Thread.sleep(seconds * 1000L);
                    } catch (InterruptedException ignored) {
                    }
                    Bukkit.broadcastMessage(ChatColor.YELLOW + "[SimLag] done");
                }
            }, 1L);
            return true;
        }
        if (name.equals("nicktest")) {
            int count = Bukkit.getOnlinePlayers().size() + 1;
            Bukkit.broadcastMessage(ChatColor.YELLOW + "MysteriousPlayer has joined (" + count + "/80)!");
            sender.sendMessage(ChatColor.GRAY + "Sent a fake join message for a player who is not "
                    + "in the tablist. A nick checker should flag it.");
            return true;
        }
        return false;
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
