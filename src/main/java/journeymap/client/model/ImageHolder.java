/*
 * JourneyMap Mod <journeymap.info> for Minecraft
 * Copyright (c) 2011-2017 Techbrew Interactive, LLC <techbrew.net>. All Rights Reserved.
 */

package journeymap.client.model;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.locks.ReentrantLock;

import javax.imageio.ImageIO;

import net.minecraft.world.storage.IThreadedFileIO;
import net.minecraft.world.storage.ThreadedFileIOBase;

import org.apache.logging.log4j.Logger;

import com.google.common.base.Objects;

import journeymap.client.cartography.ChunkPainter;
import journeymap.client.io.RegionImageHandler;
import journeymap.client.log.StatTimer;
import journeymap.client.render.texture.TextureImpl;
import journeymap.client.task.main.ExpireTextureTask;
import journeymap.common.Journeymap;

/**
 * Formerly ImageSet.Wrapper
 */
public class ImageHolder implements IThreadedFileIO {

    final static Logger logger = Journeymap.getLogger();
    final MapType mapType;
    final ReentrantLock writeLock = new ReentrantLock();
    final Path imagePath;
    final int imageSize;
    boolean blank = true;
    private boolean dirty;
    boolean partialUpdate;
    StatTimer writeToDiskTimer = StatTimer.get("ImageHolder.writeToDisk", 2, 1000);
    private volatile TextureImpl texture;

    ImageHolder(MapType mapType, File imageFile, int imageSize) {
        this.mapType = mapType;
        this.imagePath = imageFile.toPath();
        this.imageSize = imageSize;
        getTexture();
    }

    public static Graphics2D initRenderingHints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    File getFile() {
        return imagePath.toFile();
    }

    MapType getMapType() {
        return mapType;
    }

    BufferedImage getImage() {
        return texture.getImage();
    }

    void setImage(BufferedImage image) {
        writeLock.lock();
        try {
            texture.setImage(image, true);
            blank = false;
            dirty = true;
        } finally {
            writeLock.unlock();
        }
    }

    void partialImageUpdate(BufferedImage imagePart, int x, int y) {
        writeLock.lock();
        try {
            if (texture != null) {
                BufferedImage textureImage = texture.getImage();
                Graphics2D g2D = initRenderingHints(textureImage.createGraphics());
                g2D.setComposite(ChunkPainter.ALPHA_OPAQUE);
                g2D.drawImage(imagePart, x, y, null);
                g2D.dispose();
                dirty = true;
                partialUpdate = true;
                blank = false;
            } else {
                logger.warn("{} can't partialImageUpdate without a texture.", this);
            }
        } finally {
            writeLock.unlock();
        }
    }

    void finishPartialImageUpdates() {
        writeLock.lock();
        try {
            if (partialUpdate) {
                BufferedImage textureImage = texture.getImage();
                texture.setImage(textureImage, true);
                partialUpdate = false;
                // System.out.println("Finished image updates on " + this);
            }
        } finally {
            writeLock.unlock();
        }
    }

    public boolean hasTexture() {
        return texture != null && !texture.isDefunct();
    }

    public TextureImpl getTexture() {
        if (!hasTexture()) {
            BufferedImage image = RegionImageHandler.readRegionImage(imagePath.toFile(), false);
            if (image == null || image.getWidth() != imageSize || image.getHeight() != imageSize) {
                image = new BufferedImage(imageSize, imageSize, BufferedImage.TYPE_INT_ARGB);
                blank = true;
            } else {
                blank = false;
            }
            this.texture = new TextureImpl(null, image, true, false);
            texture.setDescription(imagePath.toString());
        }
        return texture;
    }

    /**
     * A synchronous flush takes over queued work or waits for this image's writer to finish.
     *
     * @return whether the image was written or queued
     */
    boolean writeToDisk(boolean force, boolean async) {
        writeLock.lock();
        try {
            if ((!force && !dirty) || blank || texture == null || !texture.hasImage()) {
                return false;
            }
            if (async) {
                dirty = true;
                ThreadedFileIOBase.threadedIOInstance.queueIO(this);
                return true;
            }
            return writeImageToFile();
        } finally {
            writeLock.unlock();
        }
    }

    @Override
    public boolean writeNextIO() {
        if (!writeLock.tryLock()) {
            return true;
        }
        try {
            // A synchronous flush may already have saved the queued image
            if (dirty && texture != null && texture.hasImage()) {
                writeImageToFile();
            }
            return false;
        } finally {
            writeLock.unlock();
        }
    }

    private boolean writeImageToFile() {
        writeToDiskTimer.start();
        try {
            // Map exports can read this region while a later update is being encoded
            Path directory = Files.createDirectories(imagePath.getParent());
            Path temp = Files.createTempFile(directory, "region-", ".tmp");
            try {
                try (BufferedOutputStream out = new BufferedOutputStream(Files.newOutputStream(temp))) {
                    if (!ImageIO.write(texture.getImage(), "PNG", out)) {
                        throw new IOException("No PNG writer available");
                    }
                }
                Files.move(temp, imagePath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                dirty = false;
                return true;
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException | RuntimeException e) {
            logger.error("Error writing region image {}", imagePath, e);
            return false;
        } finally {
            writeToDiskTimer.stop();
        }
    }

    @Override
    public String toString() {
        return Objects.toStringHelper(this)
            .add("mapType", mapType)
            .add("textureId", texture == null ? null : texture.isBound() ? texture.getGlTextureId(false) : -1)
            .add("dirty", dirty)
            .add("imagePath", imagePath)
            .toString();
    }

    public void clear() {
        TextureImpl expired;
        writeLock.lock();
        try {
            expired = texture;
            texture = null;
            partialUpdate = false;
            dirty = false;
        } finally {
            writeLock.unlock();
        }
        ExpireTextureTask.queue(expired);
    }

    public void finalize() {
        if (texture != null) {
            // This shouldn't have happened
            clear();
        }
    }

    public long getImageTimestamp() {
        if (texture != null) {
            return texture.getLastImageUpdate();
        }
        return 0;
    }
}
