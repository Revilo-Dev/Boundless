package net.revilodev.boundless.client.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

final class FtbSnbtParser {
   private static final Pattern NUMBER = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?[bBsSlLfFdD]?");
   private final String source;
   private int position;

   private FtbSnbtParser(String source) {
      this.source = source == null ? "" : source;
   }

   static CompoundTag parse(String source) {
      FtbSnbtParser parser = new FtbSnbtParser(source);
      if (parser.next() != '{') {
         throw parser.error("Expected '{'");
      } else {
         CompoundTag result = parser.readCompound();
         parser.skipSeparators();
         if (parser.position < parser.source.length()) {
            throw parser.error("Unexpected trailing content");
         } else {
            return result;
         }
      }
   }

   private CompoundTag readCompound() {
      CompoundTag result = new CompoundTag();

      while (true) {
         this.skipSeparators();
         if (this.peek() == '}') {
            this.position++;
            return result;
         }

         String key = this.readKey();
         this.skipWhitespaceAndComments();
         char separator = this.nextRaw();
         if (separator != ':' && separator != '=') {
            throw this.error("Expected ':' after key " + key);
         }

         result.put(key, this.readValue());
      }
   }

   private String readKey() {
      char first = this.peek();
      if (first != '"' && first != '\'') {
         String key = this.readWord();
         if (key.isBlank()) {
            throw this.error("Expected a key");
         } else {
            return key;
         }
      } else {
         this.position++;
         return this.readQuoted(first);
      }
   }

   private Tag readValue() {
      this.skipWhitespaceAndComments();
      char first = this.nextRaw();
      if (first == '{') {
         return this.readCompound();
      }

      if (first == '[') {
         return this.readListOrArray();
      }

      if (first != '"' && first != '\'') {
         this.position--;
         String word = this.readWord();
         if (word.isBlank()) {
            throw this.error("Expected a value");
         }

         if (word.equalsIgnoreCase("true")) {
            return ByteTag.ONE;
         }

         if (word.equalsIgnoreCase("false")) {
            return ByteTag.ZERO;
         }

         if (word.equalsIgnoreCase("Infinity") || word.equalsIgnoreCase("+Infinity")) {
            return DoubleTag.valueOf(Double.POSITIVE_INFINITY);
         }

         if (word.equalsIgnoreCase("-Infinity")) {
            return DoubleTag.valueOf(Double.NEGATIVE_INFINITY);
         }

         if (word.equalsIgnoreCase("NaN")) {
            return DoubleTag.valueOf(Double.NaN);
         }

         Tag number = number(word);
         return (Tag)(number == null ? StringTag.valueOf(word) : number);
      } else {
         return StringTag.valueOf(this.readQuoted(first));
      }
   }

   private Tag readListOrArray() {
      int contentStart = this.position;
      this.skipWhitespaceAndComments();
      if (this.position + 1 < this.source.length() && this.source.charAt(this.position + 1) == ';') {
         char arrayType = Character.toUpperCase(this.source.charAt(this.position));
         if (arrayType == 'B' || arrayType == 'I' || arrayType == 'L') {
            this.position += 2;
            return this.readArray(arrayType);
         }
      }

      this.position = contentStart;
      ListTag result = new ListTag();

      while (true) {
         this.skipSeparators();
         if (this.peek() == ']') {
            this.position++;
            return result;
         }

         Tag value = this.readValue();
         if (!result.isEmpty() && ((Tag)result.getFirst()).getId() != value.getId()) {
            throw this.error("Lists cannot mix value types");
         }

         result.add(value);
      }
   }

   private Tag readArray(char type) {
      List<Number> values = new ArrayList<>();

      while (true) {
         this.skipSeparators();
         if (this.peek() == ']') {
            this.position++;

            return (Tag)(switch (type) {
               case 'I' -> new IntArrayTag(values.stream().mapToInt(Number::intValue).toArray());
               case 'L' -> new LongArrayTag(values.stream().mapToLong(Number::longValue).toArray());
               default -> {
                  byte[] bytes = new byte[values.size()];

                  for (int index = 0; index < bytes.length; index++) {
                     bytes[index] = values.get(index).byteValue();
                  }

                  yield new ByteArrayTag(bytes);
               }
            });
         }

         if (!(this.readValue() instanceof NumericTag numeric)) {
            throw this.error("Array values must be numeric");
         }

         values.add(numeric.longValue());
      }
   }

