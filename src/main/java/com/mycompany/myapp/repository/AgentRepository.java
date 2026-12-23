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

    /**
     * Les agents couverts d'une region dont la famille attend une premiere carte : eux-memes, ou
     * l'un de leurs ayants droit verifies, n'en ont jamais eu. Une carte expiree compte comme une
     * carte : c'est alors un renouvellement.
     */
    @Query(
        """
        select a.id from Agent a
        where a.direction.region.id = :regionId and a.id > :apres
          and a.statut = com.mycompany.myapp.domain.enumeration.StatutAgent.ACTIF
          and a.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationAgent.VALIDE
          and (
            not exists (select 1 from CarteBeneficiaire c where c.agent = a and c.ayantDroit is null)
            or exists (
              select 1 from AyantDroit ad
              where ad.agent = a
                and ad.statut = com.mycompany.myapp.domain.enumeration.StatutAyantDroit.ACTIF
                and ad.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationAyantDroit.VALIDE
                and not exists (select 1 from CarteBeneficiaire c where c.ayantDroit = ad)
            )
          )
        order by a.id
        """
    )
    List<Long> findFamillesSansPremiereCarte(@Param("regionId") Long regionId, @Param("apres") Long apres, Pageable pageable);

    /** Parmi ces agents, ceux qui n'ont jamais eu de carte a leur nom. */
    @Query(
        "select a.id as id, a.matricule as matricule, a.nom as nom, a.prenom as prenom from Agent a where a.id in :ids" +
            " and not exists (select 1 from CarteBeneficiaire c where c.agent = a and c.ayantDroit is null)"
    )
    List<TitulaireCarte> findSansCarte(@Param("ids") Collection<Long> ids);

    /** Les agents actifs d'une region qui n'ont jamais eu de carte, par etat du dossier et presence d'une photo. */
    @Query(
        """
        select case when a.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationAgent.VALIDE then true else false end as valide,
          case when a.photoContentType is null then false else true end as avecPhoto, count(a) as nombre
        from Agent a
        where a.direction.region.id = :regionId
          and a.statut = com.mycompany.myapp.domain.enumeration.StatutAgent.ACTIF
          and not exists (select 1 from CarteBeneficiaire c where c.agent = a and c.ayantDroit is null)
        group by 1, 2
        """
    )
    List<ComptePremieresCartes> compterSansCarte(@Param("regionId") Long regionId);
}
