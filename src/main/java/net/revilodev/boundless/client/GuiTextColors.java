package net.revilodev.boundless.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.revilodev.boundless.Config;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

public final class GuiTextColors {
   private static final ResourceLocation RESOURCE = ResourceLocation.fromNamespaceAndPath("boundless", "gui_colors.json");
   private static ResourceManager loadedManager;
   private static Map<String, Integer> overrides = Map.of();

   private GuiTextColors() {
   }

   public static int color(String key, int fallback) {
      ensureLoaded();
      return overrides.getOrDefault(key, fallback);
   }

    public static int token(char code, int fallback) {
        var setting = switch (Character.toLowerCase(code)) {
            case 'a' -> Config.COLOR_CODE_A;
            case 'b' -> Config.COLOR_CODE_B;
            case 'g' -> Config.COLOR_CODE_G;
            case 'o' -> Config.COLOR_CODE_O;
            case 'p' -> Config.COLOR_CODE_P;
            case 'r' -> Config.COLOR_CODE_R;
            case 'w' -> Config.COLOR_CODE_W;
            case 'y' -> Config.COLOR_CODE_Y;
            default -> null;
        };
        return setting == null ? fallback : color("colorCode" + Character.toUpperCase(code), Config.guiColor(setting, fallback));
    }

   private static void ensureLoaded() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft == null) {
         return;
      }

      ResourceManager manager = minecraft.getResourceManager();
      if (manager == loadedManager) {
         return;
      }

      loadedManager = manager;
      Map<String, Integer> values = new HashMap<>();
      if (manager.getResourceStack(RESOURCE).size() <= 1) {
         overrides = Map.of();
         return;
      }

      try (Reader reader = new InputStreamReader(manager.getResource(RESOURCE).orElseThrow().open(), StandardCharsets.UTF_8)) {
         JsonElement element = JsonParser.parseReader(reader);
         if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
               if (entry.getValue().isJsonPrimitive()) {
                  String value = entry.getValue().getAsString().trim();
                  if (value.startsWith("#")) {
                     value = value.substring(1);
                  }

                  if (value.matches("[0-9a-fA-F]{6}")) {
                     values.put(entry.getKey(), Integer.parseInt(value, 16));
                  }
               }
            }
         }
      } catch (Exception ignored) {
      }

      overrides = Map.copyOf(values);
   }
}
