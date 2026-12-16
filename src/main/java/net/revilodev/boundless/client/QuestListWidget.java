package net.revilodev.boundless.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;
import net.revilodev.boundless.client.editor.QuestEditorEmojis;
import net.revilodev.boundless.client.editor.QuestEditorItemIcons;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestTracker;

public final class QuestListWidget extends AbstractWidget {
   private static final Identifier ROW_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget.png");
   private static final Identifier ROW_TEX_DISABLED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_disabled.png");
   private static final Identifier ROW_TEX_REDEEMABLE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_redeemable.png");
   private static final Identifier ROW_TEX_COMPLETED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_completed.png");
   private static final Identifier ROW_TEX_DISCARDED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_discarded.png");
   private static final Identifier ICON_ATTENTION = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/attention.png");
   private static final Map<Identifier, Boolean> TEXTURE_EXISTS_CACHE = new HashMap<>();
   private static final Map<String, Boolean> SUBCATEGORY_OPEN_STATES = new HashMap<>();
   private final Minecraft mc = Minecraft.getInstance();
   private final List<QuestData.Quest> quests = new ArrayList<>();
   private final Consumer<QuestData.Quest> onClick;
   private float scrollY = 0.0F;
   private final int rowH = 27;
   private final int pad = 1;
   private final int subHeaderH = 12;
   private String category = "all";
   private String background = "";
   private float backgroundTileScale = 0.5F;
   private boolean backgroundDarkening;
   private float backgroundDarkeningOpacity = 0.45F;
   private int backgroundX;
   private int backgroundY;
   private int backgroundWidth;
   private int backgroundHeight;
   private boolean customBackgroundBounds;
   private boolean bypassFilters = false;
   private List<QuestListWidget.RowEntry> cachedRows = List.of();
   private int cachedContentHeight = 0;
   private long cachedTick = Long.MIN_VALUE;
   private String cachedCategory = null;
   private boolean cachedBypassFilters = false;
   private boolean cachedAllowCompleted = false;
   private boolean cachedAllowRejected = false;
   private boolean cachedAllowLocked = true;
   private final Map<String, QuestListWidget.QuestRenderState> cachedQuestStates = new HashMap<>();
   private long cachedQuestStateTick = Long.MIN_VALUE;
   private String searchQuery = "";
   private int topInset = 0;
   private boolean useConfigScaling = true;
   private boolean alwaysShowIcons;
   private boolean showScrollbar = true;
   private boolean draggingScrollbar;

   public QuestListWidget(int x, int y, int w, int h, Consumer<QuestData.Quest> onClick) {
      super(x, y, w, h, Component.empty());
      this.onClick = onClick;
   }

   public void setQuests(Iterable<QuestData.Quest> qs) {
      this.quests.clear();

      for (QuestData.Quest q : qs) {
         this.quests.add(q);
      }

      this.quests.sort(Comparator.comparing(QuestData.Quest::sourceSortKey));
      this.scrollY = 0.0F;
      this.invalidateRowsCache();
   }

   public void beginQuestLoad() {
      this.quests.clear();
      this.scrollY = 0.0F;
      this.invalidateRowsCache();
   }

   public void appendQuests(List<QuestData.Quest> loadedQuests) {
      if (loadedQuests != null && !loadedQuests.isEmpty()) {
         this.quests.addAll(loadedQuests);
         this.invalidateRowsCache();
      }
   }

   public void setCategory(String cat) {
      this.category = cat == null ? "all" : cat;
      QuestData.Category categoryData = QuestData.categoryById(this.category).orElse(null);
      this.background = categoryData == null ? "" : categoryData.background;
      this.backgroundTileScale = categoryData == null ? 0.5F : categoryData.backgroundTileScale;
      this.backgroundDarkening = categoryData != null && categoryData.backgroundDarkening;
      this.backgroundDarkeningOpacity = categoryData == null ? 0.45F : categoryData.backgroundDarkeningOpacity;
      this.scrollY = 0.0F;
      this.invalidateRowsCache();
   }

