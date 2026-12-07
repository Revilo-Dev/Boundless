package net.revilodev.boundless.command;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.network.BoundlessNetwork;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestPackStorage;
import net.revilodev.boundless.quest.QuestTracker;

public final class BoundlessCommands {
   private static final Path INSTANCE_QUEST_PACKS_ROOT = FMLPaths.GAMEDIR.get().resolve("config").resolve("boundless").resolve("questpacks");

   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                              "boundless"
                           )
                           .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)))
                        .then(Commands.literal("reload").executes(ctx -> {
                           MinecraftServer server = ((CommandSourceStack)ctx.getSource()).getServer();
                           BoundlessNetwork.reloadAndSyncAll(server);
                           ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> cmd("reload.success"), true);
                           return 1;
                        })))
                     .then(
                        ((LiteralArgumentBuilder)Commands.literal("reset")
                              .then(
                                 ((LiteralArgumentBuilder)Commands.literal("all")
                                       .executes(ctx -> resetAll((CommandSourceStack)ctx.getSource(), selfOrEmpty((CommandSourceStack)ctx.getSource()))))
                                    .then(
                                       Commands.argument("targets", EntityArgument.players())
                                          .executes(ctx -> resetAll((CommandSourceStack)ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))
                                    )
                              ))
                           .then(
                              ((RequiredArgumentBuilder)Commands.argument("id", StringArgumentType.string())
                                    .suggests((ctx, builder) -> {
                                       for (QuestData.Quest q : QuestData.all()) {
                                          builder.suggest(q.id);
                                       }

                                       return builder.buildFuture();
                                    })
                                    .executes(
                                       ctx -> resetQuest(
                                          (CommandSourceStack)ctx.getSource(),
                                          selfOrEmpty((CommandSourceStack)ctx.getSource()),
                                          StringArgumentType.getString(ctx, "id")
                                       )
                                    ))
                                 .then(
                                    Commands.argument("targets", EntityArgument.players())
                                       .executes(
                                          ctx -> resetQuest(
                                             (CommandSourceStack)ctx.getSource(),
                                             EntityArgument.getPlayers(ctx, "targets"),
                                             StringArgumentType.getString(ctx, "id")
                                          )
                                       )
                                 )
                           )
                     ))
                  .then(
                     ((LiteralArgumentBuilder)Commands.literal("complete")
                           .then(
                              ((LiteralArgumentBuilder)Commands.literal("all")
                                    .executes(ctx -> completeAll((CommandSourceStack)ctx.getSource(), selfOrEmpty((CommandSourceStack)ctx.getSource()))))
                                 .then(
                                    Commands.argument("targets", EntityArgument.players())
                                       .executes(ctx -> completeAll((CommandSourceStack)ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))
                                 )
                           ))
                        .then(
                           ((RequiredArgumentBuilder)Commands.argument("id", StringArgumentType.string())
                                 .suggests((ctx, builder) -> {
                                    for (QuestData.Quest q : QuestData.all()) {
                                       builder.suggest(q.id);
                                    }

                                    return builder.buildFuture();
                                 })
                                 .executes(
                                    ctx -> completeQuest(
                                       (CommandSourceStack)ctx.getSource(),
                                       selfOrEmpty((CommandSourceStack)ctx.getSource()),
                                       StringArgumentType.getString(ctx, "id")
                                    )
                                 ))
                              .then(
                                 Commands.argument("targets", EntityArgument.players())
                                    .executes(
                                       ctx -> completeQuest(
                                          (CommandSourceStack)ctx.getSource(),
                                          EntityArgument.getPlayers(ctx, "targets"),
                                          StringArgumentType.getString(ctx, "id")
                                       )
                                    )
                              )
                        )
                  ))
               .then(
                  ((LiteralArgumentBuilder)Commands.literal("redeem")
                        .then(
                           ((LiteralArgumentBuilder)Commands.literal("all")
                                 .executes(ctx -> redeemAll((CommandSourceStack)ctx.getSource(), selfOrEmpty((CommandSourceStack)ctx.getSource()))))
                              .then(
                                 Commands.argument("targets", EntityArgument.players())
                                    .executes(ctx -> redeemAll((CommandSourceStack)ctx.getSource(), EntityArgument.getPlayers(ctx, "targets")))
                              )
                        ))
                     .then(
                        ((RequiredArgumentBuilder)Commands.argument("id", StringArgumentType.string())
                              .suggests((ctx, builder) -> {
                                 for (QuestData.Quest q : QuestData.all()) {
                                    builder.suggest(q.id);
                                 }

                                 return builder.buildFuture();
                              })
                              .executes(
                                 ctx -> redeemQuest(
                                    (CommandSourceStack)ctx.getSource(),
                                    selfOrEmpty((CommandSourceStack)ctx.getSource()),
                                    StringArgumentType.getString(ctx, "id")
                                 )
                              ))
                           .then(
                              Commands.argument("targets", EntityArgument.players())
                                 .executes(
                                    ctx -> redeemQuest(
                                       (CommandSourceStack)ctx.getSource(), EntityArgument.getPlayers(ctx, "targets"), StringArgumentType.getString(ctx, "id")
                                    )
                                 )
                           )
                     )
               ))
            .then(
               ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("questpack")
                        .then(Commands.literal("enable").then(Commands.argument("id", StringArgumentType.word()).suggests((ctx, builder) -> {
                           listInstanceQuestPacks().keySet().forEach(builder::suggest);
                           return builder.buildFuture();
                        }).executes(ctx -> setQuestPackEnabled((CommandSourceStack)ctx.getSource(), StringArgumentType.getString(ctx, "id"), true)))))
                     .then(Commands.literal("disable").then(Commands.argument("id", StringArgumentType.word()).suggests((ctx, builder) -> {
                        listInstanceQuestPacks().keySet().forEach(builder::suggest);
                        return builder.buildFuture();
                     }).executes(ctx -> setQuestPackEnabled((CommandSourceStack)ctx.getSource(), StringArgumentType.getString(ctx, "id"), false)))))
                  .then(Commands.literal("list").executes(ctx -> listQuestPacks((CommandSourceStack)ctx.getSource())))
            )
      );
   }

   private static List<ServerPlayer> selfOrEmpty(CommandSourceStack source) {
      ServerPlayer player = source.getPlayer();
      return player == null ? List.of() : List.of(player);
   }

   private static int resetAll(CommandSourceStack source, Collection<ServerPlayer> targets) {
      if (targets.isEmpty()) {
         source.sendFailure(cmd("error.no_targets"));
         return 0;
      }

      for (ServerPlayer player : targets) {
         QuestTracker.reset(player);
      }

      source.sendSuccess(() -> cmd("reset.all.success", targets.size()), false);
      return targets.size();
   }

   private static int resetQuest(CommandSourceStack source, Collection<ServerPlayer> targets, String id) {
      if (targets.isEmpty()) {
         source.sendFailure(cmd("error.no_targets"));
         return 0;
      }

      MinecraftServer server = source.getServer();
      Optional<QuestData.Quest> opt = QuestData.byIdServer(server, id);
      if (opt.isEmpty()) {
         source.sendFailure(cmd("error.unknown_quest", id));
         return 0;
      }

      for (ServerPlayer player : targets) {
         QuestTracker.setServerStatus(player, id, null);
         BoundlessNetwork.sendStatus(player, id, QuestTracker.Status.INCOMPLETE.name());
         BoundlessNetwork.sendProgressMeta(player, id);
      }

      source.sendSuccess(() -> cmd("reset.quest.success", id, targets.size()), false);
      return targets.size();
   }

   private static int completeAll(CommandSourceStack source, Collection<ServerPlayer> targets) {
      if (targets.isEmpty()) {
         source.sendFailure(cmd("error.no_targets"));
         return 0;
      }

      for (ServerPlayer player : targets) {
         for (QuestData.Quest q : QuestData.allServer(source.getServer())) {
            QuestTracker.forceCompleteWithoutRewards(q, player);
            BoundlessNetwork.sendProgressMeta(player, q.id);
         }
      }

      source.sendSuccess(() -> cmd("complete.all.success", targets.size()), false);
      return targets.size();
   }

   private static int completeQuest(CommandSourceStack source, Collection<ServerPlayer> targets, String id) {
      if (targets.isEmpty()) {
         source.sendFailure(cmd("error.no_targets"));
         return 0;
      }

      Optional<QuestData.Quest> opt = QuestData.byIdServer(source.getServer(), id);
      if (opt.isEmpty()) {
         source.sendFailure(cmd("error.invalid_quest", id));
         return 0;
      }

      QuestData.Quest q = opt.get();

      for (ServerPlayer player : targets) {
         QuestTracker.forceCompleteWithoutRewards(q, player);
         BoundlessNetwork.sendProgressMeta(player, q.id);
      }

      source.sendSuccess(() -> cmd("complete.quest.success", q.id, targets.size()), false);
      return targets.size();
   }

   private static int redeemAll(CommandSourceStack source, Collection<ServerPlayer> targets) {
      if (targets.isEmpty()) {
         source.sendFailure(cmd("error.no_targets"));
         return 0;
      }

      int redeemedCount = 0;

      for (ServerPlayer player : targets) {
         for (QuestData.Quest q : QuestData.allServer(source.getServer())) {
            QuestTracker.forceCompleteWithoutRewards(q, player);
            if (QuestTracker.serverRedeem(q, player)) {
               BoundlessNetwork.sendStatus(player, q.id, QuestTracker.Status.REDEEMED.name());
               BoundlessNetwork.sendProgressMeta(player, q.id);
               redeemedCount++;
            }
         }
      }

      int finalRedeemedCount = redeemedCount;
      source.sendSuccess(() -> cmd("redeem.all.success", finalRedeemedCount, targets.size()), false);
      return redeemedCount;
   }

   private static int redeemQuest(CommandSourceStack source, Collection<ServerPlayer> targets, String id) {
      if (targets.isEmpty()) {
         source.sendFailure(cmd("error.no_targets"));
         return 0;
      }

      Optional<QuestData.Quest> opt = QuestData.byIdServer(source.getServer(), id);
      if (opt.isEmpty()) {
         source.sendFailure(cmd("error.invalid_quest", id));
         return 0;
      }

      QuestData.Quest q = opt.get();
      int redeemedPlayers = 0;

      for (ServerPlayer player : targets) {
         QuestTracker.forceCompleteWithoutRewards(q, player);
         if (QuestTracker.serverRedeem(q, player)) {
            BoundlessNetwork.sendStatus(player, q.id, QuestTracker.Status.REDEEMED.name());
            BoundlessNetwork.sendProgressMeta(player, q.id);
            redeemedPlayers++;
         }
      }

      int finalRedeemedPlayers = redeemedPlayers;
      source.sendSuccess(() -> cmd("redeem.quest.success", q.id, finalRedeemedPlayers), false);
      return redeemedPlayers;
   }

   private static int setQuestPackEnabled(CommandSourceStack source, String id, boolean enabled) {
      String key = id == null ? "" : id.trim();
      if (key.isBlank()) {
         source.sendFailure(cmd("error.questpack_id_required"));
         return 0;
      } else {
         Path packRoot = INSTANCE_QUEST_PACKS_ROOT.resolve(key);
         if (!Files.isDirectory(packRoot)) {
            source.sendFailure(cmd("error.unknown_questpack", key));
            return 0;
         } else {
            Config.setQuestPackApplied(key, enabled);
            MinecraftServer server = source.getServer();
            BoundlessNetwork.reloadAndSyncAll(server);
            source.sendSuccess(() -> cmd(enabled ? "questpack.enable.success" : "questpack.disable.success", key), true);
            return 1;
         }
      }
   }

   private static int listQuestPacks(CommandSourceStack source) {
      Map<String, Boolean> packs = listInstanceQuestPacks();
      if (packs.isEmpty()) {
         source.sendSuccess(() -> cmd("questpack.list.empty"), false);
         return 0;
      } else {
         source.sendSuccess(() -> cmd("questpack.list.header"), false);
         packs.forEach(
            (id, enabled) -> source.sendSuccess(() -> cmd("questpack.list.entry", id, cmd(enabled ? "state.enabled" : "state.disabled").getString()), false)
         );
         return packs.size();
      }
   }

   private static Map<String, Boolean> listInstanceQuestPacks() {
      Map<String, Boolean> out = new LinkedHashMap<>();
      if (!Files.isDirectory(INSTANCE_QUEST_PACKS_ROOT)) {
         return out;
      }

      try (DirectoryStream<Path> stream = Files.newDirectoryStream(INSTANCE_QUEST_PACKS_ROOT)) {
         for (Path path : stream) {
            if (Files.isDirectory(path)) {
               String id = path.getFileName() == null ? "" : path.getFileName().toString();
               if (QuestPackStorage.isQuestPackDirectoryName(id)) {
                  out.put(id, readQuestPackEnabled(path));
               }
            }
         }
      } catch (Exception e) {
         BoundlessDebug.warnRateLimited("questpack-command-list", 5000L, "could not list questpacks in {}", INSTANCE_QUEST_PACKS_ROOT, e);
      }

      return out;
   }

   private static boolean readQuestPackEnabled(Path packRoot) {
      String id = packRoot != null && packRoot.getFileName() != null ? packRoot.getFileName().toString() : "";
      Boolean enabledFromPackJson = readEnabledFlag(packRoot.resolve("boundless").resolve("pack.json"));
      boolean defaultEnabled;
      if (enabledFromPackJson != null) {
         defaultEnabled = enabledFromPackJson;
      } else {
         Boolean enabledFromMcmeta = readEnabledFlag(packRoot.resolve("pack.mcmeta"));
         defaultEnabled = enabledFromMcmeta == null || enabledFromMcmeta;
      }

      return Config.isQuestPackApplied(id, defaultEnabled);
   }

   private static Boolean readEnabledFlag(Path metaPath) {
      if (metaPath != null && Files.exists(metaPath)) {
         try (BufferedReader reader = Files.newBufferedReader(metaPath, StandardCharsets.UTF_8)) {
            if (!(JsonParser.parseReader(reader) instanceof JsonObject root)) {
               return null;
            } else if (root.has("boundless") && root.get("boundless").isJsonObject()) {
               JsonObject boundless = root.getAsJsonObject("boundless");
               if (!boundless.has("enabled")) {
                  return null;
               } else {
                  JsonElement enabled = boundless.get("enabled");
                  if (enabled == null || !enabled.isJsonPrimitive()) {
                     return null;
                  } else {
                     return enabled.getAsJsonPrimitive().isBoolean() ? enabled.getAsBoolean() : Boolean.parseBoolean(enabled.getAsString());
                  }
               }
            } else {
               return null;
            }
         } catch (Exception ignored) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static Component cmd(String key, Object... args) {
      return Component.translatable("commands.boundless." + key, args);
   }
}
