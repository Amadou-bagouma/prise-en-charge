package com.mycompany.myapp.repository;

import com.mycompany.myapp.domain.Parametre;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for the Parametre entity.
 */
@Repository
public interface ParametreRepository extends JpaRepository<Parametre, Long> {
    /** Le reglage portant ce code, s'il existe. C'est par le code que le programme l'interroge. */
    Optional<Parametre> findOneByCode(String code);

    /** Champs de configuration lus au démarrage sans ouvrir l'image stockée en LOB. */
    @Query("select p.id as id, p.description as description, p.socle as socle from Parametre p where p.code = :code")
    Optional<ParametreInitialisation> findInitialisationByCode(@Param("code") String code);

    @Modifying
    @Query("update Parametre p set p.description = :description, p.socle = true where p.id = :id")
    int completerPourSocle(@Param("id") Long id, @Param("description") String description);

    interface ParametreInitialisation {
        Long getId();

        String getDescription();

        boolean isSocle();
    }
}
