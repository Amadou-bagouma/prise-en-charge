package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.enumeration.LienParente;
import com.mycompany.myapp.domain.enumeration.StatutAyantDroit;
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
 * Spring Data JPA repository for the AyantDroit entity.
 */
@Repository
public interface AyantDroitRepository extends JpaRepository<AyantDroit, Long>, JpaSpecificationExecutor<AyantDroit> {
    default Optional<AyantDroit> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<AyantDroit> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<AyantDroit> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select ayantDroit from AyantDroit ayantDroit left join fetch ayantDroit.agent",
        countQuery = "select count(ayantDroit) from AyantDroit ayantDroit"
    )
    Page<AyantDroit> findAllWithToOneRelationships(Pageable pageable);

    @Query("select ayantDroit from AyantDroit ayantDroit left join fetch ayantDroit.agent")
    List<AyantDroit> findAllWithToOneRelationships();

    @Query("select ayantDroit from AyantDroit ayantDroit left join fetch ayantDroit.agent where ayantDroit.id =:id")
    Optional<AyantDroit> findOneWithToOneRelationships(@Param("id") Long id);

    /**
     * Le plus grand code deja attribue pour un prefixe donne.
     *
     * <p>Le prefixe vaut « matricule + chiffre de type » : la sequence repart donc de zero pour
     * chaque agent et chaque famille de lien. Conjoints et enfants ne partagent pas la meme
     * serie, mais enfants et « autres » si, puisqu'ils partagent le chiffre 3.
     *
     * <p>Le tri est lexicographique, ce qui est exact ici parce que la sequence est sur deux
     * chiffres a longueur fixe : « 09 » precede bien « 10 ».
     */
    /** Les ayants droit d'un agent, pour repercuter le statut de celui-ci. */
    List<AyantDroit> findByAgentId(Long agentId);

    /**
     * Les enfants encore couverts nes entre deux dates : ceux qui atteignent l'age limite dans la
     * periode. Un enfant dont la couverture n'est suspendue que par repercussion de l'agent
     * ({@code statutAvantCascade} actif) compte aussi : sa propre fin de droit doit etre posee,
     * sinon la reintegration de l'agent le rendrait couvert au-dela de la limite.
     */
    @Query(
        "select a from AyantDroit a join fetch a.agent where a.lien in :liens and a.dateNaissance between :nesApres and :nesAvant" +
            " and (a.statut = :actif or a.statutAvantCascade = :actif) order by a.dateNaissance asc"
    )
    List<AyantDroit> findEnfantsCouvertsNesEntre(
        @Param("liens") Collection<LienParente> liens,
        @Param("nesApres") LocalDate nesApres,
        @Param("nesAvant") LocalDate nesAvant,
        @Param("actif") StatutAyantDroit actif
    );

    /** Les ayants droit couverts et verifies de ces agents, qui n'ont jamais eu de carte. */
    @Query(
        """
        select ad.id as id, ad.agent.matricule as matricule, ad.nom as nom, ad.prenom as prenom
        from AyantDroit ad
        where ad.agent.id in :agentIds
          and ad.statut = com.mycompany.myapp.domain.enumeration.StatutAyantDroit.ACTIF
          and ad.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationAyantDroit.VALIDE
          and not exists (select 1 from CarteBeneficiaire c where c.ayantDroit = ad)
        order by ad.codeAyantDroit, ad.id
        """
    )
    List<TitulaireCarte> findSansCarte(@Param("agentIds") Collection<Long> agentIds);

    /** Les ayants droit actifs des agents actifs d'une region qui n'ont jamais eu de carte. */
    @Query(
        """
        select case when ad.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationAyantDroit.VALIDE
            and ad.agent.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationAgent.VALIDE then true else false end as valide,
          case when ad.photoContentType is null then false else true end as avecPhoto, count(ad) as nombre
        from AyantDroit ad
        where ad.agent.direction.region.id = :regionId
          and ad.agent.statut = com.mycompany.myapp.domain.enumeration.StatutAgent.ACTIF
          and ad.statut = com.mycompany.myapp.domain.enumeration.StatutAyantDroit.ACTIF
          and not exists (select 1 from CarteBeneficiaire c where c.ayantDroit = ad)
        group by 1, 2
        """
    )
    List<ComptePremieresCartes> compterSansCarte(@Param("regionId") Long regionId);

    @Query("select max(a.codeAyantDroit) from AyantDroit a where a.codeAyantDroit like concat(:prefixe, '%')")
    Optional<String> trouverDernierCode(@Param("prefixe") String prefixe);
}
