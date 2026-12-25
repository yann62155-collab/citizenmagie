package fr.citizen.magie;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Sélection WorldEdit du joueur, ou à défaut /magie pos1 et /magie pos2. */
public record Selection(BlockPos min, BlockPos max, boolean sphere) {
    private static final Map<UUID, BlockPos[]> MANUELLES = new HashMap<>();

    public static class Erreur extends Exception {
        public Erreur(String m) {
            super(m);
        }
    }

    public static void poser(ServerPlayer j, int coin, BlockPos p) {
        MANUELLES.computeIfAbsent(j.getUUID(), k -> new BlockPos[2])[coin] = p;
    }

    public static void oublier(ServerPlayer j) {
        MANUELLES.remove(j.getUUID());
    }

    public static Selection de(ServerPlayer j) throws Erreur {
        BlockPos[] m = MANUELLES.get(j.getUUID());
        if (m != null && m[0] != null && m[1] != null) return entre(m[0], m[1], false);
        String aide = "Aucune sélection. Prends la hache avec //wand (ou fais /magie pos1 puis /magie pos2).";
        try {
            Class<?> we = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object sessions = we.getMethod("getSessionManager").invoke(we.getMethod("getInstance").invoke(null));
            Object session = Class.forName("com.sk89q.worldedit.session.SessionManager")
                    .getMethod("findByName", String.class).invoke(sessions, j.getGameProfile().getName());
            if (session == null) throw new Erreur(aide);
            Class<?> ls = Class.forName("com.sk89q.worldedit.LocalSession");
            Object monde = ls.getMethod("getSelectionWorld").invoke(session);
            if (monde == null) throw new Erreur(aide);
            Object region;
            try {
                region = ls.getMethod("getSelection", Class.forName("com.sk89q.worldedit.world.World")).invoke(session, monde);
            } catch (InvocationTargetException e) {
                throw new Erreur("Sélection WorldEdit incomplète : il faut les deux positions.");
            }
            Class<?> reg = Class.forName("com.sk89q.worldedit.regions.Region");
            return entre(pos(reg.getMethod("getMinimumPoint").invoke(region)), pos(reg.getMethod("getMaximumPoint").invoke(region)),
                    region.getClass().getSimpleName().contains("Ellipsoid"));
        } catch (ClassNotFoundException e) {
            throw new Erreur("WorldEdit n'est pas installé : utilise /magie pos1 puis /magie pos2.");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            CitizenMagie.LOGGER.warn("[Citizen Magie] Lecture de la sélection WorldEdit impossible", e);
            throw new Erreur("Impossible de lire la sélection WorldEdit : utilise /magie pos1 puis /magie pos2.");
        }
    }

    private static Selection entre(BlockPos a, BlockPos b, boolean sphere) {
        return new Selection(
                new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ())),
                new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())), sphere);
    }

    private static BlockPos pos(Object v) throws ReflectiveOperationException {
        return new BlockPos(coord(v, "x"), coord(v, "y"), coord(v, "z"));
    }

    private static int coord(Object v, String axe) throws ReflectiveOperationException {
        try {
            return ((Number) v.getClass().getMethod(axe).invoke(v)).intValue();
        } catch (NoSuchMethodException e) {
            return ((Number) v.getClass().getMethod("getBlock" + axe.toUpperCase(java.util.Locale.ROOT)).invoke(v)).intValue();
        }
    }
}
