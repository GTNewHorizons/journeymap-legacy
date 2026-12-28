/*
 * JourneyMap Mod <journeymap.info> for Minecraft
 * Copyright (c) 2011-2017 Techbrew Interactive, LLC <techbrew.net>. All Rights Reserved.
 */

package journeymap.client.cartography;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import journeymap.client.Constants;
import journeymap.client.JourneymapClient;
import journeymap.client.forge.helper.ForgeHelper;
import journeymap.client.forge.helper.IColorHelper;
import journeymap.client.forge.helper.IForgeHelper;
import journeymap.client.model.BlockMD;
import journeymap.client.model.BlockSpriteMD;
import journeymap.client.task.multi.MapPlayerTask;
import journeymap.common.Journeymap;

/**
 * Manages of block colors derived from the current texture pack.
 *
 * @author techbrew
 */
public class ColorManager {

    private final IForgeHelper forgeHelper = ForgeHelper.INSTANCE;
    private final IColorHelper colorHelper = forgeHelper.getColorHelper();
    private String lastResourcePackNames;
    private String lastModNames;
    private File lastWorldPalette;
    private long retryAfter;
    private boolean retryPending;
    private final AtomicBoolean stitched = new AtomicBoolean();

    public void atlasStitched() {
        stitched.set(true);
    }

    public static ColorManager instance() {
        return Holder.INSTANCE;
    }

    /**
     * Ensure the colors in the cache match the current resource packs.
     * Must be called on main Minecraft thread in case the blocks texture
     * is stitched.
     */
    public void ensureCurrent() {
        if (!forgeHelper.getClient()
            .func_152345_ab()) {
            forgeHelper.getClient()
                .func_152344_a(this::ensureCurrent);
            return;
        }

        JourneymapClient client = JourneymapClient.getInstance();
        boolean wasMapping = client.isMapping();
        if (prepareColors() && wasMapping && !client.isMapping()) client.startMapping();
    }

    /**
     * Called on the client thread before mapping tasks may use the palette.
     */
    public boolean prepareColors() {
        if (!forgeHelper.getClient()
            .func_152345_ab()) throw new IllegalStateException("Client thread required");
        boolean atlasChanged = stitched.getAndSet(false);
        if (retryPending && !atlasChanged && System.nanoTime() - retryAfter < 0) return false;

        String packs = Constants.getResourcePackNames();
        String mods = Constants.getModNames();
        File worldPalette = ColorPalette.getAvailableWorldPaletteFile();
        boolean loadoutChanged = !packs.equals(lastResourcePackNames) || !mods.equals(lastModNames);
        if (!atlasChanged && !retryPending && !loadoutChanged && Objects.equals(worldPalette, lastWorldPalette))
            return true;

        if (!JourneymapClient.getInstance()
            .pauseMappingForColors()) {
            if (atlasChanged) stitched.set(true);
            return false;
        }
        try {
            colorHelper.initBlocksTexture();
            BlockMD.reset();
            BlockSpriteMD.reset();
            initBlockColors(atlasChanged || retryPending || (lastModNames != null && loadoutChanged));
            lastResourcePackNames = packs;
            lastModNames = mods;
            lastWorldPalette = worldPalette;
            retryPending = false;
            return true;
        } catch (IOException | RuntimeException failure) {
            retryPending = true;
            retryAfter = System.nanoTime() + 2_000_000_000L;
            Journeymap.getLogger()
                .error("Could not prepare map colors", failure);
            return false;
        } finally {
            colorHelper.clearBlocksTexture();
        }
    }

    /**
     * Load color palette. Needs to be called on the main thread
     * so the texture atlas can be loaded.
     */
    private static void initBlockColors(boolean currentPaletteInvalid) throws IOException {
        // Start with existing palette colors and set them on the corresponding BlockMDs
        long start1 = System.currentTimeMillis();
        ColorPalette palette = ColorPalette.getActiveColorPalette();
        long elapsed1 = System.currentTimeMillis() - start1;
        if (palette != null) {
            Journeymap.getLogger()
                .info("Loaded color palette from file in {}ms: {}", elapsed1, palette.getOrigin());
        }

        boolean standard = true;
        boolean permanent = false;
        if (palette != null) {
            standard = palette.isStandard();
            permanent = palette.isPermanent();
            if (currentPaletteInvalid && !permanent) {
                Journeymap.getLogger()
                    .info("New color palette will be created");
                palette = null;
            } else {
                try {
                    long start2 = System.currentTimeMillis();
                    for (Map.Entry<BlockMD, Integer> entry : palette.getBasicColorMap()
                        .entrySet()) {
                        entry.getKey()
                            .setColor(entry.getValue());
                    }
                    long elapsed2 = System.currentTimeMillis() - start2;
                    Journeymap.getLogger()
                        .info("Loaded {} block colors from color palette in {}ms", palette.size(), elapsed2);
                } catch (Exception e) {
                    Journeymap.getLogger()
                        .warn("Could not load existing color palette, new one will be created: {}", String.valueOf(e));
                    palette = null;
                }
            }
        }

        // Load textures for the others
        final Collection<BlockMD> allBlocks = BlockMD.getAll();
        int blockCount = 0;
        int spriteCount = 0;
        long start3 = System.currentTimeMillis();
        for (BlockMD blockMD : allBlocks) {
            if (blockMD.ensureColor()) {
                blockCount++;
            }
        }
        long blocksTime = System.currentTimeMillis() - start3;
        BlockSpriteMD.loadColorsFrom(allBlocks);
        long start4 = System.currentTimeMillis();
        for (BlockSpriteMD spriteMD : BlockSpriteMD.getCached()) {
            if (spriteMD.ensureColor()) {
                spriteCount++;
            }
        }
        long spritesTime = System.currentTimeMillis() - start4;
        Journeymap.getLogger()
            .info(
                "Initialized {} block colors ({}ms) and {} sprite colors ({}ms) from mods and resource packs",
                blockCount,
                blocksTime,
                spriteCount,
                spritesTime);

        if (palette != null) {
            if (blockCount > 0) {
                ColorPalette.create(standard, permanent, false);
            } else {
                Journeymap.getLogger()
                    .info("Color palette was sufficient: {}", palette.getOrigin());
            }
        }

        // Remap around player
        MapPlayerTask.forceNearbyRemap();
    }

    /**
     * Singleton
     */
    private static class Holder {

        private static final ColorManager INSTANCE = new ColorManager();
    }

}
