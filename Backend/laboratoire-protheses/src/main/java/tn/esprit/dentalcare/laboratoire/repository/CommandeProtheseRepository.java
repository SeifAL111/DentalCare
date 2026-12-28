package tn.esprit.dentalcare.laboratoire.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.dentalcare.laboratoire.domain.CommandeProthese;
import tn.esprit.dentalcare.laboratoire.domain.StatutProthese;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommandeProtheseRepository extends JpaRepository<CommandeProthese, Long> {

    // Permet de filtrer les commandes par laboratoire (consigne du guide équipe)
    List<CommandeProthese> findByLaboratoireId(Long laboratoireId);

    boolean existsByLaboratoireId(Long laboratoireId);

    List<CommandeProthese> findAllByOrderByIdDesc();

    /**
     * SELECT ... FOR UPDATE : si le service tourne en deux exemplaires, le deuxième attend le premier,
     * puis ne trouve plus la commande, car son retard est déjà signalé.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CommandeProthese c where c.id = :id and c.retardSignaleLe is null")
    Optional<CommandeProthese> verrouillerSiRetardPasSignale(@Param("id") Long id);

    List<CommandeProthese> findByPlanId(Long planId);

    // Une commande active existe-t-elle déjà pour cette étape du plan ? (message livré deux fois)
    boolean existsByEtapePlanIdAndStatutNot(Long etapePlanId, StatutProthese statut);

    // Permet de filtrer par statut (ex: trouver toutes les commandes en attente)
    List<CommandeProthese> findByStatut(StatutProthese statut);
}