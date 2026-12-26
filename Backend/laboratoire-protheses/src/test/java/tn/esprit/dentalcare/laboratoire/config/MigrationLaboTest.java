package tn.esprit.dentalcare.laboratoire.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/** La base d'avant : patient_id numérique et liste de statuts sans ANNULEE. */
class MigrationLaboTest {

    private final JdbcTemplate jdbc = new JdbcTemplate(
            new SingleConnectionDataSource("jdbc:h2:mem:ancien_labo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE", "sa", "", true));

    @Test
    void lesCommandesExistantesSontGardeesAvecLIdentifiantDuPatient() {
        jdbc.execute("create table commande_prothese (id bigint primary key, patient_id bigint, statut varchar(255), "
                + "constraint commande_prothese_statut_check check (statut in ('EN_ATTENTE', 'ACCEPTEE')))");
        jdbc.execute("insert into commande_prothese values (1, 1, 'EN_ATTENTE'), (2, 2, 'EN_ATTENTE'), (3, 7, 'ACCEPTEE')");
        MigrationLabo migration = new MigrationLabo(jdbc);

        migration.migrer();
        migration.migrer(); // sans effet la deuxième fois

        assertEquals(List.of("patient-ahmed", "patient-elodie-mercier", "7"),
                jdbc.queryForList("select patient_id from commande_prothese order by id", String.class));
        jdbc.execute("update commande_prothese set statut = 'ANNULEE' where id = 3");
        jdbc.execute("drop table commande_prothese");
    }

    /** Cas réel : Hibernate a déjà changé la colonne en texte, mais les valeurs sont encore « 1 » et « 2 ». */
    @Test
    void lesIdentifiantsSontCorrigesMemeSiHibernateADejaChangeLaColonne() {
        jdbc.execute("create table commande_prothese (id bigint primary key, patient_id varchar(80), statut varchar(255))");
        jdbc.execute("insert into commande_prothese values (1, '1', 'EN_ATTENTE'), (2, '2', 'EN_ATTENTE')");

        new MigrationLabo(jdbc).migrer();

        assertEquals(List.of("patient-ahmed", "patient-elodie-mercier"),
                jdbc.queryForList("select patient_id from commande_prothese order by id", String.class));
        jdbc.execute("drop table commande_prothese");
    }
}
