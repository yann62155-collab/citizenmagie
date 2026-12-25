package fr.citizen.magie.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.citizen.magie.CitizenMagie;
import fr.citizen.magie.EtatClient;
import fr.citizen.magie.Zone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dessin des magies avec le shader « magie ». */
final class Rendu {
    private static final ResourceLocation RUNES = CitizenMagie.id("textures/runes.png");
    private static final double PORTEE = 160;
    private static final int FACES_MAX = 6000;
    private static final int MUR = 0, DOME = 1, CERCLE = 2, GRAVURE = 3, HALO = 4;

    static ShaderInstance shader;

    /** Morceau dessiné en une fois ; w et h = taille en blocs. */
    private record Morceau(VertexBuffer tampon, int mode, float w, float h) {}

    private static final class Modele {
        final long creation;
        final Vec3 origine;
        final double construit = EtatClient.secondes();
        final List<Morceau> morceaux = new ArrayList<>();

        Modele(Zone z) {
            creation = z.creation;
            origine = z.forme == Zone.Forme.DOME || z.forme == Zone.Forme.CERCLE
                    ? new Vec3(z.cx, z.cy, z.cz) : Vec3.atLowerCornerOf(z.min);
        }

        void fermer() {
            for (Morceau m : morceaux) m.tampon.close();
        }
    }

    private static final Map<Integer, Modele> MODELES = new HashMap<>();
    private static final double[][] ONDES = new double[4][4];
    private static int prochaineOnde;

    static {
        for (double[] o : ONDES) o[3] = -1000;
    }

    private Rendu() {}

    static void onde(Vec3 p) {
        ONDES[prochaineOnde] = new double[]{p.x, p.y, p.z, EtatClient.secondes()};
        prochaineOnde = (prochaineOnde + 1) % ONDES.length;
    }

    static void vider() {
        MODELES.values().forEach(Modele::fermer);
        MODELES.clear();
    }

    static void dessiner(RenderLevelStageEvent e) {
        List<Zone> zones = EtatClient.zones;
        if (!MODELES.isEmpty()) MODELES.entrySet().removeIf(m -> {
            for (Zone z : zones) if (z.id == m.getKey() && z.creation == m.getValue().creation) return false;
            m.getValue().fermer();
            return true;
        });
        Minecraft mc = Minecraft.getInstance();
        if (zones.isEmpty() || shader == null || mc.level == null || mc.player == null) return;
        Vec3 cam = e.getCamera().getPosition();
        List<Zone> vues = new ArrayList<>();
        for (Zone z : zones) if (z.distance(cam) < PORTEE && e.getFrustum().isVisible(z.limites.inflate(1))) vues.add(z);
        if (vues.isEmpty()) return;
        vues.sort(Comparator.comparingDouble((Zone z) -> z.limites.getCenter().distanceToSqr(cam)).reversed());

        float partiel = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        double t = EtatClient.secondes();
        Vec3 moi = mc.player.getPosition(partiel).add(0, 1.2, 0).subtract(cam);

        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, RUNES);

