package fr.citizen.magie;

/** Couleurs des mancies (mêmes identifiants que Citizen Mancie). */
public enum Couleur {
    LUMINOMANCIE("luminomancie", "Luminomancie", 0xFFC94A, 0xFFF6CF),
    PYROMANCIE("pyromancie", "Pyromancie", 0xFF5A1F, 0xFFD08A),
    HEMATOMANCIE("hematomancie", "Hématomancie", 0xE0133C, 0xFF9AA8),
    FURIE_NOCTURNE("furynocturne", "Furie Nocturne", 0x8A4DFF, 0xDCC6FF),
    DRAGON_BLANC("dragonblanc", "Dragon Blanc", 0x5FD0FF, 0xF2FDFF),
    DRAGON_NOIR("dragonnoir", "Dragon Noir", 0x2FBF8A, 0xC9FFE6);

    public final String id;
    public final String nom;
    public final int teinte;
    public final int coeur;

    Couleur(String id, String nom, int teinte, int coeur) {
        this.id = id;
        this.nom = nom;
        this.teinte = teinte;
        this.coeur = coeur;
    }

    public static Couleur parId(String id) {
        for (Couleur c : values()) if (c.id.equalsIgnoreCase(id)) return c;
        return null;
    }
}