   private String readQuoted(char quote) {
      StringBuilder result = new StringBuilder();

      while (this.position < this.source.length()) {
         char current = this.source.charAt(this.position++);
         if (current == quote) {
            return result.toString();
         }

         if (current != '\\') {
            result.append(current);
         } else {
            if (this.position >= this.source.length()) {
               throw this.error("Unterminated escape sequence");
            }

            char escaped = this.source.charAt(this.position++);
            switch (escaped) {
               case '"':
               case '\'':
               case '/':
               case '\\':
                  result.append(escaped);
                  break;
               case 'b':
                  result.append('\b');
                  break;
               case 'f':
                  result.append('\f');
                  break;
               case 'n':
                  result.append('\n');
                  break;
               case 'r':
                  result.append('\r');
                  break;
               case 't':
                  result.append('\t');
                  break;
               case 'u':
                  result.append(this.readUnicodeEscape());
                  break;
               default:
                  result.append(escaped);
            }
         }
      }

      throw this.error("Unterminated string");
   }

   private char readUnicodeEscape() {
      if (this.position + 4 > this.source.length()) {
         throw this.error("Invalid Unicode escape");
      }

      String digits = this.source.substring(this.position, this.position + 4);
      this.position += 4;

      try {
         return (char)Integer.parseInt(digits, 16);
      } catch (NumberFormatException exception) {
         throw this.error("Invalid Unicode escape");
      }
   }

   private String readWord() {
      this.skipWhitespaceAndComments();
      int start = this.position;

      while (this.position < this.source.length()) {
         char current = this.source.charAt(this.position);
         if (Character.isWhitespace(current)
            || current == ','
            || current == ':'
            || current == '='
            || current == '{'
            || current == '}'
            || current == '['
            || current == ']') {
            break;
         }

         this.position++;
      }

      return this.source.substring(start, this.position);
   }

   private char peek() {
      this.skipWhitespaceAndComments();
      if (this.position >= this.source.length()) {
         throw this.error("Unexpected end of input");
      } else {
         return this.source.charAt(this.position);
      }
   }

   private char next() {
      this.skipWhitespaceAndComments();
      return this.nextRaw();
   }

   private char nextRaw() {
      if (this.position >= this.source.length()) {
         throw this.error("Unexpected end of input");
      } else {
         return this.source.charAt(this.position++);
      }
   }

   private void skipSeparators() {
      while (true) {
         this.skipWhitespaceAndComments();
         if (this.position >= this.source.length() || this.source.charAt(this.position) != ',') {
            return;
         }

         this.position++;
      }
   }

   private void skipWhitespaceAndComments() {
      while (this.position < this.source.length()) {
         char current = this.source.charAt(this.position);
         if (Character.isWhitespace(current)) {
            this.position++;
         } else if (current == '#') {
            this.skipLine();
         } else {
            if (current == '/' && this.position + 1 < this.source.length()) {
               char next = this.source.charAt(this.position + 1);
               if (next == '/') {
                  this.position += 2;
                  this.skipLine();
                  continue;
               }

               if (next == '*') {
                  this.position += 2;

                  while (this.position + 1 < this.source.length() && (this.source.charAt(this.position) != '*' || this.source.charAt(this.position + 1) != '/')) {
                     this.position++;
                  }

                  this.position = Math.min(this.source.length(), this.position + 2);
                  continue;
               }
            }

            return;
         }
      }
   }

   private void skipLine() {
      while (this.position < this.source.length() && this.source.charAt(this.position) != '\n' && this.source.charAt(this.position) != '\r') {
         this.position++;
      }
   }

   private static Tag number(String word) {
      if (!NUMBER.matcher(word).matches()) {
         return null;
      }

      char suffix = Character.toLowerCase(word.charAt(word.length() - 1));
      boolean hasSuffix = suffix == 'b' || suffix == 's' || suffix == 'l' || suffix == 'f' || suffix == 'd';
      String number = hasSuffix ? word.substring(0, word.length() - 1) : word;

      try {
         return (Tag)(switch (suffix) {
            case 'b' -> ByteTag.valueOf(Byte.parseByte(number));
            case 'd' -> DoubleTag.valueOf(Double.parseDouble(number));
            case 'f' -> FloatTag.valueOf(Float.parseFloat(number));
            case 'l' -> LongTag.valueOf(Long.parseLong(number));
            case 's' -> ShortTag.valueOf(Short.parseShort(number));
            default -> {
               if (!number.contains(".") && !number.contains("e") && !number.contains("E")) {
                  long value = Long.parseLong(number);
                  yield value == (int)value ? IntTag.valueOf((int)value) : LongTag.valueOf(value);
               } else {
                  yield DoubleTag.valueOf(Double.parseDouble(number));
               }
            }
         });
      } catch (NumberFormatException ignored) {
         return null;
      }
   }

   private IllegalArgumentException error(String message) {
      int line = 1;

      for (int index = 0; index < Math.min(this.position, this.source.length()); index++) {
         if (this.source.charAt(index) == '\n') {
            line++;
         }
      }

      return new IllegalArgumentException(message + " at line " + line + ", position " + this.position);
   }
}
