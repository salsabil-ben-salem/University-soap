package tn.univ.scolarite.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @NoArgsConstructor @AllArgsConstructor
@XmlAccessorType(XmlAccessType.FIELD)
public class NoteDto {
    private Long id;
    private Long idEtudiant;
    private Long idMatiere;
    private String matiere;
    private double valeur;
    private String type;
}
