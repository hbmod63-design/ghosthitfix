package me.ghosthitfix.combat;

import me.ghosthitfix.config.Settings;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** Decides whether an attack received from a client is safe to accept early. */
public final class HitValidator {

    /** Returns null when the attack is valid, otherwise a short reason for debug output. */
    public String findRejection(Player attacker, Player target, Settings settings) {
        if (!attacker.hasPermission("ghosthitfix.use")) {
            return "attacker lacks ghosthitfix.use";
        }
        if (attacker.isDead() || target.isDead()) {
            return "a participant is dead";
        }
        if (!attacker.getWorld().equals(target.getWorld())) {
            return "players are in different worlds";
        }
        if (attacker.getGameMode() == GameMode.SPECTATOR) {
            return "attacker is a spectator";
        }
        GameMode targetMode = target.getGameMode();
        if (target.isInvulnerable() || (targetMode != GameMode.SURVIVAL && targetMode != GameMode.ADVENTURE)) {
            return "target cannot be damaged";
        }
        if (attacker.getAttackCooldown() < settings.minAttackCooldown()) {
            return "attack was not charged enough";
        }
        double maxDistance = settings.maxDistance();
        if (squaredDistance(attacker.getEyeLocation().toVector(), target.getBoundingBox())
                > maxDistance * maxDistance) {
            return "target is too far away";
        }
        if (settings.requireLineOfSight() && !attacker.hasLineOfSight(target)) {
            return "no line of sight";
        }
        return null;
    }

    private double squaredDistance(Vector point, BoundingBox box) {
        double x = point.getX() - Math.max(box.getMinX(), Math.min(point.getX(), box.getMaxX()));
        double y = point.getY() - Math.max(box.getMinY(), Math.min(point.getY(), box.getMaxY()));
        double z = point.getZ() - Math.max(box.getMinZ(), Math.min(point.getZ(), box.getMaxZ()));
        return x * x + y * y + z * z;
    }
}
