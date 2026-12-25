package fr.citizen.magie;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Une magie posée dans le monde. */
public final class Zone {
    public static final double HAUTEUR_CERCLE = 5;

    public enum Forme {
        MUR("barriere", "Barrière"), DOME("dome", "Dôme"), CERCLE("cercle", "Cercle rituel"), RUNES("runes", "Runes gravées");

        public final String id;
        public final String nom;

        Forme(String id, String nom) {
            this.id = id;
            this.nom = nom;
        }

        static Forme parId(String id) {
            for (Forme f : values()) if (f.id.equals(id)) return f;
            return MUR;
        }
    }

    /** Panneau plat : axe perpendiculaire (0 = x, 1 = y, 2 = z), position et limites. */
    public record Panneau(int axe, double p, double[] rect) {}

    public final int id;
    public final Forme forme;
    public final BlockPos min;
    public final BlockPos max;
    public final double cx, cy, cz, r;
    public Couleur couleur;
    /** "joueurs", "faction:<id>", "mancie:<id>" ou "mancie:toutes" ; vide = personne. */
    public final List<String> passage = new ArrayList<>();
    public boolean enApprochant;
    public float puissance = 1F;
    public long creation;

    /** Côté client : ce joueur a-t-il le droit de traverser, et depuis quand la magie existe (secondes). */
    public boolean passe;
    public double naissance;

    public final List<Panneau> panneaux;
    public final AABB limites;

    public Zone(int id, Forme forme, Couleur couleur, BlockPos min, BlockPos max, double cx, double cy, double cz, double r) {
        this.id = id;
        this.forme = forme;
        this.couleur = couleur;
        this.min = min;
        this.max = max;
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.r = r;
        this.panneaux = forme == Forme.MUR ? decouper(min, max) : List.of();
        this.limites = switch (forme) {
            case DOME -> new AABB(cx - r, cy - r, cz - r, cx + r, cy + r, cz + r);
            case CERCLE -> new AABB(cx - r, cy - 1, cz - r, cx + r, cy + HAUTEUR_CERCLE, cz + r);
            default -> new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
        };
    }

