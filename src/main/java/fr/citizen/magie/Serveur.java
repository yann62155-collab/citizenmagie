package fr.citizen.magie;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = CitizenMagie.MODID)
public final class Serveur {
    private static final class Suivi {
        Vec3 position;
        ResourceKey<Level> monde;
        Set<String> etiquettes = new HashSet<>();
        String envoye = "";
    }

    private static final Map<UUID, Suivi> SUIVIS = new HashMap<>();
    private static int version;
    private static int tic;

    private Serveur() {}

    private static Suivi suivi(ServerPlayer j) {
        return SUIVIS.computeIfAbsent(j.getUUID(), k -> new Suivi());
    }

    /** À appeler après toute modification d'une magie. */
    public static void modifie(ServerLevel monde) {
        Registre.de(monde).setDirty();
        version++;
        for (ServerPlayer j : monde.players()) actualiser(j);
    }

    private static boolean libre(ServerPlayer j) {
        GameType mode = j.gameMode.getGameModeForPlayer();
        return mode == GameType.CREATIVE || mode == GameType.SPECTATOR;
    }

    static Vec3 bloquer(Entity e, AABB boite, Vec3 m) {
        if (!(e.level() instanceof ServerLevel monde)) return m;
        boolean monstre = e instanceof Enemy;
        if (!monstre && !(e instanceof ServerPlayer) && e.getPassengers().isEmpty()) return m;
        List<Zone> zones = Registre.de(monde).zones;
        if (zones.isEmpty()) return m;
        Vec3 r = m;
        for (Zone z : zones) if (z.bloquante() && interdit(e, z, monstre)) r = z.bloquer(boite, r);
        return r;
    }

    private static boolean interdit(Entity e, Zone z, boolean monstre) {
        if (monstre) return true;
        if (e instanceof ServerPlayer j) return !libre(j) && !Droits.peutPasser(z, suivi(j).etiquettes);
        for (Entity p : e.getPassengers()) if (p instanceof ServerPlayer && interdit(p, z, false)) return true;
        return false;
    }

    @SubscribeEvent
    public static void tic(ServerTickEvent.Post event) {
        tic++;
        for (ServerPlayer j : event.getServer().getPlayerList().getPlayers()) {
            Suivi s = suivi(j);
            if ((tic + j.getId()) % 20 == 0) actualiser(j);
            if ((tic + j.getId()) % 8 == 0) particules(j);
            surveiller(j, s);
        }
    }

    /** Joueurs sans le mod (console) ou client modifié : le serveur ramène devant la barrière. */
    private static void surveiller(ServerPlayer j, Suivi s) {
        Vec3 ici = j.position();
        if (s.position != null && s.monde == j.level().dimension() && !j.isPassenger() && j.isAlive() && !libre(j)) {
            Vec3 d = ici.subtract(s.position);
            double l = d.lengthSqr();
            if (l > 1.0E-6 && l < 100) {
                Vec3 ok = bloquer(j, j.getBoundingBox().move(-d.x, -d.y, -d.z), d);
                if (ok != d && ok.distanceToSqr(d) > 0.0025) {
                    ici = s.position.add(ok);
                    j.connection.teleport(ici.x, ici.y, ici.z, j.getYRot(), j.getXRot());
                }
            }
        }
        s.position = ici;
        s.monde = j.level().dimension();
    }

    private static void actualiser(ServerPlayer j) {
        ServerLevel monde = j.serverLevel();
        Suivi s = suivi(j);
        List<Zone> zones = Registre.de(monde).zones;
        s.etiquettes = zones.isEmpty() ? Set.of() : Droits.de(j);
        StringBuilder cle = new StringBuilder(monde.dimension().location().toString()).append('#').append(version).append('#');
        for (Zone z : zones) cle.append(Droits.peutPasser(z, s.etiquettes) ? '1' : '0');
        if (cle.toString().equals(s.envoye) || !j.connection.hasChannel(ZonesPayload.TYPE)) return;
        s.envoye = cle.toString();
        ListTag l = new ListTag();
        for (Zone z : zones) {
            CompoundTag t = z.ecrire();
            t.putBoolean("passe", Droits.peutPasser(z, s.etiquettes));
            t.putInt("age", (int) Math.max(0, Math.min(100000, monde.getGameTime() - z.creation)));
            l.add(t);
        }
        CompoundTag t = new CompoundTag();
        t.put("zones", l);
        PacketDistributor.sendToPlayer(j, new ZonesPayload(t));
    }

    /** Rendu en particules pour les joueurs qui n'ont pas le mod. */
    private static void particules(ServerPlayer j) {
        if (j.connection.hasChannel(ZonesPayload.TYPE)) return;
        ServerLevel monde = j.serverLevel();
        for (Zone z : Registre.de(monde).zones) {
            double d = z.distance(j.position());
            if (d > (z.enApprochant ? 7 : 32)) continue;
            Vector3f c = Vec3.fromRGB24(z.couleur.teinte).toVector3f();
            DustParticleOptions poudre = new DustParticleOptions(c, 1.3F);
            for (int i = 0; i < 30; i++) {
                Vec3 p = z.pointAuHasard(monde.random);
                monde.sendParticles(j, poudre, true, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
    }

    @SubscribeEvent
    public static void connexion(PlayerEvent.PlayerLoggedInEvent e) {
        SUIVIS.remove(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer j) actualiser(j);
    }

    @SubscribeEvent
    public static void deconnexion(PlayerEvent.PlayerLoggedOutEvent e) {
        SUIVIS.remove(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer j) Selection.oublier(j);
    }

    @SubscribeEvent
    public static void monde(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer j) actualiser(j);
    }

    @SubscribeEvent
    public static void perle(EntityTeleportEvent.EnderPearl e) {
        teleportation(e, e.getPlayer());
    }

    @SubscribeEvent
    public static void chorus(EntityTeleportEvent.ChorusFruit e) {
        if (e.getEntity() instanceof ServerPlayer j) teleportation(e, j);
    }

    @SubscribeEvent
    public static void commandeTp(EntityTeleportEvent.TeleportCommand e) {
        if (e.getEntity() instanceof ServerPlayer j) suivi(j).position = null;
    }

    private static <E extends EntityTeleportEvent & net.neoforged.bus.api.ICancellableEvent> void teleportation(E e, ServerPlayer j) {
        Vec3 d = e.getTarget().subtract(j.position());
        if (bloquer(j, j.getBoundingBox(), d) != d) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void commandes(RegisterCommandsEvent e) {
        Commandes.enregistrer(e.getDispatcher());
    }

    @SubscribeEvent
    public static void arret(ServerStoppedEvent e) {
        SUIVIS.clear();
    }
}
