package net.revilodev.boundless.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public record QuestToastPayload(String questId) {
   public static final Identifier ID = Identifier.fromNamespaceAndPath("boundless", "quest_toast");
   public static final StreamCodec<FriendlyByteBuf, QuestToastPayload> CODEC = StreamCodec.of(
      (buf, msg) -> buf.writeUtf(msg.questId), buf -> new QuestToastPayload(buf.readUtf())
   );
}
