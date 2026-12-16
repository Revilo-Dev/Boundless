package net.revilodev.boundless.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;

public final class QuestCategoryBackgroundRenderer {
   private static final int BASE_TILE_SIZE = 32;
   private static final int SOURCE_TILE_SIZE = 16;

   private QuestCategoryBackgroundRenderer() {
   }

   public static void render(GuiGraphicsExtractor graphics, String background, int x, int y, int width, int height) {
      render(graphics, background, false, 0.0F, 0.5F, x, y, width, height);
   }

   public static void render(GuiGraphicsExtractor graphics, String background, boolean darkening, float darkeningOpacity, int x, int y, int width, int height) {
      render(graphics, background, darkening, darkeningOpacity, 0.5F, x, y, width, height);
   }

   public static void render(
      GuiGraphicsExtractor graphics, String background, boolean darkening, float darkeningOpacity, float tileScale, int x, int y, int width, int height
   ) {
      if (Config.enableBackgroundThemes() && Config.customBackgrounds() && background != null && !background.isBlank() && width > 0 && height > 0) {
         int tileSize = Math.max(3, Math.round(32.0F * Math.max(0.1F, Math.min(2.0F, tileScale))));
         String value = background.trim();
         if (value.startsWith("custom_tile:")) {
            renderTexture(graphics, value.substring("custom_tile:".length()), x, y, width, height, true, tileSize);
         } else if (value.startsWith("full:")) {
            renderTexture(graphics, value.substring("full:".length()), x, y, width, height, false, tileSize);
         } else {
            if (value.startsWith("tile:")) {
               value = value.substring("tile:".length());
            }

            Block block = block(value);
            if (block != null && block != Blocks.AIR) {
               TextureAtlasSprite sprite = Minecraft.getInstance()
                  .getModelManager()
                  .getBlockStateModelSet()
                  .getParticleMaterial(block.defaultBlockState())
                  .sprite();
               graphics.enableScissor(x, y, x + width, y + height);

               for (int tileY = y; tileY < y + height; tileY += tileSize) {
                  for (int tileX = x; tileX < x + width; tileX += tileSize) {
                     graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, tileX, tileY, tileSize, tileSize);
                  }
               }

               graphics.disableScissor();
            }
         }

         if (darkening) {
            int alpha = Math.max(0, Math.min(255, Math.round(darkeningOpacity * 255.0F)));
            if (alpha > 0) {
               graphics.fill(x, y, x + width, y + height, alpha << 24);
            }
         }
      }
   }

   private static void renderTexture(GuiGraphicsExtractor graphics, String assetId, int x, int y, int width, int height, boolean tiled, int tileSize) {
      String value = assetId == null ? "" : assetId.trim();
      Identifier texture = QuestEditorCustomIcons.texture(value);
      if (texture == null && !value.isBlank()) {
         try {
            texture = Identifier.parse(value);
         } catch (RuntimeException ignored) {
         }
      }

      if (texture != null) {
         graphics.enableScissor(x, y, x + width, y + height);
         if (!tiled) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, width, height, width, height);
         } else {
            float scale = tileSize / 16.0F;

            for (int tileY = y; tileY < y + height; tileY += tileSize) {
               for (int tileX = x; tileX < x + width; tileX += tileSize) {
                  graphics.pose().pushMatrix();
                  graphics.pose().translate(tileX, tileY);
                  graphics.pose().scale(scale, scale);
                  graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, 16, 16, 16, 16);
                  graphics.pose().popMatrix();
               }
            }
         }

         graphics.disableScissor();
      }
   }

   private static Block block(String rawId) {
      if (rawId != null && !rawId.isBlank()) {
         try {
            Identifier id = Identifier.parse(rawId.trim());
            return (Block)BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
         } catch (RuntimeException ignored) {
            return null;
         }
      } else {
         return null;
      }
   }
}
