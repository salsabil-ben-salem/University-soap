package tn.univ.scolarite.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @NoArgsConstructor @AllArgsConstructor
@XmlAccessorType(XmlAccessType.FIELD)
public class MoyenneDto {
    private Long idEtudiant;
    private double moyenne;
    private String mention;       // absente si la moyenne est < 10
    private String statut;
    private boolean provisoire;   // vrai si une matière attend encore sa note d'examen
    @XmlElement(name = "matiere")
    private List<MatiereNoteDto> matieres;
}
