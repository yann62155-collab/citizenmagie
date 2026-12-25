package fr.citizen.magie;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Appelé à chaque déplacement d'entité, côté client et côté serveur. */
public final class Blocage {
    private Blocage() {}

    public static Vec3 appliquer(Entity e, Vec3 m) {
        if (m.lengthSqr() < 1.0E-12) return m;
        if (!e.level().isClientSide) return Serveur.bloquer(e, e.getBoundingBox(), m);
        if (EtatClient.zones.isEmpty()) return m;
        Player moi = e instanceof Player p && p.isLocalPlayer() ? p
                : e.getControllingPassenger() instanceof Player p && p.isLocalPlayer() ? p : null;
        return moi == null ? m : EtatClient.bloquer(moi, e.getBoundingBox(), m);
    }
}
