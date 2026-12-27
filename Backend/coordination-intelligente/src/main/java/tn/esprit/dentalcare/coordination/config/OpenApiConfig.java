package tn.esprit.dentalcare.coordination.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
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
    public OpenAPI coordinationOpenApi() {
        return new OpenAPI().info(new Info()
                .title("DentalCare — Coordination Intelligente")
                .description("Service commun de l'équipe : propositions validées par un praticien, conversations et journal d'audit.")
                .version("1.0.0"));
    }

    /**
     * Complète la documentation : le token « bearer », la réponse 401 de chaque endpoint, et le format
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
                if (reponses.containsKey("403")) {
                    reponses.get("403").setContent(null);
                }
            });
        };
    }

    private static Schema<?> schemaProblemDetail() {
        return new ObjectSchema()
                .description("Erreur au format RFC 9457")
                .addProperty("type", new StringSchema().example("about:blank"))
                .addProperty("title", new StringSchema().example("Conflit"))
                .addProperty("status", new IntegerSchema().example(409))
                .addProperty("detail", new StringSchema().example("La proposition 12 est déjà APPROUVEE"))
                .addProperty("instance", new StringSchema().example("/api/propositions/12/approuver"))
                .addProperty("erreur", new StringSchema().description("Même texte que detail"))
                .addProperty("erreurs", new MapSchema().additionalProperties(new StringSchema())
                        .description("Validation seulement : un message par champ invalide"));
    }
}