        regler("Temps", (float) (t % 3600));
        regler("Jour", mc.level.dimensionType().hasSkyLight() ? Mth.clamp(1 - mc.level.getStarBrightness(partiel) * 2, 0, 1) : 0);
        regler("Joueur", (float) moi.x, (float) moi.y, (float) moi.z);
        for (int i = 0; i < ONDES.length; i++) {
            double[] o = ONDES[i];
            shader.safeGetUniform("Onde" + i).set((float) (o[0] - cam.x), (float) (o[1] - cam.y), (float) (o[2] - cam.z), (float) Math.min(1000, t - o[3]));
        }
        try {
            for (Zone z : vues) {
                Modele m = modele(z, mc.level, t);
                couleur("Teinte", z.couleur.teinte);
                couleur("Coeur", z.couleur.coeur);
                regler("Pose", (float) Mth.clamp((t - z.naissance) / 2.0, 0, 1));
                regler("Puissance", z.puissance * (float) Mth.clamp((PORTEE - z.distance(cam)) / 30, 0, 1));
                regler("Approche", z.enApprochant ? 1 : 0);
                boolean ouvre = z.passe || mc.player.isCreative() || mc.player.isSpectator();
                regler("Ouvre", ouvre ? 1 : 0);
                regler("Decal", (float) (m.origine.x - cam.x), (float) (m.origine.y - cam.y), (float) (m.origine.z - cam.z));
                regler("Rayon", (float) z.r);
                for (Morceau x : m.morceaux) {
                    regler("Mode", x.mode);
                    shader.safeGetUniform("Taille").set(x.w, x.h);
                    x.tampon.bind();
                    x.tampon.drawWithShader(e.getModelViewMatrix(), e.getProjectionMatrix(), shader);
                }
            }
        } finally {
            VertexBuffer.unbind();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static void regler(String nom, float v) {
        shader.safeGetUniform(nom).set(v);
    }

    private static void regler(String nom, float x, float y, float z) {
        shader.safeGetUniform(nom).set(x, y, z);
    }

    private static void couleur(String nom, int rgb) {
        regler(nom, (rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F);
    }

    private static Modele modele(Zone z, ClientLevel monde, double t) {
        Modele m = MODELES.get(z.id);
        // Les runes gravées suivent les blocs : on les recalcule de temps en temps.
        if (m != null && (z.forme != Zone.Forme.RUNES || t - m.construit < 5)) return m;
        if (m != null) m.fermer();
        m = new Modele(z);
        switch (z.forme) {
            case MUR -> panneaux(z, m);
            case DOME -> dome(z, m);
            case CERCLE -> cercle(z, m);
            case RUNES -> gravures(z, m, monde);
        }
        MODELES.put(z.id, m);
        return m;
    }

    private static BufferBuilder debut() {
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
    }

    private static void fin(Modele m, BufferBuilder b, int mode, float w, float h) {
        MeshData d = b.build();
        if (d == null) return;
        VertexBuffer v = new VertexBuffer(VertexBuffer.Usage.STATIC);
        v.bind();
        v.upload(d);
        VertexBuffer.unbind();
        m.morceaux.add(new Morceau(v, mode, w, h));
    }

    private static void point(BufferBuilder b, double x, double y, double z, double u, double v) {
        b.addVertex((float) x, (float) y, (float) z).setUv((float) u, (float) v);
    }

    private static void panneaux(Zone z, Modele m) {
        double dx = m.origine.x, dy = m.origine.y, dz = m.origine.z;
        for (Zone.Panneau p : z.panneaux) {
            double[] r = p.rect();
            double x0 = r[0] - dx, y0 = r[1] - dy, z0 = r[2] - dz, x1 = r[3] - dx, y1 = r[4] - dy, z1 = r[5] - dz;
            double lx = x1 - x0, ly = y1 - y0, lz = z1 - z0;
            BufferBuilder b = debut();
            if (p.axe() == 0) {
                double x = p.p() - dx;
                point(b, x, y0, z0, 0, 0); point(b, x, y0, z1, lz, 0); point(b, x, y1, z1, lz, ly); point(b, x, y1, z0, 0, ly);
                fin(m, b, MUR, (float) lz, (float) ly);
            } else if (p.axe() == 2) {
                double c = p.p() - dz;
                point(b, x0, y0, c, 0, 0); point(b, x1, y0, c, lx, 0); point(b, x1, y1, c, lx, ly); point(b, x0, y1, c, 0, ly);
                fin(m, b, MUR, (float) lx, (float) ly);
            } else {
                double y = p.p() - dy;
                point(b, x0, y, z0, 0, 0); point(b, x1, y, z0, lx, 0); point(b, x1, y, z1, lx, lz); point(b, x0, y, z1, 0, lz);
                fin(m, b, MUR, (float) lx, (float) lz);
            }
        }
    }

    private static void dome(Zone z, Modele m) {
        int tours = Mth.clamp((int) (z.r * 8), 32, 128), etages = tours / 4;
        double large = Math.max(3, Math.round(2 * Math.PI * z.r / 1.5)) * 1.5, bas = -0.35, haut = Math.PI / 2;
        BufferBuilder b = debut();
        for (int i = 0; i < etages; i++) {
            double a0 = bas + (haut - bas) * i / etages, a1 = bas + (haut - bas) * (i + 1) / etages;
            for (int k = 0; k < tours; k++) {
                sommet(b, z.r, a0, k, tours, large);
                sommet(b, z.r, a0, k + 1, tours, large);
                sommet(b, z.r, a1, k + 1, tours, large);
                sommet(b, z.r, a1, k, tours, large);
            }
        }
        fin(m, b, DOME, (float) large, (float) (z.r * haut));
    }

    private static void sommet(BufferBuilder b, double r, double lat, int k, int tours, double large) {
        double an = Math.PI * 2 * k / tours, c = Math.cos(lat) * r;
        point(b, Math.cos(an) * c, Math.sin(lat) * r, Math.sin(an) * c, large * k / tours, lat * r);
    }

    private static void cercle(Zone z, Modele m) {
        double r = z.r;
        BufferBuilder b = debut();
        point(b, -r, 0.03, -r, 0, 0); point(b, -r, 0.03, r, 0, 2 * r); point(b, r, 0.03, r, 2 * r, 2 * r); point(b, r, 0.03, -r, 2 * r, 0);
        fin(m, b, CERCLE, (float) (2 * r), (float) (2 * r));
        b = debut();
        int n = 64;
        double h = 3.4, ri = r * 0.9, tour = Math.round(2 * Math.PI * ri);
        for (int k = 0; k < n; k++) {
            double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
            point(b, Math.cos(a0) * ri, 0, Math.sin(a0) * ri, tour * k / n, 0);
            point(b, Math.cos(a1) * ri, 0, Math.sin(a1) * ri, tour * (k + 1) / n, 0);
            point(b, Math.cos(a1) * ri, h, Math.sin(a1) * ri, tour * (k + 1) / n, h);
            point(b, Math.cos(a0) * ri, h, Math.sin(a0) * ri, tour * k / n, h);
        }
        fin(m, b, HALO, (float) tour, (float) h);
    }

    /** Une rune par face de bloc visible, sur les murs ; sur le dessus si la sélection ne fait qu'un bloc de haut. */
    private static void gravures(Zone z, Modele m, ClientLevel monde) {
        boolean sol = z.min.getY() == z.max.getY();
        BufferBuilder b = debut();
        int faces = 0;
        double e = 0.012;
        BlockPos.MutableBlockPos voisin = new BlockPos.MutableBlockPos();
        for (BlockPos p : BlockPos.betweenClosed(z.min, z.max)) {
            if (faces >= FACES_MAX) break;
            if (!monde.getBlockState(p).isSolidRender(monde, p)) continue;
            double x = p.getX() - z.min.getX(), y = p.getY() - z.min.getY(), c = p.getZ() - z.min.getZ();
            for (Direction d : Direction.values()) {
                if (d == Direction.DOWN || (d == Direction.UP) != sol) continue;
                voisin.setWithOffset(p, d);
                if (monde.getBlockState(voisin).isSolidRender(monde, voisin)) continue;
                faces++;
                switch (d) {
                    case NORTH -> face(b, x + 1, y, c - e, x, y + 1, c - e, x, y);
                    case SOUTH -> face(b, x, y, c + 1 + e, x + 1, y + 1, c + 1 + e, x + 300, y);
                    case WEST -> face(b, x - e, y, c, x - e, y + 1, c + 1, c + 600, y);
                    case EAST -> face(b, x + 1 + e, y, c + 1, x + 1 + e, y + 1, c, c + 900, y);
                    default -> {
                        double h = y + 1 + e;
                        point(b, x, h, c + 1, x, c); point(b, x + 1, h, c + 1, x + 1, c);
                        point(b, x + 1, h, c, x + 1, c + 1); point(b, x, h, c, x, c + 1);
                    }
                }
            }
        }
        fin(m, b, GRAVURE, 1, 1);
    }

    private static void face(BufferBuilder b, double x0, double y0, double z0, double x1, double y1, double z1, double u, double v) {
        point(b, x0, y0, z0, u, v); point(b, x1, y0, z1, u + 1, v); point(b, x1, y1, z1, u + 1, v + 1); point(b, x0, y1, z0, u, v + 1);
    }
}
