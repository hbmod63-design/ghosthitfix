package me.ghosthitfix.listeners;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import me.ghosthitfix.GhostHitFix;
import me.ghosthitfix.combat.HitValidator;
import me.ghosthitfix.combat.HitWindowTracker;
import me.ghosthitfix.config.Settings;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Never deals damage, applies knockback or creates attacks. It only shortens the last tick or two
 * of a melee hit cooldown so that vanilla accepts an attack the client really sent.
 */
public final class CombatListener implements Listener {

    private final GhostHitFix plugin;
    private final HitWindowTracker tracker = new HitWindowTracker();
    private final HitValidator validator = new HitValidator();
    private final Map<UUID, PendingHit> pending = new HashMap<>();
    private long acceptedEarlyHits;

    public CombatListener(GhostHitFix plugin) {
        this.plugin = plugin;
    }

    /** Runs late so attacks cancelled by other plugins are left alone. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPreAttack(PrePlayerAttackEntityEvent event) {
        Settings settings = plugin.settings();
        if (!settings.enabled() || !settings.syncEnabled() || !event.willAttack()
                || !(event.getAttacked() instanceof Player target)) {
            return;
        }
        Player attacker = event.getPlayer();
        int originalTicks = target.getNoDamageTicks();
        int halfWindow = target.getMaximumNoDamageTicks() / 2;
        int ticksEarly = originalTicks - halfWindow;
        if (ticksEarly <= 0) {
            return; // Vanilla accepts this hit without help.
        }

        int tolerance = settings.toleranceFor(attacker.getPing());
        if (ticksEarly > tolerance) {
            debug(attacker, target, "target still protected for " + ticksEarly + " tick(s)");
            return;
        }
        UUID targetId = target.getUniqueId();
        if (!tracker.allowsEarlyHit(targetId, Bukkit.getCurrentTick(), tolerance)) {
            debug(attacker, target, "protection was not from a tracked melee hit, or rate limit reached");
            return;
        }
        String rejection = validator.findRejection(attacker, target, settings);
        if (rejection != null) {
            debug(attacker, target, "early hit not accepted: " + rejection);
            return;
        }

        PendingHit hit = new PendingHit(originalTicks, halfWindow);
        pending.put(targetId, hit);
        target.setNoDamageTicks(halfWindow);

        // One-shot safety net: if no damage event followed, put the protection back.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (pending.remove(targetId, hit)) {
                restore(target, hit);
            }
        });
    }

    /** Observes the outcome. The damage event itself is never modified. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player target)) {
            return;
        }
        Player attacker = null;
        if (event instanceof EntityDamageByEntityEvent byEntity
                && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && byEntity.getDamager() instanceof Player damager) {
            attacker = damager;
        }
        UUID targetId = target.getUniqueId();
        PendingHit hit = attacker == null ? null : pending.remove(targetId);

        if (event.isCancelled()) {
            if (hit != null) {
                restore(target, hit);
            }
            if (attacker != null) {
                debug(attacker, target, "hit cancelled by another plugin");
            }
            return;
        }
        if (!plugin.settings().enabled()) {
            return;
        }
        int halfWindow = target.getMaximumNoDamageTicks() / 2;
        if (target.getNoDamageTicks() > halfWindow) {
            return; // Extra damage from a stronger hit: the cooldown is not restarted.
        }
        if (attacker == null) {
            tracker.forget(targetId); // Never shorten protection that came from another damage source.
            return;
        }
        tracker.recordHit(targetId, Bukkit.getCurrentTick(), halfWindow);
        if (hit != null) {
            acceptedEarlyHits++;
            debug(attacker, target, "accepted " + (hit.originalTicks() - hit.halfWindow()) + " tick(s) early");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        forget(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        forget(event.getEntity().getUniqueId());
    }

    public void clear() {
        tracker.clear();
        pending.clear();
    }

    public long acceptedEarlyHits() {
        return acceptedEarlyHits;
    }

    private void forget(UUID id) {
        tracker.forget(id);
        pending.remove(id);
    }

    private void restore(Player target, PendingHit hit) {
        // A higher value means something else already started a new cooldown.
        if (target.getNoDamageTicks() <= hit.halfWindow()) {
            target.setNoDamageTicks(hit.originalTicks());
        }
    }

    private void debug(Player attacker, Player target, String message) {
        if (plugin.settings().debug()) {
            plugin.getLogger().info("[debug] " + attacker.getName() + " -> " + target.getName() + " (ping "
                    + attacker.getPing() + " ms): " + message);
        }
    }

    /** Compared by identity, so an old safety-net task cannot touch a newer hit. */
    private static final class PendingHit {
        private final int originalTicks;
        private final int halfWindow;

        private PendingHit(int originalTicks, int halfWindow) {
            this.originalTicks = originalTicks;
            this.halfWindow = halfWindow;
        }

        private int originalTicks() {
            return originalTicks;
        }

        private int halfWindow() {
            return halfWindow;
        }
    }
}
