package fr.citizen.magie;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

@Mod(CitizenMagie.MODID)
public class CitizenMagie {
    public static final String MODID = "citizenmagie";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CitizenMagie(IEventBus modBus) {
        modBus.addListener(CitizenMagie::reseau);
    }

    private static void reseau(RegisterPayloadHandlersEvent event) {
        // optional() : les joueurs console, sans le mod, peuvent quand même se connecter.
        event.registrar("1").optional().playToClient(ZonesPayload.TYPE, ZonesPayload.STREAM_CODEC,
                (p, ctx) -> EtatClient.recevoir(p.donnees()));
    }

    public static ResourceLocation id(String chemin) {
        return ResourceLocation.fromNamespaceAndPath(MODID, chemin);
    }
}
