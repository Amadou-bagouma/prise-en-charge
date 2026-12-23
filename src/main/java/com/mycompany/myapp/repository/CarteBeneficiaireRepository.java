package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.domain.enumeration.StatutValidationCarte;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the CarteBeneficiaire entity.
 */
@Repository
public interface CarteBeneficiaireRepository extends JpaRepository<CarteBeneficiaire, Long>, JpaSpecificationExecutor<CarteBeneficiaire> {
    default Optional<CarteBeneficiaire> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<CarteBeneficiaire> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<CarteBeneficiaire> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select carteBeneficiaire from CarteBeneficiaire carteBeneficiaire left join fetch carteBeneficiaire.agent left join fetch carteBeneficiaire.ayantDroit",
        countQuery = "select count(carteBeneficiaire) from CarteBeneficiaire carteBeneficiaire"
    )
    Page<CarteBeneficiaire> findAllWithToOneRelationships(Pageable pageable);

    @Query(
        "select carteBeneficiaire from CarteBeneficiaire carteBeneficiaire left join fetch carteBeneficiaire.agent left join fetch carteBeneficiaire.ayantDroit"
    )
    List<CarteBeneficiaire> findAllWithToOneRelationships();

    @Query(
        "select carteBeneficiaire from CarteBeneficiaire carteBeneficiaire left join fetch carteBeneficiaire.agent left join fetch carteBeneficiaire.ayantDroit where carteBeneficiaire.id =:id"
    )
    Optional<CarteBeneficiaire> findOneWithToOneRelationships(@Param("id") Long id);

    /** Les numeros deja portes par les cartes commencant ainsi (ceux des ayants droit d'un agent). */
    @Query("select distinct c.numeroCarte from CarteBeneficiaire c where c.numeroCarte like concat(:prefixe, '%')")
    List<String> findNumerosCommencantPar(@Param("prefixe") String prefixe);

    /**
     * Les cartes imprimables d'une region : validees, en cours, d'un titulaire actif. Chaque agent
     * est suivi de ses ayants droit. Un duplicata porte le numero de la carte perdue, qui reste
     * valide : seul le plus recent des deux sort.
     */
    @Query(
        value = """
        select c from CarteBeneficiaire c
          join fetch c.agent a join a.direction dir join dir.region r
          left join fetch a.fonction left join fetch c.ayantDroit ad
        where r.id = :regionId
          and c.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationCarte.VALIDEE
          and c.dateDebutValidite <= :jour and c.dateFinValidite >= :jour
          and a.statut = com.mycompany.myapp.domain.enumeration.StatutAgent.ACTIF
          and (ad.id is null or ad.statut = com.mycompany.myapp.domain.enumeration.StatutAyantDroit.ACTIF)
          and not exists (
            select 1 from CarteBeneficiaire d
            where d.numeroCarte = c.numeroCarte and d.id > c.id
              and d.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationCarte.VALIDEE
              and d.dateDebutValidite <= :jour and d.dateFinValidite >= :jour
          )
        order by a.nom, a.prenom, a.id, case when ad.id is null then 0 else 1 end, ad.nom, ad.prenom, c.id
        """,
        countQuery = """
        select count(c) from CarteBeneficiaire c
          join c.agent a join a.direction dir join dir.region r left join c.ayantDroit ad
        where r.id = :regionId
          and c.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationCarte.VALIDEE
          and c.dateDebutValidite <= :jour and c.dateFinValidite >= :jour
          and a.statut = com.mycompany.myapp.domain.enumeration.StatutAgent.ACTIF
          and (ad.id is null or ad.statut = com.mycompany.myapp.domain.enumeration.StatutAyantDroit.ACTIF)
          and not exists (
            select 1 from CarteBeneficiaire d
            where d.numeroCarte = c.numeroCarte and d.id > c.id
              and d.statutValidation = com.mycompany.myapp.domain.enumeration.StatutValidationCarte.VALIDEE
              and d.dateDebutValidite <= :jour and d.dateFinValidite >= :jour
          )
        """
    )
    Page<CarteBeneficiaire> findImprimablesDeLaRegion(@Param("regionId") Long regionId, @Param("jour") LocalDate jour, Pageable pageable);

    /** Les cartes d'une region en attente d'un visa et non expirees, par etape. */
    @Query(
        """
        select c.statutValidation as etape, count(c) as nombre, max(c.id) as derniere,
          sum(case when (ad.id is null and a.photoContentType is null) or (ad.id is not null and ad.photoContentType is null)
            then 1 else 0 end) as sansPhoto
        from CarteBeneficiaire c join c.agent a join a.direction dir left join c.ayantDroit ad
        where dir.region.id = :regionId
          and c.statutValidation <> com.mycompany.myapp.domain.enumeration.StatutValidationCarte.VALIDEE
          and c.dateFinValidite >= :jour
        group by c.statutValidation
        """
    )
    List<CartesAViser> compterAViser(@Param("regionId") Long regionId, @Param("jour") LocalDate jour);

    /** Un lot de ces cartes a une etape donnee, dans l'ordre ou elles ont ete etablies. */
    @Query(
        """
        select c.id as id, a.matricule as matricule, coalesce(ad.nom, a.nom) as nom, coalesce(ad.prenom, a.prenom) as prenom
        from CarteBeneficiaire c join c.agent a join a.direction dir left join c.ayantDroit ad
        where dir.region.id = :regionId and c.statutValidation = :etape and c.dateFinValidite >= :jour
          and c.id > :apres and c.id <= :derniere
        order by c.id
        """
    )
    List<TitulaireCarte> findAViser(
        @Param("regionId") Long regionId,
        @Param("etape") StatutValidationCarte etape,
        @Param("jour") LocalDate jour,
        @Param("apres") Long apres,
        @Param("derniere") Long derniere,
        Pageable pageable
    );

    /** Les cartes deja etablies pour cet agent, de la plus recente a la plus ancienne. */
    List<CarteBeneficiaire> findByAgentIdOrderByDateFinValiditeDesc(Long agentId);

    /** Les cartes deja etablies pour cet ayant droit, de la plus recente a la plus ancienne. */
    List<CarteBeneficiaire> findByAyantDroitIdOrderByDateFinValiditeDesc(Long ayantDroitId);
}
