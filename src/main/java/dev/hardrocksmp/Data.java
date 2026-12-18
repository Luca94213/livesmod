package dev.hardrocksmp;

import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Everything the plugin remembers. Saved to plugins/HardrockSMP/data.yml. */
public final class Data {
    private final JavaPlugin plugin;
    private final File file;

    private final Map<UUID, Integer> lives = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastHit = new ConcurrentHashMap<>();

    public final Set<UUID> banned = ConcurrentHashMap.newKeySet();
    public final Set<UUID> pendingRevive = ConcurrentHashMap.newKeySet();
    public final Map<UUID, Grave> graves = new LinkedHashMap<>();
    public final Set<String> liveBlocks = new HashSet<>();

    // leaderboard stats
    private final Map<UUID, Integer> bansCount = new HashMap<>();
    private final Map<UUID, Integer> revivesCount = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();

    // bounties: hunted player -> rewards
    public final Map<UUID, List<BountyEntry>> bounties = new LinkedHashMap<>();
    private final Map<String, UUID> graveBlocks = new HashMap<>();

    public Data(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public static String key(Block b) {
        return key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }

    public static String key(String world, int x, int y, int z) {
        return world + ";" + x + ";" + y + ";" + z;
    }

    // ------------------------------------------------------------- lives

    public int getLives(UUID id) {
        return lives.getOrDefault(id, plugin.getConfig().getInt("max-lives", 3));
    }

    public void setLives(UUID id, int amount) {
        lives.put(id, amount);
    }

    // ------------------------------------------------------------ combat

    public void markHit(UUID id) {
        lastHit.put(id, System.currentTimeMillis());
    }

    public boolean inCombat(UUID id) {
        Long t = lastHit.get(id);
        if (t == null) return false;
        long window = plugin.getConfig().getLong("combat-seconds", 30) * 1000L;
        return System.currentTimeMillis() - t < window;
    }

    // ------------------------------------------------------------ graves

    public void addGrave(Grave g) {
        graves.put(g.owner(), g);
        graveBlocks.put(key(g.world(), g.x(), g.y(), g.z()), g.owner());
        graveBlocks.put(key(g.world(), g.signX(), g.signY(), g.signZ()), g.owner());
    }

    public Grave removeGrave(UUID owner) {
        Grave g = graves.remove(owner);
        if (g != null) {
            graveBlocks.remove(key(g.world(), g.x(), g.y(), g.z()));
            graveBlocks.remove(key(g.world(), g.signX(), g.signY(), g.signZ()));
        }
        return g;
    }

    /** The grave this block (obsidian or sign) belongs to, or null. */
    public Grave graveAt(Block b) {
        if (graveBlocks.isEmpty()) return null;
        UUID owner = graveBlocks.get(key(b));
        return owner == null ? null : graves.get(owner);
    }

    // ------------------------------------------------------- leaderboards

    public void addBan(UUID id, String name) {
        bansCount.merge(id, 1, Integer::sum);
        names.put(id, name);
    }

    public void addRevive(UUID id, String name) {
        revivesCount.merge(id, 1, Integer::sum);
        names.put(id, name);
    }

    public String nameOf(UUID id) {
        return names.getOrDefault(id, "?");
    }

    // ------------------------------------------------------- bounties

    public void addBounty(UUID target, String targetName, BountyEntry entry) {
        bounties.computeIfAbsent(target, k -> new ArrayList<>()).add(entry);
        names.put(target, targetName);
    }

    /** Removes and returns every reward on this player. */
    public List<BountyEntry> takeBounties(UUID target) {
        List<BountyEntry> list = bounties.remove(target);
        return list == null ? List.of() : list;
    }

    /** Removes and returns the rewards one placer put on a target. */
    public List<BountyEntry> cancelBounties(UUID target, UUID placer) {
        List<BountyEntry> list = bounties.get(target);
        if (list == null) return List.of();
        List<BountyEntry> mine = list.stream().filter(b -> b.placerId().equals(placer)).toList();
        list.removeIf(b -> b.placerId().equals(placer));
        if (list.isEmpty()) bounties.remove(target);
        return mine;
    }

    /** Highest counts first. */
    public List<Map.Entry<UUID, Integer>> top(boolean banned, int n) {
        Map<UUID, Integer> src = banned ? bansCount : revivesCount;
        return src.entrySet().stream()
                .filter(en -> en.getValue() > 0)
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(n)
                .toList();
    }

    // ------------------------------------------------------- persistence

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);

