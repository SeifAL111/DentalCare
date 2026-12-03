package tn.esprit.dentalcare.odontogramme.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableFeignClients(basePackageClasses = {DossierMedicalClient.class, SuiviClient.class})
@ConditionalOnProperty(name = "dentalcare.feign.enabled", havingValue = "true", matchIfMissing = true)
public class ClientsFeignConfig {
}
