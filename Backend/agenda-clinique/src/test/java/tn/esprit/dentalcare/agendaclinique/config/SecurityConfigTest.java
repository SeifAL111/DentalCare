package tn.esprit.dentalcare.agendaclinique.config;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** Le service vérifie lui-même le token, même si l'appel ne passe pas par la Gateway. */
@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false",
        "management.prometheus.metrics.export.enabled=true"})
class SecurityConfigTest {

    @Autowired
    private WebApplicationContext context;

    /** Remplace Keycloak : « user » et « admin » sont des tokens valides, tout le reste est refusé. */
    @MockitoBean
    private JwtDecoder decodeur;

    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        when(decodeur.decode(anyString())).thenThrow(new BadJwtException("token invalide"));
        doReturn(jeton("user")).when(decodeur).decode("user");
        doReturn(jeton("user", "admin")).when(decodeur).decode("admin");
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    private static Jwt jeton(String... roles) {
        return Jwt.withTokenValue("jeton").header("alg", "RS256").subject("test")
                .claim("resource_access", Map.of("dentalcare-gateway", Map.of("roles", List.of(roles))))
                .build();
    }

    @Test
    void sansTokenOuAvecUnMauvaisTokenLAccesEstRefuse() throws Exception {
        mvc.perform(get("/api/fauteuils")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/fauteuils").header("Authorization", "Bearer faux")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    void avecUnTokenValideLeServiceRepond() throws Exception {
        mvc.perform(get("/api/fauteuils").header("Authorization", "Bearer user")).andExpect(status().isOk());
    }

    @Test
    void laSanteEtLaDocumentationRestentPubliques() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/api-docs")).andExpect(status().isOk());
    }

    /** Prometheus lit les mesures avec le token du compte de service. */
    @Test
    void lesMesuresDemandentUnToken() throws Exception {
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/prometheus").header("Authorization", "Bearer user"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("jvm_memory_used_bytes")));
    }

    @Test
    void supprimerEstReserveAuRoleAdmin() throws Exception {
        mvc.perform(delete("/api/disponibilites/999999")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/disponibilites/999999").header("Authorization", "Bearer user")).andExpect(status().isForbidden());
        // l'admin passe la sécurité : le service répond que l'élément n'existe pas
        mvc.perform(delete("/api/disponibilites/999999").header("Authorization", "Bearer admin")).andExpect(status().isNotFound());
    }
}