    /** Sélection fine : un seul panneau au milieu. Sélection épaisse : une enceinte fermée. */
    private static List<Panneau> decouper(BlockPos a, BlockPos b) {
        double[] rect = {a.getX(), a.getY(), a.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1};
        double[] t = {rect[3] - rect[0], rect[4] - rect[1], rect[5] - rect[2]};
        int fin = 0;
        for (int i = 1; i < 3; i++) if (t[i] < t[fin]) fin = i;
        boolean unique = true;
        for (int i = 0; i < 3; i++) if (i != fin && t[i] == t[fin]) unique = false;
        if (unique && t[fin] <= 2) return List.of(new Panneau(fin, (rect[fin] + rect[fin + 3]) / 2, rect));
        List<Panneau> l = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            l.add(new Panneau(i, rect[i], rect));
            l.add(new Panneau(i, rect[i + 3], rect));
        }
        return l;
    }

    public boolean bloquante() {
        return forme != Forme.RUNES && !passage.contains("joueurs");
    }

    /** Déplacement autorisé pour un joueur qui n'a pas le droit de traverser. */
    public Vec3 bloquer(AABB boite, Vec3 m) {
        if (forme == Forme.RUNES || !boite.expandTowards(m).inflate(0.6).intersects(limites)) return m;
        double[] b = {boite.minX, boite.minY, boite.minZ, boite.maxX, boite.maxY, boite.maxZ};
        double[] d = {m.x, m.y, m.z};
        switch (forme) {
            case DOME -> Champ.sphere(b, d, cx, cy, cz, r);
            case CERCLE -> Champ.cylindre(b, d, cx, cz, r, cy - 1, cy + HAUTEUR_CERCLE);
            default -> {
                for (Panneau p : panneaux) Champ.panneau(b, d, p.axe(), p.p(), p.rect());
            }
        }
        return d[0] == m.x && d[1] == m.y && d[2] == m.z ? m : new Vec3(d[0], d[1], d[2]);
    }

    /** Vrai si le point touche la surface magique (pour les ondes quand on frappe). */
    public boolean surface(Vec3 p, double marge) {
        if (!limites.inflate(marge).contains(p)) return false;
        return switch (forme) {
            case DOME -> Math.abs(p.distanceTo(new Vec3(cx, cy, cz)) - r) < marge;
            case CERCLE -> Math.abs(p.y - cy) < marge && Math.hypot(p.x - cx, p.z - cz) < r;
            case MUR -> {
                double[] c = {p.x, p.y, p.z};
                for (Panneau q : panneaux) if (Math.abs(c[q.axe()] - q.p()) < marge) yield true;
                yield false;
            }
            case RUNES -> false;
        };
    }

    public Vec3 pointAuHasard(RandomSource a) {
        double t = a.nextDouble() * Math.PI * 2;
        switch (forme) {
            case DOME -> {
                double h = a.nextDouble(), k = Math.sqrt(1 - h * h);
                return new Vec3(cx + Math.cos(t) * k * r, cy + h * r, cz + Math.sin(t) * k * r);
            }
            case CERCLE -> {
                double k = r * 0.94 * (a.nextInt(3) == 0 ? 0.68 : 1);
                return new Vec3(cx + Math.cos(t) * k, cy + 0.1, cz + Math.sin(t) * k);
            }
            case MUR -> {
                Panneau p = panneaux.get(a.nextInt(panneaux.size()));
                double[] c = new double[3];
                for (int i = 0; i < 3; i++) c[i] = i == p.axe() ? p.p() : p.rect()[i] + a.nextDouble() * (p.rect()[i + 3] - p.rect()[i]);
                return new Vec3(c[0], c[1], c[2]);
            }
            default -> {
                boolean x = a.nextBoolean(), bord = a.nextBoolean();
                double px = x ? (bord ? limites.minX - 0.1 : limites.maxX + 0.1) : limites.minX + a.nextDouble() * limites.getXsize();
                double pz = !x ? (bord ? limites.minZ - 0.1 : limites.maxZ + 0.1) : limites.minZ + a.nextDouble() * limites.getZsize();
                return new Vec3(px, limites.minY + a.nextDouble() * limites.getYsize(), pz);
            }
        }
    }

    public double distance(Vec3 p) {
        return Math.sqrt(limites.distanceToSqr(p));
    }

    public CompoundTag ecrire() {
        CompoundTag t = new CompoundTag();
        t.putInt("id", id);
        t.putString("forme", forme.id);
        t.putString("couleur", couleur.id);
        t.putLong("min", min.asLong());
        t.putLong("max", max.asLong());
        t.putDouble("cx", cx);
        t.putDouble("cy", cy);
        t.putDouble("cz", cz);
        t.putDouble("r", r);
        ListTag l = new ListTag();
        for (String s : passage) l.add(StringTag.valueOf(s));
        t.put("passage", l);
        t.putBoolean("approche", enApprochant);
        t.putFloat("puissance", puissance);
        t.putLong("creation", creation);
        return t;
    }

    public static Zone lire(CompoundTag t) {
        Couleur c = Couleur.parId(t.getString("couleur"));
        Zone z = new Zone(t.getInt("id"), Forme.parId(t.getString("forme")), c == null ? Couleur.LUMINOMANCIE : c,
                BlockPos.of(t.getLong("min")), BlockPos.of(t.getLong("max")),
                t.getDouble("cx"), t.getDouble("cy"), t.getDouble("cz"), t.getDouble("r"));
        ListTag l = t.getList("passage", Tag.TAG_STRING);
        for (int i = 0; i < l.size(); i++) z.passage.add(l.getString(i));
        z.enApprochant = t.getBoolean("approche");
        z.puissance = t.getFloat("puissance");
        z.creation = t.getLong("creation");
        return z;
    }
}