   public void setBypassFilters(boolean bypass) {
      this.bypassFilters = bypass;
      this.invalidateRowsCache();
   }

   public void setBounds(int x, int y, int w, int h) {
      this.setX(x);
      this.setY(y);
      this.width = w;
      this.height = h;
   }

   public void setBackgroundBounds(int x, int y, int width, int height) {
      this.backgroundX = x;
      this.backgroundY = y;
      this.backgroundWidth = width;
      this.backgroundHeight = height;
      this.customBackgroundBounds = true;
   }

   public void setSearchQuery(String searchQuery) {
      String next = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);
      if (!Objects.equals(this.searchQuery, next)) {
         this.searchQuery = next;
         this.scrollY = 0.0F;
         this.invalidateRowsCache();
      }
   }

   public void setTopInset(int topInset) {
      this.topInset = Math.max(0, topInset);
   }

   public void setUseConfigScaling(boolean useConfigScaling) {
      this.useConfigScaling = useConfigScaling;
   }

   public void setAlwaysShowIcons(boolean alwaysShowIcons) {
      this.alwaysShowIcons = alwaysShowIcons;
   }

   public void setShowScrollbar(boolean showScrollbar) {
      this.showScrollbar = showScrollbar;
      this.draggingScrollbar = false;
   }

   private float configuredTextScale() {
      return this.useConfigScaling ? Config.questTextScale() : 1.0F;
   }

   private float configuredIconScale() {
      return this.useConfigScaling ? Config.questIconScale() : 1.0F;
   }

   private int configuredWidgetTextColor() {
      return this.useConfigScaling ? Config.questWidgetTextColor() : 16777215;
   }

   private String subKey(String cat, String subId) {
      String c = cat == null ? "" : cat;
      String s = subId == null ? "" : subId;
      return c + "::" + s;
   }

   private boolean isSubOpen(QuestData.SubCategory sc) {
      if (sc == null) {
         return true;
      }

      String key = this.subKey(sc.category, sc.id);
      return SUBCATEGORY_OPEN_STATES.getOrDefault(key, sc.defaultOpen);
   }

   private void toggleSubOpen(QuestData.SubCategory sc) {
      if (sc != null) {
         String key = this.subKey(sc.category, sc.id);
         boolean next = !this.isSubOpen(sc);
         SUBCATEGORY_OPEN_STATES.put(key, next);
         this.invalidateRowsCache();
      }
   }

   private String prettifyId(String raw) {
      if (raw != null && !raw.isBlank()) {
         String clean = raw.replace('_', ' ').replace('-', ' ').trim();
         String[] parts = clean.split("\\s+");
         StringBuilder out = new StringBuilder();

         for (String part : parts) {
            if (!part.isEmpty()) {
               if (out.length() > 0) {
                  out.append(' ');
               }

               out.append(Character.toUpperCase(part.charAt(0)));
               if (part.length() > 1) {
                  out.append(part.substring(1));
               }
            }
         }

         return out.toString();
      } else {
         return "";
      }
   }

   private void drawScaledString(GuiGraphicsExtractor gg, String text, float scale, int x, int y, int color) {
      if (text != null && !text.isEmpty()) {
         gg.pose().pushMatrix();
         gg.pose().scale(scale, scale);
         float inv = 1.0F / scale;
         gg.text(this.mc.font, text, Mth.floor(x * inv), Mth.floor(y * inv), QuestTextFormatting.opaque(color), false);
         gg.pose().popMatrix();
      }
   }

   private boolean categoryUnlocked(String catId) {
      QuestData.Category c = QuestData.categoryById(catId).orElse(null);
      return this.mc.player == null ? true : QuestData.isCategoryUnlocked(c, this.mc.player);
   }

   private boolean includeInAll(QuestData.Quest q) {
      return this.mc.player == null ? true : QuestData.includeQuestInAll(q, this.mc.player);
   }

   private boolean matchesCategory(QuestData.Quest q) {
      if (this.bypassFilters) {
         return true;
      } else if (Config.isCategoryDisabled(q.category)) {
         return false;
      } else if ("all".equalsIgnoreCase(this.category)) {
         return this.includeInAll(q);
      } else {
         return !q.category.equalsIgnoreCase(this.category) ? false : this.categoryUnlocked(q.category);
      }
   }

   private boolean isActuallyVisible(QuestData.Quest q) {
      if (this.bypassFilters) {
         return true;
      }

      if (this.mc.player == null) {
         return true;
      }

      QuestListWidget.QuestRenderState state = this.questState(q);
      return state.status != QuestTracker.Status.INCOMPLETE ? true : !q.hiddenUnderDependency || q.dependencies.isEmpty() || state.dependenciesMet;
   }

   private boolean passesFilters(QuestData.Quest q) {
      if (this.bypassFilters) {
         return true;
      } else if (this.mc.player == null) {
         return true;
      } else {
         QuestListWidget.QuestRenderState state = this.questState(q);
         if (!QuestFilterBar.allowCompleted() && state.status == QuestTracker.Status.REDEEMED) {
            return false;
         } else {
            return !QuestFilterBar.allowRejected() && state.status == QuestTracker.Status.REJECTED
               ? false
               : QuestFilterBar.allowLocked() || state.dependenciesMet;
         }
      }
   }

   private boolean matchesSearch(QuestData.Quest q) {
      if (q == null) {
         return false;
      } else {
         return this.searchQuery != null && !this.searchQuery.isBlank() ? q.name != null && q.name.toLowerCase(Locale.ROOT).contains(this.searchQuery) : true;
      }
   }

   private List<QuestListWidget.RowEntry> buildRows() {
      List<QuestListWidget.RowEntry> rows = new ArrayList<>();
      if (this.mc.player == null) {
         return rows;
      }

      List<QuestData.Quest> ungrouped = new ArrayList<>();
      Map<String, List<QuestData.Quest>> grouped = new HashMap<>();

      for (QuestData.Quest q : this.quests) {
         if (this.matchesCategory(q) && this.isActuallyVisible(q) && this.passesFilters(q) && this.matchesSearch(q)) {
            if (q.subCategory != null && !q.subCategory.isBlank()) {
               String key = this.subKey(q.category, q.subCategory);
               grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(q);
            } else {
               ungrouped.add(q);
            }
         }
      }

      for (QuestData.Quest q : ungrouped) {
         rows.add(new QuestListWidget.RowEntry(q));
      }

      Set<String> seen = new HashSet<>();

      for (QuestData.SubCategory sc : "all".equalsIgnoreCase(this.category)
         ? QuestData.subCategoriesAllOrdered()
         : QuestData.subCategoriesForCategory(this.category)) {
         String key = this.subKey(sc.category, sc.id);
         List<QuestData.Quest> qs = grouped.get(key);
         if (qs != null && !qs.isEmpty()) {
            rows.add(new QuestListWidget.RowEntry(sc));
            if (this.isSubOpen(sc)) {
               for (QuestData.Quest q : qs) {
                  rows.add(new QuestListWidget.RowEntry(q));
               }
            }

            seen.add(key);
         }
      }

      for (Entry<String, List<QuestData.Quest>> entry : grouped.entrySet()) {
         if (!seen.contains(entry.getKey())) {
            List<QuestData.Quest> qs = entry.getValue();
            if (qs != null && !qs.isEmpty()) {
               QuestData.Quest first = qs.get(0);
               QuestData.SubCategory sc = new QuestData.SubCategory(
                  first.subCategory, first.category, first.icon, this.prettifyId(first.subCategory), 0, true, List.of(), ""
               );
               rows.add(new QuestListWidget.RowEntry(sc));
               if (this.isSubOpen(sc)) {
                  for (QuestData.Quest q : qs) {
                     rows.add(new QuestListWidget.RowEntry(q));
                  }
               }
            }
         }
      }

      return rows;
   }

   private void invalidateRowsCache() {
      this.cachedRows = List.of();
      this.cachedContentHeight = 0;
      this.cachedTick = Long.MIN_VALUE;
      this.cachedQuestStates.clear();
      this.cachedQuestStateTick = Long.MIN_VALUE;
   }

   private QuestListWidget.QuestRenderState questState(QuestData.Quest quest) {
      long tick = this.mc.level == null ? Long.MIN_VALUE : this.mc.level.getGameTime();
      if (this.cachedQuestStateTick != tick) {
         this.cachedQuestStates.clear();
         this.cachedQuestStateTick = tick;
      }

      return this.cachedQuestStates
         .computeIfAbsent(
            quest.id,
            ignored -> new QuestListWidget.QuestRenderState(QuestTracker.getStatus(quest, this.mc.player), QuestTracker.dependenciesMet(quest, this.mc.player))
         );
   }

   private boolean isReady(QuestData.Quest quest, QuestListWidget.QuestRenderState state) {
      if (!state.dependenciesMet) {
         return false;
      }

      if (state.ready == null) {
         state.ready = QuestTracker.isReady(quest, this.mc.player);
      }

      return state.ready;
   }

   private List<QuestListWidget.RowEntry> rowsForCurrentState() {
      if (this.mc.player == null) {
         return List.of();
      }

      long tick = this.mc.level != null ? this.mc.level.getGameTime() : Long.MIN_VALUE;
      boolean allowCompleted = QuestFilterBar.allowCompleted();
      boolean allowRejected = QuestFilterBar.allowRejected();
      boolean allowLocked = QuestFilterBar.allowLocked();
      boolean stale = this.cachedTick != tick
         || !Objects.equals(this.cachedCategory, this.category)
         || this.cachedBypassFilters != this.bypassFilters
         || this.cachedAllowCompleted != allowCompleted
         || this.cachedAllowRejected != allowRejected
         || this.cachedAllowLocked != allowLocked;
      if (stale) {
         this.cachedRows = this.buildRows();
         this.cachedContentHeight = this.contentHeight(this.cachedRows);
         this.cachedTick = tick;
         this.cachedCategory = this.category;
         this.cachedBypassFilters = this.bypassFilters;
         this.cachedAllowCompleted = allowCompleted;
         this.cachedAllowRejected = allowRejected;
         this.cachedAllowLocked = allowLocked;
      }

      return this.cachedRows;
   }

   private int rowHeight(QuestListWidget.RowEntry row) {
      return row == null ? 0 : (row.isHeader() ? 12 : 27) + 1;
   }

   private int contentHeight(List<QuestListWidget.RowEntry> rows) {
      int total = 0;

      for (QuestListWidget.RowEntry row : rows) {
         total += this.rowHeight(row);
      }

      return total;
   }

   private int contentHeight() {
      this.rowsForCurrentState();
      return this.cachedContentHeight;
   }

   protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float pt) {
      if (this.visible && this.mc.player != null) {
         QuestCategoryBackgroundRenderer.render(
            gg,
            this.background,
            this.backgroundDarkening,
            this.backgroundDarkeningOpacity,
            this.backgroundTileScale,
            this.customBackgroundBounds ? this.backgroundX : this.getX(),
            this.customBackgroundBounds ? this.backgroundY : this.getY(),
            this.customBackgroundBounds ? this.backgroundWidth : this.width,
            this.customBackgroundBounds ? this.backgroundHeight : this.height
         );
         int contentTop = this.getY() + this.topInset;
         int viewportHeight = Math.max(0, this.height - this.topInset);
         gg.enableScissor(this.getX(), contentTop, this.getX() + this.width, contentTop + viewportHeight);
         int yOff = contentTop - Mth.floor(this.scrollY);
         int yCursor = yOff;
         List<QuestListWidget.RowEntry> rows = this.rowsForCurrentState();
         List<QuestListWidget.HeaderRender> visibleHeaders = new ArrayList<>();
         boolean hideIcons = !this.alwaysShowIcons && Config.hideQuestWidgetIcons();
         int widgetTextColor = this.configuredWidgetTextColor();

         for (QuestListWidget.RowEntry row : rows) {
            int h = row.isHeader() ? 12 : 27;
            int top = yCursor;
            if (top > contentTop + viewportHeight) {
               break;
            }

            if (top + h < contentTop) {
               yCursor += this.rowHeight(row);
            } else {
               if (row.isHeader()) {
                  visibleHeaders.add(new QuestListWidget.HeaderRender(row.subCategory, top));
               } else {
                  QuestData.Quest q = row.quest;
                  if (q != null && q.id != null && q.id.startsWith("settings_spacer_")) {
                     yCursor += this.rowHeight(row);
                     continue;
                  }

                  QuestListWidget.QuestRenderState state = this.questState(q);
                  QuestTracker.Status st = state.status;
                  boolean deps = state.dependenciesMet;
                  boolean ready = this.isReady(q, state);
                  Identifier tex;
                  if (!deps) {
                     tex = ROW_TEX_DISABLED;
                  } else if (st == QuestTracker.Status.REJECTED) {
                     tex = ROW_TEX_DISCARDED;
                  } else if (st == QuestTracker.Status.REDEEMED) {
                     tex = ROW_TEX_COMPLETED;
                  } else if (ready) {
                     tex = ROW_TEX_REDEEMABLE;
                  } else {
                     tex = ROW_TEX;
                  }

                  boolean hovered = this.active && mouseX >= this.getX() && mouseX <= this.getX() + this.width && mouseY >= top && mouseY <= top + h;
                  this.blitQuestWidget(gg, tex, this.getX(), top, 127, 27, hovered);
                  int textX = this.getX() + 23;
                  if (!hideIcons) {
                     this.renderQuestIcon(gg, q, this.getX() + 4, top + 5);
                  } else {
                     textX = this.getX() + 6;
                  }

                  float textScale = this.configuredTextScale();
                  String name = q.name == null ? "" : q.name;
                  int maxW = this.getX() + this.width - textX - 4;
                  int maxWUnscaled = maxW > 0 ? (int)(maxW / textScale) : 0;
                  if (this.mc.font.width(name) > maxWUnscaled) {
                     name = this.mc.font.plainSubstrByWidth(name, Math.max(0, maxWUnscaled - this.mc.font.width("..."))) + "...";
                  }

                  int textH = Math.round(9.0F * textScale);
                  int textY = top + (h - textH) / 2 + 1;
                  this.drawScaledString(gg, name, textScale, textX, textY, deps ? widgetTextColor : 10526880);
                  if (QuestTracker.canAcknowledge(q, this.mc.player)) {
                     gg.blit(RenderPipelines.GUI_TEXTURED, ICON_ATTENTION, this.getX() + 119, top + 7, 0.0F, 0.0F, 6, 13, 6, 13);
                  }
               }

               yCursor += this.rowHeight(row);
            }
         }

         gg.pose().pushMatrix();
         gg.nextStratum();

         for (QuestListWidget.HeaderRender header : visibleHeaders) {
            this.renderSubCategoryHeader(gg, header.subCategory, header.y, hideIcons, widgetTextColor);
         }

         gg.pose().popMatrix();
         if (Config.stickySubCategoryHeaders() && this.scrollY > 0.0F) {
            gg.pose().pushMatrix();
            gg.nextStratum();
            this.renderStickySubCategoryHeader(gg, rows, contentTop, hideIcons, widgetTextColor);
            gg.pose().popMatrix();
         }

         gg.disableScissor();
         int content = this.contentHeight(rows);
         if (this.showScrollbar && content > viewportHeight) {
            int trackX = this.getX() + this.width + 4;
            int trackY = this.getY() - 3;
            float maxScroll = content - viewportHeight;
            int barH = this.scrollbarHeight(viewportHeight, content);
            float scrollRatio = maxScroll <= 0.0F ? 0.0F : this.scrollY / maxScroll;
            int barY = trackY + (int)((QuestPanelSlider.TRACK_HEIGHT - barH) * scrollRatio);

            if (Config.sliderStyle().equals("classic")) {
               QuestPanelSlider.renderClassic(gg, trackX, trackY, barY, barH);
            } else {
               QuestPanelSlider.render(gg, trackX, trackY, barY, barH);
            }
         }
      }
   }

   private void renderStickySubCategoryHeader(
      GuiGraphicsExtractor gg, List<QuestListWidget.RowEntry> rows, int contentTop, boolean hideIcons, int widgetTextColor
   ) {
      int offset = 0;
      QuestData.SubCategory activeHeader = null;

      for (QuestListWidget.RowEntry row : rows) {
         if (row.isHeader() && offset <= this.scrollY) {
            activeHeader = row.subCategory;
         }

         if (offset > this.scrollY) {
            break;
         }

         offset += this.rowHeight(row);
      }

      if (activeHeader != null) {
         this.renderSubCategoryHeader(gg, activeHeader, contentTop, hideIcons, widgetTextColor);
      }
   }

   private void renderSubCategoryHeader(GuiGraphicsExtractor gg, QuestData.SubCategory activeHeader, int contentTop, boolean hideIcons, int widgetTextColor) {
      int h = 12;
      float iconScale = 0.45F * this.configuredIconScale();
      int iconSize = (int)(16.0F * iconScale);
      int iconX = this.getX() + 2;
      int iconY = contentTop + (h - iconSize) / 2;
      if (!hideIcons) {
         activeHeader.iconItem().ifPresent(item -> {
            gg.pose().pushMatrix();
            gg.pose().translate(iconX, iconY);
            gg.pose().scale(iconScale, iconScale);
            gg.item(new ItemStack(item), 0, 0);
            gg.pose().popMatrix();
         });
      }

      float textScale = 0.66F * this.configuredTextScale();
      int textX = iconX + (hideIcons ? 0 : iconSize) + 2;
      String name = activeHeader.name == null ? "" : activeHeader.name;
      String symbol = this.isSubOpen(activeHeader) ? "-" : "+";
      int symbolWidth = (int)(this.mc.font.width(symbol) * textScale);
      int symbolX = this.getX() + this.width - symbolWidth - 2;
      int subCategoryColor = GuiTextColors.color("subCategoryTextColor", Config.subCategoryTextColor());
      int maxWidth = (int)((symbolX - textX - 2) / textScale);
      Component formattedName = QuestTextFormatting.componentByWidth(name, subCategoryColor, this.mc.font, maxWidth);
      int textY = contentTop + (h - (int)(9.0F * textScale)) / 2 + 1;
      QuestSubCategoryHeaderRenderer.drawOutlinedText(gg, this.mc.font, formattedName, textScale, textX, textY, subCategoryColor);
      QuestSubCategoryHeaderRenderer.drawOutlinedText(gg, this.mc.font, symbol, textScale, symbolX, textY, subCategoryColor);
   }

   private void blitQuestWidget(GuiGraphicsExtractor gg, Identifier texture, int x, int y, int w, int h, boolean hovered) {
      gg.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, w, h, w, h);
   }

   private void renderScaledItem(GuiGraphicsExtractor gg, ItemStack stack, int x, int y) {
      if (stack != null && !stack.isEmpty()) {
         float scale = this.configuredIconScale();
         int size = Math.max(1, Math.round(16.0F * scale));
         int dx = x + (16 - size) / 2;
         int dy = y + (16 - size) / 2;
         gg.pose().pushMatrix();
         gg.pose().translate(dx, dy);
         gg.pose().scale(scale, scale);
         gg.item(stack, 0, 0);
         gg.pose().popMatrix();
      }
   }

   private void renderQuestIcon(GuiGraphicsExtractor gg, QuestData.Quest quest, int x, int y) {
      if (quest != null) {
         if (quest.icon != null && quest.icon.startsWith("boundless:effect/")) {
            String effectId = quest.icon.substring("boundless:effect/".length()).replaceFirst("/", ":");
            QuestEditorItemIcons.renderEffectPickerIcon(gg, QuestEditorItemIcons.effectIconStack(effectId), x, y);
         } else {
            String emoji = QuestEditorEmojis.nameFromIconId(quest.icon);
            if (emoji != null) {
               this.renderScaledTextureIcon(gg, QuestEditorEmojis.texture(emoji), x, y);
            } else {
               Identifier customTexture = QuestEditorCustomIcons.texture(quest.icon);
               if (customTexture != null) {
                  this.renderScaledTextureIcon(gg, customTexture, x, y);
               } else {
                  Identifier texture = this.textureIcon(quest.icon);
                  if (texture != null) {
                     this.renderScaledTextureIcon(gg, texture, x, y);
                  } else {
                     ItemStack stack = QuestEditorItemIcons.iconStackFromId(quest.icon);
                     if (!stack.isEmpty()) {
                        this.renderScaledItem(gg, stack, x, y);
                     }
                  }
               }
            }
         }
      }
   }

   private Identifier textureIcon(String icon) {
      if (icon != null && !icon.isBlank()) {
         try {
            Identifier rl = Identifier.parse(icon);
            if (!rl.getPath().startsWith("textures/")) {
               return null;
            } else {
               return this.textureExists(rl) ? rl : null;
            }
         } catch (Exception ignored) {
            return null;
         }
      } else {
         return null;
      }
   }

   private boolean textureExists(Identifier texture) {
      if (texture == null) {
         return false;
      }

      Boolean cached = TEXTURE_EXISTS_CACHE.get(texture);
      if (cached != null) {
         return cached;
      }

      boolean exists = false;

      try {
         exists = this.mc.getResourceManager().getResource(texture).isPresent();
      } catch (Exception var5) {
      }

      TEXTURE_EXISTS_CACHE.put(texture, exists);
      return exists;
   }

   private void renderScaledTextureIcon(GuiGraphicsExtractor gg, Identifier texture, int x, int y) {
      float scale = this.configuredIconScale();
      int size = Math.max(1, Math.round(16.0F * scale));
      int dx = x + (16 - size) / 2;
      int dy = y + (16 - size) / 2;
      gg.pose().pushMatrix();
      gg.pose().translate(dx, dy);
      gg.pose().scale(scale, scale);
      gg.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, 16, 16, 16, 16);
      gg.pose().popMatrix();
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mxD = event.x();
      double myD = event.y();
      int button = event.button();
      if (this.visible && this.active && button == 1) {
         int mx = (int)mxD;
         int my = (int)myD;
         if (!this.isMouseOver(mx, my)) {
            return false;
         }

         if (this.mc.player == null) {
            return false;
         }

         if (this.scrollbarContains(mxD, myD)) {
            this.draggingScrollbar = true;
            this.setScrollFromMouse(myD);
            return true;
         }

         if (my < this.getY() + this.topInset) {
            return false;
         }

         int localY = (int)(my - (this.getY() + this.topInset) + this.scrollY);
         int yCursor = 0;

         for (QuestListWidget.RowEntry row : this.rowsForCurrentState()) {
            int h = this.rowHeight(row);
            if (localY >= yCursor && localY < yCursor + h) {
               if (row.isHeader()) {
                  this.toggleSubOpen(row.subCategory);
                  return true;
               }

               if (row.quest != null && this.onClick != null) {
                  this.onClick.accept(row.quest);
                  return true;
               }

               return false;
            }

            yCursor += h;
         }

         return false;
      } else {
         return false;
      }
   }

   @Override
   public boolean isMouseOver(double mouseX, double mouseY) {
      return super.isMouseOver(mouseX, mouseY) || this.scrollbarContains(mouseX, mouseY);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (this.visible && this.active) {
         int content = this.contentHeight();
         int viewportHeight = Math.max(0, this.height - this.topInset);
         if (content <= viewportHeight) {
            return false;
         }

         float max = content - viewportHeight;
         this.scrollY = Mth.clamp(this.scrollY - (float)(delta * 12.0), 0.0F, max);
         return true;
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
      return this.mouseScrolled(mouseX, mouseY, deltaY);
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (this.draggingScrollbar && event.button() == 1) {
         this.setScrollFromMouse(event.y());
         return true;
      }

      return false;
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (event.button() == 1 && this.draggingScrollbar) {
         this.draggingScrollbar = false;
         return true;
      }

      return false;
   }

   private boolean scrollbarContains(double mouseX, double mouseY) {
      if (!this.showScrollbar) {
         return false;
      }

      int viewportHeight = Math.max(0, this.height - this.topInset);
      int content = this.contentHeight();
      if (content <= viewportHeight) {
         return false;
      }

      int barHeight = this.scrollbarHeight(viewportHeight, content);
      int barY = this.scrollbarY();
      return mouseX >= this.getX() + this.width + 1
         && mouseX <= this.getX() + this.width + 7
         && mouseY >= barY
         && mouseY <= barY + barHeight;
   }

   private int scrollbarY() {
      int viewportHeight = Math.max(0, this.height - this.topInset);
      int content = this.contentHeight();
      int barHeight = this.scrollbarHeight(viewportHeight, content);
      float maxScroll = Math.max(0.0F, content - viewportHeight);
      float ratio = maxScroll <= 0.0F ? 0.0F : this.scrollY / maxScroll;
      return this.getY() - 3 + (int)((QuestPanelSlider.TRACK_HEIGHT - barHeight) * ratio);
   }

   private void setScrollFromMouse(double mouseY) {
      int viewportHeight = Math.max(0, this.height - this.topInset);
      int content = this.contentHeight();
      int barHeight = this.scrollbarHeight(viewportHeight, content);
      int track = Math.max(1, QuestPanelSlider.TRACK_HEIGHT - barHeight);
      double target = mouseY - (this.getY() - 3) - barHeight * 0.5;
      this.scrollY = Mth.clamp((float)(target / track * Math.max(0, content - viewportHeight)), 0.0F, Math.max(0, content - viewportHeight));
   }

   private int scrollbarHeight(int viewportHeight, int content) {
      return Math.max(12, QuestPanelSlider.TRACK_HEIGHT * viewportHeight / Math.max(1, content));
   }

   protected void updateWidgetNarration(NarrationElementOutput n) {
   }

   private record HeaderRender(QuestData.SubCategory subCategory, int y) {
   }

   private static final class QuestRenderState {
      final QuestTracker.Status status;
      final boolean dependenciesMet;
      Boolean ready;

      QuestRenderState(QuestTracker.Status status, boolean dependenciesMet) {
         this.status = status;
         this.dependenciesMet = dependenciesMet;
      }
   }

   private static final class RowEntry {
      final QuestData.SubCategory subCategory;
      final QuestData.Quest quest;

      RowEntry(QuestData.SubCategory subCategory) {
         this.subCategory = subCategory;
         this.quest = null;
      }

      RowEntry(QuestData.Quest quest) {
         this.quest = quest;
         this.subCategory = null;
      }

      boolean isHeader() {
         return this.subCategory != null;
      }
   }
}