        ConfigurationSection ls = y.getConfigurationSection("lives");
        if (ls != null) {
            for (String k : ls.getKeys(false)) {
                try {
                    lives.put(UUID.fromString(k), ls.getInt(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        for (String s : y.getStringList("banned")) {
            try {
                banned.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
            }
        }
        for (String s : y.getStringList("pending-revive")) {
            try {
                pendingRevive.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
            }
        }
        ConfigurationSection gs = y.getConfigurationSection("graves");
        if (gs != null) {
            for (String k : gs.getKeys(false)) {
                ConfigurationSection g = gs.getConfigurationSection(k);
                if (g == null) continue;
                try {
                    addGrave(new Grave(UUID.fromString(k), g.getString("name", "?"), g.getString("world", "world"),
                            g.getInt("x"), g.getInt("y"), g.getInt("z"),
                            g.getInt("sx"), g.getInt("sy"), g.getInt("sz"),
                            g.getLong("time")));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        liveBlocks.addAll(y.getStringList("live-blocks"));

        ConfigurationSection bs = y.getConfigurationSection("bounties");
        if (bs != null) {
            for (String k : bs.getKeys(false)) {
                try {
                    UUID target = UUID.fromString(k);
                    List<String> ids = bs.getStringList(k + ".placer-ids");
                    List<String> who = bs.getStringList(k + ".placers");
                    List<?> items = bs.getList(k + ".items", List.of());
                    List<BountyEntry> list = new ArrayList<>();
                    for (int i = 0; i < items.size() && i < ids.size() && i < who.size(); i++) {
                        if (items.get(i) instanceof ItemStack it) {
                            list.add(new BountyEntry(UUID.fromString(ids.get(i)), who.get(i), it));
                        }
                    }
                    if (!list.isEmpty()) bounties.put(target, list);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        loadCounts(y.getConfigurationSection("stats.banned"), bansCount);
        loadCounts(y.getConfigurationSection("stats.revived"), revivesCount);
        ConfigurationSection ns = y.getConfigurationSection("stats.names");
        if (ns != null) {
            for (String k : ns.getKeys(false)) {
                try {
                    names.put(UUID.fromString(k), ns.getString(k, "?"));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private static void loadCounts(ConfigurationSection sec, Map<UUID, Integer> into) {
        if (sec == null) return;
        for (String k : sec.getKeys(false)) {
            try {
                into.put(UUID.fromString(k), sec.getInt(k));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public synchronized void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Integer> en : lives.entrySet()) {
            y.set("lives." + en.getKey(), en.getValue());
        }
        y.set("banned", banned.stream().map(UUID::toString).toList());
        y.set("pending-revive", pendingRevive.stream().map(UUID::toString).toList());
        for (Grave g : graves.values()) {
            String p = "graves." + g.owner() + ".";
            y.set(p + "name", g.name());
            y.set(p + "world", g.world());
            y.set(p + "x", g.x());
            y.set(p + "y", g.y());
            y.set(p + "z", g.z());
            y.set(p + "sx", g.signX());
            y.set(p + "sy", g.signY());
            y.set(p + "sz", g.signZ());
            y.set(p + "time", g.time());
        }
        y.set("live-blocks", new ArrayList<>(liveBlocks));
        for (Map.Entry<UUID, Integer> en : bansCount.entrySet()) y.set("stats.banned." + en.getKey(), en.getValue());
        for (Map.Entry<UUID, Integer> en : revivesCount.entrySet()) y.set("stats.revived." + en.getKey(), en.getValue());
        for (Map.Entry<UUID, String> en : names.entrySet()) y.set("stats.names." + en.getKey(), en.getValue());
        for (Map.Entry<UUID, List<BountyEntry>> en : bounties.entrySet()) {
            String bp = "bounties." + en.getKey() + ".";
            List<String> ids = new ArrayList<>();
            List<String> who = new ArrayList<>();
            List<ItemStack> items = new ArrayList<>();
            for (BountyEntry b : en.getValue()) {
                ids.add(b.placerId().toString());
                who.add(b.placer());
                items.add(b.item());
            }
            y.set(bp + "placer-ids", ids);
            y.set(bp + "placers", who);
            y.set(bp + "items", items);
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save data.yml: " + ex.getMessage());
        }
    }
}
