package fr.citizen.magie;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.util.HashSet;
import java.util.Locale;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Lit la faction (Citizen Factions) et les mancies (Citizen Mancie) d'un joueur, sans dépendance directe. */
public final class Droits {
    private static boolean avertiFaction;
    private static boolean avertiMancie;

    private Droits() {}

    /** Étiquettes du joueur : "faction:dragonnier", "mancie:pyromancie", "mancie:toutes"... */
    public static Set<String> de(ServerPlayer j) {
        Set<String> s = new HashSet<>();
        faction(j.getUUID(), s);
        mancies(j, s);
        return s;
    }

    public static boolean peutPasser(Zone z, Set<String> etiquettes) {
        if (!z.bloquante()) return true;
        for (String p : z.passage) if (etiquettes.contains(p)) return true;
        return false;
    }

    private static void faction(UUID id, Set<String> s) {
        try {
            Class<?> c = Class.forName("fr.citizen.factions.platform.FactionRuntime");
            Object rt = c.getMethod("current").invoke(null);
            if (rt == null) return;
            Object service = c.getMethod("service").invoke(rt);
            Object f = service.getClass().getMethod("factionOf", UUID.class).invoke(service, id);
            if (f != null) s.add("faction:" + String.valueOf(f.getClass().getMethod("id").invoke(f)).toLowerCase(Locale.ROOT));
        } catch (ClassNotFoundException e) {
            // Citizen Factions absent
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!avertiFaction) CitizenMagie.LOGGER.warn("[Citizen Magie] Lecture de Citizen Factions impossible : {}", e.toString());
            avertiFaction = true;
        }
    }

    @SuppressWarnings("unchecked")
    private static void mancies(ServerPlayer j, Set<String> s) {
        try {
            Object champ = Class.forName("fr.citizen.mancie.spell.ModAttachments").getField("DATA").get(null);
            Object donnees = j.getData(((Supplier<AttachmentType<Object>>) champ).get());
            for (Object sort : (List<?>) donnees.getClass().getMethod("known").invoke(donnees)) {
                Object m = sort.getClass().getMethod("mancie").invoke(sort);
                s.add("mancie:" + m.getClass().getMethod("id").invoke(m));
                s.add("mancie:toutes");
            }
        } catch (ClassNotFoundException e) {
            // Citizen Mancie absent
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!avertiMancie) CitizenMagie.LOGGER.warn("[Citizen Magie] Lecture de Citizen Mancie impossible : {}", e.toString());
            avertiMancie = true;
        }
    }

    /** Identifiants des factions existantes, pour l'aide à la saisie. */
    public static List<String> factions() {
        try {
            Class<?> c = Class.forName("fr.citizen.factions.platform.FactionRuntime");
            Object service = c.getMethod("service").invoke(c.getMethod("current").invoke(null));
            List<String> l = new java.util.ArrayList<>();
            for (Object f : (java.util.Collection<?>) service.getClass().getMethod("factions").invoke(service))
                l.add(String.valueOf(f.getClass().getMethod("id").invoke(f)).toLowerCase(Locale.ROOT));
            if (!l.isEmpty()) return l;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // liste par défaut
        }
        return List.of("dragonnier", "chasseur");
    }
}
