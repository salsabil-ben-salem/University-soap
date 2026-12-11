package tn.univ.scolarite.soap.dto;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @NoArgsConstructor @AllArgsConstructor
@XmlAccessorType(XmlAccessType.FIELD)
public class DemandeCompteDto {
    private Long id;
    private String nom;
    private String prenom;
    private String classe;
    private String email;
    private String role;
    private String date;
}
