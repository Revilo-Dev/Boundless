package net.revilodev.boundless.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.net.URI;
import com.mojang.blaze3d.Blaze3D;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;
import net.revilodev.boundless.client.editor.QuestEditorEmojis;
import net.revilodev.boundless.client.editor.QuestEditorItemIcons;
import net.revilodev.boundless.client.editor.QuestEditorTooltips;
import net.revilodev.boundless.client.screen.QuestEditorScreen;
import net.revilodev.boundless.compat.JeiCompat;
import net.revilodev.boundless.compat.LevelUpCompat;
import net.revilodev.boundless.network.BoundlessNetwork;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestItemSpec;
import net.revilodev.boundless.quest.QuestTracker;

public final class QuestDetailsPanel extends AbstractWidget {
   private static final int LINE_ITEM_ROW = 22;
   private static final int BOTTOM_PADDING = 12;
   private static final int CONTENT_BOTTOM_MARGIN = 6;
   private static final int HEADER_HEIGHT = 19;
   private static final int DESC_CHAR_LIMIT = 180;
   private static final Pattern ITEM_ID_PATTERN = Pattern.compile("\\b[a-z0-9_.-]+:[a-z0-9_./-]+\\b");
   private static final Pattern LINK_PATTERN = Pattern.compile("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)");
   private static final int LINK_COLOR = 0x55AAFF;
   private static final Identifier TEX_PIN = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/pin.png");
   private static final Identifier TEX_PIN_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/pin-hovered.png");
   private static final Identifier TEX_UNPIN = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/unpin.png");
   private static final Identifier TEX_UNPIN_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/unpin-hovered.png");
   private static final Identifier TEX_SCROLL = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/scroll-icon.png");
   private static final Identifier TEX_EDIT = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/edit.png");
   private static final Identifier TEX_EDIT_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/edit-hover.png");
   private static final Identifier TEX_COMPLETE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/complete.png");
   private static final Identifier TEX_REVERT = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/revert.png");
   private static final Identifier TEX_REJECT = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_reject.png");
   private static final Identifier TEX_REJECT_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_reject_highlighted.png");
   private static final Identifier TEX_REJECT_DISABLED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_reject_disabled.png");
   private static final Map<Identifier, Boolean> TEXTURE_EXISTS_CACHE = new HashMap<>();
   private static final Map<Identifier, List<Item>> TAG_ITEM_CACHE = new HashMap<>();
   private final Minecraft mc = Minecraft.getInstance();
   private QuestData.Quest quest;
   private final QuestDetailsPanel.BackButton back;
   private final QuestDetailsPanel.CompleteButton complete;
   private final QuestDetailsPanel.RejectButton reject;
   private final QuestDetailsPanel.PinButton pin;
   private final QuestDetailsPanel.EditButton edit;
   private final QuestDetailsPanel.ScrollButton scroll;
   private final Runnable onBack;
   private float scrollY = 0.0F;
   private int measuredContentHeight = 0;
   private boolean descExpanded = false;
   private boolean hideBackButton = false;
   private QuestDetailsPanel.LayoutCache layoutCache = QuestDetailsPanel.LayoutCache.empty();
   private QuestMediaRenderer.RenderResult mediaRender = new QuestMediaRenderer.RenderResult(0, 0, 0, 0, 0, null);
   private final List<QuestDetailsPanel.DepClickRegion> depRegions = new ArrayList<>();
   private final List<QuestDetailsPanel.ItemClickRegion> itemRegions = new ArrayList<>();
   private final Map<String, EditBox> inputBoxes = new HashMap<>();

   private static Identifier safeParse(String id) {
      return id != null && !id.isBlank() ? Identifier.tryParse(id) : null;
   }

   private static Item resolveItem(String id) {
      Identifier rl = safeParse(id);
      return rl == null ? null : (Item)BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
   }

   private String cycledAcceptedId(QuestData.Target target) {
      if (target == null) {
         return "";
      }

      List<String> accepted = target.acceptedIdsOrLegacy();
      if (accepted.isEmpty()) {
         return "";
      }

      int index = accepted.size() == 1 ? 0 : (int)(Util.getMillis() / 1200L % accepted.size());
      return accepted.get(index);
   }

   private String cycledAcceptedRewardId(QuestData.RewardEntry reward) {
      if (reward == null) {
         return "";
      }

      List<String> accepted = reward.acceptedItemsOrLegacy();
      if (accepted.isEmpty()) {
         return "";
      }

      int index = accepted.size() == 1 ? 0 : (int)(Util.getMillis() / 1200L % accepted.size());
      return accepted.get(index);
   }

   private List<Component> acceptedEntriesTooltip(QuestData.Target target) {
      List<Component> lines = new ArrayList<>();
      if (target == null) {
         return lines;
      }

      List<String> accepted = target.acceptedIdsOrLegacy();
      if (accepted.isEmpty()) {
         return lines;
      }

      Component label = target.isSubmit()
         ? Component.translatable("ui.boundless.questbook.submit")
         : (target.isEntity() ? Component.translatable("ui.boundless.questbook.kill") : Component.translatable("ui.boundless.questbook.collect"));
      lines.add(label);

      for (String acceptedId : accepted) {
         lines.add(Component.literal(this.acceptedEntryName(target, acceptedId)));
      }

      return lines;
   }

   private String acceptedEntryName(QuestData.Target target, String acceptedId) {
      if (target != null && target.isEntity()) {
         Identifier rl = safeParse(acceptedId);
         EntityType<?> type = rl == null ? null : (EntityType)BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
         return type == null ? acceptedId : type.getDescription().getString();
      }

      QuestItemSpec spec = QuestItemSpec.parse(acceptedId);
      if (spec.tag) {
         return acceptedId;
      }

      Item item = spec.item();
      return item == null ? acceptedId : new ItemStack(item).getHoverName().getString();
   }

   private List<Component> acceptedRewardEntriesTooltip(QuestData.RewardEntry reward) {
      List<Component> lines = new ArrayList<>();
      if (reward == null) {
         return lines;
      }

      List<String> accepted = reward.acceptedItemsOrLegacy();
      if (accepted.isEmpty()) {
         return lines;
      }

      lines.add(Component.translatable("ui.boundless.questbook.reward"));

      for (String acceptedId : accepted) {
         QuestItemSpec spec = QuestItemSpec.parse(acceptedId);
         if (spec.tag) {
            lines.add(Component.literal(acceptedId));
         } else {
            Item item = spec.item();
            lines.add(Component.literal(item == null ? acceptedId : new ItemStack(item).getHoverName().getString()));
         }
      }

      return lines;
   }

   private String objectiveDisplayName(QuestData.Target target) {
      if (target == null) {
         return "";
      }

      if (target.isObserve()) {
         Identifier rl = safeParse(target.id);
         if (rl != null) {
            Item item = (Item)BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
            if (item != null && item != Items.AIR) {
               return new ItemStack(item).getHoverName().getString();
            }

            EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
            if (type != null) {
               return type.getDescription().getString();
            }

            Block block = (Block)BuiltInRegistries.BLOCK.getOptional(rl).orElse(null);
            if (block != null && block.asItem() != Items.AIR) {
               return new ItemStack(block.asItem()).getHoverName().getString();
            }
         }
      }

      if (target.isBiome() || target.isDimension()) {
         Identifier rl = safeParse(target.id);
         if (rl != null) {
            return rl.getPath();
         }
      }

      return target.id == null ? "" : target.id;
   }

   private String pendingCheckLabel() {
      if (this.quest != null && this.quest.completion != null && this.quest.completion.targets != null) {
         for (QuestData.Target target : this.quest.completion.targets) {
            if (target != null && target.isCheck()) {
               String label = target.id == null ? "" : target.id.trim();
               return label.isBlank() ? Component.translatable("ui.boundless.questbook.understand").getString() : label;
            }
         }

         return Component.translatable("ui.boundless.questbook.understand").getString();
      } else {
         return Component.translatable("ui.boundless.questbook.understand").getString();
      }
   }

   public QuestDetailsPanel(int x, int y, int w, int h, Runnable onBack) {
      super(x, y, w, h, Component.empty());
      this.onBack = onBack;
      this.back = new QuestDetailsPanel.BackButton(this.getX(), this.getY(), () -> {
         if (this.onBack != null) {
            this.onBack.run();
         }
      });
      this.back.visible = false;
      this.back.active = false;
      this.complete = new QuestDetailsPanel.CompleteButton(this.getX(), this.getY(), () -> {
         if (this.quest != null && this.mc.player != null) {
            QuestTracker.Status status = QuestTracker.getStatus(this.quest, this.mc.player);
            if (status == QuestTracker.Status.REJECTED && this.quest.optional) {
               ClientPacketDistributor.sendToServer(new BoundlessNetwork.UndoReject(this.quest.id), new CustomPacketPayload[0]);
               if (this.onBack != null) {
                  this.onBack.run();
               }
            } else if (QuestTracker.canAcknowledge(this.quest, this.mc.player)) {
               ClientPacketDistributor.sendToServer(new BoundlessNetwork.Redeem(this.quest.id), new CustomPacketPayload[0]);
            } else if (QuestTracker.canRestartRepeatable(this.quest, this.mc.player)) {
               ClientPacketDistributor.sendToServer(new BoundlessNetwork.RestartRepeatable(this.quest.id), new CustomPacketPayload[0]);
               if (this.onBack != null) {
                  this.onBack.run();
               }
            } else {
               ClientPacketDistributor.sendToServer(new BoundlessNetwork.Redeem(this.quest.id), new CustomPacketPayload[0]);
               if (this.onBack != null) {
                  this.onBack.run();
               }
            }
         }
      });
      this.complete.visible = false;
      this.complete.active = false;
      this.reject = new QuestDetailsPanel.RejectButton(this.getX(), this.getY(), () -> {
         if (this.quest != null && this.mc.player != null && this.quest.optional) {
            ClientPacketDistributor.sendToServer(new BoundlessNetwork.Reject(this.quest.id), new CustomPacketPayload[0]);
            if (this.onBack != null) {
               this.onBack.run();
            }
         }
      });
      this.reject.visible = false;
      this.reject.active = false;
      this.pin = new QuestDetailsPanel.PinButton(this.getX(), this.getY());
      this.pin.visible = false;
      this.pin.active = false;
      this.edit = new QuestDetailsPanel.EditButton(this.getX(), this.getY(), () -> {
         if (this.quest != null && this.canQuickEdit()) {
            QuestPanelClient.rememberQuickEditReturn(this.mc.gui.screen(), this.quest.id);
            this.mc.gui.setScreen(new QuestEditorScreen(this.mc.gui.screen(), this.quest));
         }
      });
      this.edit.visible = false;
      this.edit.active = false;
      this.scroll = new QuestDetailsPanel.ScrollButton(this.getX(), this.getY(), () -> {
         if (this.quest != null && this.mc.player != null) {
            ClientPacketDistributor.sendToServer(new BoundlessNetwork.CreateScroll(this.quest.id), new CustomPacketPayload[0]);
         }
      });
      this.scroll.visible = false;
      this.scroll.active = false;
      this.setBounds(x, y, w, h);
   }

   public AbstractButton backButton() {
      return this.back;
   }

   public AbstractButton completeButton() {
      return this.complete;
   }

   public AbstractButton rejectButton() {
      return this.reject;
   }

   public AbstractButton pinButton() {
      return this.pin;
   }

   public AbstractButton editButton() {
      return this.edit;
   }

   public AbstractButton scrollButton() {
      return this.scroll;
   }

   public void setHideBackButton(boolean v) {
      this.hideBackButton = v;
   }

   public void setBounds(int x, int y, int w, int h) {
      this.setX(x);
      this.setY(y);
      this.width = w;
      this.height = h;
      this.layoutBottomButtons();
      int actionX = x + w - this.pin.getWidth() - 5;
      int actionY = y + 4;
      this.pin.setPosition(actionX, actionY);
      this.scroll.setPosition(actionX, actionY);
      this.edit.setPosition(actionX - this.edit.getWidth() - 2, actionY);
   }

   public void setQuest(QuestData.Quest q) {
      this.quest = q;
      this.scrollY = 0.0F;
      this.descExpanded = false;
      this.reject.resetConfirmState();
      this.inputBoxes.clear();
      this.invalidateLayoutCache();
      if (q != null) {
         PinnedQuestHud.setCurrentQuestId(q.id);
      }
   }

   public String currentQuestTitle() {
      return this.quest == null ? "" : this.quest.name;
   }

   protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      this.edit.visible = false;
      this.edit.active = false;
      if (this.visible && this.quest != null) {
         this.depRegions.clear();
         this.itemRegions.clear();
         List<Component> hoveredTooltips = new ArrayList<>();

         for (EditBox box : this.inputBoxes.values()) {
            box.visible = false;
            box.active = false;
         }

         int x = this.getX();
         int y = this.getY();
         int w = this.width;
         boolean stickyHeader = Config.stickyDescriptionHeaders();
         int headerHeight = 19;
         int contentTop = stickyHeader ? y + headerHeight : y;
         int contentBottom = this.complete.getY() - 6;
         int viewportH = Math.max(0, contentBottom - contentTop);
         QuestDetailsPanel.LayoutCache cache = this.getLayoutCache(w);
         this.measuredContentHeight = cache.measuredContentHeight + (stickyHeader ? 0 : headerHeight);
         int maxScroll = Math.max(0, this.measuredContentHeight + 12 - viewportH);
         this.scrollY = Mth.clamp(this.scrollY, 0.0F, maxScroll);
         if (stickyHeader) {
            this.renderDescriptionHeader(gg, x, y, w, mouseX, mouseY, partialTick, hoveredTooltips);
         }

         gg.enableScissor(x, contentTop, x + w, contentBottom);
         if (!stickyHeader) {
            this.renderDescriptionHeader(gg, x, y - Mth.floor(this.scrollY), w, mouseX, mouseY, partialTick, hoveredTooltips);
         }

         int[] curY = new int[]{contentTop + 3 + (stickyHeader ? 0 : headerHeight) - Mth.floor(this.scrollY)};
         if (!cache.shownDescription.isBlank()) {
            String full = this.quest.description;
            boolean needsMore = Config.enableDescriptionReadMore() && full.length() > 180;
            this.addDescriptionLinkRegions(cache.descriptionLines, x + 4, curY[0], w - 8);
            int wrapHeight = this.drawFormattedDescription(gg, cache.descriptionLines, x + 4, curY[0], w - 8, mouseX, mouseY);
            this.addDescriptionItemRegions(cache.descriptionLines, x + 4, curY[0], w - 8);
            if (needsMore) {
               int toggleY = curY[0] + wrapHeight + 2;
               String toggleText = this.descExpanded
                  ? Component.translatable("ui.boundless.questbook.read_less").getString()
                  : Component.translatable("ui.boundless.questbook.read_more").getString();
               int toggleW = this.scaledTextWidth(toggleText);
               int toggleX = x + (w - toggleW) / 2;
               this.drawScaledString(gg, toggleText, toggleX, toggleY, GuiTextColors.color("readMoreTextColor", Config.readMoreTextColor()));
               this.depRegions.add(new QuestDetailsPanel.DepClickRegion(toggleX, toggleY, toggleW, this.scaledLineHeight(), "__desc_toggle__"));
               curY[0] += wrapHeight + this.scaledLineHeight() + 6;
            } else {
               curY[0] += wrapHeight + 8;
            }
         }

         if (this.quest.media != null && !this.quest.media.isBlank()) {
            this.mediaRender = QuestMediaRenderer.render(gg, this.quest.media, x + 4, curY[0], w - 8);
            curY[0] += this.mediaRender.height() + (this.mediaRender.height() > 0 ? 8 : 0);
         } else {
            this.mediaRender = new QuestMediaRenderer.RenderResult(0, 0, 0, 0, 0, null);
         }

         if (!this.quest.dependencies.isEmpty()) {
            Component requiresLabel = Component.translatable("ui.boundless.questbook.requires");
            this.drawScaledWordWrap(gg, requiresLabel, x + 4, curY[0], w - 8, Config.requiresTextColor());
            curY[0] += this.scaledWrappedHeight(requiresLabel, w - 8) + 2;

            for (String depId : this.quest.dependencies) {
               QuestData.Quest depQuest = QuestData.byId(depId).orElse(null);
               String depName = depQuest != null ? depQuest.name : depId;
               int lineY = curY[0];
               int textX = x + 24;
               int textW = this.scaledTextWidth(depName);
               int color = Config.incompleteTextColor();
               if (depQuest != null && this.mc.player != null) {
                  QuestTracker.Status status = QuestTracker.getStatus(depQuest, this.mc.player);
                  if (status == QuestTracker.Status.REDEEMED) {
                     color = Config.completedTextColor();
                  }
               }

               if (depQuest != null) {
                  this.renderQuestIcon(gg, depQuest.icon, x + 4, lineY);
               }

               this.drawScaledString(gg, depName, textX, lineY + 4, color);
               int underlineY = lineY + 4 + this.scaledLineHeight();
               gg.fill(textX, underlineY, textX + textW, underlineY + 1, color);
               QuestDetailsPanel.DepClickRegion region = new QuestDetailsPanel.DepClickRegion(textX, lineY, textW, this.scaledLineHeight() + 6, depId);
               this.depRegions.add(region);
               if (region.contains(mouseX, mouseY)) {
                  hoveredTooltips.add(Component.translatable("ui.boundless.questbook.view"));
               }

               curY[0] += this.scaledRowHeight();
            }

            curY[0] += 2;
         }

         if (this.quest.completion != null && !this.quest.completion.targets.isEmpty() && this.mc.player != null) {
            boolean printedCollectHeader = false;
            boolean printedSubmitHeader = false;
            boolean printedKillHeader = false;

            for (QuestData.Target t : this.quest.completion.targets) {
               boolean isSubmitTarget = t.isSubmit();
               boolean isItemLike = t.isItem() || t.isSubmit();
               if (t.isXp()) {
                  if (!printedSubmitHeader) {
                     this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.submit"), x + 4, curY[0], Config.submitTextColor());
                     curY[0] += this.scaledLineHeight() + 2;
                     printedSubmitHeader = true;
                  }

                  int have = Math.min(QuestTracker.getXpAmount(this.mc.player, t.id), t.count);
                  int color = this.progressTextColor(have >= t.count);
                  String label = "levels".equals(QuestTracker.normalizeXpType(t.id))
                     ? Component.translatable("ui.boundless.questbook.levels").getString()
                     : Component.translatable("ui.boundless.questbook.xp").getString();
                  this.renderScaledItem(gg, new ItemStack(Items.EXPERIENCE_BOTTLE), x + 4, curY[0]);
                  this.drawScaledString(gg, label + ": " + have + "/" + t.count, x + 24, curY[0] + 4, color);
                  curY[0] += this.scaledRowHeight();
               } else if (t.isLevelUpLevel()) {
                  if (!printedSubmitHeader) {
                     this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.submit"), x + 4, curY[0], Config.submitTextColor());
                     curY[0] += this.scaledLineHeight() + 2;
                     printedSubmitHeader = true;
                  }

                  int have = Math.min(LevelUpCompat.getLevel(this.mc.player), t.count);
                  int color = this.progressTextColor(have >= t.count);
                  this.renderScaledItem(gg, new ItemStack(Items.EXPERIENCE_BOTTLE), x + 4, curY[0]);
                  this.drawScaledString(
                     gg, Component.translatable("ui.boundless.questbook.levelup_level_progress", new Object[]{have, t.count}), x + 24, curY[0] + 4, color
                  );
                  curY[0] += this.scaledRowHeight();
               } else if (t.isFieldInput()) {
                  this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.input"), x + 4, curY[0], Config.submitTextColor());
                  curY[0] += this.scaledLineHeight() + 2;
                  String key = this.quest.id + ":field:" + t.id;
                  EditBox box = this.inputBoxes.computeIfAbsent(key, ignored -> this.createInputBox());
                  if (!box.isFocused()) {
                     box.setValue(QuestTracker.getFieldInputProgress(this.mc.player, key));
                  }

                  box.setHint(Component.literal(t.hint == null ? "" : t.hint));
                  box.setPosition(x + 4, curY[0]);
                  box.setWidth(w - 8);
                  box.visible = true;
                  box.active = true;
                  boolean ready = QuestTracker.isReady(this.quest, this.mc.player);
                  int borderColor = ready ? -11163051 : -7434610;
                  gg.fill(box.getX() - 1, box.getY() - 1, box.getX() + box.getWidth() + 1, box.getY(), borderColor);
                  gg.fill(box.getX() - 1, box.getY() + box.getHeight(), box.getX() + box.getWidth() + 1, box.getY() + box.getHeight() + 1, borderColor);
                  gg.fill(box.getX() - 1, box.getY() - 1, box.getX(), box.getY() + box.getHeight() + 1, borderColor);
                  gg.fill(box.getX() + box.getWidth(), box.getY() - 1, box.getX() + box.getWidth() + 1, box.getY() + box.getHeight() + 1, borderColor);
                  box.extractRenderState(gg, mouseX, mouseY, partialTick);
                  curY[0] += box.getHeight() + 4;
               } else if (isItemLike) {
                  if (isSubmitTarget) {
                     if (!printedSubmitHeader) {
                        this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.submit"), x + 4, curY[0], Config.submitTextColor());
                        curY[0] += this.scaledLineHeight() + 2;
                        printedSubmitHeader = true;
                     }
                  } else if (!printedCollectHeader) {
                     this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.collect"), x + 4, curY[0], Config.collectTextColor());
                     curY[0] += this.scaledLineHeight() + 2;
                     printedCollectHeader = true;
                  }

                  String raw = this.cycledAcceptedId(t);
                  QuestItemSpec spec = QuestItemSpec.parse(raw);
                  boolean isTagSyntax = spec.tag;
                  String key = spec.id;
                  Identifier rl = safeParse(key);
                  if (rl == null) {
                     this.drawScaledString(
                        gg, Component.translatable("ui.boundless.questbook.invalid_item_target"), x + 4, curY[0] + 4, Config.incompleteTextColor()
                     );
                     curY[0] += this.scaledRowHeight();
                  } else {
                     Item direct = spec.item();
                     boolean treatAsTag = isTagSyntax || direct == null;
                     int need = t.count;
                     int found = QuestTracker.getAcceptedItemCountInInventory(t, this.mc.player);
                     int permFound = QuestTracker.getTrackedItemProgress(this.quest, t, this.mc.player);
                     int shownCount = Math.min(permFound, need);
                     boolean ready = shownCount >= need;
                     int color = this.progressTextColor(ready);
                     int px = x + 4;
                     Item iconItem;
                     if (treatAsTag) {
                        List<Item> tagItems = this.resolveTagItems(rl);
                        iconItem = tagItems.isEmpty()
                           ? null
                           : tagItems.get((int)((this.mc.level != null ? this.mc.level.getGameTime() : 0L) / 20L % tagItems.size()));
                     } else {
                        iconItem = direct;
                     }

                     if (iconItem != null) {
                        ItemStack st = new ItemStack(iconItem);
                        this.renderScaledItem(gg, st, px, curY[0]);
                        this.itemRegions.add(new QuestDetailsPanel.ItemClickRegion(px, curY[0], 16, 16, st.copy(), true, true));
                        if (mouseX >= px && mouseX <= px + 16 && mouseY >= curY[0] && mouseY <= curY[0] + 16) {
                           hoveredTooltips.addAll(this.acceptedEntriesTooltip(t));
                        }

                        px += 20;
                     }

                     this.drawScaledString(gg, shownCount + "/" + need, px, curY[0] + 4, color);
                     curY[0] += this.scaledRowHeight();
                  }
               } else if (t.isEntity()) {
                  if (!printedKillHeader) {
                     this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.kill"), x + 4, curY[0], Config.killTextColor());
                     curY[0] += this.scaledLineHeight() + 2;
                     printedKillHeader = true;
                  }

                  Identifier rl = safeParse(this.cycledAcceptedId(t));
                  if (rl == null) {
                     this.drawScaledString(
                        gg, Component.translatable("ui.boundless.questbook.invalid_entity_target"), x + 4, curY[0] + 4, Config.incompleteTextColor()
                     );
                     curY[0] += this.scaledRowHeight();
                  } else {
                     EntityType<?> et = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
                     if (et == null) {
                        rl.toString();
                     } else {
                        et.getDescription().getString();
                     }

                     int rawKills = QuestTracker.getAcceptedKillCount(t, this.mc.player);
                     int have = Math.min(rawKills, t.count);
                     int color = this.progressTextColor(have >= t.count);
                     Item iconItem;
                     if (et != null) {
                        Identifier eggRl = Identifier.fromNamespaceAndPath(rl.getNamespace(), rl.getPath() + "_spawn_egg");
                        iconItem = BuiltInRegistries.ITEM.getOptional(eggRl).orElse(Items.DIAMOND_SWORD);
                     } else {
                        iconItem = Items.DIAMOND_SWORD;
                     }

                     ItemStack icon = new ItemStack(iconItem);
                     this.renderScaledItem(gg, icon, x + 4, curY[0]);
                     if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.addAll(this.acceptedEntriesTooltip(t));
                     }

                     this.drawScaledString(gg, have + "/" + t.count, x + 24, curY[0] + 4, color);
                     curY[0] += this.scaledRowHeight();
                  }
               } else if (t.isEffect()) {
                  this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.have_effect"), x + 4, curY[0], Config.effectTextColor());
                  curY[0] += this.scaledLineHeight() + 2;
                  Identifier rl = safeParse(t.id);
                  if (rl == null) {
                     this.drawScaledString(
                        gg, Component.translatable("ui.boundless.questbook.invalid_effect_target"), x + 4, curY[0] + 4, Config.incompleteTextColor()
                     );
                     curY[0] += this.scaledRowHeight();
                  } else {
                     MobEffect eff = (MobEffect)BuiltInRegistries.MOB_EFFECT.getOptional(rl).orElse(null);
                     String eName = eff == null ? rl.toString() : Component.translatable(eff.getDescriptionId()).getString();
                     boolean has = QuestTracker.hasEffect(this.mc.player, t.id);
                     int color = this.progressTextColor(has);
                     QuestEditorItemIcons.renderEffectPickerIcon(gg, QuestEditorItemIcons.effectIconStack(t.id), x + 4, curY[0]);
                     this.drawScaledString(gg, eName, x + 26, curY[0] + 6, color);
                     if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.add(Component.literal(eName));
                     }

                     curY[0] += this.scaledRowHeight();
                  }
               } else if (t.isAdvancement()) {
                  this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.achieve"), x + 4, curY[0], Config.achieveTextColor());
                  curY[0] += this.scaledLineHeight() + 2;
                  Identifier rl = safeParse(t.id);
                  if (rl == null) {
                     this.drawScaledString(
                        gg, Component.translatable("ui.boundless.questbook.invalid_advancement_target"), x + 4, curY[0] + 4, Config.incompleteTextColor()
                     );
                     curY[0] += this.scaledRowHeight();
                  } else {
                     ItemStack icon = new ItemStack(Items.MOJANG_BANNER_PATTERN);
                     String advName = rl.toString();
                     AdvancementHolder holder = null;
                     if (this.mc.getConnection() != null) {
                        holder = this.mc.getConnection().getAdvancements().get(rl);
                     }

                     if (holder == null && this.mc.hasSingleplayerServer()) {
                        IntegratedServer server = this.mc.getSingleplayerServer();
                        if (server != null) {
                           holder = server.getAdvancements().get(rl);
                        }
                     }

                     if (holder != null) {
                        Optional<DisplayInfo> displayOpt = holder.value().display();
                        if (displayOpt.isPresent()) {
                           DisplayInfo di = displayOpt.get();
                           advName = di.title().getString();
                           icon = di.icon().create();
                        }
                     }

                     boolean done = QuestTracker.hasAdvancement(this.mc.player, t.id);
                     int color = this.progressTextColor(done);
                     this.renderScaledItem(gg, icon, x + 4, curY[0]);
                     this.drawScaledString(gg, advName, x + 26, curY[0] + 6, color);
                     if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                        hoveredTooltips.add(Component.literal(advName));
                     }

                     curY[0] += this.scaledRowHeight();
                  }
               } else if (t.isObserve()) {
                  this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.observe"), x + 4, curY[0], Config.observeTextColor());
                  curY[0] += this.scaledLineHeight() + 2;
                  boolean done = QuestTracker.isTargetSatisfied(this.quest, t, this.mc.player);
                  int color = this.progressTextColor(done);
                  this.renderScaledItem(gg, new ItemStack(Items.SPYGLASS), x + 4, curY[0]);
                  String name = this.objectiveDisplayName(t);
                  this.drawScaledString(gg, name, x + 24, curY[0] + 4, color);
                  if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                     hoveredTooltips.add(Component.literal(name));
                  }

