package tn.esprit.dentalcare.odontogramme.config;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.Filter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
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
        for (String role : List.of("dentiste", "assistant", "prothesiste", "patient")) {
            doReturn(jeton(role)).when(decodeur).decode(role);
        }
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    private static Jwt jeton(String... roles) {
        return Jwt.withTokenValue("jeton").header("alg", "RS256").subject("test").claim("preferred_username", "test")
                .claim("resource_access", Map.of("dentalcare-gateway", Map.of("roles", List.of(roles))))
                .build();
    }

    @Test
    void sansTokenOuAvecUnMauvaisTokenLAccesEstRefuse() throws Exception {
        mvc.perform(get("/api/actes/recents")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/actes/recents").header("Authorization", "Bearer faux")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
    }

    @Test
    void avecUnTokenValideLeServiceRepond() throws Exception {
        mvc.perform(get("/api/actes/recents").header("Authorization", "Bearer user")).andExpect(status().isOk());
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

    /** Les 5 rôles de la conception. Le patient du test s'appelle « test ». */
    @ParameterizedTest
    @CsvSource({
        "patient,     GET,    /api/actes/recents,                        403",
        "prothesiste, GET,    /api/actes/recents,                        403",
        "dentiste,    GET,    /api/actes/recents,                        200",
        "assistant,   GET,    /api/actes/recents,                        200",
        "assistant,   POST,   /api/ordonnances,                          403",
        "assistant,   POST,   /api/actes,                                403",
        "assistant,   POST,   /api/odontogrammes/p/dents/11/corrections, 403"
    })
    void chaqueRoleASesDroits(String role, String methode, String chemin, int attendu) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(methode), chemin).header("Authorization", "Bearer " + role)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().is(attendu));
    }
}
