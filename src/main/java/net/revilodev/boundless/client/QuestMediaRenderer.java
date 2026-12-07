package net.revilodev.boundless.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.revilodev.boundless.Config;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

public final class QuestMediaRenderer {
   private static final Map<Path, QuestMediaRenderer.MediaAsset> CACHE = new HashMap<>();
   private static final Map<Path, Long> RESTART_TIMES = new HashMap<>();

   private QuestMediaRenderer() {
   }

   public static Path directory() {
      return Config.questMediaRoot();
   }

   public static int preferredHeight(String reference, int maxWidth) {
      QuestMediaRenderer.MediaAsset asset = asset(reference);
      return asset != null && maxWidth > 0 ? Math.max(1, Math.min(112, Math.round(maxWidth * ((float)asset.height / asset.width)))) : 0;
   }

   public static QuestMediaRenderer.RenderResult render(GuiGraphicsExtractor graphics, String reference, int x, int y, int maxWidth) {
      QuestMediaRenderer.MediaAsset asset = asset(reference);
      if (asset != null && !asset.frames.isEmpty() && maxWidth > 0) {
         int height = preferredHeight(reference, maxWidth);
         int width = Math.max(1, Math.min(maxWidth, Math.round(height * ((float)asset.width / asset.height))));
         int drawX = x + (maxWidth - width) / 2;
         QuestMediaRenderer.MediaFrame frame = asset.frameAt(Util.getMillis() - RESTART_TIMES.getOrDefault(asset.path, 0L));
         graphics.blit(RenderPipelines.GUI_TEXTURED, frame.texture, drawX, y, 0.0F, 0.0F, width, height, asset.width, asset.height, asset.width, asset.height);
         boolean animated = asset.frames.size() > 1;
         if (animated) {
            int buttonX = drawX + width - 13;
            int buttonY = y + height - 13;
            graphics.fill(buttonX, buttonY, buttonX + 11, buttonY + 11, -1342177280);
            graphics.text(Minecraft.getInstance().font, "↻", buttonX + 2, buttonY + 1, -1, false);
            return new QuestMediaRenderer.RenderResult(height, buttonX, buttonY, 11, 11, asset.path);
         } else {
            return new QuestMediaRenderer.RenderResult(height, 0, 0, 0, 0, asset.path);
         }
      } else {
         return QuestMediaRenderer.RenderResult.EMPTY;
      }
   }

   public static void restart(Path path) {
      if (path != null) {
         RESTART_TIMES.put(path, Util.getMillis());
      }
   }

   public static void clear() {
      Minecraft minecraft = Minecraft.getInstance();

      for (QuestMediaRenderer.MediaAsset asset : CACHE.values()) {
         if (asset != null) {
            for (QuestMediaRenderer.MediaFrame frame : asset.frames) {
               minecraft.getTextureManager().release(frame.texture);
            }
         }
      }

      CACHE.clear();
      RESTART_TIMES.clear();
   }

   private static QuestMediaRenderer.MediaAsset asset(String reference) {
      Path path = resolve(reference);
      return path == null ? null : CACHE.computeIfAbsent(path, QuestMediaRenderer::load);
   }

   private static Path resolve(String reference) {
      if (reference != null && !reference.isBlank()) {
         try {
            Path root = directory().toAbsolutePath().normalize();
            Path path = root.resolve(reference.replace('\\', '/')).normalize();
            return path.startsWith(root) && Files.isRegularFile(path) ? path : null;
         } catch (RuntimeException ignored) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static QuestMediaRenderer.MediaAsset load(Path path) {
      try {
         String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
         if (name.endsWith(".gif")) {
            return loadGif(path);
         }

         try (InputStream input = Files.newInputStream(path)) {
            NativeImage image = NativeImage.read(input);
            Identifier texture = register(path, 0, image);
            return new QuestMediaRenderer.MediaAsset(
               path, image.getWidth(), image.getHeight(), List.of(new QuestMediaRenderer.MediaFrame(texture, Long.MAX_VALUE))
            );
         }
      } catch (Exception ignored) {
         return null;
      }
   }

   private static QuestMediaRenderer.MediaAsset loadGif(Path path) throws IOException {
      List<QuestMediaRenderer.MediaFrame> frames = new ArrayList<>();
      int width = 0;
      int height = 0;

      try (ImageInputStream input = ImageIO.createImageInputStream(path.toFile())) {
         Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
         if (!readers.hasNext()) {
            return null;
         }

         ImageReader reader = readers.next();

         try {
            reader.setInput(input, false, false);
            int count = reader.getNumImages(true);

            for (int index = 0; index < count; index++) {
               BufferedImage buffered = reader.read(index);
               width = buffered.getWidth();
               height = buffered.getHeight();
               ByteArrayOutputStream png = new ByteArrayOutputStream();
               ImageIO.write(buffered, "png", png);
               NativeImage image = NativeImage.read(new ByteArrayInputStream(png.toByteArray()));
               frames.add(new QuestMediaRenderer.MediaFrame(register(path, index, image), gifDelay(reader.getImageMetadata(index))));
            }
         } finally {
            reader.dispose();
         }
      }

      return frames.isEmpty() ? null : new QuestMediaRenderer.MediaAsset(path, width, height, List.copyOf(frames));
   }

   private static Identifier register(Path path, int frame, NativeImage image) {
      String key = Integer.toHexString(path.toString().hashCode()) + "/" + frame;
      Identifier texture = Identifier.fromNamespaceAndPath("boundless", "media/" + key);
      Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> texture.toString(), image));
      return texture;
   }

   private static long gifDelay(IIOMetadata metadata) {
      try {
         Node root = metadata.getAsTree("javax_imageio_gif_image_1.0");
         Node control = findNode(root, "GraphicControlExtension");
         NamedNodeMap attributes = control == null ? null : control.getAttributes();
         Node delay = attributes == null ? null : attributes.getNamedItem("delayTime");
         return Math.max(20L, Long.parseLong(delay.getNodeValue()) * 10L);
      } catch (Exception ignored) {
         return 100L;
      }
   }

   private static Node findNode(Node node, String name) {
      if (node == null) {
         return null;
      }

      if (name.equals(node.getNodeName())) {
         return node;
      }

      for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()) {
         Node found = findNode(child, name);
         if (found != null) {
            return found;
         }
      }

      return null;
   }

   private record MediaAsset(Path path, int width, int height, List<QuestMediaRenderer.MediaFrame> frames) {
      QuestMediaRenderer.MediaFrame frameAt(long elapsed) {
         if (this.frames.size() == 1) {
            return this.frames.getFirst();
         }

         long duration = 0L;

         for (QuestMediaRenderer.MediaFrame frame : this.frames) {
            duration += frame.duration;
         }

         long time = Math.floorMod(elapsed, Math.max(1L, duration));

         for (QuestMediaRenderer.MediaFrame frame : this.frames) {
            if (time < frame.duration) {
               return frame;
            }

            time -= frame.duration;
         }

         return this.frames.getLast();
      }
   }

   private record MediaFrame(Identifier texture, long duration) {
   }

   public record RenderResult(int height, int restartX, int restartY, int restartWidth, int restartHeight, Path path) {
      private static final QuestMediaRenderer.RenderResult EMPTY = new QuestMediaRenderer.RenderResult(0, 0, 0, 0, 0, null);

      public boolean restartContains(double mouseX, double mouseY) {
         return this.restartWidth > 0
            && mouseX >= this.restartX
            && mouseX <= this.restartX + this.restartWidth
            && mouseY >= this.restartY
            && mouseY <= this.restartY + this.restartHeight;
      }
   }
}
