package me.ghosthitfix.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Keeps, per target, the tick at which the next full melee hit is due on an ideal schedule.
 * Accepting a hit early does not move that schedule forward early, so tolerance absorbs jitter
 * without ever raising the average hit rate. Main thread only.
 */
public final class HitWindowTracker {

    private final Map<UUID, Integer> nextDueTick = new HashMap<>();

    public void recordHit(UUID target, int currentTick, int windowTicks) {
        int scheduled = Math.max(currentTick, nextDueTick.getOrDefault(target, currentTick));
        nextDueTick.put(target, scheduled + windowTicks);
    }

    public boolean allowsEarlyHit(UUID target, int currentTick, int toleranceTicks) {
        Integer due = nextDueTick.get(target);
        return due != null && currentTick >= due - toleranceTicks;
    }

    public void forget(UUID target) {
        nextDueTick.remove(target);
    }

    public void clear() {
        nextDueTick.clear();
    }
}
