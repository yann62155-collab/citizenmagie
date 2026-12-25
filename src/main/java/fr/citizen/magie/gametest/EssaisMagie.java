package fr.citizen.magie.gametest;

import fr.citizen.magie.CitizenMagie;
import fr.citizen.magie.Couleur;
import fr.citizen.magie.Droits;
import fr.citizen.magie.Registre;
import fr.citizen.magie.Serveur;
import fr.citizen.magie.Zone;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;

/** Vérifications lancées par gradle runGameTestServer, jamais en jeu normal. */
@GameTestHolder(CitizenMagie.MODID)
@PrefixGameTestTemplate(false)
public final class EssaisMagie {
    private static final int Y = 200;

    private EssaisMagie() {}

    private static ServerPlayer joueur(GameTestHelper h, double x, double z) {
        ServerPlayer j = h.makeMockServerPlayerInLevel();
        j.setGameMode(GameType.SURVIVAL);
        j.moveTo(x, Y, z, 0, 0);
        return j;
    }

    private static boolean avance(ServerPlayer j, double x, double z, double dz, double ligne) {
        j.moveTo(x, Y, z, 0, 0);
        j.noPhysics = false;
        j.move(MoverType.SELF, new Vec3(0, 0, dz));
        return j.getZ() > ligne;
    }

    @GameTest(template = "empty", batch = "a")
    public static void barriereCommandesEtDroits(GameTestHelper h) {
        ServerLevel m = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        double x = o.getX() + 0.5, z = o.getZ() + 0.5;
        ServerPlayer j = joueur(h, x, z);
        var src = j.createCommandSourceStack().withPermission(4);
        var cmd = m.getServer().getCommands();
        j.moveTo(x - 3, Y - 2, z + 3, 0, 0);
        cmd.performPrefixedCommand(j.createCommandSourceStack().withPermission(4), "magie pos1");
        j.moveTo(x + 3, Y + 4, z + 3, 0, 0);
        cmd.performPrefixedCommand(j.createCommandSourceStack().withPermission(4), "magie pos2");
        cmd.performPrefixedCommand(j.createCommandSourceStack().withPermission(4), "magie barriere luminomancie");
        var zones = Registre.de(m).zones;
        h.assertTrue(zones.size() == 1, "barrière créée par la commande");
        double ligne = z + 3;
        h.assertFalse(avance(j, x, z, 5, ligne), "joueur normal bloqué");
        h.assertTrue(avance(j, x + 8, z, 5, ligne), "libre à côté de la barrière");
        j.setGameMode(GameType.CREATIVE);
        h.assertTrue(avance(j, x, z, 5, ligne), "créatif libre");
        j.setGameMode(GameType.SURVIVAL);
        Zombie zombie = new Zombie(EntityType.ZOMBIE, m);
        zombie.moveTo(x, Y, z, 0, 0);
        zombie.move(MoverType.SELF, new Vec3(0, 0, 5));
        h.assertTrue(zombie.getZ() < ligne, "monstre bloqué");

        cmd.performPrefixedCommand(src, "magie passage faction:dragonnier mancie:toutes");
        Zone b = zones.get(0);
        h.assertTrue(b.passage.size() == 2, "passage enregistré : " + b.passage);
        h.assertTrue(Droits.peutPasser(b, Set.of("faction:dragonnier")), "dragonnier autorisé");
        h.assertTrue(Droits.peutPasser(b, Set.of("mancie:pyromancie", "mancie:toutes")), "mancien autorisé");
        h.assertFalse(Droits.peutPasser(b, Set.of("faction:chasseur")), "chasseur refusé");
        h.assertFalse(avance(j, x, z, 5, ligne), "sans faction toujours bloqué");
        Zone copie = Zone.lire(b.ecrire());
        h.assertTrue(copie.passage.equals(b.passage) && copie.min.equals(b.min) && copie.couleur == b.couleur, "sauvegarde fidèle");

        cmd.performPrefixedCommand(src, "magie passage joueurs");
        h.assertTrue(avance(j, x, z, 5, ligne), "ouvert à tous");
        cmd.performPrefixedCommand(src, "magie enlever");
        h.assertTrue(zones.isEmpty(), "barrière enlevée");
        j.discard();
        h.succeed();
    }

    @GameTest(template = "empty", batch = "b")
    public static void domeEtCercle(GameTestHelper h) {
        ServerLevel m = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        double x = o.getX() + 0.5, z = o.getZ() + 0.5;
        ServerPlayer j = joueur(h, x, z);
        for (Zone.Forme f : new Zone.Forme[]{Zone.Forme.DOME, Zone.Forme.CERCLE}) {
            Zone d = new Zone(900, f, Couleur.PYROMANCIE, BlockPos.containing(x, Y, z + 10), BlockPos.containing(x, Y, z + 10), x, Y, z + 10, 6);
            Registre.de(m).zones.add(d);
            Serveur.modifie(m);
            h.assertFalse(avance(j, x, z, 12, z + 4), f.nom + " : entrée refusée");
            h.assertFalse(avance(j, x, z + 10, 12, z + 16), f.nom + " : sortie refusée");
            d.passage.add("joueurs");
            h.assertTrue(avance(j, x, z, 12, z + 4), f.nom + " : entrée permise");
            Registre.de(m).zones.remove(d);
        }
        Serveur.modifie(m);
        j.discard();
        h.succeed();
    }
}
