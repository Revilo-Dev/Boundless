package net.revilodev.boundless.client.screen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.BoundlessPermissions;
import net.revilodev.boundless.client.QuestMediaRenderer;
import net.revilodev.boundless.client.QuestPanelBackgroundRenderer;
import net.revilodev.boundless.client.editor.QuestEditorControls;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;
import net.revilodev.boundless.client.editor.QuestEditorEmojis;
import net.revilodev.boundless.client.editor.QuestNativeDialogs;

public final class QuestAssetManagerScreen extends Screen {
   private static final int PANEL_WIDTH = 270;
   private static final int PANEL_HEIGHT = 166;
   private static final int ROW_HEIGHT = 28;
   private static final int LIST_HEIGHT = 76;
   private static final int LIST_COLUMNS = 2;
   private static final int COLUMN_GAP = 2;
   private static final Identifier MEDIA_ICON = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/inventory.png");
   private static final Identifier PANEL_TEXTURE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/quest_panel.png");
   private final Screen parent;
   private QuestAssetManagerScreen.AssetType type = QuestAssetManagerScreen.AssetType.ASSET;
   private List<QuestAssetManagerScreen.AssetEntry> entries = List.of();
   private QuestAssetManagerScreen.AssetEntry selected;
   private int scroll;
   private int panelX;
   private int panelY;
   private Button deleteButton;
   private Button uploadButton;
   private Button renameButton;
   private String status = "";
   private int statusColor = -6226016;
   private boolean loading;
   private int loadGeneration;

   public QuestAssetManagerScreen(Screen parent) {
      super(Component.literal("Asset Manager"));
      this.parent = parent;
   }

