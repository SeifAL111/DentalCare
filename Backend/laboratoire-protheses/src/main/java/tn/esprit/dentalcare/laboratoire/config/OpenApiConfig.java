package tn.esprit.dentalcare.laboratoire.config;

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
    public OpenAPI laboratoireOpenApi() {
        return new OpenAPI().info(new Info()
                .title("DentalCare — Laboratoire & Prothèses")
                .description("Laboratoires partenaires, commandes de prothèses et retouches. Base PostgreSQL, enregistré dans Eureka.")
                .version("1.0.0")
                .contact(new Contact().name("Seifeddine Alaimi")));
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
                // Ce service est fermé au rôle patient, pour toutes les opérations (SecurityConfig)
                reponses.addApiResponse("403", new ApiResponse().description(reponses.containsKey("403")
                        ? reponses.get("403").getDescription() : "Le rôle patient n'a pas accès au laboratoire"));
            });
        };
    }

    private static Schema<?> schemaProblemDetail() {
        return new ObjectSchema()
                .description("Erreur au format RFC 9457")
                .addProperty("type", new StringSchema().example("about:blank"))
                .addProperty("title", new StringSchema().example("Conflit"))
                .addProperty("status", new IntegerSchema().example(409))
                .addProperty("detail", new StringSchema().example("Transition interdite de EN_ATTENTE vers PRETE"))
                .addProperty("instance", new StringSchema().example("/api/protheses/8/statut"))
                .addProperty("erreur", new StringSchema().description("Même texte que detail"))
                .addProperty("erreurs", new MapSchema().additionalProperties(new StringSchema())
                        .description("Validation seulement : un message par champ invalide"));
    }
}
