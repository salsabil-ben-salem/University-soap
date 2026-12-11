package tn.univ.scolarite.model;

public final class Roles {
    private Roles() {}
    public static final String ADMIN = "ADMIN", ENSEIGNANT = "ENSEIGNANT", ETUDIANT = "ETUDIANT";
    /** Mot de passe initial des comptes étudiants créés automatiquement. */
    public static final String DEFAULT_STUDENT_PASSWORD = "Etudiant123";
}
