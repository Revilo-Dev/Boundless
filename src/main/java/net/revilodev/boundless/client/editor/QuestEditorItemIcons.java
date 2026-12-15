package net.revilodev.boundless.client.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.mojang.brigadier.StringReader;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ItemLike;
import net.revilodev.boundless.quest.QuestItemSpec;

public final class QuestEditorItemIcons {
   private static final String EFFECT_PREFIX = "boundless:effect/";

   private QuestEditorItemIcons() {
   }

   public static ItemStack iconStackFromId(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            QuestItemSpec spec = QuestItemSpec.parse(raw);
            if (!spec.components.isBlank() && Minecraft.getInstance().player != null) {
               return new ItemParser(Minecraft.getInstance().player.registryAccess()).parse(new StringReader(spec.commandSyntax())).createItemStack(1);
            }

            return new ItemStack((ItemLike)BuiltInRegistries.ITEM.getOptional(Identifier.parse(spec.id)).orElseThrow());
         } catch (Exception ignored) {
            return ItemStack.EMPTY;
         }
      } else {
         return ItemStack.EMPTY;
      }
   }

   public static boolean hasRenderableIcon(String raw) {
      return !iconStackFromId(raw).isEmpty()
         || QuestEditorCustomIcons.texture(raw) != null
         || effectId(raw) != null
         || QuestEditorEmojis.nameFromIconId(raw) != null;
   }

   public static void renderIcon(GuiGraphicsExtractor gg, String raw, int x, int y) {
      String effectId = effectId(raw);
      if (effectId != null) {
         renderEffectPickerIcon(gg, effectIconStack(effectId), x, y);
      } else {
         Identifier texture = QuestEditorCustomIcons.texture(raw);
         if (texture != null) {
            gg.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
         } else {
            String emoji = QuestEditorEmojis.nameFromIconId(raw);
            if (emoji != null) {
               gg.blit(RenderPipelines.GUI_TEXTURED, QuestEditorEmojis.texture(emoji), x, y, 0.0F, 0.0F, 16, 16, 16, 16);
            } else {
               ItemStack stack = iconStackFromId(raw);
               if (!stack.isEmpty()) {
                  gg.item(stack, x, y);
               }
            }
         }
      }
   }

   private static String effectId(String raw) {
      if (raw != null && raw.startsWith("boundless:effect/")) {
         String encoded = raw.substring("boundless:effect/".length());
         int separator = encoded.indexOf(47);
         return separator < 0 ? null : encoded.substring(0, separator) + ":" + encoded.substring(separator + 1);
      } else {
         return null;
      }
   }

   public static String stripTagPrefix(String tagId) {
      String value = safe(tagId).trim();
      return value.startsWith("#") ? value.substring(1).trim() : value;
   }

   public static ItemStack itemTagIconStack(String tagId, Map<String, List<Item>> itemTagIconItemCache) {
      String normalized = QuestEditorEntryCodec.normalizeNamespacedId(tagId, true);
      String clean = stripTagPrefix(normalized);
      Identifier tagRl = Identifier.tryParse(clean);
      if (tagRl == null) {
         return ItemStack.EMPTY;
      }

      try {
         List<Item> matching = itemTagIconItemCache == null ? null : itemTagIconItemCache.get(tagId);
         if (matching == null) {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, tagRl);
            matching = new ArrayList<>();

            for (Item item : BuiltInRegistries.ITEM) {
               ItemStack stack = new ItemStack(item);
               if (stack.is(tag)) {
                  matching.add(item);
               }
            }

            if (itemTagIconItemCache != null) {
               itemTagIconItemCache.put(tagId, matching);
            }
         }

         if (!matching.isEmpty()) {
            int index = (int)(System.currentTimeMillis() / 900L % matching.size());
            ItemStack stack = new ItemStack((ItemLike)matching.get(index));
            stack.set(DataComponents.ITEM_NAME, Component.literal(tagId));
            return stack;
         }
      } catch (Exception var10) {
      }

      ItemStack fallback = new ItemStack(Items.PAPER);
      fallback.set(DataComponents.ITEM_NAME, Component.literal(tagId));
      return fallback;
   }

   public static void renderEffectPickerIcon(GuiGraphicsExtractor gg, ItemStack stack, int x, int y) {
      String effectId = effectIdFromStack(stack, List.of());
      Identifier tex = effectTexture(effectId);
      if (tex != null) {
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
      } else {
         gg.item(stack, x, y);
      }
   }

   private static Identifier effectTexture(String effectId) {
      Identifier effect = Identifier.tryParse(effectId);
      if (effect == null) {
         return null;
      }

      for (Identifier candidate : List.of(
         Identifier.fromNamespaceAndPath("boundless", "textures/gui/effects/" + effect.getPath() + ".png"),
         Identifier.fromNamespaceAndPath(effect.getNamespace(), "textures/gui/effects/" + effect.getPath() + ".png"),
         Identifier.fromNamespaceAndPath(effect.getNamespace(), "textures/gui/mob_effect/" + effect.getPath() + ".png"),
         Identifier.fromNamespaceAndPath(effect.getNamespace(), "textures/mob_effect/" + effect.getPath() + ".png"),
         Identifier.fromNamespaceAndPath(effect.getNamespace(), "textures/mob_effects/" + effect.getPath() + ".png")
      )) {
         try {
            if (Minecraft.getInstance().getResourceManager().getResource(candidate).isPresent()) {
               return candidate;
            }
         } catch (Exception var6) {
         }
      }

      return null;
   }

   public static ItemStack effectIconStack(String effectId) {
      Identifier rl = Identifier.tryParse(effectId);
      if (rl != null) {
         Identifier tex = Identifier.fromNamespaceAndPath("boundless", "textures/gui/effects/" + rl.getPath() + ".png");
         ItemStack stack = new ItemStack(Items.POTION);
         if (tex != null) {
            stack.set(DataComponents.ITEM_NAME, Component.literal(effectId));
         }

         return stack;
      } else {
         return ItemStack.EMPTY;
      }
   }

   public static ItemStack mobEggIconStack(String entityId) {
      Identifier entityRl = Identifier.tryParse(entityId);
      if (entityRl == null) {
         return ItemStack.EMPTY;
      }

      Identifier eggRl = Identifier.fromNamespaceAndPath(entityRl.getNamespace(), entityRl.getPath() + "_spawn_egg");
      if (BuiltInRegistries.ITEM.containsKey(eggRl)) {
         return new ItemStack((ItemLike)BuiltInRegistries.ITEM.getOptional(eggRl).orElseThrow());
      }

      for (Item item : BuiltInRegistries.ITEM) {
         if (item instanceof SpawnEggItem) {
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if (key != null && key.getPath().contains(entityRl.getPath())) {
               return new ItemStack(item);
            }
         }
      }

      return ItemStack.EMPTY;
   }

   public static Component mobDisplayNameForMobId(String id) {
      Identifier rl = Identifier.tryParse(id);
      return (Component)(rl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(rl)
         ? ((EntityType)BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElseThrow()).getDescription()
         : Component.literal(id == null ? "" : id));
   }

   public static Component effectDisplayNameForPickerItem(ItemStack stack, List<String> effectIds) {
      String id = effectIdFromStack(stack, effectIds);
      return Component.literal(effectDisplayName(id));
   }

   public static String effectDisplayName(String id) {
      Identifier rl = Identifier.tryParse(id);
      if (rl != null && BuiltInRegistries.MOB_EFFECT.containsKey(rl)) {
         return ((MobEffect)BuiltInRegistries.MOB_EFFECT.getOptional(rl).orElseThrow()).getDisplayName().getString();
      } else {
         return id == null ? "" : id;
      }
   }

   public static String effectIdFromStack(ItemStack stack, List<String> effectIds) {
      if (stack != null && !stack.isEmpty()) {
         String name = stack.getHoverName().getString();

         for (String effectId : effectIds) {
            if (effectId.equals(name)) {
               return effectId;
            }
         }

         return name;
      } else {
         return "";
      }
   }

   public static String mobIdFromStack(ItemStack stack, List<String> entityIds) {
      if (stack != null && !stack.isEmpty()) {
         Item item = stack.getItem();
         Identifier key = BuiltInRegistries.ITEM.getKey(item);
         if (key == null) {
            return "";
         }

         String path = key.getPath();
         if (!path.endsWith("_spawn_egg")) {
            return "";
         }

         String entityPath = path.substring(0, path.length() - "_spawn_egg".length());
         String id = key.getNamespace() + ":" + entityPath;
         return entityIds.contains(id) ? id : "";
      } else {
         return "";
      }
   }

   public static String displayNameForItem(String itemId) {
      Identifier rl = Identifier.tryParse(itemId);
      return rl != null && BuiltInRegistries.ITEM.containsKey(rl)
         ? new ItemStack((ItemLike)BuiltInRegistries.ITEM.getOptional(rl).orElseThrow()).getHoverName().getString()
         : itemId;
   }

   public static ItemStack selectedItemStack(String idPart, String type, Map<String, List<Item>> itemTagIconItemCache) {
      String strippedId = QuestItemSpec.stripComponents(idPart);
      if (strippedId.startsWith("#")) {
         return itemTagIconStack(strippedId, itemTagIconItemCache);
      } else if ("effect".equals(type)) {
         return effectIconStack(strippedId);
      } else if (!"kill".equals(type) && !"entity".equals(type)) {
         Identifier rl = Identifier.tryParse(QuestEditorEntryCodec.normalizeNamespacedId(strippedId, false));
         return rl != null && BuiltInRegistries.ITEM.containsKey(rl)
            ? new ItemStack((ItemLike)BuiltInRegistries.ITEM.getOptional(rl).orElseThrow())
            : ItemStack.EMPTY;
      } else {
         return mobEggIconStack(strippedId);
      }
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }
}
