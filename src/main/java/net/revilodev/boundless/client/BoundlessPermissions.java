package net.revilodev.boundless.client;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

public final class BoundlessPermissions {
   private BoundlessPermissions() {
   }

   public static boolean canManageQuests() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.player == null) {
         return false;
      }

      if (minecraft.getSingleplayerServer() == null) {
         return minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
      }

      ServerPlayer serverPlayer = minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
      return serverPlayer != null && serverPlayer.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
   }
}
