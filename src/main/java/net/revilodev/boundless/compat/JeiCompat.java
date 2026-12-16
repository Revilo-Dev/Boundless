package net.revilodev.boundless.compat;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

public final class JeiCompat {
   private static Object runtime;
   private static final Map<Screen, Boolean> hiddenIngredientLists = new WeakHashMap<>();

   private JeiCompat() {
   }

   public static boolean isJeiInstalled() {
      return ModList.get().isLoaded("jei");
   }

   public static void setRuntime(Object jeiRuntime) {
      runtime = jeiRuntime;
   }

   public static void refreshScreenLayout(Screen screen) {
      if (runtime != null && screen != null) {
         refreshOverlay(runtime, "getIngredientListOverlay", screen);
         refreshOverlay(runtime, "getBookmarkOverlay", screen);
      }
   }

   public static void setIngredientListHidden(Screen screen, boolean hidden) {
      if (runtime == null || screen == null) {
         return;
      }

      try {
         Object overlay = invoke(runtime, "getIngredientListOverlay");
         if (hidden) {
            hiddenIngredientLists.put(screen, true);
            Object controller = readField(overlay, "controller");
            invoke(controller, "clearScreen");
         } else if (Boolean.TRUE.equals(hiddenIngredientLists.remove(screen))) {
            refreshScreenLayout(screen);
         }
      } catch (Throwable ignored) {
      }
   }

   private static void refreshOverlay(Object jeiRuntime, String getterName, Screen screen) {
      try {
         Object overlay = invoke(jeiRuntime, getterName);
         Object updater = invoke(overlay, "getScreenPropertiesUpdater");
         Object pending = invoke(updater, "updateScreen", Screen.class, screen);
         invoke(pending, "forceUpdate");
      } catch (Throwable var6) {
      }
   }

   private static Object invoke(Object target, String name, Object... arguments) throws Exception {
      Class<?>[] parameterTypes = new Class<?>[arguments.length];
      Object[] values = new Object[arguments.length];
      for (int index = 0; index < arguments.length; index++) {
         if (arguments[index] instanceof Class<?> type) {
            parameterTypes[index] = type;
            values[index] = arguments[++index];
         } else {
            parameterTypes[index] = arguments[index].getClass();
            values[index] = arguments[index];
         }
      }

      Method method = findMethod(target.getClass(), name, parameterTypes);
      method.setAccessible(true);
      return method.invoke(target, values);
   }

   private static Method findMethod(Class<?> type, String name, Class<?>... parameterTypes) throws NoSuchMethodException {
      Class<?> current = type;
      while (current != null) {
         try {
            return current.getDeclaredMethod(name, parameterTypes);
         } catch (NoSuchMethodException ignored) {
            current = current.getSuperclass();
         }
      }

      return type.getMethod(name, parameterTypes);
   }

   private static Object readField(Object target, String name) throws Exception {
      Class<?> type = target.getClass();
      while (type != null) {
         try {
            var field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
         } catch (NoSuchFieldException ignored) {
            type = type.getSuperclass();
         }
      }

      throw new NoSuchFieldException(name);
   }

   public static boolean showItem(ItemStack stack, boolean showRecipe) {
      if (stack != null && !stack.isEmpty() && runtime != null) {
         try {
            Class<?> ingredientRoleClass = Class.forName("mezz.jei.api.recipe.RecipeIngredientRole");
            Object role = ingredientRoleClass.getField(showRecipe ? "OUTPUT" : "INPUT").get(null);
            Object vanillaItemStackType = Class.forName("mezz.jei.api.constants.VanillaTypes").getField("ITEM_STACK").get(null);
            Object jeiHelpers = runtime.getClass().getMethod("getJeiHelpers").invoke(runtime);
            Object focusFactory = jeiHelpers.getClass().getMethod("getFocusFactory").invoke(jeiHelpers);
            Object focus = focusFactory.getClass()
               .getMethod("createFocus", ingredientRoleClass, Class.forName("mezz.jei.api.ingredients.IIngredientType"), Object.class)
               .invoke(focusFactory, role, vanillaItemStackType, stack.copy());
            Object recipesGui = runtime.getClass().getMethod("getRecipesGui").invoke(runtime);
            recipesGui.getClass().getMethod("show", Class.forName("mezz.jei.api.recipe.IFocus")).invoke(recipesGui, focus);
            return true;
         } catch (Throwable ignored) {
            return false;
         }
      } else {
         return false;
      }
   }
}
