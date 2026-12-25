package fr.citizen.magie.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import fr.citizen.magie.CitizenMagie;
import fr.citizen.magie.EtatClient;
import fr.citizen.magie.Zone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.io.IOException;
import java.util.List;

public final class ClientMagie {
    private static double dernierContact;

    private ClientMagie() {}

    @EventBusSubscriber(modid = CitizenMagie.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Mod {
        @SubscribeEvent
        public static void shaders(RegisterShadersEvent e) {
            EtatClient.contact = ClientMagie::repousse;
            try {
                e.registerShader(new ShaderInstance(e.getResourceProvider(), CitizenMagie.id("magie"), DefaultVertexFormat.POSITION_TEX),
                        s -> Rendu.shader = s);
            } catch (IOException x) {
                CitizenMagie.LOGGER.error("[Citizen Magie] Effet visuel impossible à charger", x);
            }
        }
    }

    @EventBusSubscriber(modid = CitizenMagie.MODID, value = Dist.CLIENT)
    public static final class Jeu {
        @SubscribeEvent
        public static void rendu(RenderLevelStageEvent e) {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) Rendu.dessiner(e);
        }

        @SubscribeEvent
        public static void deconnexion(ClientPlayerNetworkEvent.LoggingOut e) {
            EtatClient.zones = List.of();
            Rendu.vider();
        }

        /** Frapper dans le vide vers la magie : onde visible à l'endroit touché. */
        @SubscribeEvent
        public static void frappe(InputEvent.InteractionKeyMappingTriggered e) {
            Minecraft mc = Minecraft.getInstance();
            if (!e.isAttack() || mc.player == null || EtatClient.zones.isEmpty()) return;
            Vec3 oeil = mc.player.getEyePosition(), dir = mc.player.getLookAngle();
            for (double d = 0; d < 5; d += 0.1) {
                Vec3 p = oeil.add(dir.scale(d));
                for (Zone z : EtatClient.zones) {
                    if (!z.surface(p, 0.12)) continue;
                    Rendu.onde(p);
                    mc.player.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 0.8F, 0.7F);
                    return;
                }
            }
        }
    }

    private static void repousse(Vec3 p) {
        double t = EtatClient.secondes();
        if (t - dernierContact < 0.6) return;
        dernierContact = t;
        Rendu.onde(p);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 0.6F);
        mc.player.displayClientMessage(Component.literal("Une force magique te repousse.").withColor(0xFFD76A), true);
    }
}