                  curY[0] += this.scaledRowHeight();
               } else if (t.isBiome()) {
                  this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.biome"), x + 4, curY[0], Config.biomeTextColor());
                  curY[0] += this.scaledLineHeight() + 2;
                  boolean done = QuestTracker.isTargetSatisfied(this.quest, t, this.mc.player);
                  int color = this.progressTextColor(done);
                  this.renderScaledItem(gg, new ItemStack(Items.GRASS_BLOCK), x + 4, curY[0]);
                  String biomeName = this.objectiveDisplayName(t);
                  this.drawScaledString(gg, biomeName, x + 24, curY[0] + 4, color);
                  if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                     hoveredTooltips.add(Component.literal(t.id));
                  }

                  curY[0] += this.scaledRowHeight();
               } else if (t.isDimension()) {
                  this.drawScaledString(gg, Component.translatable("ui.boundless.questbook.dimension"), x + 4, curY[0], Config.dimensionTextColor());
                  curY[0] += this.scaledLineHeight() + 2;
                  boolean done = QuestTracker.isTargetSatisfied(this.quest, t, this.mc.player);
                  int color = this.progressTextColor(done);
                  this.renderScaledItem(gg, new ItemStack(Items.ENDER_PEARL), x + 4, curY[0]);
                  String dimensionName = this.objectiveDisplayName(t);
                  this.drawScaledString(gg, dimensionName, x + 24, curY[0] + 4, color);
                  if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= curY[0] && mouseY <= curY[0] + 18) {
                     hoveredTooltips.add(Component.literal(t.id));
                  }

                  curY[0] += this.scaledRowHeight();
               }
            }

            curY[0] += 2;
         }

         int lootCommandCount = cache.lootCommandCount;
         boolean hasItemRewards = this.quest.rewards != null && this.quest.rewards.items != null && !this.quest.rewards.items.isEmpty();
         boolean hasCommandRewards = this.quest.rewards != null && this.quest.rewards.hasCommands() && this.quest.rewards.commands.size() > lootCommandCount;
         boolean hasFunctionRewards = this.quest.rewards != null && this.quest.rewards.hasFunctions();
         boolean hasLootTableRewards = this.quest.rewards != null && this.quest.rewards.hasLootTables() || lootCommandCount > 0;
         boolean hasAdvancementRewards = this.quest.rewards != null && this.quest.rewards.hasAdvancements();
         boolean hasToastRewards = this.quest.rewards != null && this.quest.rewards.hasToasts();
         boolean hasExpReward = this.quest.rewards != null && this.quest.rewards.hasExp();
         List<QuestData.Category> unlockedCategories = cache.unlockedCategories;
         boolean hasCategoryUnlocks = !unlockedCategories.isEmpty();
         boolean hasAnyReward = hasItemRewards
            || hasCommandRewards
            || hasFunctionRewards
            || hasLootTableRewards
            || hasAdvancementRewards
            || hasToastRewards
            || hasExpReward
            || hasCategoryUnlocks;

         for (QuestDetailsPanel.ItemClickRegion region : this.itemRegions) {
            if (!region.customTooltip && region.contains(mouseX, mouseY) && region.stack != null && !region.stack.isEmpty()) {
               hoveredTooltips.add(region.stack.getHoverName());
               break;
            }
         }

         if (!hasAnyReward) {
            gg.disableScissor();
            if (!hoveredTooltips.isEmpty()) {
               QuestEditorTooltips.renderComponents(gg, this.mc.font, hoveredTooltips, mouseX, mouseY);
            }

            this.updateBottomButtons();
         } else {
            Component rewardLabel = Component.translatable("ui.boundless.questbook.reward");
            this.drawScaledWordWrap(gg, rewardLabel, x + 4, curY[0], w - 8, Config.rewardTextColor());
            curY[0] += this.scaledWrappedHeight(rewardLabel, w - 8) + 4;
            if (hasItemRewards) {
               for (QuestData.RewardEntry re : this.quest.rewards.items) {
                  String rewardId = this.cycledAcceptedRewardId(re);
                  if (rewardId.isBlank()) {
                     rewardId = re.item;
                  }

                  QuestItemSpec rewardSpec = QuestItemSpec.parse(rewardId);
                  Item item = resolveItem(rewardSpec.id);
                  int lineY = curY[0];
                  if (item != null) {
                     ItemStack st = new ItemStack(item, Math.max(1, re.count));
                     this.renderScaledItem(gg, st, x + 4, lineY);
                     this.itemRegions.add(new QuestDetailsPanel.ItemClickRegion(x + 4, lineY, 16, 16, st.copy(), false));
                     this.drawScaledString(gg, "x" + st.getCount(), x + 24, lineY + 6, Config.rewardTextColor());
                     if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                        if (re.acceptedItemsOrLegacy().size() > 1) {
                           hoveredTooltips.addAll(this.acceptedRewardEntriesTooltip(re));
                        } else {
                           hoveredTooltips.add(st.getHoverName());
                        }
                     }
                  } else {
                     this.drawScaledWordWrap(
                        gg, Component.literal("- " + rewardId + " x" + Math.max(1, re.count)), x + 4, lineY, w - 8, Config.rewardTextColor()
                     );
                  }

                  curY[0] += this.scaledRowHeight();
               }
            }

            if (hasCommandRewards) {
               for (QuestData.CommandReward cr : this.quest.rewards.commands) {
                  String lootTableId = this.lootTableIdFromCommand(cr.command);
                  if (lootTableId.isBlank()) {
                     int lineY = curY[0];
                     ItemStack icon = new ItemStack(Items.COMMAND_BLOCK);
                     if (cr.icon != null && !cr.icon.isBlank()) {
                        Item it = resolveItem(cr.icon);
                        if (it != null) {
                           icon = new ItemStack(it);
                        }
                     }

                     String display = cr.title != null && !cr.title.isBlank() ? cr.title : cr.command;
                     Component displayComponent = Component.literal(display);
                     this.renderScaledItem(gg, icon, x + 4, lineY);
                     this.drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, Config.rewardTextColor());
                     if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                        hoveredTooltips.add(Component.literal(cr.command));
                     }

                     curY[0] += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(displayComponent, w - 30) + 8);
                  }
               }
            }

            if (hasFunctionRewards) {
               for (QuestData.FunctionReward fr : this.quest.rewards.functions) {
                  int lineY = curY[0];
                  ItemStack icon = new ItemStack(Items.KNOWLEDGE_BOOK);
                  if (fr.icon != null && !fr.icon.isBlank()) {
                     Item it = resolveItem(fr.icon);
                     if (it != null) {
                        icon = new ItemStack(it);
                     }
                  }

                  String display = fr.title != null && !fr.title.isBlank() ? fr.title : fr.function;
                  Component displayComponent = Component.literal(display);
                  this.renderScaledItem(gg, icon, x + 4, lineY);
                  this.drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, Config.rewardTextColor());
                  if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                     hoveredTooltips.add(Component.literal(fr.function));
                  }

                  curY[0] += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(displayComponent, w - 30) + 8);
               }
            }

            if (hasLootTableRewards) {
               if (this.quest.rewards != null && this.quest.rewards.commands != null) {
                  for (QuestData.CommandReward cr : this.quest.rewards.commands) {
                     String lootTableId = this.lootTableIdFromCommand(cr.command);
                     if (!lootTableId.isBlank()) {
                        int lineY = curY[0];
                        ItemStack icon = this.lootTableIcon(lootTableId);
                        String pretty = this.prettyLootTableName(lootTableId);
                        String display = Component.translatable("ui.boundless.questbook.loot_table", new Object[]{pretty}).getString();
                        Component displayComponent = Component.literal(display);
                        this.renderScaledItem(gg, icon, x + 4, lineY);
                        this.drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, Config.rewardTextColor());
                        if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                           hoveredTooltips.add(Component.literal(pretty));
                        }

                        curY[0] += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(displayComponent, w - 30) + 8);
                     }
                  }
               }

               for (QuestData.LootTableReward lr : this.quest.rewards.lootTables) {
                  int lineY = curY[0];
                  ItemStack icon = this.lootTableIcon(lr.lootTable);
                  if (lr.icon != null && !lr.icon.isBlank()) {
                     Item it = resolveItem(lr.icon);
                     if (it != null) {
                        icon = new ItemStack(it);
                     }
                  }

                  String pretty = lr.title != null && !lr.title.isBlank() ? lr.title : this.prettyLootTableName(lr.lootTable);
                  String display = Component.translatable("ui.boundless.questbook.loot_table", new Object[]{pretty}).getString();
                  Component displayComponent = Component.literal(display);
                  this.renderScaledItem(gg, icon, x + 4, lineY);
                  this.drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, Config.rewardTextColor());
                  if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                     hoveredTooltips.add(Component.literal(pretty));
                  }

                  curY[0] += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(displayComponent, w - 30) + 8);
               }
            }

            if (hasAdvancementRewards) {
               for (QuestData.AdvancementReward ar : this.quest.rewards.advancements) {
                  if (ar != null && ar.advancement != null && !ar.advancement.isBlank()) {
                     int lineY = curY[0];
                     Component displayComponent = Component.literal(ar.advancement);
                     this.renderScaledItem(gg, new ItemStack(Items.MOJANG_BANNER_PATTERN), x + 4, lineY);
                     this.drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, Config.rewardTextColor());
                     if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                        hoveredTooltips.add(displayComponent);
                     }

                     curY[0] += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(displayComponent, w - 30) + 8);
                  }
               }
            }

            if (hasToastRewards) {
               for (QuestData.ToastReward tr : this.quest.rewards.toasts) {
                  if (tr != null) {
                     int lineY = curY[0];
                     Item iconItem = tr.icon != null && !tr.icon.isBlank() ? resolveItem(tr.icon) : Items.PAPER;
                     if (iconItem == null) {
                        iconItem = Items.PAPER;
                     }

                     String display = (tr.title == null ? "" : tr.title) + (tr.description != null && !tr.description.isBlank() ? " - " + tr.description : "");
                     Component displayComponent = Component.literal(display.trim());
                     this.renderScaledItem(gg, new ItemStack(iconItem), x + 4, lineY);
                     this.drawScaledWordWrap(gg, displayComponent, x + 24, lineY + 4, w - 30, Config.rewardTextColor());
                     if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                        hoveredTooltips.add(displayComponent);
                     }

                     curY[0] += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(displayComponent, w - 30) + 8);
                  }
               }
            }

            if (hasExpReward) {
               int lineY = curY[0];
               this.renderScaledItem(gg, new ItemStack(Items.EXPERIENCE_BOTTLE), x + 4, lineY);

               String txt = switch (this.quest.rewards.expType) {
                  case "levels" -> Component.translatable("ui.boundless.questbook.levels_amount", new Object[]{this.quest.rewards.expAmount}).getString();
                  case "levelup" -> Component.translatable("ui.boundless.questbook.levelup_xp_amount", new Object[]{this.quest.rewards.expAmount}).getString();
                  case "levelup_levels" -> Component.translatable("ui.boundless.questbook.levelup_levels_amount", new Object[]{this.quest.rewards.expAmount})
                     .getString();
                  default -> Component.translatable("ui.boundless.questbook.xp_amount", new Object[]{this.quest.rewards.expAmount}).getString();
               };
               this.drawScaledString(gg, txt, x + 24, lineY + 6, Config.rewardTextColor());
               if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                  hoveredTooltips.add(Component.literal(txt));
               }

               curY[0] += this.scaledRowHeight();
            }

            if (hasCategoryUnlocks) {
               for (QuestData.Category category : unlockedCategories) {
                  int lineY = curY[0];
                  String categoryName = category.name != null && !category.name.isBlank() ? category.name : category.id;
                  Component unlocksLabel = Component.translatable("ui.boundless.questbook.unlocks_category", new Object[]{categoryName});
                  this.renderCategoryIcon(gg, category, x + 4, lineY);
                  this.drawScaledWordWrap(gg, unlocksLabel, x + 24, lineY + 4, w - 30, Config.unlockTextColor());
                  if (mouseX >= x + 4 && mouseX <= x + 20 && mouseY >= lineY && mouseY <= lineY + 16) {
                     hoveredTooltips.add(Component.literal(categoryName));
                  }

                  curY[0] += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(unlocksLabel, w - 30) + 8);
               }
            }

            curY[0] += 2;
            gg.disableScissor();
            if (!hoveredTooltips.isEmpty()) {
               QuestEditorTooltips.renderComponents(gg, this.mc.font, hoveredTooltips, mouseX, mouseY);
            }

            this.updateBottomButtons();
         }
      }
   }

   private void renderDescriptionHeader(
      GuiGraphicsExtractor gg,
      int x,
      int headerY,
      int panelWidth,
      int mouseX,
      int mouseY,
      float partialTick,
      List<Component> hoveredTooltips
   ) {
      this.renderQuestIcon(gg, this.quest.icon, x + 4, headerY + 2);
      int nameWidth = panelWidth - 32 - 18;
      this.drawEmojiAwareHeaderTitle(gg, this.quest.name, x + 26, headerY + 6, nameWidth);
      boolean showScrollButton = Config.enableQuestScrolls() && QuestTracker.canCreateScroll(this.quest, this.mc.player);
      boolean pinningEnabled = !Config.disableQuestPinning() && !showScrollButton;
      boolean quickEditEnabled = this.canQuickEdit();
      int actionX = x + panelWidth - this.pin.getWidth() - 5;
      int actionY = headerY + 4;
      this.pin.setPosition(actionX, actionY);
      this.scroll.setPosition(actionX, actionY);
      this.edit.setPosition(actionX - this.edit.getWidth() - 2, actionY);
      this.pin.visible = pinningEnabled;
      this.pin.active = pinningEnabled;
      if (pinningEnabled) {
         this.pin.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      this.scroll.visible = showScrollButton;
      this.scroll.active = showScrollButton;
      if (showScrollButton) {
         this.scroll.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      this.edit.visible = quickEditEnabled;
      this.edit.active = quickEditEnabled;
      if (quickEditEnabled) {
         this.edit.extractRenderState(gg, mouseX, mouseY, partialTick);
         if (this.edit.isMouseOver(mouseX, mouseY)) {
            hoveredTooltips.add(Component.literal("Edit quest"));
         }
      }
   }

   private void updateBottomButtons() {
      if (this.quest != null && this.mc.player != null) {
         boolean depsMet = QuestTracker.dependenciesMet(this.quest, this.mc.player);
         QuestTracker.Status status = QuestTracker.getStatus(this.quest, this.mc.player);
         boolean canRepeat = QuestTracker.canRestartRepeatable(this.quest, this.mc.player);
         boolean red = status == QuestTracker.Status.REDEEMED;
         boolean rej = status == QuestTracker.Status.REJECTED;
         boolean done = red || rej;
         boolean canAcknowledge = depsMet && !done && QuestTracker.canAcknowledge(this.quest, this.mc.player);
         boolean ready = !done && QuestTracker.isRedeemable(this.quest, this.mc.player);
         boolean canUndoReject = rej && this.quest.optional;
         this.complete.setUndoReject(canUndoReject);
         this.complete
            .setMessage(
               canUndoReject
                  ? Component.translatable("ui.boundless.questbook.undo_reject")
                  : (
                     canAcknowledge
                        ? Component.literal(this.pendingCheckLabel())
                        : Component.translatable(canRepeat ? "ui.boundless.questbook.repeat" : "quest.boundless.complete")
                  )
            );
         this.complete.active = canUndoReject || canRepeat || canAcknowledge || ready;
         this.complete.visible = canUndoReject || !rej && (canRepeat || !red);
         this.reject.setOptionalAllowed(this.quest.optional);
         this.reject.active = Config.enableQuestRejecting() && !done && !canRepeat && this.quest.optional;
         this.reject.visible = this.reject.active;
         if (!this.reject.active || !this.reject.visible) {
            this.reject.resetConfirmState();
         }

         this.back.visible = !this.hideBackButton;
         this.back.active = !this.hideBackButton;
         this.layoutBottomButtons();
      }
   }

   private void layoutBottomButtons() {
      int buttonY = this.getY() + this.height - this.complete.getHeight() - 2;
      int left = this.getX() + 2;
      int right = this.getX() + this.width - 2;
      this.back.setPosition(left, buttonY);
      if (this.back.visible) {
         left += this.back.getWidth() + 2;
      }

      int available = Math.max(1, right - left);
      if (this.reject.visible) {
         int gap = 2;
         int rejectWidth = 24;
         int completeWidth = Math.max(1, available - gap - rejectWidth);
         this.complete.setWidth(completeWidth);
         this.reject.setWidth(rejectWidth);
         this.complete.setPosition(left, buttonY);
         this.reject.setPosition(left + completeWidth + gap, buttonY);
      } else {
         this.complete.setWidth(available);
         this.complete.setPosition(left, buttonY);
         this.reject.setPosition(right - this.reject.getWidth(), buttonY);
      }
   }

   private int measureContentHeight(int panelWidth) {
      if (this.quest == null) {
         return 0;
      }

      QuestDetailsPanel.LayoutCache cache = this.getLayoutCache(panelWidth);
      return cache.measuredContentHeight;
   }

   private QuestDetailsPanel.LayoutCache getLayoutCache(int panelWidth) {
      if (this.quest == null) {
         return QuestDetailsPanel.LayoutCache.empty();
      }

      QuestDetailsPanel.LayoutCacheKey key = new QuestDetailsPanel.LayoutCacheKey(
         System.identityHashCode(this.quest),
         panelWidth,
         this.descExpanded,
         Float.floatToIntBits(this.textScale()),
         Config.enableDescriptionReadMore(),
         Config.descriptionTextColor(),
         Config.enableDescriptionColors(),
         Config.enableDescriptionTextWrapping(),
         Config.descriptionTextAlignment()
      );
      if (key.equals(this.layoutCache.key)) {
         return this.layoutCache;
      }

      String shownDescription = this.shownDescriptionText();
      List<QuestDetailsPanel.DescriptionLine> descriptionLines = shownDescription.isBlank()
         ? List.of()
         : Collections.unmodifiableList(
            this.buildDescriptionLines(shownDescription, panelWidth - 8, Config.descriptionTextColor(), Config.enableDescriptionColors())
         );
      int descriptionHeight = descriptionLines.isEmpty() ? 0 : Math.max(1, Math.round(descriptionLines.size() * 9 * this.textScale()));
      List<QuestData.Category> unlockedCategories = Collections.unmodifiableList(this.computeUnlockedCategoriesForQuest());
      int lootCommandCount = this.computeCommandLootRewardCount();
      int w = panelWidth;
      int y = 0;
      if (!shownDescription.isBlank()) {
         boolean needsMore = Config.enableDescriptionReadMore() && this.quest.description.length() > 180;
         int wrapH = descriptionHeight;
         if (needsMore) {
            y += wrapH + this.scaledLineHeight() + 6;
         } else {
            y += wrapH + 8;
         }
      }

      if (this.quest.media != null && !this.quest.media.isBlank()) {
         int mediaHeight = QuestMediaRenderer.preferredHeight(this.quest.media, w - 8);
         y += mediaHeight + (mediaHeight > 0 ? 8 : 0);
      }

      if (!this.quest.dependencies.isEmpty()) {
         y += this.scaledWrappedHeight(Component.translatable("ui.boundless.questbook.requires"), w - 8) + 2;
         y += this.quest.dependencies.size() * this.scaledRowHeight() + 2;
      }

      if (this.quest.completion != null && !this.quest.completion.targets.isEmpty()) {
         boolean printedCollectHeader = false;
         boolean printedSubmitHeader = false;
         boolean printedKillHeader = false;

         for (QuestData.Target target : this.quest.completion.targets) {
            if (target != null) {
               if (!target.isXp() && !target.isLevelUpLevel() && !target.isSubmit() && !target.isFieldInput()) {
                  if (target.isItem()) {
                     if (!printedCollectHeader) {
                        y += this.scaledLineHeight() + 2;
                        printedCollectHeader = true;
                     }
                  } else if (target.isEntity()) {
                     if (!printedKillHeader) {
                        y += this.scaledLineHeight() + 2;
                        printedKillHeader = true;
                     }
                  } else if (target.isEffect() || target.isAdvancement() || target.isObserve() || target.isBiome() || target.isDimension()) {
                     y += this.scaledLineHeight() + 2;
                  }
               } else if (!printedSubmitHeader) {
                  y += this.scaledLineHeight() + 2;
                  printedSubmitHeader = true;
               }

               if (!target.isCheck()) {
                  if (target.isFieldInput()) {
                     y += 24;
                  } else {
                     y += this.scaledRowHeight();
                  }
               }
            }
         }

         y += 2;
      }

      boolean hasItemRewards = this.quest.rewards != null && this.quest.rewards.items != null && !this.quest.rewards.items.isEmpty();
      boolean hasCommandRewards = this.quest.rewards != null && this.quest.rewards.hasCommands() && this.quest.rewards.commands.size() > lootCommandCount;
      boolean hasFunctionRewards = this.quest.rewards != null && this.quest.rewards.hasFunctions();
      boolean hasLootTableRewards = this.quest.rewards != null && this.quest.rewards.hasLootTables() || lootCommandCount > 0;
      boolean hasAdvancementRewards = this.quest.rewards != null && this.quest.rewards.hasAdvancements();
      boolean hasToastRewards = this.quest.rewards != null && this.quest.rewards.hasToasts();
      boolean hasExpReward = this.quest.rewards != null && this.quest.rewards.hasExp();
      if (hasItemRewards
         || hasCommandRewards
         || hasFunctionRewards
         || hasLootTableRewards
         || hasAdvancementRewards
         || hasToastRewards
         || hasExpReward
         || !unlockedCategories.isEmpty()) {
         y += this.scaledWrappedHeight(Component.translatable("ui.boundless.questbook.reward"), w - 8) + 4;
         if (hasItemRewards) {
            y += this.quest.rewards.items.size() * this.scaledRowHeight();
         }

         if (hasCommandRewards) {
            for (QuestData.CommandReward cr : this.quest.rewards.commands) {
               if (this.lootTableIdFromCommand(cr.command).isBlank()) {
                  String display = cr.title != null && !cr.title.isBlank() ? cr.title : cr.command;
                  y += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(Component.literal(display), w - 30) + 8);
               }
            }
         }

         if (hasFunctionRewards) {
            for (QuestData.FunctionReward fr : this.quest.rewards.functions) {
               String display = fr.title != null && !fr.title.isBlank() ? fr.title : fr.function;
               y += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(Component.literal(display), w - 30) + 8);
            }
         }

         if (hasLootTableRewards) {
            if (this.quest.rewards.commands != null) {
               for (QuestData.CommandReward cr : this.quest.rewards.commands) {
                  String lootTableId = this.lootTableIdFromCommand(cr.command);
                  if (!lootTableId.isBlank()) {
                     String pretty = this.prettyLootTableName(lootTableId);
                     String display = Component.translatable("ui.boundless.questbook.loot_table", new Object[]{pretty}).getString();
                     y += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(Component.literal(display), w - 30) + 8);
                  }
               }
            }

            for (QuestData.LootTableReward lr : this.quest.rewards.lootTables) {
               String pretty = lr.title != null && !lr.title.isBlank() ? lr.title : this.prettyLootTableName(lr.lootTable);
               String display = Component.translatable("ui.boundless.questbook.loot_table", new Object[]{pretty}).getString();
               y += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(Component.literal(display), w - 30) + 8);
            }
         }

         if (hasAdvancementRewards) {
            for (QuestData.AdvancementReward ar : this.quest.rewards.advancements) {
               y += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(Component.literal(ar.advancement), w - 30) + 8);
            }
         }

         if (hasToastRewards) {
            for (QuestData.ToastReward tr : this.quest.rewards.toasts) {
               String display = (tr.title == null ? "" : tr.title) + (tr.description != null && !tr.description.isBlank() ? " - " + tr.description : "");
               y += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(Component.literal(display.trim()), w - 30) + 8);
            }
         }

         if (hasExpReward) {
            y += this.scaledRowHeight();
         }

         for (QuestData.Category category : unlockedCategories) {
            String categoryName = category.name != null && !category.name.isBlank() ? category.name : category.id;
            Component unlocksLabel = Component.translatable("ui.boundless.questbook.unlocks_category", new Object[]{categoryName});
            y += Math.max(this.scaledRowHeight(), this.scaledWrappedHeight(unlocksLabel, w - 30) + 8);
         }

         y += 2;
      }

      this.layoutCache = new QuestDetailsPanel.LayoutCache(key, shownDescription, descriptionLines, descriptionHeight, unlockedCategories, lootCommandCount, y);
      return this.layoutCache;
   }

   private void invalidateLayoutCache() {
      this.layoutCache = QuestDetailsPanel.LayoutCache.empty();
   }

   private String shownDescriptionText() {
      if (this.quest != null && !this.quest.description.isBlank()) {
         String full = this.quest.description;
         boolean needsMore = Config.enableDescriptionReadMore() && full.length() > 180;
         if (needsMore && !this.descExpanded) {
            int cut = full.lastIndexOf(" ", 180);
            if (cut < 0) {
               cut = 180;
            }

            return full.substring(0, cut) + "...";
         } else {
            return full;
         }
      } else {
         return "";
      }
   }

   private List<QuestData.Category> computeUnlockedCategoriesForQuest() {
      List<QuestData.Category> unlocked = new ArrayList<>();
      if (this.quest != null && this.quest.id != null && !this.quest.id.isBlank()) {
         for (QuestData.Category category : QuestData.categoriesOrdered()) {
            if (category != null
               && category.id != null
               && !category.id.isBlank()
               && !"all".equalsIgnoreCase(category.id)
               && this.quest.id.equals(category.dependency)) {
               unlocked.add(category);
            }
         }

         return unlocked;
      } else {
         return unlocked;
      }
   }

   private int wrappedHeight(Component component, int maxWidth) {
      return component != null && maxWidth > 0 ? this.mc.font.split(component, maxWidth).size() * 9 : 0;
   }

   private float textScale() {
      return Config.questTextScale();
   }

   private int scaledLineHeight() {
      return Math.max(1, Math.round(9.0F * this.textScale()));
   }

   private int scaledRowHeight() {
      return Math.max(22, this.scaledLineHeight() + 10);
   }

   private int scaledWrapWidth(int physicalWidth) {
      float scale = this.textScale();
      return Math.max(1, (int)Math.floor(physicalWidth / scale));
   }

   private int scaledWrappedHeight(Component component, int physicalWidth) {
      if (component != null && physicalWidth > 0) {
         int wrapWidth = this.scaledWrapWidth(physicalWidth);
         return Math.max(1, Math.round(this.mc.font.split(component, wrapWidth).size() * 9 * this.textScale()));
      } else {
         return 0;
      }
   }

   private int scaledTextWidth(String text) {
      return text != null && !text.isEmpty() ? Math.round(this.mc.font.width(text) * this.textScale()) : 0;
   }

   private void drawScaledString(GuiGraphicsExtractor gg, Component text, int x, int y, int color) {
      if (text != null) {
         float scale = this.textScale();
         gg.pose().pushMatrix();
         gg.pose().scale(scale, scale);
         float inv = 1.0F / scale;
         gg.text(this.mc.font, text, (int)(x * inv), (int)(y * inv), QuestTextFormatting.opaque(color), false);
         gg.pose().popMatrix();
      }
   }

   private void drawScaledString(GuiGraphicsExtractor gg, String text, int x, int y, int color) {
      if (text != null && !text.isEmpty()) {
         float scale = this.textScale();
         gg.pose().pushMatrix();
         gg.pose().scale(scale, scale);
         float inv = 1.0F / scale;
         gg.text(this.mc.font, text, (int)(x * inv), (int)(y * inv), QuestTextFormatting.opaque(color), false);
         gg.pose().popMatrix();
      }
   }

   private void drawScaledWordWrap(GuiGraphicsExtractor gg, Component text, int x, int y, int physicalWidth, int color) {
      if (text != null && physicalWidth > 0) {
         float scale = this.textScale();
         gg.pose().pushMatrix();
         gg.pose().scale(scale, scale);
         float inv = 1.0F / scale;
         gg.textWithWordWrap(this.mc.font, text, (int)(x * inv), (int)(y * inv), this.scaledWrapWidth(physicalWidth), QuestTextFormatting.opaque(color));
         gg.pose().popMatrix();
      }
   }

   private void drawEmojiAwareHeaderTitle(GuiGraphicsExtractor gg, String title, int x, int y, int physicalWidth) {
      List<QuestDetailsPanel.StyledDescriptionChar> chars = this.parseDescriptionChars(
         title, GuiTextColors.color("descriptionTitleColor", Config.descriptionTitleColor())
      );
      int titleWidth = this.descriptionLineWidth(chars);
      float scale = this.textScale();
      if (titleWidth > 0) {
         scale = Math.max(0.5F, Math.min(scale, (float)physicalWidth / titleWidth));
      }

      gg.pose().pushMatrix();
      gg.pose().scale(scale, scale);
      float inv = 1.0F / scale;
      int drawX = (int)(x * inv);
      int drawY = (int)(y * inv);
      int maxX = drawX + (int)(physicalWidth * inv);

      for (QuestDetailsPanel.StyledDescriptionChar ch : chars) {
         int charWidth = this.descriptionCharWidth(ch);
         if (drawX + charWidth > maxX) {
            break;
         }

         if (ch.emoji != null) {
            int emojiSize = QuestEditorEmojis.glyphSize();
            QuestEditorEmojis.render(gg, ch.emoji, drawX, drawY, emojiSize);
         } else {
            gg.text(
               this.mc.font,
               Component.literal(String.valueOf(ch.value))
                  .withStyle(
                     Style.EMPTY
                        .withColor(ch.color)
                        .withBold(ch.bold)
                        .withItalic(ch.italic)
                        .withObfuscated(ch.encrypted)
                        .withUnderlined(ch.underlined)
                        .withStrikethrough(ch.strikethrough)
                  ),
               drawX,
               drawY,
               QuestTextFormatting.opaque(ch.color),
               false
            );
         }

         drawX += charWidth;
      }

      gg.pose().popMatrix();
   }

   private int drawFormattedDescription(
      GuiGraphicsExtractor gg, List<QuestDetailsPanel.DescriptionLine> lines, int x, int y, int physicalWidth, double mouseX, double mouseY
   ) {
      if (physicalWidth <= 0) {
         return 0;
      }

      if (lines.isEmpty()) {
         return this.scaledLineHeight();
      }

      float scale = this.textScale();
      float inv = 1.0F / scale;
      int baseX = (int)(x * inv);
      int baseY = (int)(y * inv);
      int wrapWidth = this.scaledWrapWidth(physicalWidth);
      gg.pose().pushMatrix();
      gg.pose().scale(scale, scale);
      int globalIndex = 0;

      for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
         QuestDetailsPanel.DescriptionLine line = lines.get(lineIndex);
         int drawX = baseX + this.descriptionAlignmentOffset(line, wrapWidth);
         int drawY = baseY + lineIndex * 9;
         int extraSpace = this.descriptionExtraSpacePerGap(line, wrapWidth);
         int remainder = this.descriptionExtraSpaceRemainder(line, wrapWidth);
         int spacesSeen = 0;

         for (QuestDetailsPanel.StyledDescriptionChar ch : line.chars) {
            int color = ch.highlight ? this.highlightColor(ch.color, globalIndex) : ch.color;
            if (ch.emoji != null) {
               int emojiSize = QuestEditorEmojis.glyphSize();
               QuestEditorEmojis.render(gg, ch.emoji, drawX, drawY, emojiSize);
               drawX += emojiSize;
            } else {
               Component component = Component.literal(String.valueOf(ch.value))
                  .withStyle(
                     Style.EMPTY
                        .withColor(color)
                        .withBold(ch.bold)
                        .withItalic(ch.italic)
                        .withObfuscated(ch.encrypted)
                        .withUnderlined(ch.underlined || this.isHoveredDescriptionLink(ch.link, mouseX, mouseY))
                        .withStrikethrough(ch.strikethrough)
                  );
               gg.text(this.mc.font, component, drawX, drawY, QuestTextFormatting.opaque(color), false);
               drawX += this.mc.font.width(component);
            }

            if (ch.value == ' ' && extraSpace > 0) {
               drawX += extraSpace;
               if (spacesSeen < remainder) {
                  drawX++;
               }

               spacesSeen++;
            }

            globalIndex++;
         }
      }

      gg.pose().popMatrix();
      return Math.max(1, Math.round(lines.size() * 9 * scale));
   }

   private List<QuestDetailsPanel.DescriptionLine> buildDescriptionLines(String raw, int physicalWidth, int defaultColor, boolean allowFormatting) {
      List<QuestDetailsPanel.StyledDescriptionChar> chars = allowFormatting
         ? this.parseDescriptionChars(raw, defaultColor)
         : this.parsePlainDescriptionChars(this.stripColorTokens(raw), defaultColor);
      int wrapWidth = this.scaledWrapWidth(physicalWidth);
      boolean wrap = Config.enableDescriptionTextWrapping();
      List<QuestDetailsPanel.DescriptionLine> lines = new ArrayList<>();
      List<QuestDetailsPanel.StyledDescriptionChar> line = new ArrayList<>();
      int lineWidth = 0;

      for (QuestDetailsPanel.StyledDescriptionChar ch : chars) {
         if (ch.value == '\n') {
            lines.add(new QuestDetailsPanel.DescriptionLine(new ArrayList<>(line), lineWidth, false, false));
            line = new ArrayList<>();
            lineWidth = 0;
         } else {
            int charWidth = this.descriptionCharWidth(ch);
            if (wrap && !line.isEmpty() && lineWidth + charWidth > wrapWidth) {
               QuestDetailsPanel.DescriptionWordWrapResult result = this.wrapDescriptionLineAtWord(line, wrapWidth);
               lines.add(new QuestDetailsPanel.DescriptionLine(result.line, this.descriptionLineWidth(result.line), !result.remainder.isEmpty(), false));
               line = new ArrayList<>(result.remainder);
               lineWidth = this.descriptionLineWidth(line);
               if (ch.value == ' ' && line.isEmpty()) {
                  continue;
               }
            } else if (!wrap && !line.isEmpty() && lineWidth + charWidth > wrapWidth) {
               List<QuestDetailsPanel.StyledDescriptionChar> clipped = this.clipDescriptionLineWithHyphen(line, wrapWidth);
               lines.add(new QuestDetailsPanel.DescriptionLine(clipped, this.descriptionLineWidth(clipped), false, true));
               line = new ArrayList<>();
               lineWidth = 0;
            }

            line.add(ch);
            lineWidth += charWidth;
         }
      }

      if (!line.isEmpty() || lines.isEmpty()) {
         lines.add(new QuestDetailsPanel.DescriptionLine(new ArrayList<>(line), lineWidth, false, false));
      }

      return lines;
   }

   private QuestDetailsPanel.DescriptionWordWrapResult wrapDescriptionLineAtWord(List<QuestDetailsPanel.StyledDescriptionChar> line, int wrapWidth) {
      int split = -1;

      for (int i = line.size() - 1; i >= 0; i--) {
         if (line.get(i).value == ' ') {
            split = i;
            break;
         }
      }

      if (split < 0) {
         return new QuestDetailsPanel.DescriptionWordWrapResult(new ArrayList<>(line), List.of());
      }

      List<QuestDetailsPanel.StyledDescriptionChar> head = new ArrayList<>(line.subList(0, split));

      while (!head.isEmpty() && head.get(head.size() - 1).value == ' ') {
         head.remove(head.size() - 1);
      }

      List<QuestDetailsPanel.StyledDescriptionChar> tail = new ArrayList<>(line.subList(split + 1, line.size()));

      while (!tail.isEmpty() && tail.get(0).value == ' ') {
         tail.remove(0);
      }

      return !head.isEmpty() && !tail.isEmpty()
         ? new QuestDetailsPanel.DescriptionWordWrapResult(head, tail)
         : new QuestDetailsPanel.DescriptionWordWrapResult(new ArrayList<>(line), List.of());
   }

   private List<QuestDetailsPanel.StyledDescriptionChar> clipDescriptionLineWithHyphen(List<QuestDetailsPanel.StyledDescriptionChar> line, int wrapWidth) {
      if (line.isEmpty()) {
         return line;
      }

      int hyphenWidth = this.mc.font.width("-");
      List<QuestDetailsPanel.StyledDescriptionChar> clipped = new ArrayList<>(line);

      while (!clipped.isEmpty() && this.descriptionLineWidth(clipped) + hyphenWidth > wrapWidth) {
         clipped.remove(clipped.size() - 1);
      }

      while (!clipped.isEmpty() && clipped.get(clipped.size() - 1).value == ' ') {
         clipped.remove(clipped.size() - 1);
      }

      if (clipped.isEmpty()) {
         QuestDetailsPanel.StyledDescriptionChar first = line.get(0);
         return List.of(new QuestDetailsPanel.StyledDescriptionChar('-', first.color, first.bold, first.italic, first.encrypted, first.highlight));
      } else {
         QuestDetailsPanel.StyledDescriptionChar style = clipped.get(clipped.size() - 1);
         clipped.add(new QuestDetailsPanel.StyledDescriptionChar('-', style.color, style.bold, style.italic, style.encrypted, style.highlight));
         return clipped;
      }
   }

   private int descriptionLineWidth(List<QuestDetailsPanel.StyledDescriptionChar> chars) {
      int width = 0;

      for (QuestDetailsPanel.StyledDescriptionChar ch : chars) {
         width += this.descriptionCharWidth(ch);
      }

      return width;
   }

   private List<QuestDetailsPanel.StyledDescriptionChar> parsePlainDescriptionChars(String raw, int defaultColor) {
      List<QuestDetailsPanel.StyledDescriptionChar> chars = new ArrayList<>();
      String text = raw == null ? "" : raw;

      for (int i = 0; i < text.length(); i++) {
         Matcher link = LINK_PATTERN.matcher(text);
         link.region(i, text.length());
         if (link.lookingAt()) {
            String label = link.group(1);
            for (int labelIndex = 0; labelIndex < label.length(); labelIndex++) {
               chars.add(new QuestDetailsPanel.StyledDescriptionChar(label.charAt(labelIndex), LINK_COLOR, false, false, false, false, false, false, null, link.group(2)));
            }

            i = link.end() - 1;
            continue;
         }

         int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
         if (emojiEnd >= 0) {
            chars.add(new QuestDetailsPanel.StyledDescriptionChar('\u0000', defaultColor, false, false, false, false, text.substring(i + 1, emojiEnd)));
            i = emojiEnd;
         } else {
            chars.add(new QuestDetailsPanel.StyledDescriptionChar(text.charAt(i), defaultColor, false, false, false, false));
         }
      }

      return chars;
   }

   private List<QuestDetailsPanel.StyledDescriptionChar> parseDescriptionChars(String raw, int defaultColor) {
      List<QuestDetailsPanel.StyledDescriptionChar> chars = new ArrayList<>();
      String text = raw == null ? "" : raw;
      int color = defaultColor;
      boolean bold = false;
      boolean italic = false;
      boolean encrypted = false;
      boolean underlined = false;
      boolean strikethrough = false;
      boolean highlight = false;

      for (int i = 0; i < text.length(); i++) {
         Matcher link = LINK_PATTERN.matcher(text);
         link.region(i, text.length());
         if (link.lookingAt()) {
            String label = link.group(1);
            for (int labelIndex = 0; labelIndex < label.length(); labelIndex++) {
               chars.add(
                  new QuestDetailsPanel.StyledDescriptionChar(
                     label.charAt(labelIndex), LINK_COLOR, bold, italic, encrypted, false, strikethrough, highlight, null, link.group(2)
                  )
               );
            }

            i = link.end() - 1;
            continue;
         }

         if (this.isEscapedSlash(text, i)) {
            chars.add(new QuestDetailsPanel.StyledDescriptionChar('/', color, bold, italic, encrypted, underlined, strikethrough, highlight, null));
            i++;
            continue;
         }

         if (this.startsWithColorToken(text, i)) {
            char code = Character.toLowerCase(text.charAt(i + 1));
            if (code == 'l') {
               bold = !bold;
            } else if (code == 'i') {
               italic = !italic;
            } else if (code == 'e') {
               encrypted = !encrypted;
            } else if (code == 'h') {
               highlight = !highlight;
            } else if (code == 'x') {
               color = defaultColor;
               bold = false;
               italic = false;
               encrypted = false;
               underlined = false;
               strikethrough = false;
               highlight = false;
            } else {
               color = this.formatColor(code, defaultColor);
            }

            i++;
         } else if (this.startsWithVanillaFormat(text, i)) {
            char code = Character.toLowerCase(text.charAt(i + 1));
            if (code == 'x') {
               Integer hex = this.parseVanillaHexColor(text, i);
               if (hex != null) {
                  color = hex;
                  strikethrough = false;
                  underlined = false;
                  encrypted = false;
                  italic = false;
                  bold = false;
                  i += 13;
                  continue;
               }
            }

            Integer vanillaColor = this.vanillaColor(code);
            if (vanillaColor != null) {
               color = vanillaColor;
               strikethrough = false;
               underlined = false;
               encrypted = false;
               italic = false;
               bold = false;
            } else if (code == 'k') {
               encrypted = true;
            } else if (code == 'l') {
               bold = true;
            } else if (code == 'm') {
               strikethrough = true;
            } else if (code == 'n') {
               underlined = true;
            } else if (code == 'o') {
               italic = true;
            } else if (code == 'r') {
               color = defaultColor;
               highlight = false;
               strikethrough = false;
               underlined = false;
               encrypted = false;
               italic = false;
               bold = false;
            }

            i++;
         } else {
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
            if (emojiEnd >= 0) {
               chars.add(
                  new QuestDetailsPanel.StyledDescriptionChar(
                     '\u0000', color, bold, italic, encrypted, underlined, strikethrough, highlight, text.substring(i + 1, emojiEnd)
                  )
               );
               i = emojiEnd;
            } else {
               chars.add(
                  new QuestDetailsPanel.StyledDescriptionChar(text.charAt(i), color, bold, italic, encrypted, underlined, strikethrough, highlight, null)
               );
            }
         }
      }

      return chars;
   }

   private int progressTextColor(boolean completed) {
      return completed ? Config.completedTextColor() : Config.incompleteTextColor();
   }

   private int descriptionCharWidth(QuestDetailsPanel.StyledDescriptionChar ch) {
      return ch.emoji != null ? QuestEditorEmojis.glyphSize() : this.mc.font.width(String.valueOf(ch.value)) + (ch.bold ? 1 : 0);
   }

   private int highlightColor(int baseColor, int index) {
      float phase = (float)(Util.getMillis() % 1800L) / 1800.0F;
      float position = index % 36 / 36.0F;
      float distance = Math.abs(position - phase);
      distance = Math.min(distance, 1.0F - distance);
      float shine = Mth.clamp(1.0F - distance / 0.22F, 0.0F, 1.0F);
      return this.lightenColor(baseColor, 44 + Math.round(110.0F * shine));
   }

   private int lightenColor(int color, int amount) {
      int r = Math.min(255, (color >>> 16 & 0xFF) + amount);
      int g = Math.min(255, (color >>> 8 & 0xFF) + amount);
      int b = Math.min(255, (color & 0xFF) + amount);
      return r << 16 | g << 8 | b;
   }

   private void renderQuestIcon(GuiGraphicsExtractor graphics, String raw, int x, int y) {
      if (raw == null || raw.isBlank()) {
         return;
      }

      String effectId = raw.startsWith("boundless:effect/") ? raw.substring("boundless:effect/".length()).replaceFirst("/", ":") : null;
      if (effectId != null) {
         QuestEditorItemIcons.renderEffectPickerIcon(graphics, QuestEditorItemIcons.effectIconStack(effectId), x, y);
         return;
      }

      String emoji = QuestEditorEmojis.nameFromIconId(raw);
      if (emoji != null) {
         this.renderScaledTextureIcon(graphics, QuestEditorEmojis.texture(emoji), x, y);
         return;
      }

      Identifier customTexture = QuestEditorCustomIcons.texture(raw);
      if (customTexture != null) {
         this.renderScaledTextureIcon(graphics, customTexture, x, y);
         return;
      }

      try {
         Identifier texture = Identifier.parse(raw);
         if (texture.getPath().startsWith("textures/") && this.textureExists(texture)) {
            this.renderScaledTextureIcon(graphics, texture, x, y);
            return;
         }
      } catch (RuntimeException ignored) {
      }

      ItemStack stack = QuestEditorItemIcons.iconStackFromId(raw);
      if (!stack.isEmpty()) {
         this.renderScaledItem(graphics, stack, x, y);
      }
   }

   private void renderCategoryIcon(GuiGraphicsExtractor graphics, QuestData.Category category, int x, int y) {
      if (category != null) {
         this.renderQuestIcon(graphics, category.icon, x, y);
      }
   }

   private void renderScaledItem(GuiGraphicsExtractor gg, ItemStack stack, int x, int y) {
      if (stack != null && !stack.isEmpty()) {
         float scale = Config.questIconScale();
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

   private void renderScaledTextureIcon(GuiGraphicsExtractor gg, Identifier texture, int x, int y) {
      if (texture != null) {
         float scale = Config.questIconScale();
         int size = Math.max(1, Math.round(16.0F * scale));
         int dx = x + (16 - size) / 2;
         int dy = y + (16 - size) / 2;
         gg.pose().pushMatrix();
         gg.pose().translate(dx, dy);
         gg.pose().scale(scale, scale);
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, 16, 16, 16, 16);
         gg.pose().popMatrix();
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

   private void addDescriptionItemRegions(List<QuestDetailsPanel.DescriptionLine> lines, int x, int y, int maxWidth) {
      if (lines != null && !lines.isEmpty() && maxWidth > 0) {
         float scale = this.textScale();
         int wrapWidth = this.scaledWrapWidth(maxWidth);
         int lineY = y;

         for (QuestDetailsPanel.DescriptionLine line : lines) {
            String plain = line.plainText();
            Matcher matcher = ITEM_ID_PATTERN.matcher(plain);
            int offset = this.descriptionAlignmentOffset(line, wrapWidth);
            int extraSpace = this.descriptionExtraSpacePerGap(line, wrapWidth);
            int remainder = this.descriptionExtraSpaceRemainder(line, wrapWidth);

            while (matcher.find()) {
               String token = matcher.group();
               Item item = resolveItem(token);
               if (item != null) {
                  int prefixWidth = this.mc.font.width(plain.substring(0, matcher.start()));
                  int spacesBefore = this.countSpaces(plain, matcher.start());
                  int justifyOffset = spacesBefore * extraSpace + Math.min(spacesBefore, remainder);
                  int startX = x + Math.round((offset + prefixWidth + justifyOffset) * scale);
                  int width = Math.round(this.mc.font.width(token) * scale);
                  this.itemRegions.add(new QuestDetailsPanel.ItemClickRegion(startX, lineY, width, this.scaledLineHeight(), new ItemStack(item)));
               }
            }

            lineY += this.scaledLineHeight();
         }
      }
   }

   private int descriptionAlignmentOffset(QuestDetailsPanel.DescriptionLine line, int wrapWidth) {
      String alignment = Config.descriptionTextAlignment();
      if ("center".equals(alignment)) {
         return Math.max(0, (wrapWidth - line.width) / 2);
      } else {
         return "right".equals(alignment) ? Math.max(0, wrapWidth - line.width) : 0;
      }
   }

   private int descriptionExtraSpacePerGap(QuestDetailsPanel.DescriptionLine line, int wrapWidth) {
      if ("adjust".equals(Config.descriptionTextAlignment()) && Config.enableDescriptionTextWrapping() && line.justify) {
         int gaps = line.spaceCount();
         return gaps <= 0 ? 0 : Math.max(0, (wrapWidth - line.width) / gaps);
      } else {
         return 0;
      }
   }

   private int descriptionExtraSpaceRemainder(QuestDetailsPanel.DescriptionLine line, int wrapWidth) {
      if ("adjust".equals(Config.descriptionTextAlignment()) && Config.enableDescriptionTextWrapping() && line.justify) {
         int gaps = line.spaceCount();
         return gaps <= 0 ? 0 : Math.max(0, (wrapWidth - line.width) % gaps);
      } else {
         return 0;
      }
   }

   private int countSpaces(String text, int endExclusive) {
      int count = 0;
      int end = Math.max(0, Math.min(text.length(), endExclusive));

      for (int i = 0; i < end; i++) {
         if (text.charAt(i) == ' ') {
            count++;
         }
      }

      return count;
   }

   private boolean isHoveredDescriptionLink(String link, double mouseX, double mouseY) {
      if (link == null) {
         return false;
      }

      for (QuestDetailsPanel.DepClickRegion region : this.depRegions) {
         if (link.equals(region.questId) && region.contains(mouseX, mouseY)) {
            return true;
         }
      }

      return false;
   }

   private void addDescriptionLinkRegions(List<QuestDetailsPanel.DescriptionLine> lines, int x, int y, int maxWidth) {
      if (lines == null || lines.isEmpty() || maxWidth <= 0) {
         return;
      }

      float scale = this.textScale();
      int wrapWidth = this.scaledWrapWidth(maxWidth);
      int lineY = y;
      for (QuestDetailsPanel.DescriptionLine line : lines) {
         int offset = this.descriptionAlignmentOffset(line, wrapWidth);
         int extraSpace = this.descriptionExtraSpacePerGap(line, wrapWidth);
         int remainder = this.descriptionExtraSpaceRemainder(line, wrapWidth);
         int spacesSeen = 0;
         int prefixWidth = 0;
         int index = 0;
         while (index < line.chars.size()) {
            QuestDetailsPanel.StyledDescriptionChar current = line.chars.get(index);
            if (current.link == null) {
               if (current.value == ' ') {
                  prefixWidth += extraSpace + (spacesSeen < remainder ? 1 : 0);
                  spacesSeen++;
               }

               prefixWidth += this.descriptionCharWidth(current);
               index++;
               continue;
            }

            String link = current.link;
            int linkWidth = 0;
            int linkStart = prefixWidth;
            while (index < line.chars.size() && link.equals(line.chars.get(index).link)) {
               QuestDetailsPanel.StyledDescriptionChar linked = line.chars.get(index++);
               linkWidth += this.descriptionCharWidth(linked);
            }

            int regionX = x + Math.round((offset + linkStart) * scale);
            this.depRegions.add(new QuestDetailsPanel.DepClickRegion(regionX, lineY, Math.max(1, Math.round(linkWidth * scale)), this.scaledLineHeight(), link));
            prefixWidth += linkWidth;
         }

         lineY += this.scaledLineHeight();
      }
   }

   private Component formatColorCodes(String raw, int defaultColor) {
      if (!Config.enableDescriptionColors()) {
         return Component.literal(this.stripColorTokens(raw)).withStyle(Style.EMPTY.withColor(defaultColor));
      }

      MutableComponent out = Component.empty();
      String text = raw == null ? "" : raw;
      int current = defaultColor;
      boolean bold = false;
      boolean italic = false;
      boolean encrypted = false;
      int segStart = 0;

      for (int i = 0; i < text.length(); i++) {
         if (this.isEscapedSlash(text, i)) {
            out.append(Component.literal("/").withStyle(Style.EMPTY.withColor(current).withBold(bold).withItalic(italic).withObfuscated(encrypted)));
            i++;
            continue;
         }

         if (this.startsWithColorToken(text, i)) {
            if (i > segStart) {
               out.append(
                  Component.literal(text.substring(segStart, i))
                     .withStyle(Style.EMPTY.withColor(current).withBold(bold).withItalic(italic).withObfuscated(encrypted))
               );
            }

            char code = Character.toLowerCase(text.charAt(i + 1));
            if (code == 'l') {
               bold = !bold;
            } else if (code == 'i') {
               italic = !italic;
            } else if (code == 'e') {
               encrypted = !encrypted;
            } else if (code != 'h') {
               if (code == 'x') {
                  current = defaultColor;
                  bold = false;
                  italic = false;
                  encrypted = false;
               } else {
                  current = this.formatColor(code, defaultColor);
               }
            }

            segStart = ++i + 1;
         }
      }

      if (segStart < text.length()) {
         out.append(
            Component.literal(text.substring(segStart)).withStyle(Style.EMPTY.withColor(current).withBold(bold).withItalic(italic).withObfuscated(encrypted))
         );
      }

      return out;
   }

   private String stripColorTokens(String raw) {
      String text = raw == null ? "" : raw;
      StringBuilder out = new StringBuilder(text.length());

      for (int i = 0; i < text.length(); i++) {
         if (this.isEscapedSlash(text, i)) {
            out.append('/');
            i++;
         } else if (this.startsWithColorToken(text, i)) {
            i++;
         } else if (this.startsWithVanillaFormat(text, i)) {
            if (Character.toLowerCase(text.charAt(i + 1)) == 'x' && this.parseVanillaHexColor(text, i) != null) {
               i += 13;
            } else {
               i++;
            }
         } else {
            out.append(text.charAt(i));
         }
      }

      return out.toString();
   }

   private boolean startsWithColorToken(String text, int index) {
      return index > 0 && text.charAt(index - 1) == '\\'
         ? false
         : index + 1 < text.length() && text.charAt(index) == '/' && this.isColorTokenCode(text.charAt(index + 1));
   }

   private boolean isEscapedSlash(String text, int index) {
      return index + 1 < text.length()
         && ((text.charAt(index) == '\\' && text.charAt(index + 1) == '/') || (text.charAt(index) == '/' && text.charAt(index + 1) == '/'));
   }

   private boolean isColorTokenCode(char code) {
      return switch (Character.toLowerCase(code)) {
         case 'a', 'b', 'e', 'g', 'h', 'i', 'l', 'o', 'p', 'r', 'w', 'x', 'y' -> true;
         default -> false;
      };
   }

   private int formatColor(char code, int fallback) {
      return code == 'x' ? fallback : GuiTextColors.color("colorCode" + Character.toUpperCase(code), Config.colorCode(code, fallback));
   }

   private String lootTableIdFromCommand(String command) {
      if (command == null) {
         return "";
      }

      String trimmed = command.trim();
      if (trimmed.startsWith("/")) {
         trimmed = trimmed.substring(1).trim();
      }

      String prefix = "loot give @s loot ";
      return !trimmed.regionMatches(true, 0, prefix, 0, prefix.length()) ? "" : trimmed.substring(prefix.length()).trim();
   }

   private int computeCommandLootRewardCount() {
      if (this.quest != null && this.quest.rewards != null && this.quest.rewards.commands != null) {
         int total = 0;

         for (QuestData.CommandReward cr : this.quest.rewards.commands) {
            if (cr != null && !this.lootTableIdFromCommand(cr.command).isBlank()) {
               total++;
            }
         }

         return total;
      } else {
         return 0;
      }
   }

   private String prettyLootTableName(String lootTableId) {
      if (lootTableId != null && !lootTableId.isBlank()) {
         String cleaned = lootTableId;
         int colon = cleaned.indexOf(58);
         if (colon >= 0 && colon + 1 < cleaned.length()) {
            cleaned = cleaned.substring(colon + 1);
         }

         if (cleaned.startsWith("chests/")) {
            cleaned = cleaned.substring("chests/".length());
         } else if (cleaned.startsWith("entities/")) {
            cleaned = cleaned.substring("entities/".length());
         }

         cleaned = cleaned.replace('/', ' ').replace('_', ' ').trim();
         if (cleaned.isBlank()) {
            return Component.translatable("ui.boundless.questbook.unknown").getString();
         }

         String[] parts = cleaned.split("\\s+");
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
         return Component.translatable("ui.boundless.questbook.unknown").getString();
      }
   }

   private ItemStack lootTableIcon(String lootTableId) {
      if (lootTableId != null && !lootTableId.isBlank()) {
         String namespace = "minecraft";
         String path = lootTableId;
         int colon = lootTableId.indexOf(58);
         if (colon >= 0) {
            namespace = lootTableId.substring(0, colon);
            if (colon + 1 < lootTableId.length()) {
               path = lootTableId.substring(colon + 1);
            }
         }

         if (path.startsWith("entities/")) {
            String entityPath = path.substring("entities/".length());
            Item egg = (Item)BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(namespace, entityPath + "_spawn_egg")).orElse(null);
            if (egg == null) {
               egg = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath("minecraft", "zombie_spawn_egg")).orElse(Items.ZOMBIE_SPAWN_EGG);
            }

            return new ItemStack(egg);
         } else {
            return new ItemStack(Items.CHEST);
         }
      } else {
         return new ItemStack(Items.CHEST);
      }
   }

   private List<Item> resolveTagItems(Identifier tagId) {
      List<Item> cached = TAG_ITEM_CACHE.get(tagId);
      if (cached != null) {
         return cached;
      }

      List<Item> out = new ArrayList<>();
      TagKey<Item> itemTag = TagKey.create(Registries.ITEM, tagId);

      for (Item it : BuiltInRegistries.ITEM) {
         if (it.builtInRegistryHolder().is(itemTag)) {
            out.add(it);
         }
      }

      if (out.isEmpty()) {
         TagKey<Block> blockTag = TagKey.create(Registries.BLOCK, tagId);

         for (Item it : BuiltInRegistries.ITEM) {
            if (it instanceof BlockItem bi && bi.getBlock().builtInRegistryHolder().is(blockTag)) {
               out.add(it);
            }
         }
      }

      List<Item> resolved = out.isEmpty() ? List.of() : List.copyOf(out);
      TAG_ITEM_CACHE.put(tagId, resolved);
      return resolved;
   }

   private EditBox createInputBox() {
      EditBox box = new EditBox(this.mc.font, 0, 0, 40, 16, Component.empty());
      box.setMaxLength(128);
      box.setResponder(
         value -> {
            if (this.quest != null && this.quest.completion != null && this.quest.completion.targets != null && this.mc.player != null) {
               for (QuestData.Target target : this.quest.completion.targets) {
                  if (target != null && target.isFieldInput()) {
                     String key = this.quest.id + ":field:" + target.id;
                     EditBox targetBox = this.inputBoxes.get(key);
                     if (targetBox == box) {
                        String normalized = value == null ? "" : value.trim();
                        QuestTracker.setFieldInputProgress(this.mc.player, key, normalized);
                        ClientPacketDistributor.sendToServer(
                           new BoundlessNetwork.UpdateFieldInput(this.quest.id, target.id, normalized), new CustomPacketPayload[0]
                        );
                        break;
                     }
                  }
               }
            }
         }
      );
      return box;
   }

   private boolean openJeiForStack(ItemStack stack) {
      return stack != null && !stack.isEmpty() && JeiCompat.isJeiInstalled() ? JeiCompat.showItem(stack, true) || JeiCompat.showItem(stack, false) : false;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
      if (this.visible && this.active) {
         int contentTop = this.getY() + (Config.stickyDescriptionHeaders() ? HEADER_HEIGHT : 0);
         int contentBottom = this.complete.getY() - 6;
         if (mouseX < this.getX() || mouseX > this.getX() + this.width) {
            return false;
         }

         if (!(mouseY < contentTop) && !(mouseY > contentBottom)) {
            int viewportH = Math.max(0, contentBottom - contentTop);
            int maxScroll = Math.max(0, this.measuredContentHeight + 12 - viewportH);
            if (maxScroll <= 0) {
               return false;
            }

            this.scrollY = Mth.clamp(this.scrollY - (float)(delta * 12.0), 0.0F, maxScroll);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
      return this.mouseScrolled(mouseX, mouseY, deltaY);
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (!this.visible || !this.active) {
         return false;
      }

      if (button == 1 && this.mediaRender.restartContains(mouseX, mouseY)) {
         QuestMediaRenderer.restart(this.mediaRender.path());
         return true;
      }

      if (button == 1) {
         EditBox clicked = null;

         for (EditBox box : this.inputBoxes.values()) {
            if (box.visible && box.active) {
               boolean inside = mouseX >= box.getX() && mouseX <= box.getX() + box.getWidth() && mouseY >= box.getY() && mouseY <= box.getY() + box.getHeight();
               if (inside) {
                  clicked = box;
                  break;
               }
            }
         }

         if (clicked != null) {
            for (EditBox box : this.inputBoxes.values()) {
               box.setFocused(box == clicked);
            }

            clicked.mouseClicked(event, doubleClick);
            return true;
         }

         for (EditBox box : this.inputBoxes.values()) {
            box.setFocused(false);
         }
      }

      for (EditBox box : this.inputBoxes.values()) {
         if (box.visible && box.active && box.mouseClicked(event, doubleClick)) {
            return true;
         }
      }

      if (this.pin.visible && this.pin.active && this.pin.isMouseOver(mouseX, mouseY)) {
         this.pin.onPress(event);
         return true;
      }

      if (this.edit.visible && this.edit.active && this.edit.isMouseOver(mouseX, mouseY)) {
         this.edit.onPress(event);
         return true;
      }

      if (this.scroll.visible && this.scroll.active && this.scroll.isMouseOver(mouseX, mouseY)) {
         this.scroll.onPress(event);
         return true;
      }

      if (this.back.visible && this.back.active && this.back.mouseClicked(event, doubleClick)) {
         return true;
      }

      if (this.complete.visible && this.complete.active && this.complete.mouseClicked(event, doubleClick)) {
         return true;
      }

      if (this.reject.visible && this.reject.mouseClicked(event, doubleClick)) {
         return true;
      }

      for (QuestDetailsPanel.DepClickRegion r : this.depRegions) {
         if (r.contains(mouseX, mouseY)) {
            if ("__desc_toggle__".equals(r.questId)) {
               this.descExpanded = !this.descExpanded;
               this.invalidateLayoutCache();
               return true;
            }

            if (r.questId.startsWith("https://") || r.questId.startsWith("http://")) {
               try {
                  Blaze3D.openUri(URI.create(r.questId));
                  return true;
               } catch (IllegalArgumentException ignored) {
                  return true;
               }
            }

            QuestData.Quest depQuest = QuestData.byId(r.questId).orElse(null);
            if (depQuest != null) {
               this.setQuest(depQuest);
               return true;
            }
         }
      }

      if (button == 1) {
         for (QuestDetailsPanel.ItemClickRegion region : this.itemRegions) {
            if (region.jeiEnabled && region.contains(mouseX, mouseY) && this.openJeiForStack(region.stack)) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean keyPressed(KeyEvent event) {
      for (EditBox box : this.inputBoxes.values()) {
         if (box.visible && box.active && box.keyPressed(event)) {
            return true;
         }
      }

      return super.keyPressed(event);
   }

   public boolean charTyped(CharacterEvent event) {
      for (EditBox box : this.inputBoxes.values()) {
         if (box.visible && box.active && box.charTyped(event)) {
            return true;
         }
      }

      return super.charTyped(event);
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }

   private boolean startsWithVanillaFormat(String text, int index) {
      if (index + 1 >= text.length()) {
         return false;
      }

      char prefix = text.charAt(index);
      char code = Character.toLowerCase(text.charAt(index + 1));
      return (prefix == 167 || prefix == '&') && "0123456789abcdefklmnorx".indexOf(code) >= 0;
   }

   private Integer parseVanillaHexColor(String text, int index) {
      if (index + 13 >= text.length()) {
         return null;
      }

      char prefix = text.charAt(index);
      StringBuilder hex = new StringBuilder(6);

      for (int pair = 0; pair < 6; pair++) {
         int marker = index + 2 + pair * 2;
         if (text.charAt(marker) != prefix) {
            return null;
         }

         char digit = text.charAt(marker + 1);
         if (Character.digit(digit, 16) < 0) {
            return null;
         }

         hex.append(digit);
      }

      try {
         return Integer.parseInt(hex.toString(), 16);
      } catch (NumberFormatException ignored) {
         return null;
      }
   }

   private Integer vanillaColor(char code) {
      return switch (Character.toLowerCase(code)) {
         case '0' -> 0;
         case '1' -> 170;
         case '2' -> 43520;
         case '3' -> 43690;
         case '4' -> 11141120;
         case '5' -> 11141290;
         case '6' -> 16755200;
         case '7' -> 11184810;
         case '8' -> 5592405;
         case '9' -> 5592575;
         default -> null;
         case 'a' -> 5635925;
         case 'b' -> 5636095;
         case 'c' -> 16733525;
         case 'd' -> 16733695;
         case 'e' -> 16777045;
         case 'f' -> 16777215;
      };
   }

   private boolean canQuickEdit() {
      return Config.quickEdit() && BoundlessPermissions.canManageQuests();
   }

   private static final class BackButton extends AbstractButton {
      private static final Identifier TEX_NORMAL = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_back.png");
      private static final Identifier TEX_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_back_hovered.png");
      private final Runnable onPress;

      public BackButton(int x, int y, Runnable onPress) {
         super(x, y, 24, 20, Component.empty());
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         Identifier tex = hovered ? TEX_HOVER : TEX_NORMAL;
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class CompleteButton extends AbstractButton {
      private final Runnable onPress;
      private boolean undoReject;

      public CompleteButton(int x, int y, Runnable onPress) {
         super(x, y, 68, 20, Component.translatable("quest.boundless.complete"));
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      public void setUndoReject(boolean undoReject) {
         this.undoReject = undoReject;
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         this.extractDefaultSprite(gg);
         Font font = Minecraft.getInstance().font;
         Identifier icon = this.undoReject ? QuestDetailsPanel.TEX_REVERT : QuestDetailsPanel.TEX_COMPLETE;
         int iconX = this.getX() + 6;
         int iconY = this.getY() + (this.getHeight() - 9) / 2;
         gg.blit(RenderPipelines.GUI_TEXTURED, icon, iconX, iconY, 0.0F, 0.0F, 9, 9, 9, 9);
         int textX = iconX + 13;
         int textY = this.getY() + (this.height - 9) / 2 + 1;
         String text = font.plainSubstrByWidth(this.getMessage().getString(), Math.max(0, this.getX() + this.getWidth() - textX - 3));
         gg.text(font, text, textX, textY, QuestTextFormatting.opaque(this.getLabelTextColor()), false);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class DepClickRegion {
      final int x;
      final int y;
      final int w;
      final int h;
      final String questId;

      DepClickRegion(int x, int y, int w, int h, String questId) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
         this.questId = questId;
      }

      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private static final class DescriptionLine {
      final List<QuestDetailsPanel.StyledDescriptionChar> chars;
      final int width;
      final boolean justify;
      final boolean continuation;

      DescriptionLine(List<QuestDetailsPanel.StyledDescriptionChar> chars, int width, boolean justify, boolean continuation) {
         this.chars = chars;
         this.width = width;
         this.justify = justify;
         this.continuation = continuation;
      }

      int spaceCount() {
         int count = 0;

         for (QuestDetailsPanel.StyledDescriptionChar ch : this.chars) {
            if (ch.value == ' ') {
               count++;
            }
         }

         return count;
      }

      String plainText() {
         StringBuilder out = new StringBuilder(this.chars.size());

         for (QuestDetailsPanel.StyledDescriptionChar ch : this.chars) {
            out.append(ch.value);
         }

         return out.toString();
      }
   }

   private static final class DescriptionWordWrapResult {
      final List<QuestDetailsPanel.StyledDescriptionChar> line;
      final List<QuestDetailsPanel.StyledDescriptionChar> remainder;

      DescriptionWordWrapResult(List<QuestDetailsPanel.StyledDescriptionChar> line, List<QuestDetailsPanel.StyledDescriptionChar> remainder) {
         this.line = line;
         this.remainder = remainder;
      }
   }

   private static final class EditButton extends AbstractButton {
      private final Runnable onPress;

      private EditButton(int x, int y, Runnable onPress) {
         super(x, y, 10, 10, Component.empty());
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         Identifier texture = this.isMouseOver(mouseX, mouseY) ? QuestDetailsPanel.TEX_EDIT_HOVER : QuestDetailsPanel.TEX_EDIT;
         graphics.pose().pushMatrix();
         graphics.pose().translate(this.getX(), this.getY());
         graphics.pose().scale(0.5F, 0.5F);
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, 20, 20, 20, 20);
         graphics.pose().popMatrix();
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class ItemClickRegion {
      final int x;
      final int y;
      final int w;
      final int h;
      final ItemStack stack;
      final boolean jeiEnabled;
      final boolean customTooltip;

      ItemClickRegion(int x, int y, int w, int h, ItemStack stack) {
         this(x, y, w, h, stack, true, false);
      }

      ItemClickRegion(int x, int y, int w, int h, ItemStack stack, boolean jeiEnabled) {
         this(x, y, w, h, stack, jeiEnabled, false);
      }

      ItemClickRegion(int x, int y, int w, int h, ItemStack stack, boolean jeiEnabled, boolean customTooltip) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
         this.stack = stack;
         this.jeiEnabled = jeiEnabled;
         this.customTooltip = customTooltip;
      }

      boolean contains(double mx, double my) {
         return mx >= this.x && mx <= this.x + this.w && my >= this.y && my <= this.y + this.h;
      }
   }

   private static final class LayoutCache {
      private static final QuestDetailsPanel.LayoutCache EMPTY = new QuestDetailsPanel.LayoutCache(null, "", List.of(), 0, List.of(), 0, 0);
      final QuestDetailsPanel.LayoutCacheKey key;
      final String shownDescription;
      final List<QuestDetailsPanel.DescriptionLine> descriptionLines;
      final int descriptionHeight;
      final List<QuestData.Category> unlockedCategories;
      final int lootCommandCount;
      final int measuredContentHeight;

      private LayoutCache(
         QuestDetailsPanel.LayoutCacheKey key,
         String shownDescription,
         List<QuestDetailsPanel.DescriptionLine> descriptionLines,
         int descriptionHeight,
         List<QuestData.Category> unlockedCategories,
         int lootCommandCount,
         int measuredContentHeight
      ) {
         this.key = key;
         this.shownDescription = shownDescription;
         this.descriptionLines = descriptionLines;
         this.descriptionHeight = descriptionHeight;
         this.unlockedCategories = unlockedCategories;
         this.lootCommandCount = lootCommandCount;
         this.measuredContentHeight = measuredContentHeight;
      }

      private static QuestDetailsPanel.LayoutCache empty() {
         return EMPTY;
      }
   }

   private record LayoutCacheKey(
      int questIdentity,
      int panelWidth,
      boolean descExpanded,
      int textScaleBits,
      boolean enableDescriptionReadMore,
      int descriptionTextColor,
      boolean enableDescriptionColors,
      boolean enableDescriptionTextWrapping,
      String descriptionTextAlignment
   ) {
   }

   private static final class PinButton extends AbstractButton {
      public PinButton(int x, int y) {
         super(x, y, 10, 10, Component.empty());
      }

      public void onPress(InputWithModifiers input) {
         PinnedQuestHud.toggleCurrentQuest();
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean pinned = PinnedQuestHud.isPinnedCurrentQuest();
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         Identifier tex = pinned
            ? (hovered ? QuestDetailsPanel.TEX_UNPIN_HOVER : QuestDetailsPanel.TEX_UNPIN)
            : (hovered ? QuestDetailsPanel.TEX_PIN_HOVER : QuestDetailsPanel.TEX_PIN);
         gg.pose().pushMatrix();
         gg.pose().translate(this.getX(), this.getY());
         gg.pose().scale(0.5F, 0.5F);
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0.0F, 0.0F, 20, 20, 20, 20);
         gg.pose().popMatrix();
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class RejectButton extends AbstractButton {
      private final Runnable onPress;
      private boolean optionalAllowed;
      private boolean confirmArmed;

      public RejectButton(int x, int y, Runnable onPress) {
         super(x, y, 24, 20, Component.translatable("ui.boundless.questbook.reject"));
         this.onPress = onPress;
      }

      public void setOptionalAllowed(boolean v) {
         this.optionalAllowed = v;
      }

      public void resetConfirmState() {
         this.confirmArmed = false;
         this.setMessage(Component.translatable("ui.boundless.questbook.reject"));
      }

      public void onPress(InputWithModifiers input) {
         if (this.active) {
            if (!this.confirmArmed) {
               this.confirmArmed = true;
               this.setMessage(Component.translatable("ui.boundless.questbook.confirm_reject"));
            } else {
               this.confirmArmed = false;
               if (this.onPress != null) {
                  this.onPress.run();
               }

               this.active = false;
               this.visible = false;
            }
         }
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         if (this.visible && event.button() == 1) {
            boolean over = this.isMouseOver(event.x(), event.y());
            if (this.confirmArmed && !over) {
               this.resetConfirmState();
               return false;
            } else {
               return super.mouseClicked(event, doubleClick);
            }
         } else {
            return false;
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         if (!this.active && this.confirmArmed) {
            this.resetConfirmState();
         }

         Identifier texture = !this.active
            ? QuestDetailsPanel.TEX_REJECT_DISABLED
            : (!this.confirmArmed && !this.isMouseOver(mouseX, mouseY) ? QuestDetailsPanel.TEX_REJECT : QuestDetailsPanel.TEX_REJECT_HOVER);
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, this.getX(), this.getY(), 0.0F, 0.0F, 24, 20, 24, 20);
         if (this.isMouseOver(mouseX, mouseY)) {
            Component tooltip = (Component)(!this.active && !this.optionalAllowed
               ? Component.translatable("ui.boundless.questbook.not_optional")
               : this.getMessage());
            QuestEditorTooltips.render(gg, Minecraft.getInstance().font, tooltip, mouseX, mouseY);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class ScrollButton extends AbstractButton {
      private final Runnable onPress;

      private ScrollButton(int x, int y, Runnable onPress) {
         super(x, y, 10, 10, Component.empty());
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         gg.pose().pushMatrix();
         gg.pose().translate(this.getX(), this.getY());
         gg.pose().scale(0.5F, 0.5F);
         gg.blit(RenderPipelines.GUI_TEXTURED, QuestDetailsPanel.TEX_SCROLL, 0, 0, 0.0F, 0.0F, 20, 20, 20, 20);
         gg.pose().popMatrix();
         if (this.isMouseOver(mouseX, mouseY)) {
            QuestEditorTooltips.render(gg, Minecraft.getInstance().font, Component.translatable("ui.boundless.questbook.create_scroll"), mouseX, mouseY);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class StyledDescriptionChar {
      final char value;
      final int color;
      final boolean bold;
      final boolean italic;
      final boolean encrypted;
      final boolean underlined;
      final boolean strikethrough;
      final boolean highlight;
      final String emoji;
      final String link;

      StyledDescriptionChar(char value, int color, boolean bold, boolean italic, boolean encrypted, boolean highlight) {
         this(value, color, bold, italic, encrypted, false, false, highlight, null);
      }

      StyledDescriptionChar(char value, int color, boolean bold, boolean italic, boolean encrypted, boolean highlight, String emoji) {
         this(value, color, bold, italic, encrypted, false, false, highlight, emoji, null);
      }

      StyledDescriptionChar(char value, int color, boolean bold, boolean italic, boolean encrypted, boolean highlight, String emoji, String link) {
         this(value, color, bold, italic, encrypted, false, false, highlight, emoji, link);
      }

      StyledDescriptionChar(
         char value,
         int color,
         boolean bold,
         boolean italic,
         boolean encrypted,
         boolean underlined,
         boolean strikethrough,
         boolean highlight,
         String emoji
      ) {
         this(value, color, bold, italic, encrypted, underlined, strikethrough, highlight, emoji, null);
      }

      StyledDescriptionChar(
         char value,
         int color,
         boolean bold,
         boolean italic,
         boolean encrypted,
         boolean underlined,
         boolean strikethrough,
         boolean highlight,
         String emoji,
         String link
      ) {
         this.value = value;
         this.color = color;
         this.bold = bold;
         this.italic = italic;
         this.encrypted = encrypted;
         this.underlined = underlined;
         this.strikethrough = strikethrough;
         this.highlight = highlight;
         this.emoji = emoji;
         this.link = link;
      }
   }
}
