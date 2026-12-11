package tn.univ.scolarite.service;

public final class Dto {
    private Dto() {}
    public record EtudiantRequest(String nom, String prenom, String classe, String email, String motDePasse) {}
    public record MatiereRequest(String intitule, Double coefficient, Long idEnseignant) {}
    public record NoteRequest(Long idEtudiant, Long idMatiere, Double valeur, String type) {}
    public record EnseignantRequest(String nom, String email, String motDePasse) {}
}
