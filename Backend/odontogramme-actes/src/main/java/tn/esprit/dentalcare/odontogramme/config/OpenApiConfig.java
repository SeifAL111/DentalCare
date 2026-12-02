package tn.esprit.dentalcare.odontogramme.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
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
}
