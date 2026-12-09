package dev.classicplus.fixes;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Asks FTB Chunks whether a chunk is claimed. Uses reflection so the mod also works
 * without FTB Chunks installed. Answers are cached per chunk for a few seconds,
 * because claims change rarely and mobs ask every tick.
 */
public final class FtbClaims {
    private static final long CACHE_TICKS = 100;
    private static final int CACHE_MAX = 20_000;

    private enum State { UNCHECKED, READY, MISSING, FAILED }

    private static State state = State.UNCHECKED;
    private static Method apiMethod, isManagerLoaded, getManager, getChunk;
    private static Constructor<?> chunkDimPos;

    // value = (expiryGameTime << 1) | claimedBit
    private static final Map<ResourceKey<Level>, Long2LongOpenHashMap> CACHE = new HashMap<>();

    private FtbClaims() {}

    public static boolean isClaimed(ServerLevel level, int chunkX, int chunkZ) {
        if (state != State.READY) {
            if (state == State.UNCHECKED) init();
            if (state != State.READY) return false;
        }
        long now = level.getGameTime();
        Long2LongOpenHashMap map = CACHE.computeIfAbsent(level.dimension(), k -> {
            Long2LongOpenHashMap m = new Long2LongOpenHashMap();
            m.defaultReturnValue(-1L);
            return m;
        });
        long key = ChunkPos.asLong(chunkX, chunkZ);
        long v = map.get(key);
        if (v != -1L && (v >>> 1) > now) return (v & 1L) == 1L;

        boolean claimed = lookup(level.dimension(), chunkX, chunkZ);
        if (map.size() > CACHE_MAX) map.clear();
        map.put(key, ((now + CACHE_TICKS) << 1) | (claimed ? 1L : 0L));
        return claimed;
    }

    private static boolean lookup(ResourceKey<Level> dim, int x, int z) {
        try {
            Object api = apiMethod.invoke(null);
            if (api == null || !(Boolean) isManagerLoaded.invoke(api)) return false;
            Object manager = getManager.invoke(api);
            Object pos = chunkDimPos.newInstance(dim, x, z);
            return getChunk.invoke(manager, pos) != null;
        } catch (Throwable t) {
            state = State.FAILED;
            ClassicPlusFixes.LOGGER.error("Could not read FTB Chunks claims; claimed chunks will not be exempt", t);
            return false;
        }
    }

    private static synchronized void init() {
        if (state != State.UNCHECKED) return;
        if (!ModList.get().isLoaded("ftbchunks")) {
            state = State.MISSING;
            ClassicPlusFixes.LOGGER.info("FTB Chunks is not installed; claimed-chunk exemption is off");
            return;
        }
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
            Class<?> apiInterface = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI$API");
            Class<?> managerClass = Class.forName("dev.ftb.mods.ftbchunks.api.ClaimedChunkManager");
            Class<?> posClass = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
            apiMethod = apiClass.getMethod("api");
            isManagerLoaded = apiInterface.getMethod("isManagerLoaded");
            getManager = apiInterface.getMethod("getManager");
            getChunk = managerClass.getMethod("getChunk", posClass);
            chunkDimPos = posClass.getConstructor(ResourceKey.class, int.class, int.class);
            state = State.READY;
            ClassicPlusFixes.LOGGER.info("Hooked into FTB Chunks: mobs in claimed chunks always tick at full speed");
        } catch (Throwable t) {
            state = State.FAILED;
            ClassicPlusFixes.LOGGER.error("FTB Chunks is installed but its API was not found; claimed-chunk exemption is off", t);
        }
    }

    static void clearCache() {
        CACHE.clear();
    }

    static String statusText() {
        if (state == State.UNCHECKED) init();
        return switch (state) {
            case READY -> "hooked (claimed chunks run at full speed)";
            case MISSING -> "FTB Chunks not installed";
            case FAILED -> "FTB Chunks found but could not be read (see log)";
            default -> "not checked yet";
        };
    }
}
