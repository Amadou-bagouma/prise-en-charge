package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.PieceJustificative;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the PieceJustificative entity.
 */
@Repository
public interface PieceJustificativeRepository extends JpaRepository<PieceJustificative, Long> {
    default Optional<PieceJustificative> findOneWithEagerRelationships(Long id) {
        return this.findOneWithToOneRelationships(id);
    }

    default List<PieceJustificative> findAllWithEagerRelationships() {
        return this.findAllWithToOneRelationships();
    }

    default Page<PieceJustificative> findAllWithEagerRelationships(Pageable pageable) {
        return this.findAllWithToOneRelationships(pageable);
    }

    @Query(
        value = "select pieceJustificative from PieceJustificative pieceJustificative left join fetch pieceJustificative.demande",
        countQuery = "select count(pieceJustificative) from PieceJustificative pieceJustificative"
    )
    Page<PieceJustificative> findAllWithToOneRelationships(Pageable pageable);

    @Query("select pieceJustificative from PieceJustificative pieceJustificative left join fetch pieceJustificative.demande")
    List<PieceJustificative> findAllWithToOneRelationships();

    @Query(
        "select pieceJustificative from PieceJustificative pieceJustificative left join fetch pieceJustificative.demande where pieceJustificative.id =:id"
    )
    Optional<PieceJustificative> findOneWithToOneRelationships(@Param("id") Long id);

    /**
     * Les pieces d'un dossier, de la plus recente a la plus ancienne.
     *
     * <p>Une piece justificative ne se consulte jamais seule : elle appartient a une demande,
     * et c'est depuis la demande qu'on verifie ce qui a ete joint.
     */
    @Query(
        value = "select pieceJustificative from PieceJustificative pieceJustificative left join fetch pieceJustificative.demande where pieceJustificative.demande.id = :demandeId",
        countQuery = "select count(pieceJustificative) from PieceJustificative pieceJustificative where pieceJustificative.demande.id = :demandeId"
    )
    Page<PieceJustificative> findAllByDemandeId(@Param("demandeId") Long demandeId, Pageable pageable);

    /** Les pieces des dossiers dont l'agent releve d'une direction de cette region. */
    @Query(
        value = "select p from PieceJustificative p left join fetch p.demande d where d.agent.direction.region.id = :regionId",
        countQuery = "select count(p) from PieceJustificative p where p.demande.agent.direction.region.id = :regionId"
    )
    Page<PieceJustificative> findAllDansLaRegion(@Param("regionId") Long regionId, Pageable pageable);

    /** Les pieces des dossiers d'un agent : ceux ouverts a son nom et a celui de ses ayants droit. */
    @Query(
        value = "select p from PieceJustificative p left join fetch p.demande d where d.agent.id = :agentId",
        countQuery = "select count(p) from PieceJustificative p where p.demande.agent.id = :agentId"
    )
    Page<PieceJustificative> findAllDeLAgent(@Param("agentId") Long agentId, Pageable pageable);

    boolean existsByDemande_IdAndContenuIsNotNull(Long demandeId);

    @Query(
        "select distinct pieceJustificative.naturePiece from PieceJustificative pieceJustificative " +
            "where pieceJustificative.demande.id = :demandeId and pieceJustificative.contenu is not null " +
            "and pieceJustificative.naturePiece is not null"
    )
    List<String> findNaturesByDemandeIdAndContenuIsNotNull(@Param("demandeId") Long demandeId);
}
