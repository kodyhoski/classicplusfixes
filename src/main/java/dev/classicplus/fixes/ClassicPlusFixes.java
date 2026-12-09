package dev.classicplus.fixes;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ClassicPlusFixes.MOD_ID)
public final class ClassicPlusFixes {
    public static final String MOD_ID = "classicplusfixes";
    public static final Logger LOGGER = LoggerFactory.getLogger("Classic Plus Fixes");

    public ClassicPlusFixes() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, FixesConfig.SPEC);

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onConfig);
        modBus.addListener(this::onConfigReload);

        MinecraftForge.EVENT_BUS.addListener(this::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
        MinecraftForge.EVENT_BUS.addListener(this::onLevelUnload);
    }

    private void onConfig(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == FixesConfig.SPEC) FixesConfig.bake();
    }

    private void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == FixesConfig.SPEC) FixesConfig.bake();
    }

    private int serverTicks;

    private void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ActivationRange.endServerTick(++serverTicks);
        }
    }

    private void onLevelUnload(LevelEvent.Unload event) {
        FtbClaims.clearCache();
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("cpfixes")
                .then(Commands.literal("status").executes(ctx -> {
                    for (String line : ActivationRange.statusLines()) {
                        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                    }
                    return 1;
                })));
    }
}
