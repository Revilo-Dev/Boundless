package net.revilodev.boundless.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.neoforged.neoforge.common.NeoForge;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.compat.LevelUpCompat;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestItemSpec;
import net.revilodev.boundless.quest.QuestTracker;

public final class PinnedQuestHud {
   private static final Identifier TEX_BG = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pinned_quest_toast.png");
   private static final Gson GSON = new GsonBuilder().setLenient().create();
   private static final int TEX_W = 160;
   private static final int TEX_H = 32;
   private static final int MAX_PINS = 3;
   private static final float TOAST_SCALE = 0.66F;
   private static final float ICON_SCALE = 0.8F;
   private static final int TITLE_COLOR = -13948117;
   private static final int SUB_COLOR = -11908534;
   private static final int CORNER_PAD = 10;
   private static final int TOP_EXTRA_DOWN = 12;
   private static final int LEFT_PAD = 6;
   private static final Deque<String> PINS = new ArrayDeque<>();
   private static final Map<String, ItemStack> ITEM_ICON_CACHE = new HashMap<>();
   private static boolean REGISTERED = false;
   private static boolean LOADED = false;
   private static String ACTIVE_KEY = null;
   private static String CURRENT_QUEST_ID = null;

   private PinnedQuestHud() {
   }

   public static void init() {
      ensureRegistered();
   }

   public static void setCurrentQuestId(String questId) {
      ensureRegistered();
      CURRENT_QUEST_ID = questId;
   }

   public static String getCurrentQuestId() {
      return CURRENT_QUEST_ID;
   }

   public static boolean isPinnedCurrentQuest() {
      String id = CURRENT_QUEST_ID;
      return id != null && isPinned(id);
   }

   public static void toggleCurrentQuest() {
      String id = CURRENT_QUEST_ID;
      if (id != null && !id.isBlank()) {
         toggle(id);
      }
   }

   public static void toggle(String questId) {
      if (questId != null && !questId.isBlank()) {
         if (!Config.disableQuestPinning()) {
            ensureRegistered();
            ensureLoaded();
            if (PINS.remove(questId)) {
               save();
            } else {
               while (PINS.size() >= 3) {
                  PINS.pollFirst();
               }

               PINS.addLast(questId);
               save();
            }
         }
      }
   }

   public static boolean isPinned(String questId) {
      if (questId == null || questId.isBlank()) {
         return false;
      }

      if (Config.disableQuestPinning()) {
         return false;
      }

      ensureRegistered();
      ensureLoaded();
      return PINS.contains(questId);
   }

   public static void resetPinsOnLeave() {
      ensureRegistered();
      resetPins(true);
   }

   private static void ensureRegistered() {
      if (!REGISTERED) {
         REGISTERED = true;
         NeoForge.EVENT_BUS.addListener(PinnedQuestHud::onRenderGui);
         NeoForge.EVENT_BUS.addListener(PinnedQuestHud::onClientLogout);
      }
   }

