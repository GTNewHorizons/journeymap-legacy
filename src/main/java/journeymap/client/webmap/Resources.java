package journeymap.client.webmap;

import java.io.IOException;
import java.io.InputStream;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

public class Resources {

    public static InputStream getResourceAsStream(ResourceLocation resourceLocation) throws IOException {
        return Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(resourceLocation)
            .getInputStream();
    }
}
