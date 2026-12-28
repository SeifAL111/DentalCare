package tn.esprit.dentalcare.plantraitement.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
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
    public OpenAPI planTraitementOpenApi() {
        return new OpenAPI().info(new Info()
                .title("DentalCare — Plan de Traitement & Devis")
                .description("Microservice owned by Ahmed Bejaoui. PostgreSQL in Docker, H2 otherwise. Eureka-enabled.")
                .version("1.0.0")
                .contact(new Contact().name("Ahmed Bejaoui")));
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
                .addProperty("detail", new StringSchema().example("Only PROPOSE plans can be accepted"))
                .addProperty("instance", new StringSchema().example("/api/plans/12/accepter"))
                .addProperty("message", new StringSchema().description("Même texte que detail"))
                .addProperty("erreurs", new MapSchema().additionalProperties(new StringSchema())
                        .description("Validation seulement : un message par champ invalide"));
    }
}
