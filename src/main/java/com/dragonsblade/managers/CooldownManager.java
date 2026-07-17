package com.dragonsblade.managers;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tracks per-player, per-ability cooldowns as expiry timestamps.
 * Cooldowns are intentionally in-memory only; they are short-lived
 * and reset naturally on a server restart.
 */
public class CooldownManager {

    /** player uuid -> (ability id -> expiry epoch millis) */
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    public void set(UUID player, String ability, double seconds) {
        if (seconds <= 0) {
            return;
        }
        cooldowns.computeIfAbsent(player, k -> new HashMap<>())
                .put(ability, System.currentTimeMillis() + (long) (seconds * 1000));
    }

    public boolean isOnCooldown(UUID player, String ability) {
        return remainingMillis(player, ability) > 0;
    }

    public long remainingMillis(UUID player, String ability) {
        Map<String, Long> map = cooldowns.get(player);
        if (map == null) {
            return 0;
        }
        Long expiry = map.get(ability);
        if (expiry == null) {
            return 0;
        }
        long remaining = expiry - System.currentTimeMillis();
        if (remaining <= 0) {
            map.remove(ability);
            return 0;
        }
        return remaining;
    }

    /** Snapshot of all active cooldowns for a player: ability id -> remaining millis. */
    public Map<String, Long> active(UUID player) {
        Map<String, Long> result = new LinkedHashMap<>();
        Map<String, Long> map = cooldowns.get(player);
        if (map == null) {
            return result;
        }
        long now = System.currentTimeMillis();
        map.entrySet().removeIf(e -> e.getValue() - now <= 0);
        map.forEach((ability, expiry) -> result.put(ability, expiry - now));
        return result;
    }

    public void clear(UUID player) {
        cooldowns.remove(player);
    }
}
