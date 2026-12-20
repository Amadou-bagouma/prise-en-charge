package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.FinDroit;
import com.mycompany.myapp.domain.enumeration.EtatFinDroit;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FinDroitRepository extends JpaRepository<FinDroit, Long> {
    /** Les fins de droit d'une famille : celles de l'agent et celles de ses ayants droit. */
    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    List<FinDroit> findByAgentIdOrderByDateEffetDescIdDesc(Long agentId);

    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    List<FinDroit> findByAyantDroitIdOrderByDateEffetDescIdDesc(Long ayantDroitId);

    /** Fin de droit de l'agent lui-meme dans cet etat (pas celles de ses ayants droit). */
    @Query(
        "select f from FinDroit f where f.agent.id = :agentId and f.ayantDroit is null and f.etat = :etat order by f.dateEffet desc, f.id desc"
    )
    List<FinDroit> findDeLAgent(@Param("agentId") Long agentId, @Param("etat") EtatFinDroit etat);

    @Query("select f from FinDroit f where f.ayantDroit.id = :ayantDroitId and f.etat = :etat order by f.dateEffet desc, f.id desc")
    List<FinDroit> findDeLAyantDroit(@Param("ayantDroitId") Long ayantDroitId, @Param("etat") EtatFinDroit etat);

    /** Les fins de droit programmees dont la date d'effet est atteinte. */
    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    List<FinDroit> findByEtatAndDateEffetLessThanEqualOrderByDateEffetAsc(EtatFinDroit etat, LocalDate date);

    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    Page<FinDroit> findByEtat(EtatFinDroit etat, Pageable pageable);

    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    Page<FinDroit> findByAgentId(Long agentId, Pageable pageable);

    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    Page<FinDroit> findByAgentIdAndEtat(Long agentId, EtatFinDroit etat, Pageable pageable);

    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    List<FinDroit> findByAgentIdAndEtatAndDateEffetLessThanEqualOrderByDateEffetAsc(Long agentId, EtatFinDroit etat, LocalDate dateEffet);

    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    Page<FinDroit> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    Optional<FinDroit> findOneById(Long id);

    /**
     * Les fins de droit dont l'agent releve d'une direction de cette region.
     *
     * <p>Une fin de droit porte toujours son agent, y compris quand elle vise un ayant droit :
     * c'est donc sa region qui decide. Un agent sans direction n'est d'aucune region.
     */
    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    @Query(
        value = "select f from FinDroit f where (:etat is null or f.etat = :etat) and f.agent.direction.region.id = :regionId",
        countQuery = "select count(f) from FinDroit f where (:etat is null or f.etat = :etat) and f.agent.direction.region.id = :regionId"
    )
    Page<FinDroit> findDansLaRegion(@Param("etat") EtatFinDroit etat, @Param("regionId") Long regionId, Pageable pageable);

    /** Les fins de droit d'une famille : celles de l'agent et de ses ayants droit. */
    @EntityGraph(attributePaths = { "agent", "ayantDroit" })
    @Query(
        value = "select f from FinDroit f where (:etat is null or f.etat = :etat) and f.agent.id = :agentId",
        countQuery = "select count(f) from FinDroit f where (:etat is null or f.etat = :etat) and f.agent.id = :agentId"
    )
    Page<FinDroit> findDeLaFamille(@Param("etat") EtatFinDroit etat, @Param("agentId") Long agentId, Pageable pageable);
}
