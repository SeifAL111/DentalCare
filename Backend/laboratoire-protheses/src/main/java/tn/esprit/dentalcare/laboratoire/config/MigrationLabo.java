package tn.esprit.dentalcare.laboratoire.config;

import jakarta.annotation.PostConstruct;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Met à jour une base créée avant les événements. Hibernate (ddl-auto=update) ajoute des colonnes, mais
 * ne change ni un type de colonne ni la liste des statuts autorisés. Sans effet si c'est déjà fait.
 */
@Component
@DependsOn("entityManagerFactory")
@RequiredArgsConstructor
@Slf4j
public class MigrationLabo {

    private final JdbcTemplate jdbc;

    @PostConstruct
    public void migrer() {
        // Le statut ANNULEE n'existait pas
        jdbc.execute("alter table commande_prothese drop constraint if exists commande_prothese_statut_check");

        // Le patient était un nombre : on passe au même identifiant texte que les autres services
        List<String> type = jdbc.queryForList("select data_type from information_schema.columns "
                + "where table_name = 'commande_prothese' and column_name = 'patient_id'", String.class);
        if (type.contains("bigint") || type.contains("BIGINT")) {
            jdbc.execute("alter table commande_prothese alter column patient_id set data type varchar(80)");
            log.info("Commandes de prothèses : patient_id est maintenant un texte");
        }
        // Les deux commandes de démonstration. Hors du « if » : Hibernate a pu changer la colonne avant nous
        jdbc.update("update commande_prothese set patient_id = 'patient-ahmed' where patient_id = '1'");
        jdbc.update("update commande_prothese set patient_id = 'patient-elodie-mercier' where patient_id = '2'");
    }
}
