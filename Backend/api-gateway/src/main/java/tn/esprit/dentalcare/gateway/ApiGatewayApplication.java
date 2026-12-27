package tn.esprit.dentalcare.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

/**
 * Atelier AWD n°6 — API Gateway (même structure que le TP) :
 * {@code @EnableDiscoveryClient} + routes dynamiques {@code lb://} en Java (pas dans properties).
 */
@SpringBootApplication
@EnableDiscoveryClient
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}

	/**
	 * Partie 3 — Méthode 1 (comme en atelier) :
	 * RouteLocator + path + uri lb://nom-eureka
	 */
	@Bean
	public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
		return builder.routes()
				.route("dossier-medical", r -> r.path("/api/dossiers/**")
						.uri("lb://dossier-medical"))
				.route("plan-traitement", r -> r.path("/api/plans/**", "/api/actes-catalogue/**")
						.uri("lb://plan-traitement"))
				.route("agenda-clinique", r -> r.path("/api/rdv/**", "/api/creneaux/**",
								"/api/liste-attente/**", "/api/offres/**",
								"/api/fauteuils/**", "/api/disponibilites/**")
						.uri("lb://agenda-clinique"))
				.route("odontogramme-actes", r -> r.path("/api/actes/**", "/api/ordonnances/**",
								"/api/odontogrammes/**")
						.uri("lb://odontogramme-actes"))
				.route("laboratoire-protheses", r -> r.path("/api/protheses/**", "/api/laboratoires/**")
						.uri("lb://laboratoire-protheses"))
				.route("suivi-postoperatoire", r -> r.path("/api/protocoles/**", "/api/suivis/**")
						.uri("lb://suivi-postoperatoire"))
				.route("coordination-intelligente", r -> r.path("/api/assistant/**",
								"/api/propositions/**", "/api/audit/**", "/api/notifications/**")
						.uri("lb://coordination-intelligente"))
				// Partie 4 — agrégation OpenAPI via la Gateway
				.route("docs-dossier", r -> r.path("/docs/dossier-medical/**")
						.filters(f -> f.rewritePath("/docs/dossier-medical/(?<segment>.*)", "/${segment}"))
						.uri("lb://dossier-medical"))
				.route("docs-plan", r -> r.path("/docs/plan-traitement/**")
						.filters(f -> f.rewritePath("/docs/plan-traitement/(?<segment>.*)", "/${segment}"))
						.uri("lb://plan-traitement"))
				.route("docs-agenda", r -> r.path("/docs/agenda-clinique/**")
						.filters(f -> f.rewritePath("/docs/agenda-clinique/(?<segment>.*)", "/${segment}"))
						.uri("lb://agenda-clinique"))
				.route("docs-odonto", r -> r.path("/docs/odontogramme-actes/**")
						.filters(f -> f.rewritePath("/docs/odontogramme-actes/(?<segment>.*)", "/${segment}"))
						.uri("lb://odontogramme-actes"))
				.route("docs-labo", r -> r.path("/docs/laboratoire-protheses/**")
						.filters(f -> f.rewritePath("/docs/laboratoire-protheses/(?<segment>.*)", "/${segment}"))
						.uri("lb://laboratoire-protheses"))
				.route("docs-suivi", r -> r.path("/docs/suivi-postoperatoire/**")
						.filters(f -> f.rewritePath("/docs/suivi-postoperatoire/(?<segment>.*)", "/${segment}"))
						.uri("lb://suivi-postoperatoire"))
				.route("docs-coordination", r -> r.path("/docs/coordination-intelligente/**")
						.filters(f -> f.rewritePath("/docs/coordination-intelligente/(?<segment>.*)", "/${segment}"))
						.uri("lb://coordination-intelligente"))
				.build();
	}
}
