package net.revilodev.boundless.compat;

import java.lang.reflect.Method;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

public final class LevelUpCompat {
   private static final Identifier BOUNDLESS_QUEST_SOURCE = Identifier.fromNamespaceAndPath("boundless", "quest_reward");
   private static boolean initialized = false;
   private static boolean available = false;
   private static Method getLevelMethod;
   private static Method awardXpMethod;
   private static Method awardLevelsMethod;

   private LevelUpCompat() {
   }

   public static boolean isAvailable() {
      ensureInitialized();
      return available;
   }

   public static int getLevel(Player player) {
      if (player == null) {
         return 0;
      }

      ensureInitialized();
      if (available && getLevelMethod != null) {
         try {
            return getLevelMethod.invoke(null, player) instanceof Number number ? Math.max(0, number.intValue()) : 0;
         } catch (Throwable ignored) {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public static boolean meetsLevelRequirement(Player player, int requiredLevel) {
      return getLevel(player) >= Math.max(0, requiredLevel);
   }

   public static boolean awardXp(ServerPlayer player, long amount) {
      if (player != null && amount > 0L) {
         ensureInitialized();
         if (available && awardXpMethod != null) {
            try {
               awardXpMethod.invoke(null, player, amount, BOUNDLESS_QUEST_SOURCE);
               return true;
            } catch (Throwable ignored) {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean awardLevels(ServerPlayer player, int amount) {
      if (player != null && amount > 0) {
         ensureInitialized();
         if (available && awardLevelsMethod != null) {
            try {
               Class<?>[] params = awardLevelsMethod.getParameterTypes();
               if (params.length == 3) {
                  awardLevelsMethod.invoke(null, player, amount, BOUNDLESS_QUEST_SOURCE);
               } else {
                  awardLevelsMethod.invoke(null, player, amount);
               }

               return true;
            } catch (Throwable ignored) {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static void ensureInitialized() {
      if (!initialized) {
         initialized = true;
         if (ModList.get().isLoaded("levelup")) {
            try {
               Class<?> apiClass = Class.forName("com.revilo.levelup.api.LevelUpApi");
               getLevelMethod = apiClass.getMethod("getLevel", Player.class);
               awardXpMethod = apiClass.getMethod("awardXp", ServerPlayer.class, long.class, Identifier.class);
               awardLevelsMethod = findAwardLevelsMethod(apiClass);
               available = true;
            } catch (Throwable ignored) {
               available = false;
               getLevelMethod = null;
               awardXpMethod = null;
               awardLevelsMethod = null;
            }
         }
      }
   }

   private static Method findAwardLevelsMethod(Class<?> apiClass) {
      if (apiClass == null) {
         return null;
      }

      String[] names = new String[]{"awardLevels", "awardLevel", "addLevels", "addLevel"};

      for (String name : names) {
         Method method = findMethod(apiClass, name, ServerPlayer.class, int.class, Identifier.class);
         if (method != null) {
            return method;
         }

         method = findMethod(apiClass, name, ServerPlayer.class, int.class);
         if (method != null) {
            return method;
         }

         method = findMethod(apiClass, name, Player.class, int.class, Identifier.class);
         if (method != null) {
            return method;
         }

         method = findMethod(apiClass, name, Player.class, int.class);
         if (method != null) {
            return method;
         }
      }

      return null;
   }

   private static Method findMethod(Class<?> owner, String name, Class<?>... parameterTypes) {
      try {
         return owner.getMethod(name, parameterTypes);
      } catch (NoSuchMethodException ignored) {
         return null;
      }
   }
}
