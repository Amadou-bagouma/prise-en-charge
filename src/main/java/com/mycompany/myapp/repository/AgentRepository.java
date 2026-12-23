package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.enumeration.StatutAgent;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the Agent entity.
 */
@Repository
public interface AgentRepository extends JpaRepository<Agent, Long>, JpaSpecificationExecutor<Agent> {
    default Optional<Agent> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<Agent> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<Agent> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select agent from Agent agent left join fetch agent.direction left join fetch agent.gestion left join fetch agent.fonction",
        countQuery = "select count(agent) from Agent agent"
    )
    Page<Agent> findAllWithToOneRelationships(Pageable pageable);

    @Query("select agent from Agent agent left join fetch agent.direction left join fetch agent.gestion left join fetch agent.fonction")
    List<Agent> findAllWithToOneRelationships();

    @Query(
        "select agent from Agent agent left join fetch agent.direction left join fetch agent.gestion left join fetch agent.fonction where agent.id =:id"
    )
    Optional<Agent> findOneWithToOneRelationships(@Param("id") Long id);

    Optional<Agent> findByMatricule(String matricule);

    /**
     * Les agents nes entre deux dates, dans l'un de ces statuts : ceux qui atteignent l'age de la retraite.
     * Les detaches a la CNSS n'en sont pas : ils partent a la retraite dans leur organisme d'origine.
     */
    @Query(
        """
        select a from Agent a
        where a.dateNaissance between :nesApres and :nesAvant and a.statut in :statuts and a.detache = false
        order by a.dateNaissance asc
        """
    )
    List<Agent> findNesEntre(
        @Param("nesApres") LocalDate nesApres,
        @Param("nesAvant") LocalDate nesAvant,
        @Param("statuts") Collection<StatutAgent> statuts
    );
}
