package net.revilodev.boundless.quest;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class KillCounterState extends SavedData {
   private static final Codec<KillCounterState> CODEC = CompoundTag.CODEC.xmap(KillCounterState::load, KillCounterState::save);
   private static final SavedDataType<KillCounterState> TYPE = new SavedDataType(
      Identifier.withDefaultNamespace("boundless_kills"), KillCounterState::new, CODEC
   );
   private final Map<String, Map<String, Integer>> byPlayer = new HashMap<>();

   public static KillCounterState get(ServerLevel level) {
      ServerLevel overworld = level.getServer().overworld();
      return (KillCounterState)overworld.getDataStorage().computeIfAbsent(TYPE);
   }

   private KillCounterState() {
   }

   public static KillCounterState load(CompoundTag tag) {
      KillCounterState s = new KillCounterState();

      for (String player : tag.keySet()) {
         CompoundTag inner = tag.getCompoundOrEmpty(player);
         Map<String, Integer> m = new HashMap<>();

         for (String k : inner.keySet()) {
            m.put(k, inner.getIntOr(k, 0));
         }

         s.byPlayer.put(player, m);
      }

      return s;
   }

   private CompoundTag save() {
      CompoundTag tag = new CompoundTag();

      for (Entry<String, Map<String, Integer>> e : this.byPlayer.entrySet()) {
         CompoundTag inner = new CompoundTag();

         for (Entry<String, Integer> v : e.getValue().entrySet()) {
            inner.putInt(v.getKey(), v.getValue());
         }

         tag.put(e.getKey(), inner);
      }

      return tag;
   }

   public void inc(UUID player, String entityId) {
      Map<String, Integer> m = this.byPlayer.computeIfAbsent(player.toString(), k -> new HashMap<>());
      m.put(entityId, m.getOrDefault(entityId, 0) + 1);
      this.setDirty();
   }

   public int get(UUID player, String entityId) {
      Map<String, Integer> m = this.byPlayer.get(player.toString());
      return m == null ? 0 : m.getOrDefault(entityId, 0);
   }

   public Map<String, Integer> snapshotFor(UUID player) {
      Map<String, Integer> m = this.byPlayer.get(player.toString());
      return m == null ? Map.of() : Map.copyOf(m);
   }
}
