package net.revilodev.boundless.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.revilodev.boundless.Config;

public final class QuestTextFormatting {
   private static final Pattern LINK_PATTERN = Pattern.compile("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)");
   private QuestTextFormatting() {
   }

   public static int opaque(int color) {
      return (color & 0xFF000000) == 0 ? color | 0xFF000000 : color;
   }

   public static Component component(String raw, int defaultColor) {
      return component(raw, defaultColor, false);
   }

   public static Component component(String raw, int defaultColor, boolean underlineLinks) {
      String text = raw == null ? "" : raw;
      MutableComponent result = Component.empty();
      StringBuilder segment = new StringBuilder();
      int color = defaultColor & 16777215;
      boolean bold = false;
      boolean italic = false;
      boolean encrypted = false;
      boolean highlight = false;

      for (int index = 0; index < text.length(); index++) {
         Matcher link = LINK_PATTERN.matcher(text);
         link.region(index, text.length());
         if (link.lookingAt()) {
            append(result, segment, color, bold, italic, encrypted, highlight);
            result.append(Component.literal(link.group(1)).withStyle(Style.EMPTY.withColor(0x55AAFF).withUnderlined(underlineLinks)));
            index = link.end() - 1;
            continue;
         }

         if (isEscapedSlash(text, index)) {
            segment.append('/');
            index++;
            continue;
         }

         if (!startsWithToken(text, index)) {
            segment.append(text.charAt(index));
         } else {
            append(result, segment, color, bold, italic, encrypted, highlight);
            char code = Character.toLowerCase(text.charAt(index + 1));
            if (code == 'l') {
               bold = !bold;
            } else if (code == 'i') {
               italic = !italic;
            } else if (code == 'e') {
               encrypted = !encrypted;
            } else if (code == 'h') {
               highlight = !highlight;
            } else if (code == 'x') {
               color = defaultColor & 16777215;
               bold = false;
               italic = false;
               encrypted = false;
               highlight = false;
            } else {
               color = color(code, defaultColor);
            }

            index++;
         }
      }

      append(result, segment, color, bold, italic, encrypted, highlight);
      return result;
   }

   public static String strip(String raw) {
      String text = raw == null ? "" : raw;
      StringBuilder result = new StringBuilder(text.length());

      for (int index = 0; index < text.length(); index++) {
         if (isEscapedSlash(text, index)) {
            result.append('/');
            index++;
            continue;
         }

         if (startsWithToken(text, index)) {
            index++;
         } else if (text.charAt(index) == 167 && index + 1 < text.length()) {
            index++;
         } else {
            result.append(text.charAt(index));
         }
      }

      return result.toString();
   }

   public static Component componentByWidth(String raw, int defaultColor, Font font, int maxWidth) {
      return componentByWidth(raw, defaultColor, font, maxWidth, false);
   }

   public static Component componentByWidth(String raw, int defaultColor, Font font, int maxWidth, boolean underlineLinks) {
      Component full = component(raw, defaultColor, underlineLinks);
      if (font == null || font.width(full) <= maxWidth) {
         return full;
      }

      if (maxWidth <= 0) {
         return Component.empty();
      }

      String text = raw == null ? "" : raw;
      int lastEnd = 0;

      for (int index = 0; index < text.length(); index++) {
         if (startsWithToken(text, index)) {
            index++;
         } else {
            int end = index + 1;
            if (font.width(component(text.substring(0, end) + "...", defaultColor, underlineLinks)) > maxWidth) {
               break;
            }

            lastEnd = end;
         }
      }

      return component(text.substring(0, lastEnd) + "...", defaultColor, underlineLinks);
   }

   private static void append(MutableComponent result, StringBuilder segment, int color, boolean bold, boolean italic, boolean encrypted, boolean highlight) {
      if (!segment.isEmpty()) {
         int displayColor = highlight ? highlight(color) : color;
         result.append(
            Component.literal(segment.toString()).withStyle(Style.EMPTY.withColor(displayColor).withBold(bold).withItalic(italic).withObfuscated(encrypted))
         );
         segment.setLength(0);
      }
   }

   private static boolean startsWithToken(String text, int index) {
      if (index > 0 && text.charAt(index - 1) == '\\') {
         return false;
      }

      if (index + 1 < text.length() && text.charAt(index) == '/') {
         switch (Character.toLowerCase(text.charAt(index + 1))) {
            case 'a':
            case 'b':
            case 'e':
            case 'g':
            case 'h':
            case 'i':
            case 'l':
            case 'o':
            case 'p':
            case 'r':
            case 'w':
            case 'x':
            case 'y':
               return true;
            case 'c':
            case 'd':
            case 'f':
            case 'j':
            case 'k':
            case 'm':
            case 'n':
            case 'q':
            case 's':
            case 't':
            case 'u':
            case 'v':
         }
      }

      return false;
   }

   private static boolean isEscapedSlash(String text, int index) {
      return index + 1 < text.length()
         && ((text.charAt(index) == '\\' && text.charAt(index + 1) == '/') || (text.charAt(index) == '/' && text.charAt(index + 1) == '/'));
   }

   private static int color(char code, int fallback) {
      String key = "colorCode" + Character.toUpperCase(code);
      return GuiTextColors.color(key, Config.colorCode(code, fallback & 16777215));
   }

   private static int highlight(int color) {
      float pulse = (float)((Math.sin(Util.getMillis() / 220.0) + 1.0) * 0.5);
      int amount = 38 + Math.round(72.0F * pulse);
      int red = Mth.clamp((color >>> 16 & 0xFF) + amount, 0, 255);
      int green = Mth.clamp((color >>> 8 & 0xFF) + amount, 0, 255);
      int blue = Mth.clamp((color & 0xFF) + amount, 0, 255);
      return red << 16 | green << 8 | blue;
   }
}
