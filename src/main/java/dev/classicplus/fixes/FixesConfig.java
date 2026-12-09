package dev.classicplus.fixes;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FixesConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.BooleanValue ENABLED;
    private static final ForgeConfigSpec.IntValue RANGE;
    private static final ForgeConfigSpec.IntValue INTERVAL;
    private static final ForgeConfigSpec.BooleanValue EXEMPT_CLAIMED;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXEMPT_ENTITIES;

    // Baked copies, read every tick without touching the config system.
    public static volatile boolean enabled = true;
    public static volatile int range = 48;
    public static volatile int interval = 4;
    public static volatile boolean exemptClaimed = true;
    public static volatile Set<String> exemptIds = Set.of();
    public static volatile Set<String> exemptNamespaces = Set.of();

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Mob activation range: mobs far from every player tick less often.",
                "Mobs keep full speed when they are near a player, inside a chunk claimed with FTB Chunks,",
                "named, tamed, leashed, carrying a rider, fighting, recently hurt, a boss, or in a raid.")
                .push("activationRange");
        ENABLED = b.comment("Turn the whole feature on or off.").define("enabled", true);
        RANGE = b.comment("Mobs within this many blocks of a player (in every direction) always tick at full speed.")
                .defineInRange("range", 48, 16, 256);
        INTERVAL = b.comment("Mobs outside the range tick once every this many ticks. 4 means a quarter of the work.")
                .defineInRange("tickInterval", 4, 2, 20);
        EXEMPT_CLAIMED = b.comment("Mobs in chunks claimed with FTB Chunks (any team) always tick at full speed.",
                        "Claim the chunks your mob farms, pens and villager halls are in.")
                .define("exemptClaimedChunks", true);
        EXEMPT_ENTITIES = b.comment("Entities that always tick at full speed. Use full ids like \"minecraft:villager\",",
                        "or a whole mod like \"mowziesmobs:*\".")
                .defineList("exemptEntities", List.of(), o -> o instanceof String);
        b.pop();
        SPEC = b.build();
    }

    private FixesConfig() {}

    static void bake() {
        enabled = ENABLED.get();
        range = RANGE.get();
        interval = INTERVAL.get();
        exemptClaimed = EXEMPT_CLAIMED.get();
        Set<String> ids = new HashSet<>();
        Set<String> namespaces = new HashSet<>();
        for (String s : EXEMPT_ENTITIES.get()) {
            String t = s.trim();
            if (t.endsWith(":*")) namespaces.add(t.substring(0, t.length() - 2));
            else if (!t.isEmpty()) ids.add(t);
        }
        exemptIds = Set.copyOf(ids);
        exemptNamespaces = Set.copyOf(namespaces);
        ActivationRange.clearTypeCache();
    }
}
