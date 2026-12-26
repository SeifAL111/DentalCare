package tn.esprit.dentalcare.suivi.config;

import jakarta.annotation.PostConstruct;
import java.util.List;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Met à jour une base créée avant les événements : acte_id était obligatoire, alors qu'une étape marquée
 * réalisée à la main n'a pas d'acte. Hibernate (ddl-auto=update) ne le fait pas. Sans effet si c'est déjà fait.
 */
@Component
@DependsOn("entityManagerFactory")
public class MigrationSuivi {

    private final JdbcTemplate jdbc;

    public MigrationSuivi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    public void migrer() {
        List<String> nullable = jdbc.queryForList("select is_nullable from information_schema.columns "
                + "where table_name = 'suivis' and column_name = 'acte_id'", String.class);
        if (nullable.contains("NO")) {
            jdbc.execute("alter table suivis modify column acte_id bigint null");
        }
    }
}
