/*
 * JourneyMap Mod <journeymap.info> for Minecraft
 * Copyright (c) 2011-2017 Techbrew Interactive, LLC <techbrew.net>. All Rights Reserved.
 */

package journeymap.client.forge.event;

import java.util.EnumSet;

import net.minecraft.client.gui.GuiMainMenu;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.TextureStitchEvent;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import journeymap.client.JourneymapClient;
import journeymap.client.cartography.ColorManager;
import journeymap.client.forge.helper.ForgeHelper;
import journeymap.client.log.LogFormatter;
import journeymap.client.task.main.EnsureCurrentColorsTask;
import journeymap.client.task.main.IMainThreadTask;
import journeymap.common.Journeymap;

/**
 * Handles events related to the TextureAtlas for Blocks.
 */
public class TextureAtlasHandler implements EventHandlerManager.EventHandler {

    private boolean startupMenuSeen;
    private final IMainThreadTask task = new EnsureCurrentColorsTask();

    @Override
    public EnumSet<EventHandlerManager.BusType> getBus() {
        return EnumSet.of(EventHandlerManager.BusType.MinecraftForgeBus);
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent()
    public void onTextureStiched(TextureStitchEvent.Post event) {
        try {
            // 0==blocks, 1==items
            if (event.map.getTextureType() == 0) {
                ColorManager.instance()
                    .atlasStitched();
                JourneymapClient.getInstance()
                    .queueMainThreadTask(task);
            }
        } catch (Exception e) {
            Journeymap.getLogger()
                .warn("Error queuing TextureAtlasHandlerTask: {}", LogFormatter.toString(e));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onFirstMainMenu(GuiOpenEvent event) {
        if (event.gui instanceof GuiMainMenu && ForgeHelper.INSTANCE.getClient()
            .func_152345_ab()
            && !startupMenuSeen
            && Loader.instance()
                .isInState(LoaderState.AVAILABLE)) {
            startupMenuSeen = true;
            ColorManager.instance()
                .ensureCurrent();
        }
    }
}
