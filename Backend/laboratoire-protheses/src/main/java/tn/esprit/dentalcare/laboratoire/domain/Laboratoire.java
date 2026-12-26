package tn.esprit.dentalcare.laboratoire.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Laboratoire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nom;
    private String adresse;
    private String telephone;
    private String email;

    private Boolean suspendu; // null (ancienne ligne) équivaut à false

    public boolean accepteDesCommandes() {
        return !Boolean.TRUE.equals(suspendu);
    }

    public String getStatut() {
        return accepteDesCommandes() ? "EN_SERVICE" : "SUSPENDU";
    }
}