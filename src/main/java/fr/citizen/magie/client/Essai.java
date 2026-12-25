package fr.citizen.magie.client;

import fr.citizen.magie.CitizenMagie;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = CitizenMagie.MODID, value = Dist.CLIENT)
public final class Essai {
    static int t = -1, attente; static boolean cree;
    static final String[] PLAN = {
        "0 c time set 18000", "0 c gamerule doDaylightCycle false", "0 c difficulty peaceful", "0 c gamerule doWeatherCycle false",
        "2 c tp @s 0 -58 12 180 0", "40 c fill -8 -60 -1 8 -52 1 stone_bricks", "41 c fill -3 -60 -1 3 -54 1 air",
        "50 c tp @s -3 -60 0", "55 c magie pos1", "60 c tp @s 3 -54 0", "65 c magie pos2", "68 c magie barriere luminomancie",
        "70 c tp @s 4 -58 11 162 2", "88 s pose", "170 s mur",
        "172 c gamemode survival", "175 c tp @s 0 -60 4 180 0", "190 m mur", "205 c magie passage joueurs", "225 m ouvert", "240 c gamemode creative",
        "242 c magie enlever", "244 c tp @s -8 -60 -1", "248 c magie pos1", "252 c tp @s 8 -52 1", "256 c magie pos2", "258 c magie runes dragonblanc",
        "260 c tp @s 3 -57 12 166 0", "340 s runes",
        "342 c tp @s 20 -60 0", "346 c magie pos1", "350 c tp @s 31 -60 11", "354 c magie pos2", "356 c magie dome furynocturne", "358 c tp @s 28 -57 20 168 6", "440 s dome",
        "442 c tp @s 40 -60 0", "446 c magie pos1", "450 c tp @s 51 -60 11", "454 c magie pos2", "456 c magie cercle pyromancie", "458 c tp @s 46 -51 17 180 45", "540 s cercle",
        "542 c time set 6000", "544 c tp @s 28 -57 20 168 6", "620 s jour"};

    @SubscribeEvent
    public static void tic(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (!cree && mc.screen instanceof TitleScreen && mc.getOverlay() == null && ++attente > 40) {
                cree = true;
                mc.createWorldOpenFlows().createFreshLevel("essai", new LevelSettings("essai", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            }
            return;
        }
        if (mc.player == null) return;
        if (mc.screen != null) mc.setScreen(null);
        if (++attente < 200) return;
        t++;
        if (t < 240 || t > 242) mc.player.getAbilities().flying = mc.player.isCreative();
        for (String s : PLAN) {
            String[] p = s.split(" ", 3);
            if (Integer.parseInt(p[0]) != t) continue;
            if (p[1].equals("s")) Screenshot.grab(mc.gameDirectory, p[2] + ".png", mc.getMainRenderTarget(), x -> System.out.println("ESSAI " + x.getString()));
            else if (p[1].equals("m")) {
                double z = mc.player.getZ();
                mc.player.move(MoverType.SELF, new Vec3(0, 0, -6));
                System.out.println("ESSAI deplacement " + p[2] + " : " + z + " -> " + mc.player.getZ());
            } else {
                var srv = mc.getSingleplayerServer();
                srv.execute(() -> {
                    ServerPlayer j = srv.getPlayerList().getPlayers().get(0);
                    srv.getCommands().performPrefixedCommand(j.createCommandSourceStack().withPermission(4), p[2]);
                });
            }
        }
        if (t > 640) mc.stop();
    }
}
