package com.qolskills.pets;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Dónde está cada mascota (aunque su chunk no esté cargado). Se guarda en el mundo. */
public class PetIndex extends SavedData {
    public record Entry(UUID pet, UUID owner, String name, String type, ResourceLocation dim, BlockPos pos) {}

    public final Map<UUID, Entry> pets = new LinkedHashMap<>();

    public static PetIndex get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(PetIndex::new, PetIndex::load, null), "qolskills_pets");
    }

    private static PetIndex load(CompoundTag tag, HolderLookup.Provider reg) {
        PetIndex x = new PetIndex();
        ListTag l = tag.getList("Pets", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            Entry e = new Entry(t.getUUID("Pet"), t.getUUID("Owner"), t.getString("Name"), t.getString("Type"),
                    ResourceLocation.parse(t.getString("Dim")), BlockPos.of(t.getLong("Pos")));
            x.pets.put(e.pet(), e);
        }
        return x;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
        ListTag l = new ListTag();
        for (Entry e : pets.values()) {
            CompoundTag t = new CompoundTag();
            t.putUUID("Pet", e.pet());
            t.putUUID("Owner", e.owner());
            t.putString("Name", e.name());
            t.putString("Type", e.type());
            t.putString("Dim", e.dim().toString());
            t.putLong("Pos", e.pos().asLong());
            l.add(t);
        }
        tag.put("Pets", l);
        return tag;
    }

    public void put(Entry e) {
        Entry old = pets.put(e.pet(), e);
        if (!e.equals(old)) setDirty();
    }

    public void remove(UUID pet) {
        if (pets.remove(pet) != null) setDirty();
    }
}
