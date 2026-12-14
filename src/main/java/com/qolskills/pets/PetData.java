package com.qolskills.pets;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** Mascota: dueño, color del collar (DyeColor id), color del nombre (RGB), hambre 0..20 y si está quieta. */
public record PetData(UUID owner, int collar, int nameColor, int hunger, long hungerTime, boolean sit) {
    public static final PetData NONE = new PetData(new UUID(0, 0), 14, 0xFFFFFF, 20, 0, false);
    public static final Codec<PetData> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("owner").forGetter(PetData::owner),
            Codec.INT.fieldOf("collar").forGetter(PetData::collar),
            Codec.INT.fieldOf("name_color").forGetter(PetData::nameColor),
            Codec.INT.fieldOf("hunger").forGetter(PetData::hunger),
            Codec.LONG.fieldOf("hunger_time").forGetter(PetData::hungerTime),
            Codec.BOOL.optionalFieldOf("sit", false).forGetter(PetData::sit)).apply(i, PetData::new));

    public boolean none() { return owner.getMostSignificantBits() == 0 && owner.getLeastSignificantBits() == 0; }

    public PetData withLook(int collar, int nameColor) { return new PetData(owner, collar, nameColor, hunger, hungerTime, sit); }

    public PetData withHunger(int h, long t) { return new PetData(owner, collar, nameColor, Math.max(0, Math.min(20, h)), t, sit); }

    public PetData withSit(boolean s) { return new PetData(owner, collar, nameColor, hunger, hungerTime, s); }
}
