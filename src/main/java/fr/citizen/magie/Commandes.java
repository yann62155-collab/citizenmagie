package fr.citizen.magie;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** /magie : réservé au staff (permission 2). */
public final class Commandes {
    private static final int OR = 0xFFD76A;
    private static final int ROUGE = 0xFF7A70;
    private static final int PORTEE = 64;
    private static final int VOLUME_RUNES = 60000;

    private static final SuggestionProvider<CommandSourceStack> COULEURS = (c, b) ->
            SharedSuggestionProvider.suggest(Arrays.stream(Couleur.values()).map(x -> x.id), b);

    private static final SuggestionProvider<CommandSourceStack> PASSAGES = (c, b) -> {
        List<String> l = new ArrayList<>(List.of("personne", "joueurs", "mancie:toutes"));
        for (Couleur x : Couleur.values()) l.add("mancie:" + x.id);
        for (String f : Droits.factions()) l.add("faction:" + f);
        int debut = b.getRemaining().lastIndexOf(' ') + 1;
        String mot = b.getRemaining().substring(debut).toLowerCase(Locale.ROOT);
        var s = b.createOffset(b.getStart() + debut);
        for (String x : l) if (x.startsWith(mot) || x.contains(":" + mot)) s.suggest(x);
        return s.buildFuture();
    };

    private Commandes() {}

    public static void enregistrer(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> m = Commands.literal("magie").requires(s -> s.hasPermission(2)).executes(Commandes::aide);
        for (Zone.Forme f : Zone.Forme.values())
            m.then(Commands.literal(f.id).then(Commands.argument("magie", StringArgumentType.word()).suggests(COULEURS)
                    .executes(c -> creer(c, f))));
        m.then(Commands.literal("pos1").executes(c -> position(c, 0)));
        m.then(Commands.literal("pos2").executes(c -> position(c, 1)));
        m.then(Commands.literal("passage").then(Commands.argument("qui", StringArgumentType.greedyString()).suggests(PASSAGES)
                .executes(Commandes::passage)));
        m.then(Commands.literal("voir")
                .then(Commands.literal("toujours").executes(c -> modifier(c, z -> z.enApprochant = false, "les runes sont toujours visibles")))
                .then(Commands.literal("approche").executes(c -> modifier(c, z -> z.enApprochant = true, "les runes apparaissent quand on s'approche"))));
        m.then(Commands.literal("puissance").then(Commands.argument("valeur", FloatArgumentType.floatArg(0.3F, 1.6F)).executes(c -> {
            float v = FloatArgumentType.getFloat(c, "valeur");
            return modifier(c, z -> z.puissance = v, "puissance " + v);
        })));
        m.then(Commands.literal("couleur").then(Commands.argument("magie", StringArgumentType.word()).suggests(COULEURS).executes(c -> {
            Couleur x = Couleur.parId(StringArgumentType.getString(c, "magie"));
            if (x == null) return erreur(c, "Magie inconnue.");
            return modifier(c, z -> z.couleur = x, x.nom);
        })));
        m.then(Commands.literal("liste").executes(Commandes::liste));
        m.then(Commands.literal("enlever").executes(c -> enlever(c, proche(c)))
                .then(Commands.argument("numero", IntegerArgumentType.integer(1)).executes(c -> {
                    int id = IntegerArgumentType.getInteger(c, "numero");
                    Zone z = null;
                    for (Zone x : Registre.de(c.getSource().getLevel()).zones) if (x.id == id) z = x;
                    return enlever(c, z);
                })));
        d.register(m);
    }

    private static int aide(CommandContext<CommandSourceStack> c) {
        dire(c, "Citizen Magie : sélectionne une zone avec //wand, puis :");
        for (String s : new String[]{
                "/magie barriere|dome|cercle|runes <magie> : créer",
                "/magie passage personne|joueurs|faction:...|mancie:... : qui peut passer (plusieurs possibles)",
                "/magie voir toujours|approche : quand les runes apparaissent",
                "/magie couleur <magie>, /magie puissance <0.3 à 1.6>",
                "/magie liste, /magie enlever [numéro]",
                "Les réglages s'appliquent à la magie la plus proche de toi."}) dire(c, s);
        return 1;
    }

    private static int position(CommandContext<CommandSourceStack> c, int coin) throws CommandSyntaxException {
        ServerPlayer j = c.getSource().getPlayerOrException();
        Selection.poser(j, coin, j.blockPosition());
        dire(c, "Position " + (coin + 1) + " : " + j.blockPosition().toShortString());
        return 1;
    }

