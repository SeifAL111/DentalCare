package tn.esprit.dentalcare.gateway;

import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.context.annotation.Configuration;

/**
 * Atelier Partie 3 — Question 3 (même squelette que le TP) :
 * Random appliqué uniquement au service plan-traitement (= « Candidat » dans l'atelier).
 *
 * <p>La configuration Random est dans une classe séparée ({@link PlanRandomLoadBalancerConfig}),
 * hors du scan des composants. Si elle était imbriquée ici, Spring l'enregistrait aussi dans le
 * contexte global : toutes les autres routes lb:// échouaient alors (NullPointerException, nom de
 * service null). Seul plan-traitement utilise Random ; les autres gardent le Round Robin.
 */
@Configuration
@LoadBalancerClient(name = "plan-traitement", configuration = PlanRandomLoadBalancerConfig.class)
public class PlanLoadBalancerConfig {
}
