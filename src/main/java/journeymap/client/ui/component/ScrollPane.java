/*
 * JourneyMap Mod <journeymap.info> for Minecraft
 * Copyright (c) 2011-2017  Techbrew Interactive, LLC <techbrew.net>.  All Rights Reserved.
 */

package journeymap.client.ui.component;

import journeymap.client.forge.helper.ForgeHelper;
import journeymap.client.render.draw.DrawUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

public class ScrollPane extends GuiSlot
{
    public static final int SCROLLBAR_WIDTH = 6;
    public static final int ROW_MARGIN = 4;
    public int paneWidth = 0;
    public int paneHeight = 0;
    public Point.Double origin = new Point2D.Double();
    protected Scrollable selected = null;
    private Integer frameColor = new Color(-6250336).getRGB();
    private List<? extends Scrollable> items;
    private Minecraft mc;
    private int _mouseX;
    private int _mouseY;
    private boolean showFrame = true;
    private int firstVisibleIndex = -1;
    private int lastVisibleIndex = -1;

    public ScrollPane(Minecraft mc, int width, int height, List<? extends Scrollable> items, int itemHeight, int itemGap)
    {
        super(mc, width, height, 16, height, itemHeight + itemGap);
        this.items = items;
        paneWidth = width;
        paneHeight = height;
        this.mc = mc;
    }

    public int getX()
    {
        return (int) origin.getX();
    }

    public int getY()
    {
        return (int) origin.getY();
    }

    public int getSlotHeight()
    {
        return this.slotHeight;
    }

    public void setDimensions(int width, int height, int marginTop, int marginBottom, int x, int y)
    {
        final int paneTop = y + marginTop;
        final int paneBottom = y + height - marginBottom;
        // super.setDimensions(width, height, top, bottom);
        super.func_148122_a(width, paneBottom, paneTop, paneBottom);
        super.setSlotXBoundsFromLeft(x);
        paneWidth = width;
        paneHeight = height;
        origin.setLocation(x, y);
    }

    @Override
    protected int getSize()
    {
        return items.size();
    }

    @Override
    protected void elementClicked(int i, boolean flag, int p1, int p2)
    {
        selected = items.get(i);
    }

    @Override
    protected boolean isSelected(int i)
    {
        return items.get(i) == selected;
    }

    public boolean isSelected(Scrollable item)
    {
        return item == selected;
    }

    public void select(Scrollable item)
    {
        selected = item;
    }

    @Override
    protected void drawBackground()
    {
    }

    /**
     * Call when the mouse is clicked.  Returns a Button if one was clicked.
     */
    public journeymap.client.ui.component.Button mouseClicked(int mouseX, int mouseY, int mouseButton)
    {
        if (mouseButton == 0 && isMouseOver(mouseX, mouseY))
        {
            ArrayList<Scrollable> itemsCopy = new ArrayList<>(items);
            final int last = Math.min(lastVisibleIndex, itemsCopy.size() - 1);
            for (int i = Math.max(0, firstVisibleIndex); i <= last; i++)
            {
                Scrollable item = itemsCopy.get(i);
                if (item == null)
                {
                    continue;
                }

                if (item instanceof journeymap.client.ui.component.Button)
                {
                    journeymap.client.ui.component.Button button = (journeymap.client.ui.component.Button) item;
                    if (button.mousePressed(this.mc, mouseX, mouseY))
                    {
                        return button;
                    }
                }
                else
                {
                    item.clickScrollable(this.mc, mouseX, mouseY);
                }
            }
        }
        return null;
    }

    @Override
    public void drawScreen(int mX, int mY, float f) // func_148128_a
    {
        final boolean mouseOver = isMouseOver(mX, mY);
        _mouseX = mouseOver ? mX : -1;
        _mouseY = mouseOver ? mY : -1;

        firstVisibleIndex = -1;
        lastVisibleIndex = -1;

        enableClipping();
        try
        {
            super.drawScreen(mX, mY, f);
        }
        finally
        {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }

        if (showFrame)
        {
            drawFrame();
        }
    }

    private void enableClipping()
    {
        final ScaledResolution resolution = ForgeHelper.INSTANCE.getScaledResolution();
        final int scale = resolution.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left * scale, mc.displayHeight - (bottom * scale), Math.max(0, right - left) * scale, Math.max(0, bottom - top) * scale);
    }

    // 1.7
    @Override
    protected void drawSlot(int index, int xPosition, int yPosition, int l, Tessellator tessellator, int var6, int var7)
    {
        drawSlot(index, xPosition, yPosition, l, var6, var7);
    }

    // 1.8
    protected void drawSlot(int index, int xPosition, int yPosition, int l, int var6, int var7)
    {
        if (firstVisibleIndex == -1)
        {
            firstVisibleIndex = index;
        }
        lastVisibleIndex = Math.max(lastVisibleIndex, index);

        Scrollable item = items.get(index);
        item.setPosition(getX() + (ROW_MARGIN / 2), yPosition);
        item.setScrollableWidth(getRowWidth()); // func_180791_a
        item.drawScrollable(mc, _mouseX, _mouseY);
    }

    private boolean isMouseOver(int mouseX, int mouseY)
    {
        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    @Override
    protected int getScrollBarX()
    {
        return right - SCROLLBAR_WIDTH;
    }

    protected int getRowWidth()
    {
        final boolean scrollBarVisible = func_148135_f() > 0;
        return paneWidth - ROW_MARGIN - (scrollBarVisible ? SCROLLBAR_WIDTH : 0);
    }

    public int getWidth()
    {
        return paneWidth;
    }

    public int getFitWidth(FontRenderer fr)
    {
        int fit = 0;
        for (Scrollable item : items)
        {
            fit = Math.max(fit, item.getFitWidth(fr));
        }
        return fit;
    }

    public void setShowFrame(boolean showFrame)
    {
        this.showFrame = showFrame;
    }

    @Override
    protected void drawContainerBackground(Tessellator tess)
    {
        DrawUtil.drawRectangle(left, top, paneWidth, bottom - top, Color.BLACK.getRGB(), 100);
    }

    private void drawFrame()
    {
        final int alpha = 255;
        final int x = getX();
        final int y = getY();
        DrawUtil.drawRectangle(x - 1, y - 1, paneWidth + 2, 1, frameColor, alpha);
        DrawUtil.drawRectangle(x - 1, y + paneHeight, paneWidth + 2, 1, frameColor, alpha);

        DrawUtil.drawRectangle(x - 1, y - 1, 1, paneHeight + 2, frameColor, alpha);
        DrawUtil.drawRectangle(x + paneWidth, y - 1, 1, paneHeight + 2, frameColor, alpha);
    }

    public int getFirstVisibleIndex()
    {
        return firstVisibleIndex;
    }

    public int getLastVisibleIndex()
    {
        return lastVisibleIndex;
    }

    public interface Scrollable
    {
        public void setPosition(int x, int y);

        public int getX();

        public int getY();

        public int getWidth();

        public void setScrollableWidth(int width);

        public int getFitWidth(FontRenderer fr);

        public int getHeight();

        public void drawScrollable(Minecraft mc, int mouseX, int mouseY);

        public void clickScrollable(Minecraft mc, int mouseX, int mouseY);
    }
}