   private static void ensureLoaded() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null) {
         String key = computeClientKey(mc);
         if (!LOADED || ACTIVE_KEY == null || !ACTIVE_KEY.equals(key)) {
            LOADED = true;
            ACTIVE_KEY = key;
            load();
         }
      }
   }

   private static String computeClientKey(Minecraft mc) {
      try {
         if (mc.getSingleplayerServer() != null) {
            String name = mc.getSingleplayerServer().getWorldData().getLevelName();
            if (name == null || name.isBlank()) {
               name = "world";
            }

            return "sp_" + sanitize(name);
         }

         if (mc.getCurrentServer() != null) {
            String ip = mc.getCurrentServer().ip;
            if (ip == null || ip.isBlank()) {
               ip = "multiplayer";
            }

            return "mp_" + sanitize(ip);
         }
      } catch (Throwable var2) {
      }

      return "default";
   }

   private static String sanitize(String s) {
      if (s != null && !s.isBlank()) {
         StringBuilder out = new StringBuilder(s.length());

         for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch < 'a' || ch > 'z') && (ch < 'A' || ch > 'Z') && (ch < '0' || ch > '9') && ch != '.' && ch != '_' && ch != '-') {
               out.append('_');
            } else {
               out.append(ch);
            }
         }

         return out.isEmpty() ? "default" : out.toString();
      } else {
         return "default";
      }
   }

   private static Path savePath() {
      Minecraft mc = Minecraft.getInstance();
      File dir = new File(mc.gameDirectory, "config/boundless/pins");
      String k = ACTIVE_KEY == null ? "default" : ACTIVE_KEY;
      return new File(dir, k + ".json").toPath();
   }

   private static void load() {
      PINS.clear();

      try {
         label75: {
            Path p = savePath();
            if (!Files.exists(p)) {
               return;
            }

            try (BufferedReader r = new BufferedReader(new FileReader(p.toFile()))) {
               JsonObject obj = (JsonObject)GSON.fromJson(r, JsonObject.class);
               if (obj != null) {
                  JsonElement arrEl = obj.get("pins");
                  if (arrEl == null || !arrEl.isJsonArray()) {
                     break label75;
                  }

                  JsonArray arr = arrEl.getAsJsonArray();
                  Iterator var5 = arr.iterator();

                  while (true) {
                     if (!var5.hasNext()) {
                        break label75;
                     }

                     JsonElement el = (JsonElement)var5.next();
                     if (el.isJsonPrimitive()) {
                        String id = el.getAsString();
                        if (id != null && !id.isBlank()) {
                           PINS.addLast(id);
                        }
                     }
                  }
               }
            }

            return;
         }
      } catch (Throwable var10) {
      }

      dedupeClamp();
      ITEM_ICON_CACHE.clear();
   }

   private static void save() {
      try {
         Path p = savePath();
         Files.createDirectories(p.getParent());
         JsonObject obj = new JsonObject();
         JsonArray arr = new JsonArray();

         for (String id : PINS) {
            arr.add(id);
         }

         obj.add("pins", arr);

         try (BufferedWriter w = new BufferedWriter(new FileWriter(p.toFile()))) {
            GSON.toJson(obj, w);
         }
      } catch (Throwable var8) {
      }
   }

   private static void dedupeClamp() {
      LinkedHashSet<String> set = new LinkedHashSet<>(PINS);
      PINS.clear();

      for (String s : set) {
         PINS.addLast(s);
      }

      while (PINS.size() > 3) {
         PINS.pollFirst();
      }
   }

   private static void resetPins(boolean deleteFile) {
      try {
         if (deleteFile) {
            try {
               Files.deleteIfExists(savePath());
            } catch (Throwable var2) {
            }
         }
      } catch (Throwable var3) {
      }

      PINS.clear();
      ITEM_ICON_CACHE.clear();
      LOADED = false;
      ACTIVE_KEY = null;
   }

   public static void onClientLogout(LoggingOut e) {
      resetPins(true);
   }

   public static void onRenderGui(Post e) {
      if (!Config.disableQuestPinning()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.player != null) {
            if (mc.gui.screen() == null) {
               ensureLoaded();
               Player player = mc.player;
               if (!PINS.isEmpty()) {
                  boolean changed = false;
                  Iterator<String> it = PINS.iterator();

                  while (it.hasNext()) {
                     String qid = it.next();
                     QuestData.Quest q = QuestData.byId(qid).orElse(null);
                     if (q != null) {
                        QuestTracker.Status st = QuestTracker.getStatus(q, player);
                        if (st == QuestTracker.Status.REDEEMED || st == QuestTracker.Status.REJECTED) {
                           it.remove();
                           changed = true;
                        }
                     }
                  }

                  if (changed) {
                     save();
                  }
               }

               if (!PINS.isEmpty()) {
                  GuiGraphicsExtractor gg = e.getGuiGraphics();
                  int sw = mc.getWindow().getGuiScaledWidth();
                  int sh = mc.getWindow().getGuiScaledHeight();
                  int drawW = Mth.floor(105.600006F);
                  int drawH = Mth.floor(21.12F);
                  int gap = Mth.floor(2.64F);
                  int count = Math.min(3, PINS.size());
                  int stackH = count * drawH + (count - 1) * gap;
                  int baseX = Math.round((sw - drawW) * Config.pinnedQuestHudX() / 10000.0F);
                  int baseY = Math.round((sh - stackH) * Config.pinnedQuestHudY() / 10000.0F);
                  int idx = 0;

                  for (String qid : PINS) {
                     if (idx >= 3) {
                        break;
                     }

                     QuestData.Quest q = QuestData.byId(qid).orElse(null);
                     if (q == null) {
                        idx++;
                     } else {
                        int x = baseX;
                        int y = baseY + idx * (drawH + gap);
                        gg.pose().pushMatrix();
                        gg.pose().translate(x, y);
                        gg.pose().scale(0.66F, 0.66F);
                        gg.blit(RenderPipelines.GUI_TEXTURED, TEX_BG, 0, 0, 0.0F, 0.0F, 160, 32, 160, 32);
                        int textColor = GuiTextColors.color("pinnedQuestTextColor", Config.pinnedQuestTextColor());
                        gg.text(mc.font, mc.font.plainSubstrByWidth(q.name, 152), 6, 6, QuestTextFormatting.opaque(textColor), false);
                        renderTargetsRow(gg, mc, q, player, 6, 18, 158);
                        gg.pose().popMatrix();
                        idx++;
                     }
                  }
               }
            }
         }
      }
   }

   private static String cycledAcceptedId(QuestData.Target target) {
      if (target == null) {
         return "";
      }

      List<String> accepted = target.acceptedIdsOrLegacy();
      if (accepted.isEmpty()) {
         return "";
      }

      int index = accepted.size() == 1 ? 0 : (int)(System.currentTimeMillis() / 1200L % accepted.size());
      return accepted.get(index);
   }

   private static void renderTargetsRow(GuiGraphicsExtractor gg, Minecraft mc, QuestData.Quest q, Player player, int startX, int baseY, int maxX) {
      if (q.completion != null && q.completion.targets != null && !q.completion.targets.isEmpty()) {
         List<PinnedQuestHud.TargetView> all = new ArrayList<>();

         for (QuestData.Target t : q.completion.targets) {
            PinnedQuestHud.TargetView tv = toTargetView(mc, q, player, t);
            if (tv != null) {
               all.add(tv);
            }
         }

         if (!all.isEmpty()) {
            List<PinnedQuestHud.TargetView> remaining = new ArrayList<>();

            for (PinnedQuestHud.TargetView tv : all) {
               if (!tv.done) {
                  remaining.add(tv);
               }
            }

            List<PinnedQuestHud.TargetView> pick = all;
            boolean overflow = all.size() > 3 || wouldOverflow(mc, all, startX, maxX);
            if (overflow && !remaining.isEmpty()) {
               pick = remaining;
            }

            int cx = startX;
            boolean first = true;
            int drawn = 0;

            for (PinnedQuestHud.TargetView tv : pick) {
               if (drawn >= 3) {
                  break;
               }

               int sepW = first ? 0 : mc.font.width(" | ");
               int textW = mc.font.width(tv.text);
               int iconSlot = tv.icon.isEmpty() ? 0 : Mth.ceil(12.8F) + 2;
               int needed = sepW + iconSlot + textW;
               if (cx + needed > maxX) {
                  break;
               }

               if (!first) {
                  int textColor = GuiTextColors.color("pinnedQuestTextColor", Config.pinnedQuestTextColor());
                  gg.text(mc.font, " | ", cx, baseY, QuestTextFormatting.opaque(textColor), false);
                  cx += sepW;
               }

               if (!tv.icon.isEmpty()) {
                  gg.pose().pushMatrix();
                  gg.pose().translate(cx, baseY - 3);
                  gg.pose().scale(0.8F, 0.8F);
                  gg.item(tv.icon, 0, 0);
                  gg.pose().popMatrix();
                  cx += iconSlot;
               }

               int textColor = GuiTextColors.color("pinnedQuestTextColor", Config.pinnedQuestTextColor());
               gg.text(mc.font, tv.text, cx, baseY, QuestTextFormatting.opaque(textColor), false);
               cx += textW;
               first = false;
               drawn++;
            }
         }
      }
   }

   private static boolean wouldOverflow(Minecraft mc, List<PinnedQuestHud.TargetView> list, int startX, int maxX) {
      int cx = startX;
      boolean first = true;
      int drawn = 0;

      for (PinnedQuestHud.TargetView tv : list) {
         if (drawn >= 3) {
            break;
         }

         int sepW = first ? 0 : mc.font.width(" | ");
         int textW = mc.font.width(tv.text);
         int iconSlot = tv.icon.isEmpty() ? 0 : Mth.ceil(12.8F) + 2;
         int needed = sepW + iconSlot + textW;
         if (cx + needed > maxX) {
            return true;
         }

         cx += needed;
         first = false;
         drawn++;
      }

      return false;
   }

   private static PinnedQuestHud.TargetView toTargetView(Minecraft mc, QuestData.Quest q, Player player, QuestData.Target t) {
      try {
         if (t.isItem()) {
            int need = Math.max(1, t.count);
            int found = QuestTracker.getAcceptedItemCountInInventory(t, player);
            int perm = found;

            try {
               perm = QuestTracker.getTrackedItemProgress(q, t, player);
            } catch (Throwable var12) {
            }

            int shown = Math.min(perm, need);
            boolean done = shown >= need;
            String iconId = cycledAcceptedId(t);
            if (iconId.isBlank()) {
               iconId = t.id;
            }

            ItemStack icon = resolveItemIcon(iconId);
            return new PinnedQuestHud.TargetView(icon, shown + "/" + need, done);
         }

         if (t.isEntity()) {
            int need = Math.max(1, t.count);
            int have = Math.min(QuestTracker.getAcceptedKillCount(t, player), need);
            boolean done = have >= need;
            String entityId = cycledAcceptedId(t);
            if (entityId.isBlank()) {
               entityId = t.id;
            }

            Identifier rl = Identifier.tryParse(entityId);
            ItemStack icon = new ItemStack(Items.DIAMOND_SWORD);
            if (rl != null) {
               Identifier eggRl = Identifier.fromNamespaceAndPath(rl.getNamespace(), rl.getPath() + "_spawn_egg");
               Item egg = (Item)BuiltInRegistries.ITEM.getOptional(eggRl).orElse(null);
               if (egg != null) {
                  icon = new ItemStack(egg);
               }
            }

            return new PinnedQuestHud.TargetView(icon, have + "/" + need, done);
         }

         if (t.isEffect()) {
            boolean done = QuestTracker.hasEffect(player, t.id);
            return new PinnedQuestHud.TargetView(new ItemStack(Items.POTION), done ? "1/1" : "0/1", done);
         }

         if (t.isAdvancement()) {
            boolean done = QuestTracker.hasAdvancement(player, t.id);
            return new PinnedQuestHud.TargetView(new ItemStack(Items.BOOK), done ? "1/1" : "0/1", done);
         }

         if (t.isObserve()) {
            boolean done = QuestTracker.isTargetSatisfied(q, t, player);
            return new PinnedQuestHud.TargetView(new ItemStack(Items.SPYGLASS), done ? "1/1" : "0/1", done);
         }

         if (t.isCheck()) {
            boolean done = QuestTracker.isTargetSatisfied(q, t, player);
            return new PinnedQuestHud.TargetView(new ItemStack((ItemLike)Items.DYE.pick(DyeColor.LIME)), done ? "1/1" : "0/1", done);
         }

         if (t.isBiome()) {
            boolean done = QuestTracker.isTargetSatisfied(q, t, player);
            return new PinnedQuestHud.TargetView(new ItemStack(Items.GRASS_BLOCK), done ? "1/1" : "0/1", done);
         }

         if (t.isDimension()) {
            boolean done = QuestTracker.isTargetSatisfied(q, t, player);
            return new PinnedQuestHud.TargetView(new ItemStack(Items.ENDER_PEARL), done ? "1/1" : "0/1", done);
         }

         if (t.isLevelUpLevel()) {
            int need = Math.max(1, t.count);
            int have = Math.min(LevelUpCompat.getLevel(player), need);
            boolean done = have >= need;
            return new PinnedQuestHud.TargetView(new ItemStack(Items.EXPERIENCE_BOTTLE), have + "/" + need, done);
         }

         if (t.isFieldInput()) {
            String key = q.id + ":field:" + t.id;
            String value = QuestTracker.getFieldInputProgress(player, key);
            boolean done = value != null && value.trim().equalsIgnoreCase(t.id == null ? "" : t.id.trim());
            return new PinnedQuestHud.TargetView(new ItemStack(Items.NAME_TAG), done ? "1/1" : "0/1", done);
         }
      } catch (Throwable var13) {
      }

      return null;
   }

   private static ItemStack resolveItemIcon(String rawId) {
      ItemStack cached = ITEM_ICON_CACHE.get(rawId);
      if (cached != null) {
         return cached.copy();
      }

      ItemStack resolved = ItemStack.EMPTY;

      try {
         if (rawId == null || rawId.isBlank()) {
            return ItemStack.EMPTY;
         }

         QuestItemSpec spec = QuestItemSpec.parse(rawId);
         boolean isTagSyntax = spec.tag;
         String key = spec.id;
         Identifier rl = Identifier.tryParse(key);
         if (rl == null) {
            return ItemStack.EMPTY;
         }

         Item direct = (Item)BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
         boolean treatAsTag = isTagSyntax || direct == null;
         if (!treatAsTag && direct != null) {
            resolved = new ItemStack(direct);
         } else {
            TagKey<Item> itemTag = TagKey.create(Registries.ITEM, rl);

            for (Item it : BuiltInRegistries.ITEM) {
               if (it.builtInRegistryHolder().is(itemTag)) {
                  resolved = new ItemStack(it);
                  break;
               }
            }

            if (resolved.isEmpty()) {
               TagKey<Block> blockTag = TagKey.create(Registries.BLOCK, rl);

               for (Item it : BuiltInRegistries.ITEM) {
                  if (it instanceof BlockItem bi && bi.getBlock().builtInRegistryHolder().is(blockTag)) {
                     resolved = new ItemStack(it);
                     break;
                  }
               }
            }
         }
      } catch (Throwable var14) {
      }

      ITEM_ICON_CACHE.put(rawId, resolved.copy());
      return resolved;
   }

   private record TargetView(ItemStack icon, String text, boolean done) {
   }
}
