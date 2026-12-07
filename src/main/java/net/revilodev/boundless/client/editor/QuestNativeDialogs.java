package net.revilodev.boundless.client.editor;

import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import javax.swing.JOptionPane;

public final class QuestNativeDialogs {
   private QuestNativeDialogs() {
   }

   public static String openFile(String title, Path directory, List<String> patterns) {
      if (GraphicsEnvironment.isHeadless()) {
         return null;
      }

      FileDialog dialog = new FileDialog((Frame)null, title, 0);

      try {
         if (directory != null) {
            dialog.setDirectory(directory.toAbsolutePath().normalize().toString());
         }

         if (patterns != null && !patterns.isEmpty()) {
            List<String> suffixes = patterns.stream()
               .map(pattern -> pattern == null ? "" : pattern.replace("*", "").toLowerCase(Locale.ROOT))
               .filter(pattern -> !pattern.isBlank())
               .toList();
            dialog.setFilenameFilter((folder, name) -> {
               String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
               return suffixes.stream().anyMatch(lower::endsWith);
            });
         }

         dialog.setAlwaysOnTop(true);
         dialog.setVisible(true);
         String file = dialog.getFile();
         String selectedDirectory = dialog.getDirectory();
         return file != null && selectedDirectory != null ? Path.of(selectedDirectory, file).toString() : null;
      } finally {
         dialog.dispose();
      }
   }

   public static String input(String title, String message, String initialValue) {
      if (GraphicsEnvironment.isHeadless()) {
         return null;
      }

      Object value = JOptionPane.showInputDialog(null, message, title, -1, null, null, initialValue == null ? "" : initialValue);
      return value == null ? null : value.toString();
   }
}
