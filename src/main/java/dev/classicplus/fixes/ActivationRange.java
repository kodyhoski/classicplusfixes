package dev.classicplus.fixes;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.raid.Raider;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Port of the idea behind Paper's "entity activation range" to Forge, limited to mobs.
 * A throttled mob skips its tick but still ages and keeps its position history,
 * and every mob still runs a full tick once every {@code interval} ticks.
 * Despawn checks run outside this tick, so throttled mobs still despawn normally.
 */
public final class ActivationRange {
    private static final TagKey<EntityType<?>> FORGE_BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("forge", "bosses"));
    private static final TagKey<EntityType<?>> C_BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("c", "bosses"));

    private static final Map<EntityType<?>, Boolean> TYPE_EXEMPT = new IdentityHashMap<>();

    private static long skippedThisSecond;
    private static long fullThisSecond;
    private static double lastSkippedPerTick;
    private static double lastFullPerTick;

    private ActivationRange() {}

    /** Called from the mixin on the server thread before a top-level entity ticks. */
    public static boolean shouldSkip(ServerLevel level, Entity entity) {
        if (!FixesConfig.enabled || !(entity instanceof Mob mob)) return false;
        int interval = FixesConfig.interval;
        if (interval <= 1) return false;

        if (isAlwaysActive(level, mob)) {
            fullThisSecond++;
            return false;
        }
        // Stagger mobs by id so the throttled ticks are spread across ticks.
        if (Math.floorMod(mob.tickCount + mob.getId(), interval) == 0) {
            fullThisSecond++;
            return false;
        }
        skippedThisSecond++;
        return true;
    }

    private static boolean isAlwaysActive(ServerLevel level, Mob mob) {
        if (mob.isVehicle() || mob.isPassenger()) return true;
        if (nearPlayer(level, mob, FixesConfig.range)) return true;

        if (mob.hasCustomName() || mob.isLeashed() || mob.isPersistenceRequired()) return true;
        if (mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null) return true;
        if (mob.getTarget() != null || mob.hurtTime > 0 || mob.getLastHurtByMob() != null) return true;
        if (mob instanceof Raider raider && raider.hasActiveRaid()) return true;
        if (!mob.canChangeDimensions()) return true; // vanilla and most modded bosses
        if (isExemptType(mob.getType())) return true;

        return FixesConfig.exemptClaimed
                && FtbClaims.isClaimed(level, mob.getBlockX() >> 4, mob.getBlockZ() >> 4);
    }

    private static boolean nearPlayer(ServerLevel level, Entity e, int range) {
        double x = e.getX(), y = e.getY(), z = e.getZ();
        List<ServerPlayer> players = level.players();
        for (int i = 0, n = players.size(); i < n; i++) {
            ServerPlayer p = players.get(i);
            if (p.isSpectator()) continue;
            if (Math.abs(p.getX() - x) <= range && Math.abs(p.getZ() - z) <= range && Math.abs(p.getY() - y) <= range) {
                return true;
            }
        }
        return false;
    }

    private static boolean isExemptType(EntityType<?> type) {
        Boolean cached = TYPE_EXEMPT.get(type);
        if (cached != null) return cached;
        boolean exempt = type.is(FORGE_BOSSES) || type.is(C_BOSSES);
        if (!exempt) {
            ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
            if (id != null) {
                exempt = FixesConfig.exemptIds.contains(id.toString())
                        || FixesConfig.exemptNamespaces.contains(id.getNamespace());
            }
        }
        TYPE_EXEMPT.put(type, exempt);
        return exempt;
    }

    static synchronized void clearTypeCache() {
        TYPE_EXEMPT.clear();
    }

    static void endServerTick(int serverTick) {
        if (serverTick % 20 == 0) {
            lastSkippedPerTick = skippedThisSecond / 20.0;
            lastFullPerTick = fullThisSecond / 20.0;
            skippedThisSecond = 0;
            fullThisSecond = 0;
        }
    }

    static List<String> statusLines() {
        double total = lastSkippedPerTick + lastFullPerTick;
        double pct = total > 0 ? 100.0 * lastSkippedPerTick / total : 0;
        return List.of(
                "Classic Plus Fixes - mob activation range",
                "  enabled: " + FixesConfig.enabled + ", range: " + FixesConfig.range
                        + " blocks, far mobs tick every " + FixesConfig.interval + " ticks",
                "  FTB Chunks claims: " + (FixesConfig.exemptClaimed ? FtbClaims.statusText() : "ignored (turned off in config)"),
                String.format("  last second: %.1f mob ticks skipped per tick, %.1f run (%.0f%% saved)",
                        lastSkippedPerTick, lastFullPerTick, pct));
    }
}
