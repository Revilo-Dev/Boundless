package net.revilodev.boundless.quest;

import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class QuestItemSpec {
   public final String raw;
   public final String id;
   public final String components;
   public final boolean tag;

   private QuestItemSpec(String raw, String id, String components, boolean tag) {
      this.raw = raw == null ? "" : raw;
      this.id = id == null ? "" : id;
      this.components = components == null ? "" : components;
      this.tag = tag;
   }

   public static QuestItemSpec parse(String raw) {
      String value = raw == null ? "" : raw.trim();
      if (value.isBlank()) {
         return new QuestItemSpec("", "", "", false);
      }

      int componentStart = componentStart(value);
      String idPart = componentStart >= 0 ? value.substring(0, componentStart).trim() : value;
      String components = componentStart >= 0 ? value.substring(componentStart).trim() : "";
      boolean tag = idPart.startsWith("#");
      String id = tag ? idPart.substring(1).trim() : idPart;
      if (!id.isBlank() && !id.contains(":")) {
         id = "minecraft:" + id;
      }

      id = id.toLowerCase(Locale.ROOT);
      return new QuestItemSpec(value, id, components, tag);
   }

   public String serialized() {
      return (this.tag ? "#" : "") + this.id + this.components;
   }

   public String commandSyntax() {
      return this.components.length() >= 2 && this.components.charAt(0) == '{' && this.components.charAt(this.components.length() - 1) == '}'
         ? (this.tag ? "#" : "") + this.id + "[" + this.components.substring(1, this.components.length() - 1) + "]"
         : this.serialized();
   }

   public Identifier idLocation() {
      return Identifier.tryParse(this.id);
   }

   public Item item() {
      Identifier rl = this.idLocation();
      return rl == null ? null : (Item)BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
   }

   public boolean matches(ItemStack stack) {
      return this.matches(stack, null);
   }

   public boolean matches(ItemStack stack, Provider registries) {
      if (stack != null && !stack.isEmpty()) {
         Identifier rl = this.idLocation();
         if (rl == null) {
            return false;
         }

         if (this.tag) {
            TagKey<Item> itemTag = TagKey.create(Registries.ITEM, rl);
            if (!stack.is(itemTag)) {
               return false;
            }
         } else {
            Item item = this.item();
            if (item == null || !stack.is(item)) {
               return false;
            }
         }

         return this.components.isBlank() ? true : this.componentsMatch(stack, registries);
      } else {
         return false;
      }
   }

   public boolean componentsMatch(ItemStack stack, Provider registries) {
      return this.components.isBlank() ? true : componentMatches(this.components, describeStackComponents(stack, registries));
   }

   public static String stripComponents(String raw) {
      QuestItemSpec spec = parse(raw);
      return (spec.tag ? "#" : "") + spec.id;
   }

   public static String describeStackComponents(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         try {
            Method m = stack.getClass().getMethod("getComponentsPatch");
            Object patch = m.invoke(stack);
            return patch == null ? "" : patch.toString();
         } catch (Exception var4) {
            try {
               Method m = stack.getClass().getMethod("getComponents");
               Object comps = m.invoke(stack);
               return comps == null ? "" : comps.toString();
            } catch (Exception var3) {
               return "";
            }
         }
      } else {
         return "";
      }
   }

   public static String describeStackComponents(ItemStack stack, Provider registries) {
      return stack != null && !stack.isEmpty() ? describeStackComponents(stack) : "";
   }

   private static boolean componentMatches(String expected, String actual) {
      String e = normalizeComponents(expected);
      String a = normalizeComponents(actual);
      if (e.isBlank()) {
         return true;
      } else {
         return a.isBlank() ? false : a.equals(e) || a.contains(e);
      }
   }

   private static String normalizeComponents(String value) {
      String s = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
      if (s.startsWith("{") && s.endsWith("}") || s.startsWith("[") && s.endsWith("]")) {
         s = s.substring(1, s.length() - 1).trim();
      }

      return s.replace(" ", "");
   }

   private static int componentStart(String value) {
      int brace = value.indexOf(123);
      int bracket = value.indexOf(91);
      if (brace < 0) {
         return bracket;
      } else {
         return bracket < 0 ? brace : Math.min(brace, bracket);
      }
   }
}
