package tn.univ.scolarite.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.*;

/** Demande « mot de passe oublié » en attente de traitement par l'administrateur. */
@Entity @Table(name = "demandes_mdp")
@Data @NoArgsConstructor @AllArgsConstructor
public class DemandeMotDePasse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private String email;
    @Column(nullable = false) private String nom;
    @Column(nullable = false) private String role;
    @Column(nullable = false) private LocalDateTime dateDemande;
}
