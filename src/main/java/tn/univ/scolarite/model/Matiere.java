package tn.univ.scolarite.model;

import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name = "matieres")
@Data @NoArgsConstructor @AllArgsConstructor
public class Matiere {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String intitule;
    @Column(nullable = false) private double coefficient;
    private String enseignant;      // nom affiché
    private Long idEnseignant;      // compte enseignant responsable de la matière
}
