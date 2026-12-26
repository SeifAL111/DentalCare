package tn.esprit.dentalcare.gateway;

import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.core.RandomLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ReactorLoadBalancer;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * Load balancer Random pour plan-traitement. Volontairement sans {@code @Configuration} :
 * il n'est chargé que dans le contexte du client « plan-traitement » (voir PlanLoadBalancerConfig).
 */
public class PlanRandomLoadBalancerConfig {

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
