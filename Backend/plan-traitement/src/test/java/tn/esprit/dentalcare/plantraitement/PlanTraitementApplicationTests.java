package tn.esprit.dentalcare.plantraitement;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Les listeners ne démarrent pas : le test ne prend pas les messages d'un RabbitMQ qui tourne
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
class PlanTraitementApplicationTests {

	@Test
	void contextLoads() {
	}

}
