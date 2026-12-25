package yoka.vest;
import java.util.*;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.util.Transformation;
import org.joml.*;
import org.bukkit.*;
import org.bukkit.attribute.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.plugin.java.JavaPlugin;

public class VestPlugin extends JavaPlugin implements Listener {
    private final Map<Player, ItemDisplay> shown = new HashMap<>();
    private final Map<Player, Long> pause = new HashMap<>();
    private long tick;
    private static final String[] IDS = {"iron", "gold", "diamond", "netherite"};
    private static final String[] NAMES = {"\u00a7fRompi Iron Plate Carrier", "\u00a76Rompi Gold Komandan",
            "\u00a7bRompi Diamond Assault", "\u00a78Rompi Netherite Heavy"};
    private static final double[] ARMOR = {6, 5, 8, 8};
    private static final double[] TOUGH = {0, 0, 2, 3};

    @Override public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::update, 1L, 1L);
        Material[] mats = {Material.IRON_INGOT, Material.GOLD_INGOT, Material.DIAMOND, Material.NETHERITE_INGOT};
        for (int i = 0; i < IDS.length; i++) {
            ItemStack item = make(i);
            ShapedRecipe r = new ShapedRecipe(new NamespacedKey("yoka", "vest_" + IDS[i]), item);
            r.shape("X X", "XLX", "XXX");
            r.setIngredient('X', mats[i]);
            r.setIngredient('L', Material.LEATHER_CHESTPLATE);
            getServer().addRecipe(r);
        }
    }

    private ItemStack make(int i) {
        ItemStack item = new ItemStack(Material.CHAINMAIL_CHESTPLATE);
        ArmorMeta m = (ArmorMeta) item.getItemMeta();
        m.setDisplayName(NAMES[i]);
        m.setCustomModelData(7001 + i);
        add(m, Attribute.GENERIC_ARMOR, ARMOR[i], i);
        if (TOUGH[i] > 0) add(m, Attribute.GENERIC_ARMOR_TOUGHNESS, TOUGH[i], i);
        if (i == 3) add(m, Attribute.GENERIC_KNOCKBACK_RESISTANCE, 0.1, i);
        item.setItemMeta(m);
        return item;
    }

    private void add(ItemMeta m, Attribute a, double v, int i) {
        String n = "vest_" + IDS[i] + "_" + a.name();
        m.addAttributeModifier(a, new AttributeModifier(UUID.nameUUIDFromBytes(n.getBytes()), n, v,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlot.CHEST));
    }

    @EventHandler public void join(PlayerJoinEvent e) {
        String url = getConfig().getString("resource-pack-url");
        String sha = getConfig().getString("resource-pack-sha1");
        if (url == null || url.isEmpty()) return;
        e.getPlayer().setResourcePack(url, java.util.HexFormat.of().parseHex(sha));
    }

    private void update() {
        tick++;
        for (Player p : getServer().getOnlinePlayers()) {
            ItemStack c = p.getInventory().getChestplate();
            boolean vest = false;
            if (c != null && c.getType() == Material.CHAINMAIL_CHESTPLATE) {
                ItemMeta m = c.getItemMeta();
                vest = m.hasCustomModelData() && m.getCustomModelData() >= 7001 && m.getCustomModelData() <= 7004;
                if (vest && ((ArmorMeta) m).hasTrim()) {
                    ((ArmorMeta) m).setTrim(null);
                    c.setItemMeta(m);
                    p.getInventory().setChestplate(c);
                }
            }
            if (!vest || p.isDead() || p.isSwimming() || p.isGliding() || p.isSleeping() || p.isInvisible()
                    || p.getGameMode() == GameMode.SPECTATOR || pause.getOrDefault(p, 0L) > tick) {
                hide(p);
                continue;
            }
            ItemDisplay d = shown.get(p);
            if (d == null || !d.isValid() || !p.getPassengers().contains(d)) {
                hide(p);
                d = p.getWorld().spawn(p.getLocation(), ItemDisplay.class);
                d.setPersistent(false);
                d.addScoreboardTag("tacticalvest");
                p.addPassenger(d);
                shown.put(p, d);
            }
            d.setItemStack(c);
            boolean s = p.isSneaking();
            float y = (float) getConfig().getDouble(s ? "tinggi-jongkok" : "tinggi");
            float size = (float) getConfig().getDouble("ukuran");
            d.setTransformation(new Transformation(new Vector3f(0, y, 0),
                    new Quaternionf().rotationX(s ? 0.5f : 0f),
                    new Vector3f(size, size, size), new Quaternionf()));
            float yaw = p.getLocation().getYaw();
            try { yaw = (Float) p.getClass().getMethod("getBodyYaw").invoke(p); }
            catch (ReflectiveOperationException ignored) { }
            d.setRotation(yaw + (float) getConfig().getDouble("putar"), 0);
        }
    }

    private void hide(Player p) {
        ItemDisplay d = shown.remove(p);
        if (d != null) d.remove();
    }

    @Override public void onDisable() {
        for (ItemDisplay d : shown.values()) d.remove();
        shown.clear();
    }

    private void suspend(Player p) { pause.put(p, tick + 100); hide(p); }

    @EventHandler public void command(PlayerCommandPreprocessEvent e) {
        if (e.getMessage().toLowerCase().matches("/(\\w+:)?(tp|tpa|tpaccept|tpyes|home|spawn|warp|back|rtp|is|island|lobby)( .*)?")) suspend(e.getPlayer());
    }
    @EventHandler public void teleport(PlayerTeleportEvent e) { hide(e.getPlayer()); }
    @EventHandler public void portal(PlayerPortalEvent e) { hide(e.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent e) { hide(e.getPlayer()); pause.remove(e.getPlayer()); }
    @EventHandler public void death(PlayerDeathEvent e) { hide(e.getEntity()); }

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] args) {
        if (args.length < 1) return false;
        Player to = args.length > 1 ? getServer().getPlayerExact(args[1])
                : (s instanceof Player ? (Player) s : null);
        if (to == null) { s.sendMessage("Pemain tidak ditemukan."); return true; }
        for (int i = 0; i < IDS.length; i++) {
            if (!IDS[i].equalsIgnoreCase(args[0])) continue;
            to.getInventory().addItem(make(i));
            s.sendMessage("Rompi " + IDS[i] + " diberikan ke " + to.getName());
            return true;
        }
        return false;
    }
}
