package tn.univ.scolarite.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

/** Demande de création de compte (étudiant ou enseignant) en attente de traitement par l'administrateur. */
@Entity @Table(name = "demandes_compte")
@Data @NoArgsConstructor @AllArgsConstructor
public class DemandeCompte {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private String nom;
    @Column(nullable = false) private String prenom;
    private String classe;
    @Column(nullable = false) private String email;
    @Column(nullable = false) private String role;
    @Column(nullable = false) private LocalDateTime dateDemande;
}