   protected void init() {
      if (!BoundlessPermissions.canManageQuests()) {
         if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
         }
      } else {
         this.panelX = (this.width - 270) / 2;
         this.panelY = (this.height - 166) / 2;
         int tabY = this.panelY + 22;
         this.addRenderableWidget(new QuestAssetManagerScreen.AssetTabButton(this.panelX + 8, tabY, 80, QuestAssetManagerScreen.AssetType.ASSET));
         this.addRenderableWidget(new QuestAssetManagerScreen.AssetTabButton(this.panelX + 95, tabY, 80, QuestAssetManagerScreen.AssetType.MEDIA));
         this.addRenderableWidget(new QuestAssetManagerScreen.AssetTabButton(this.panelX + 182, tabY, 80, QuestAssetManagerScreen.AssetType.EMOJI));
         this.addRenderableWidget(new QuestEditorControls.BackButton(this.panelX - 24, this.panelY + 166 - 23, () -> this.minecraft.gui.setScreen(this.parent)));
         this.renameButton = (Button)this.addRenderableWidget(
            Button.builder(Component.literal("Rename"), button -> this.renameSelected()).bounds(this.panelX + 8, this.panelY + 166 - 35, 52, 20).build()
         );
         this.uploadButton = (Button)this.addRenderableWidget(
            Button.builder(this.uploadLabel(), button -> this.upload()).bounds(this.panelX + 66, this.panelY + 166 - 35, 92, 20).build()
         );
         this.deleteButton = (Button)this.addRenderableWidget(
            Button.builder(Component.literal("Delete"), button -> this.deleteSelected()).bounds(this.panelX + 164, this.panelY + 166 - 35, 98, 20).build()
         );
         this.renameButton.active = false;
         this.deleteButton.active = false;
         this.reloadEntries();
      }
   }

   private void setType(QuestAssetManagerScreen.AssetType type) {
      this.type = type;
      this.selected = null;
      this.scroll = 0;
      this.status = "";
      if (this.uploadButton != null) {
         this.uploadButton.setMessage(this.uploadLabel());
      }

      this.reloadEntries();
   }

   private Component uploadLabel() {
      return Component.literal("Upload");
   }

   private void reloadEntries() {
      this.reloadEntries(null);
   }

   private void reloadEntries(Runnable afterLoad) {
      int generation = ++this.loadGeneration;
      this.loading = true;
      this.status = "Loading " + this.type.label.toLowerCase(Locale.ROOT) + "...";
      this.statusColor = -5592406;
      QuestAssetManagerScreen.AssetType requestedType = this.type;
      CompletableFuture.<List<QuestAssetManagerScreen.AssetEntry>>supplyAsync(() -> this.scanEntries(requestedType), Util.backgroundExecutor())
         .thenAccept(found -> {
            if (this.minecraft != null) {
               this.minecraft.execute(() -> {
                  if (generation == this.loadGeneration && this.minecraft.gui.screen() == this) {
                     this.entries = found;
                     this.loading = false;
                     this.status = "";
                     this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
                     if (this.selected != null) {
                        this.selected = this.entries.stream().filter(entry -> entry.path.equals(this.selected.path)).findFirst().orElse(null);
                     }

                     if (afterLoad != null) {
                        afterLoad.run();
                     }
                  }
               });
            }
         });
   }

   private List<QuestAssetManagerScreen.AssetEntry> scanEntries(QuestAssetManagerScreen.AssetType requestedType) {
      String usage = this.usageCorpus();
      List<QuestAssetManagerScreen.AssetEntry> found = new ArrayList<>();
      Path root = requestedType.root();

      try {
         Files.createDirectories(root);

         try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(x$0 -> Files.isRegularFile(x$0))
               .filter(path -> requestedType.accepts(path.getFileName().toString()))
               .sorted(Comparator.comparing(Path::toString))
               .forEach(path -> found.add(this.assetEntry(requestedType, root, path, usage)));
         }
      } catch (IOException exception) {
         return List.of();
      }

      return List.copyOf(found);
   }

   private QuestAssetManagerScreen.AssetEntry assetEntry(QuestAssetManagerScreen.AssetType assetType, Path root, Path path, String usage) {
      String relative = root.relativize(path).toString().replace('\\', '/');
      String withoutExtension = relative.substring(0, relative.lastIndexOf(46)).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");

      String reference = switch (assetType) {
         case ASSET -> "boundless:custom_assets/" + withoutExtension;
         case MEDIA -> relative;
         case EMOJI -> withoutExtension;
      };
      int[] dimensions = this.dimensions(path);

      boolean used = switch (assetType) {
         case ASSET -> this.containsReference(usage, reference) || this.containsReference(usage, relative);
         case MEDIA -> this.containsReference(usage, relative);
         case EMOJI -> this.containsReference(usage, ":" + reference + ":") || this.containsReference(usage, QuestEditorEmojis.iconId(reference));
      };
      return new QuestAssetManagerScreen.AssetEntry(path, relative, reference, dimensions[0], dimensions[1], used);
   }

   private boolean containsReference(String content, String reference) {
      if (content != null && !content.isEmpty() && reference != null && !reference.isEmpty()) {
         int from = 0;

         while (from < content.length()) {
            int index = content.indexOf(reference, from);
            if (index < 0) {
               return false;
            }

            int end = index + reference.length();
            boolean leftBoundary = index == 0 || !this.isReferenceCharacter(content.charAt(index - 1));
            boolean rightBoundary = end == content.length() || !this.isReferenceCharacter(content.charAt(end));
            if (leftBoundary && rightBoundary) {
               return true;
            }

            from = index + 1;
         }

         return false;
      } else {
         return false;
      }
   }

   private boolean isReferenceCharacter(char value) {
      return Character.isLetterOrDigit(value) || value == '_' || value == '-' || value == '.' || value == '/';
   }

   private String usageCorpus() {
      StringBuilder content = new StringBuilder();
      Path root = Config.questPacksRoot();

      try {
         Files.createDirectories(root);

         try (Stream<Path> paths = Files.walk(root)) {
            paths.filter(x$0 -> Files.isRegularFile(x$0)).filter(path -> {
               String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
               return name.endsWith(".json") || name.endsWith(".json5");
            }).forEach(path -> {
               try {
                  content.append(Files.readString(path)).append('\n');
               } catch (IOException var3x) {
               }
            });
         }
      } catch (IOException var8) {
      }

      return content.toString();
   }

   private int[] dimensions(Path path) {
      try (ImageInputStream input = ImageIO.createImageInputStream(path.toFile())) {
         if (input == null) {
            return new int[]{0, 0};
         }

         Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
         if (!readers.hasNext()) {
            return new int[]{0, 0};
         }

         ImageReader reader = readers.next();

         try {
            reader.setInput(input, true, true);
            return new int[]{reader.getWidth(0), reader.getHeight(0)};
         } finally {
            reader.dispose();
         }
      } catch (IOException ignored) {
         return new int[]{0, 0};
      }
   }

   private void upload() {
      if (BoundlessPermissions.canManageQuests()) {
         try {
            Path root = this.type.root().toAbsolutePath().normalize();
            Files.createDirectories(root);
            String selectedFile = QuestNativeDialogs.openFile("Upload " + this.type.label.toLowerCase(Locale.ROOT), root, this.type.patterns());
            if (selectedFile == null || selectedFile.isBlank()) {
               return;
            }

            if (!BoundlessPermissions.canManageQuests()) {
               return;
            }

            Path source = Path.of(selectedFile).toAbsolutePath().normalize();
            if (!Files.isRegularFile(source) || !this.type.accepts(source.getFileName().toString())) {
               throw new IOException("Unsupported file type");
            }

            int[] size = this.dimensions(source);
            if (size[0] <= 0 || size[1] <= 0) {
               throw new IOException("Unreadable image");
            }

            if (this.type == QuestAssetManagerScreen.AssetType.EMOJI && size[0] != size[1]) {
               this.status = "Emoji images must use a 1:1 aspect ratio";
               this.statusColor = -36752;
               return;
            }

            String fileName = source.getFileName().toString().replaceAll("[^A-Za-z0-9_.-]", "_");
            if (this.type == QuestAssetManagerScreen.AssetType.EMOJI) {
               fileName = fileName.toLowerCase(Locale.ROOT);
            }

            String uploadedFileName = fileName;
            Path target = root.resolve(uploadedFileName).normalize();
            if (!target.startsWith(root)) {
               throw new IOException("Invalid asset path");
            }

            if (!source.equals(target)) {
               Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            }

            this.clearAssetCaches();
            this.reloadEntries(() -> {
               this.selected = this.entries.stream().filter(entry -> entry.path.equals(target)).findFirst().orElse(null);
               this.status = uploadedFileName + " uploaded";
               this.statusColor = -6226016;
            });
         } catch (Exception exception) {
            this.status = "Could not upload " + this.type.label.toLowerCase(Locale.ROOT);
            this.statusColor = -36752;
         }
      }
   }

   private void deleteSelected() {
      if (BoundlessPermissions.canManageQuests()) {
         if (this.selected != null) {
            String name = this.selected.relative;

            try {
               Path root = this.type.root().toAbsolutePath().normalize();
               Path target = this.selected.path.toAbsolutePath().normalize();
               if (!target.startsWith(root)) {
                  throw new IOException("Invalid asset path");
               }

               Files.deleteIfExists(target);
               this.selected = null;
               this.clearAssetCaches();
               this.reloadEntries();
               this.status = name + " deleted";
               this.statusColor = -6226016;
            } catch (IOException exception) {
               this.status = "Could not delete " + name;
               this.statusColor = -36752;
            }
         }
      }
   }

   private void renameSelected() {
      if (BoundlessPermissions.canManageQuests()) {
         if (this.selected != null) {
            QuestAssetManagerScreen.AssetEntry entry = this.selected;
            String requested = QuestNativeDialogs.input(
               "Rename " + this.type.label.toLowerCase(Locale.ROOT), "New file name", entry.path.getFileName().toString()
            );
            if (requested != null) {
               if (BoundlessPermissions.canManageQuests()) {
                  requested = requested.trim();
                  if (!requested.isBlank() && !requested.contains("/") && !requested.contains("\\")) {
                     String oldName = entry.path.getFileName().toString();
                     int extensionIndex = oldName.lastIndexOf(46);
                     String extension = extensionIndex >= 0 ? oldName.substring(extensionIndex).toLowerCase(Locale.ROOT) : "";
                     if (requested.lastIndexOf(46) < 1) {
                        requested = requested + extension;
                     }

                     if (!this.type.accepts(requested)) {
                        this.status = "Unsupported file extension";
                        this.statusColor = -36752;
                     } else {
                        String sanitizedFileName = requested.replaceAll("[^A-Za-z0-9_.-]", "_");
                        if (this.type == QuestAssetManagerScreen.AssetType.EMOJI) {
                           sanitizedFileName = sanitizedFileName.toLowerCase(Locale.ROOT);
                        }

                        String fileName = sanitizedFileName;

                        try {
                           Path root = this.type.root().toAbsolutePath().normalize();
                           Path source = entry.path.toAbsolutePath().normalize();
                           Path target = source.resolveSibling(fileName).normalize();
                           if (!source.startsWith(root) || !target.startsWith(root)) {
                              throw new IOException("Invalid asset path");
                           }

                           if (Files.exists(target) && !source.equals(target)) {
                              this.status = fileName + " already exists";
                              this.statusColor = -36752;
                              return;
                           }

                           if (!oldName.equals(fileName) && source.equals(target)) {
                              Path temporary = source.resolveSibling(".boundless-rename-" + Long.toUnsignedString(System.nanoTime()) + extension);
                              Files.move(source, temporary);
                              Files.move(temporary, target);
                           } else if (!source.equals(target)) {
                              Files.move(source, target);
                           }

                           this.clearAssetCaches();
                           this.reloadEntries(() -> {
                              this.selected = this.entries.stream().filter(found -> found.path.equals(target)).findFirst().orElse(null);
                              this.status = oldName + " renamed to " + fileName;
                              this.statusColor = -6226016;
                           });
                        } catch (IOException exception) {
                           this.status = "Could not rename " + oldName;
                           this.statusColor = -36752;
                        }
                     }
                  } else {
                     this.status = "Enter a valid file name";
                     this.statusColor = -36752;
                  }
               }
            }
         }
      }
   }

   private void clearAssetCaches() {
      QuestEditorCustomIcons.clear();
      QuestEditorEmojis.clearCache();
      QuestMediaRenderer.clear();
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      graphics.pose().pushMatrix();
      graphics.nextStratum();
      graphics.fill(0, 0, this.width, this.height, -1610612736);
      QuestPanelBackgroundRenderer.render(graphics, PANEL_TEXTURE, this.panelX, this.panelY, 270, 166);
      graphics.centeredText(this.font, this.title, this.width / 2, this.panelY + 11, -1);
      int listX = this.panelX + 8;
      int listY = this.panelY + 47;
      int listWidth = 254;
      int columnWidth = (listWidth - 2) / 2;
      graphics.fill(listX, listY, listX + listWidth, listY + 76, -15658735);
      QuestAssetManagerScreen.AssetEntry hovered = null;
      int visibleRows = 2;

      for (int row = 0; row < visibleRows; row++) {
         for (int column = 0; column < 2; column++) {
            int index = (this.scroll + row) * 2 + column;
            if (index >= this.entries.size()) {
               break;
            }

            QuestAssetManagerScreen.AssetEntry entry = this.entries.get(index);
            int x = listX + column * (columnWidth + 2);
            int y = listY + row * 28;
            boolean over = mouseX >= x && mouseX < x + columnWidth && mouseY >= y && mouseY < y + 28;
            boolean chosen = entry.equals(this.selected);
            int border = chosen ? -1 : -11184811;
            graphics.fill(x + 1, y + 1, x + columnWidth - 1, y + 28 - 1, border);
            graphics.fill(x + 2, y + 2, x + columnWidth - 2, y + 28 - 2, over ? -12961222 : -14408668);
            this.renderPreview(graphics, entry, x + 5, y + 4);
            graphics.text(this.font, this.font.plainSubstrByWidth(entry.relative, columnWidth - 36), x + 31, y + 5, -1, false);
            String details = entry.width + "×" + entry.height + "  " + (entry.used ? "Used" : "Unused");
            graphics.text(this.font, this.font.plainSubstrByWidth(details, columnWidth - 36), x + 31, y + 16, entry.used ? -8323200 : -5592406, false);
            if (over) {
               hovered = entry;
            }
         }
      }

      if (!this.loading && this.entries.isEmpty()) {
         graphics.centeredText(this.font, "No " + this.type.label.toLowerCase(Locale.ROOT) + " found", this.width / 2, listY + 62, -5592406);
      }

      if (!this.status.isBlank()) {
         graphics.centeredText(this.font, this.status, this.width / 2, this.panelY + 166 - 48, this.statusColor);
      }

      this.renameButton.active = this.selected != null;
      this.deleteButton.active = this.selected != null;
      this.deleteButton.setMessage(Component.literal("Delete"));
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      if (hovered != null) {
         List<Component> tooltip = List.of(
            Component.literal(hovered.relative),
            Component.literal(this.type.label),
            Component.literal("Dimensions: " + hovered.width + " × " + hovered.height).withStyle(ChatFormatting.GRAY),
            Component.literal(hovered.used ? "Used" : "Unused").withStyle(hovered.used ? ChatFormatting.GREEN : ChatFormatting.GRAY)
         );
         graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
      }

      graphics.pose().popMatrix();
   }

   private void renderPreview(GuiGraphicsExtractor graphics, QuestAssetManagerScreen.AssetEntry entry, int x, int y) {
      Identifier texture = switch (this.type) {
         case ASSET -> QuestEditorCustomIcons.texture(entry.reference);
         case MEDIA -> MEDIA_ICON;
         case EMOJI -> QuestEditorEmojis.texture(entry.reference);
      };
      if (texture != null) {
         int sourceWidth = this.type == QuestAssetManagerScreen.AssetType.MEDIA ? 20 : Math.max(1, entry.width);
         int sourceHeight = this.type == QuestAssetManagerScreen.AssetType.MEDIA ? 20 : Math.max(1, entry.height);
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, 20, 20, sourceWidth, sourceHeight);
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (button == 1 && this.uploadButton != null && this.uploadButton.active && this.uploadButton.isMouseOver(mouseX, mouseY)) {
         this.upload();
         return true;
      }

      if (super.mouseClicked(event, doubleClick)) {
         return true;
      }

      if (button != 1) {
         return false;
      }

      int listX = this.panelX + 8;
      int listY = this.panelY + 47;
      int listWidth = 254;
      int columnWidth = (listWidth - 2) / 2;
      if (!(mouseX < listX) && !(mouseX >= listX + listWidth) && !(mouseY < listY) && !(mouseY >= listY + 76)) {
         int row = (int)((mouseY - listY) / 28.0);
         int column = Math.min(1, (int)((mouseX - listX) / (columnWidth + 2)));
         int columnX = listX + column * (columnWidth + 2);
         if (mouseX >= columnX + columnWidth) {
            return false;
         }

         int index = (this.scroll + row) * 2 + column;
         if (index >= 0 && index < this.entries.size()) {
            this.selected = this.entries.get(index);
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      int old = this.scroll;
      this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int)Math.signum(scrollY)));
      return old != this.scroll || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }

   private int maxScroll() {
      int rows = (this.entries.size() + 2 - 1) / 2;
      return Math.max(0, rows - 2);
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void tick() {
      super.tick();
      if (!BoundlessPermissions.canManageQuests() && this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }

   private record AssetEntry(Path path, String relative, String reference, int width, int height, boolean used) {
   }

   private final class AssetTabButton extends AbstractButton {
      private final QuestAssetManagerScreen.AssetType assetType;

      private AssetTabButton(int x, int y, int width, QuestAssetManagerScreen.AssetType assetType) {
         super(x, y, width, 20, Component.literal(assetType.label));
         this.assetType = assetType;
      }

      public void onPress(InputWithModifiers input) {
         if (QuestAssetManagerScreen.this.type != this.assetType) {
            QuestAssetManagerScreen.this.setType(this.assetType);
         }
      }

      protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         boolean selected = QuestAssetManagerScreen.this.type == this.assetType;
         Identifier sprite = !selected
            ? Identifier.withDefaultNamespace("widget/button_disabled")
            : Identifier.withDefaultNamespace(this.isMouseOver(mouseX, mouseY) ? "widget/button_highlighted" : "widget/button");
         graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(), this.width, this.height);
         int textWidth = QuestAssetManagerScreen.this.font.width(this.getMessage());
         graphics.text(
            QuestAssetManagerScreen.this.font, this.getMessage(), this.getX() + (this.width - textWidth) / 2, this.getY() + 6, selected ? -1 : -8355712, false
         );
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private enum AssetType {
      ASSET("Assets", List.of("*.png"), "PNG images"),
      MEDIA("Media", List.of("*.png", "*.jpg", "*.jpeg", "*.gif"), "Images and looping GIFs"),
      EMOJI("Emojis", List.of("*.png"), "Square PNG images");

      private final String label;
      private final List<String> patterns;
      private final String description;

      AssetType(String label, List<String> patterns, String description) {
         this.label = label;
         this.patterns = patterns;
         this.description = description;
      }

      private Path root() {
         return switch (this) {
            case ASSET -> QuestEditorCustomIcons.directory();
            case MEDIA -> Config.questMediaRoot();
            case EMOJI -> QuestEditorEmojis.directory();
         };
      }

      private List<String> patterns() {
         return this.patterns;
      }

      private boolean accepts(String name) {
         String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
         return this.patterns.stream().anyMatch(pattern -> lower.endsWith(pattern.substring(1)));
      }
   }
}
