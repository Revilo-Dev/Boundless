package net.revilodev.boundless.client.editor;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.Config;

public final class QuestEditorEmojis {
   public static final String ICON_PREFIX = "boundless:emoji/";
   private static final String RESOURCE_PATH = "textures/icon/emoji";
   private static final int GLYPH_SIZE = 9;
   private static List<String> cachedNames;
   private static Set<String> cachedNameSet;
   private static Map<String, Identifier> cachedTextures;
   private static Map<String, Path> customFiles;
   private static final Set<Identifier> CUSTOM_TEXTURES = new HashSet<>();

   private QuestEditorEmojis() {
   }

   public static List<String> names() {
      if (cachedNames != null) {
         return cachedNames;
      }

      Map<String, Identifier> discovered = new LinkedHashMap<>();
      Minecraft.getInstance()
         .getResourceManager()
         .listResources("textures", path -> isEmojiTexture(path.getPath()))
         .keySet()
         .stream()
         .sorted(Comparator.comparing(Identifier::toString))
         .forEach(texture -> {
            String name = emojiName(texture);
            if (!name.isBlank()) {
               String qualified = texture.getNamespace() + ":" + name;
               discovered.putIfAbsent(qualified, texture);
               if ("boundless".equals(texture.getNamespace())) {
                  discovered.putIfAbsent(name, texture);
               }
            }
         });
      discoverCustomEmojis(discovered);
      cachedTextures = discovered;
      cachedNames = discovered.keySet().stream().filter(name -> !name.startsWith("boundless:")).sorted(Comparator.naturalOrder()).toList();
      cachedNameSet = Set.copyOf(cachedNames);
      return cachedNames;
   }

   public static int tokenEnd(String text, int start) {
      if (text != null && start >= 0 && start < text.length() && text.charAt(start) == ':') {
         names();
         int end = start;

         while ((end = text.indexOf(58, end + 1)) >= 0 && end - start <= 120) {
            if (end > start + 1 && cachedNameSet.contains(text.substring(start + 1, end))) {
               return end;
            }
         }

         return -1;
      } else {
         return -1;
      }
   }

   public static Identifier texture(String name) {
      names();
      Identifier texture = cachedTexture(name);
      if (texture != null) {
         return texture;
      }

      String cachedName = normalizeCachedName(name);
      texture = cachedTexture(cachedName);
      if (texture != null) {
         return texture;
      }

      String normalized = normalizeTextureName(name);
      texture = cachedTexture(normalized);
      if (texture != null) {
         return texture;
      }

      Identifier fallback = Identifier.tryParse("boundless:textures/icon/emoji/" + normalized + ".png");
      return fallback == null ? Identifier.fromNamespaceAndPath("boundless", "textures/icon/emoji/emojis.png") : fallback;
   }

   public static int glyphSize() {
      return 9;
   }

   public static void render(GuiGraphicsExtractor graphics, String name, int x, int y, int size) {
      if (graphics != null && size > 0) {
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture(name), x, y, 0.0F, 0.0F, size, size, 16, 16, 16, 16);
      }
   }

   public static String text(String name) {
      return ":" + name + ":";
   }

   public static String iconId(String name) {
      return "boundless:emoji/" + name;
   }

   public static String nameFromIconId(String id) {
      return id != null && id.startsWith("boundless:emoji/") ? id.substring("boundless:emoji/".length()) : null;
   }

   public static void clearCache() {
      Minecraft minecraft = Minecraft.getInstance();

      for (Identifier texture : CUSTOM_TEXTURES) {
         minecraft.getTextureManager().release(texture);
      }

      CUSTOM_TEXTURES.clear();
      cachedNames = null;
      cachedNameSet = null;
      cachedTextures = null;
      customFiles = null;
   }

   public static Path directory() {
      return Config.emojiRoot();
   }

   private static void discoverCustomEmojis(Map<String, Identifier> discovered) {
      Map<String, Path> files = new LinkedHashMap<>();

      try {
         Files.createDirectories(directory());

         try (Stream<Path> paths = Files.walk(directory())) {
            paths.filter(x$0 -> Files.isRegularFile(x$0))
               .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
               .sorted(Comparator.comparing(Path::toString))
               .forEach(path -> indexCustomEmoji(path, discovered, files));
         }
      } catch (Exception var7) {
      }

      customFiles = files;
   }

   private static void indexCustomEmoji(Path path, Map<String, Identifier> discovered, Map<String, Path> files) {
      try {
         String relative = directory().relativize(path).toString().replace('\\', '/');
         String name = relative.substring(0, relative.length() - 4).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
         discovered.put(name, null);
         files.put(name, path);
      } catch (Exception var5) {
      }
   }

   private static Identifier cachedTexture(String name) {
      if (name != null && cachedTextures != null && cachedTextures.containsKey(name)) {
         Identifier existing = cachedTextures.get(name);
         if (existing != null) {
            return existing;
         }

         Path path = customFiles == null ? null : customFiles.get(name);
         if (path == null) {
            return null;
         }

         try (InputStream input = Files.newInputStream(path)) {
            NativeImage image = NativeImage.read(input);
            if (image.getWidth() != image.getHeight()) {
               image.close();
               customFiles.remove(name);
               return null;
            } else {
               Identifier texture = Identifier.fromNamespaceAndPath(
                  "boundless", "custom_emoji/" + Integer.toHexString(path.toAbsolutePath().toString().hashCode())
               );
               Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> texture.toString(), image));
               CUSTOM_TEXTURES.add(texture);
               cachedTextures.put(name, texture);
               return texture;
            }
         } catch (Exception ignored) {
            customFiles.remove(name);
            return null;
         }
      } else {
         return null;
      }
   }

   private static boolean isEmojiTexture(String path) {
      return path != null && path.endsWith(".png") && !path.endsWith("/emojis.png")
         ? path.startsWith("textures/icon/emoji/") || path.startsWith("textures/emoji/") || path.contains("/emoji/") || path.contains("/emojis/")
         : false;
   }

   private static String emojiName(Identifier texture) {
      String path = texture.getPath();
      int marker = path.lastIndexOf("/emoji/");
      int pluralMarker = path.lastIndexOf("/emojis/");
      int start = Math.max(marker < 0 ? -1 : marker + 7, pluralMarker < 0 ? -1 : pluralMarker + 8);
      if (start < 0 && path.startsWith("textures/emoji/")) {
         start = "textures/emoji/".length();
      }

      return start >= 0 && path.endsWith(".png") ? path.substring(start, path.length() - 4) : "";
   }

   private static String normalizeTextureName(String name) {
      String normalized = normalizeCachedName(name);

      while (normalized.endsWith(".png")) {
         normalized = normalized.substring(0, normalized.length() - 4);
      }

      int namespaceSeparator = normalized.indexOf(58);
      if (namespaceSeparator >= 0) {
         normalized = normalized.substring(namespaceSeparator + 1);
      }

      normalized = normalized.replaceAll("[^a-z0-9_./-]", "_").replaceAll("^/+", "");
      return normalized.isBlank() ? "emojis" : normalized;
   }

   private static String normalizeCachedName(String name) {
      String normalized = name == null ? "" : name.trim();
      if (normalized.startsWith("boundless:emoji/")) {
         normalized = normalized.substring("boundless:emoji/".length());
      }

      return normalized.replace('\\', '/').toLowerCase(Locale.ROOT);
   }
}
