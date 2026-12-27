package tn.esprit.dentalcare.coordination;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync // l'agent Secrétaire travaille après la réponse HTTP
public class CoordinationIntelligenteApplication {

	public static void main(String[] args) {
		SpringApplication.run(CoordinationIntelligenteApplication.class, args);
	}

}
