package tn.univ.scolarite.model;

import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name = "notes")
@Data @NoArgsConstructor @AllArgsConstructor
public class Note {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private Long idEtudiant;
    @Column(nullable = false) private Long idMatiere;
    @Column(nullable = false) private double valeur;
    @Column(nullable = false) private String type;
}
