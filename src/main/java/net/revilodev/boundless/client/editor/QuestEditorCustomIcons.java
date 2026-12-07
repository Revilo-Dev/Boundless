package net.revilodev.boundless.client.editor;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.Config;

public final class QuestEditorCustomIcons {
   public static final String PREFIX = "boundless:custom_assets/";
   private static final Map<String, Identifier> TEXTURES = new LinkedHashMap<>();
   private static boolean loaded;

   private QuestEditorCustomIcons() {
   }

   public static Path directory() {
      return Config.boundlessConfigRoot().resolve("assets");
   }

   public static List<String> ids() {
      ensureLoaded();
      return List.copyOf(TEXTURES.keySet());
   }

   public static Identifier texture(String iconId) {
      if (iconId != null && iconId.startsWith("boundless:custom_assets/")) {
         ensureLoaded();
         return TEXTURES.get(iconId);
      } else {
         return null;
      }
   }

   public static void clear() {
      Minecraft minecraft = Minecraft.getInstance();

      for (Identifier texture : TEXTURES.values()) {
         minecraft.getTextureManager().release(texture);
      }

      TEXTURES.clear();
      loaded = false;
   }

   private static void ensureLoaded() {
      if (!loaded) {
         reload();
      }
   }

   public static void reload() {
      loaded = true;

      try {
         Files.createDirectories(directory());
         Map<String, Identifier> found = new LinkedHashMap<>();

         try (Stream<Path> paths = Files.walk(directory())) {
            paths.filter(x$0 -> Files.isRegularFile(x$0))
               .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
               .sorted(Comparator.comparing(Path::toString))
               .forEach(path -> load(path, found));
         }

         TEXTURES.keySet().removeIf(id -> !found.containsKey(id));
         TEXTURES.putAll(found);
      } catch (IOException var6) {
      }
   }

   private static void load(Path path, Map<String, Identifier> found) {
      try (InputStream input = Files.newInputStream(path)) {
         NativeImage image = NativeImage.read(input);
         String relative = directory().relativize(path).toString().replace('\\', '/');
         String id = "boundless:custom_assets/" + relative.substring(0, relative.length() - 4).toLowerCase(Locale.ROOT);
         Identifier texture = TEXTURES.get(id);
         if (texture == null) {
            String key = Integer.toUnsignedString(path.toAbsolutePath().normalize().toString().hashCode(), 16);
            texture = Identifier.fromNamespaceAndPath("boundless", "custom/" + key);
            Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> "boundless custom icon", image));
         } else {
            image.close();
         }

         found.put(id, texture);
      } catch (Exception var10) {
      }
   }
}