    private static int creer(CommandContext<CommandSourceStack> c, Zone.Forme forme) throws CommandSyntaxException {
        ServerPlayer j = c.getSource().getPlayerOrException();
        ServerLevel monde = c.getSource().getLevel();
        Couleur couleur = Couleur.parId(StringArgumentType.getString(c, "magie"));
        if (couleur == null) return erreur(c, "Magie inconnue. Choix : " + String.join(", ", Arrays.stream(Couleur.values()).map(x -> x.id).toList()));
        Selection s;
        try {
            s = Selection.de(j);
        } catch (Selection.Erreur e) {
            return erreur(c, e.getMessage());
        }
        BlockPos a = s.min(), b = s.max();
        long lx = b.getX() - a.getX() + 1L, ly = b.getY() - a.getY() + 1L, lz = b.getZ() - a.getZ() + 1L;
        double cx = a.getX() + lx / 2.0, cz = a.getZ() + lz / 2.0, r = Math.max(lx, lz) / 2.0, cy = a.getY();
        if (forme == Zone.Forme.RUNES && lx * ly * lz > VOLUME_RUNES)
            return erreur(c, "Sélection trop grande pour des runes (maximum " + VOLUME_RUNES + " blocs).");
        if (Math.max(lx, Math.max(ly, lz)) > 256) return erreur(c, "Sélection trop grande (maximum 256 blocs de long).");
        if (forme == Zone.Forme.DOME || forme == Zone.Forme.CERCLE) {
            if (r < 2) return erreur(c, "Sélection trop petite : il faut au moins 4 blocs de large.");
            if (forme == Zone.Forme.DOME && s.sphere()) {
                cy = a.getY() + ly / 2.0;
            } else {
                // Sélection prise sur le sol : la magie se pose juste au-dessus.
                BlockPos centre = BlockPos.containing(cx, s.sphere() ? a.getY() + ly / 2.0 : a.getY(), cz);
                BlockState bloc = monde.getBlockState(centre);
                cy = centre.getY() + (bloc.isCollisionShapeFullBlock(monde, centre) ? 1 : 0);
            }
        }
        Registre reg = Registre.de(monde);
        Zone z = new Zone(reg.prochainId(), forme, couleur, a, b, cx, cy, cz, r);
        z.creation = monde.getGameTime();
        if (forme == Zone.Forme.CERCLE) z.passage.add("joueurs");
        reg.zones.add(z);
        Serveur.modifie(monde);
        Selection.oublier(j);
        Vec3 son = z.limites.getCenter();
        monde.playSound(null, son.x, son.y, son.z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.4F, 1.3F);
        monde.playSound(null, son.x, son.y, son.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2F, 0.7F);
        dire(c, forme.nom + " n°" + z.id + " créé(e) en " + couleur.nom + "."
                + (forme == Zone.Forme.RUNES ? "" : " Passage : " + qui(z) + " (change avec /magie passage)."));
        return 1;
    }

    private static int passage(CommandContext<CommandSourceStack> c) {
        List<String> l = new ArrayList<>();
        List<String> factions = Droits.factions();
        for (String mot : StringArgumentType.getString(c, "qui").toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            if (mot.equals("personne")) continue;
            boolean ok = mot.equals("joueurs") || mot.equals("mancie:toutes")
                    || mot.startsWith("mancie:") && Couleur.parId(mot.substring(7)) != null
                    || mot.startsWith("faction:") && factions.contains(mot.substring(8));
            if (!ok) return erreur(c, "« " + mot + " » n'est pas reconnu. Exemple : /magie passage mancie:toutes faction:dragonnier");
            if (!l.contains(mot)) l.add(mot);
        }
        Zone p = proche(c);
        if (p != null && p.forme == Zone.Forme.RUNES) return erreur(c, "La magie la plus proche est faite de runes gravées : elles ne bloquent personne.");
        return modifier(c, z -> {
            z.passage.clear();
            z.passage.addAll(l);
        }, l.isEmpty() ? "personne ne peut passer" : "peuvent passer : " + String.join(", ", l));
    }

    private static int modifier(CommandContext<CommandSourceStack> c, Consumer<Zone> action, String resultat) {
        Zone z = proche(c);
        if (z == null) return erreur(c, "Aucune magie à moins de " + PORTEE + " blocs.");
        action.accept(z);
        Serveur.modifie(c.getSource().getLevel());
        dire(c, z.forme.nom + " n°" + z.id + " : " + resultat + ".");
        return 1;
    }

    private static int enlever(CommandContext<CommandSourceStack> c, Zone z) {
        if (z == null) return erreur(c, "Aucune magie trouvée. Regarde les numéros avec /magie liste.");
        Registre.de(c.getSource().getLevel()).zones.remove(z);
        Serveur.modifie(c.getSource().getLevel());
        Vec3 p = z.limites.getCenter();
        c.getSource().getLevel().playSound(null, p.x, p.y, p.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.4F, 1.2F);
        dire(c, z.forme.nom + " n°" + z.id + " enlevé(e).");
        return 1;
    }

    private static int liste(CommandContext<CommandSourceStack> c) {
        List<Zone> l = Registre.de(c.getSource().getLevel()).zones;
        if (l.isEmpty()) dire(c, "Aucune magie dans ce monde.");
        for (Zone z : l) dire(c, "n°" + z.id + " " + z.forme.nom + ", " + z.couleur.nom + ", en " + BlockPos.containing(z.limites.getCenter()).toShortString()
                + (z.forme == Zone.Forme.RUNES ? "" : ", passage : " + qui(z)));
        return l.size();
    }

    private static String qui(Zone z) {
        return z.passage.isEmpty() ? "personne" : String.join(", ", z.passage);
    }

    private static Zone proche(CommandContext<CommandSourceStack> c) {
        Zone m = null;
        double d = PORTEE;
        for (Zone z : Registre.de(c.getSource().getLevel()).zones) {
            double x = z.distance(c.getSource().getPosition());
            // À égalité (magies superposées), la plus récente gagne.
            if (x <= d) {
                d = x;
                m = z;
            }
        }
        return m;
    }

    private static void dire(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Component.literal(s).withColor(OR), false);
    }

    private static int erreur(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendFailure(Component.literal(s).withColor(ROUGE));
        return 0;
    }
}
