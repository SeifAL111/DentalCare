package tn.esprit.dentalcare.gateway;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Atelier Partie 3 — Question 3 (même squelette que le TP) :
 * Random appliqué uniquement au service plan-traitement (= « Candidat » dans l'atelier).
 */
@Configuration
@LoadBalancerClient(name = "plan-traitement", configuration = PlanLoadBalancerConfig.RandomConfig.class)
public class PlanLoadBalancerConfig {

	/** Inner config — not component-scanned as a global @Configuration. */
	public static class RandomConfig {

		@Bean
		public ReactorLoadBalancer<ServiceInstance> randomLoadBalancer(
				Environment environment,
				LoadBalancerClientFactory factory) {
			String name = environment.getProperty(LoadBalancerClientFactory.PROPERTY_NAME);
			return new RandomLoadBalancer(
					factory.getLazyProvider(name, ServiceInstanceListSupplier.class),
					name);
		}
	}
}
