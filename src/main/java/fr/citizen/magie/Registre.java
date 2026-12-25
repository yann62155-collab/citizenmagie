package fr.citizen.magie;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/** Magies enregistrées dans la sauvegarde de chaque monde. */
public final class Registre extends SavedData {
    private static final Factory<Registre> FABRIQUE = new Factory<>(Registre::new, Registre::charger, null);

    public final List<Zone> zones = new ArrayList<>();
    private int suivant = 1;

    public static Registre de(ServerLevel monde) {
        return monde.getDataStorage().computeIfAbsent(FABRIQUE, "citizenmagie");
    }

    public int prochainId() {
        return suivant++;
    }

    private static Registre charger(CompoundTag t, HolderLookup.Provider p) {
        Registre r = new Registre();
        r.suivant = Math.max(1, t.getInt("suivant"));
        ListTag l = t.getList("zones", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) r.zones.add(Zone.lire(l.getCompound(i)));
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
        ListTag l = new ListTag();
        for (Zone z : zones) l.add(z.ecrire());
        t.put("zones", l);
        t.putInt("suivant", suivant);
        return t;
    }
}
