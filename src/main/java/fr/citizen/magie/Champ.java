package fr.citizen.magie;

/**
 * Calculs de blocage, sans dépendance à Minecraft.
 * Boîte du joueur : {minX, minY, minZ, maxX, maxY, maxZ} ; déplacement : {x, y, z}.
 */
public final class Champ {
    private static final double EPAISSEUR = 0.06;
    private static final double MARGE = 0.3;
    private static final double EPS = 1.0E-3;

    private Champ() {}

    /** Panneau plat : perpendiculaire à l'axe donné, à la position p, limité par la boîte rect. */
    public static void panneau(double[] b, double[] m, int axe, double p, double[] rect) {
        for (int i = 0; i < 3; i++) {
            if (i == axe) continue;
            double lo = b[i] + Math.min(0, m[i]), hi = b[i + 3] + Math.max(0, m[i]);
            if (hi <= rect[i] + EPS || lo >= rect[i + 3] - EPS) return;
        }
        double avant = p - EPAISSEUR, apres = p + EPAISSEUR;
        if (m[axe] > 0 && b[axe + 3] <= avant + EPS) m[axe] = Math.min(m[axe], Math.max(0, avant - b[axe + 3]));
        else if (m[axe] < 0 && b[axe] >= apres - EPS) m[axe] = Math.max(m[axe], Math.min(0, apres - b[axe]));
    }

    /** Cylindre vertical de rayon r centré en (cx, cz), entre les hauteurs bas et haut. */
    public static void cylindre(double[] b, double[] m, double cx, double cz, double r, double bas, double haut) {
        if (b[4] + Math.max(0, m[1]) <= bas || b[1] + Math.min(0, m[1]) >= haut) return;
        double hx = (b[0] + b[3]) / 2 - cx, hz = (b[2] + b[5]) / 2 - cz;
        if (Math.sqrt(hx * hx + hz * hz) < r) dedans(hx, hz, m, r - MARGE);
        else dehors(hx, hz, m, r + MARGE);
    }

    /** Sphère de rayon r centrée en (cx, cy, cz). */
    public static void sphere(double[] b, double[] m, double cx, double cy, double cz, double r) {
        double hx = (b[0] + b[3]) / 2 - cx, hz = (b[2] + b[5]) / 2 - cz;
        double h = Math.sqrt(hx * hx + hz * hz);
        double proche = borne(cy, b[1], b[4]) - cy;
        if (Math.sqrt(h * h + proche * proche) < r) {
            double ri = r - MARGE;
            double plafond = cy + Math.sqrt(Math.max(0, ri * ri - Math.min(h, ri) * Math.min(h, ri)));
            if (m[1] > 0 && b[4] + m[1] > plafond) m[1] = Math.min(m[1], Math.max(0, plafond - b[4]));
            double loin = Math.max(b[4] + m[1] - cy, cy - b[1] - m[1]);
            double reste = ri * ri - loin * loin;
            if (reste > 0) dedans(hx, hz, m, Math.sqrt(reste));
            return;
        }
        double re = r + MARGE;
        if (h < re) {
            double demi = Math.sqrt(re * re - h * h), haut = cy + demi, bas = cy - demi;
            if (m[1] < 0 && b[1] >= haut - 0.1 && b[1] + m[1] < haut - EPS) {
                m[1] = Math.min(0, haut - b[1]);
                if (h > EPS) { m[0] += hx / h * 0.1; m[2] += hz / h * 0.1; }
            } else if (m[1] > 0 && b[4] <= bas + 0.1 && b[4] + m[1] > bas + EPS) {
                m[1] = Math.max(0, bas - b[4]);
            }
        }
        double dy = borne(cy, b[1] + m[1], b[4] + m[1]) - cy;
        double reste = re * re - dy * dy;
        if (reste > 0) dehors(hx, hz, m, Math.sqrt(reste));
    }

    private static void dehors(double hx, double hz, double[] m, double r) {
        double l2 = m[0] * m[0] + m[2] * m[2];
        if (l2 < 1.0E-12) return;
        double t = borne(-(hx * m[0] + hz * m[2]) / l2, 0, 1);
        double px = hx + m[0] * t, pz = hz + m[2] * t;
        if (px * px + pz * pz >= r * r) return;
        double d = Math.sqrt(hx * hx + hz * hz);
        if (d < 1.0E-6) return;
        double nx = hx / d, nz = hz / d;
        double entree = -(m[0] * nx + m[2] * nz) - Math.max(0, d - r);
        if (entree > 0) { m[0] += nx * entree; m[2] += nz * entree; }
    }

    private static void dedans(double hx, double hz, double[] m, double r) {
        double px = hx + m[0], pz = hz + m[2];
        double d0 = Math.sqrt(hx * hx + hz * hz), d1 = Math.sqrt(px * px + pz * pz);
        double max = Math.max(r, d0);
        if (d1 <= max || d1 < 1.0E-6) return;
        m[0] = px * max / d1 - hx;
        m[2] = pz * max / d1 - hz;
    }

    private static double borne(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }
}
