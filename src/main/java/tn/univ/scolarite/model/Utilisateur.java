package tn.univ.scolarite.model;

import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name = "utilisateurs")
@Data @NoArgsConstructor @AllArgsConstructor
public class Utilisateur {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String email;
    @Column(nullable = false) private String motDePasse;   // haché avec BCrypt
    @Column(nullable = false) private String role;         // ADMIN, ENSEIGNANT ou ETUDIANT
    @Column(nullable = false) private String nom;
    private Long idEtudiant;                               // renseigné uniquement pour un étudiant
}
