package tn.esprit.dentalcare.odontogramme.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI odontogrammeActesOpenApi() {
        return new OpenAPI().info(new Info()
                .title("DentalCare — Odontogramme & Actes cliniques")
                .description("Historique immuable de chaque dent (numérotation FDI 11-48), actes cliniques "
                        + "et ordonnances. L'état d'une dent est recalculé à partir de ses événements, "
                        + "maintenant ou à une date passée. Base MySQL, enregistré dans Eureka, "
                        + "exposé via l'API Gateway (port 8080).")
                .version("1.0.0")
                .contact(new Contact().name("Ahmed Guesmi")));
    }

    /**
     * Complète la documentation : le token « bearer », les réponses 401 et 403 de chaque endpoint, et le format
     * Problem Details de toutes les erreurs annoncées par les @ApiResponse des contrôleurs.
     */
    @Bean
    public OpenApiCustomizer erreursProblemDetail() {
        return doc -> {
            doc.getComponents()
                    .addSchemas("ProblemDetail", schemaProblemDetail())
                    .addSecuritySchemes("keycloak", new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"));
            doc.addSecurityItem(new SecurityRequirement().addList("keycloak"));
            doc.getPaths().values().stream().flatMap(chemin -> chemin.readOperations().stream()).forEach(operation -> {
                ApiResponses reponses = operation.getResponses();
                reponses.forEach((code, reponse) -> {
                    if (code.compareTo("400") >= 0) {
                        reponse.setContent(new Content().addMediaType("application/problem+json",
                                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"))));
                    }
                });
                // Répondu par Spring Security, avant le contrôleur : pas de corps
                reponses.addApiResponse("401", new ApiResponse().description("Token absent, invalide ou expiré"));
                reponses.addApiResponse("403", new ApiResponse().description(reponses.containsKey("403")
                        ? reponses.get("403").getDescription() : "Rôle sans accès : patient ou prothésiste"));
            });
        };
    }

    private static Schema<?> schemaProblemDetail() {
        return new ObjectSchema()
                .description("Erreur au format RFC 9457")
                .addProperty("type", new StringSchema().example("about:blank"))
                .addProperty("title", new StringSchema().example("Conflit"))
                .addProperty("status", new IntegerSchema().example(409))
                .addProperty("detail", new StringSchema().example("Acte IMPLANT impossible sur la dent 36 : son état actuel est SAINE"))
                .addProperty("instance", new StringSchema().example("/api/actes"))
                .addProperty("message", new StringSchema().description("Même texte que detail"))
                .addProperty("erreurs", new ArraySchema().items(new ObjectSchema()
                                .addProperty("champ", new StringSchema().example("dent"))
                                .addProperty("message", new StringSchema().example("19 n'est pas un numéro FDI valide")))
                        .description("Validation seulement : les champs invalides"));
    }
}
