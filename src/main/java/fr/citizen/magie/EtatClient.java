package fr.citizen.magie;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Magies connues du joueur local. */
public final class EtatClient {
    public static volatile List<Zone> zones = List.of();
    /** Appelé avec le point de contact quand une barrière repousse le joueur. */
    public static Consumer<Vec3> contact = p -> {};

    private EtatClient() {}

    public static double secondes() {
        return System.nanoTime() / 1.0E9;
    }

    public static void recevoir(CompoundTag t) {
        List<Zone> l = new ArrayList<>();
        ListTag z = t.getList("zones", Tag.TAG_COMPOUND);
        for (int i = 0; i < z.size(); i++) {
            Zone n = Zone.lire(z.getCompound(i));
            n.passe = z.getCompound(i).getBoolean("passe");
            n.naissance = secondes() - z.getCompound(i).getInt("age") / 20.0;
            for (Zone a : zones) if (a.id == n.id && a.creation == n.creation) n.naissance = a.naissance;
            l.add(n);
        }
        zones = List.copyOf(l);
    }

    public static Vec3 bloquer(Player j, AABB boite, Vec3 m) {
        if (j.isCreative() || j.isSpectator()) return m;
        Vec3 r = m;
        for (Zone z : zones) if (!z.passe && z.bloquante()) r = z.bloquer(boite, r);
        if (r != m) {
            Vec3 ecart = new Vec3(m.x - r.x, 0, m.z - r.z);
            if (ecart.lengthSqr() > 4.0E-4) contact.accept(j.position().add(0, 1.2, 0).add(ecart.normalize().scale(0.35)));
        }
        return r;
    }
}
