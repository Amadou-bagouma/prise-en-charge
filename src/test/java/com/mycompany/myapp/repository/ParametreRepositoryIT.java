package com.mycompany.myapp.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.mycompany.myapp.IntegrationTest;
import com.mycompany.myapp.domain.Parametre;
import com.mycompany.myapp.domain.enumeration.TypeParametre;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
class ParametreRepositoryIT {

    @Autowired
    private ParametreRepository parametreRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void findInitialisationByCodeDoesNotNeedToReadAnInvalidLargeObject() {
        String code = "TEST_LOB_ABSENT";
        Parametre parametre = new Parametre();
        parametre.setCode(code);
        parametre.setLibelle("Parametre de test");
        parametre.setDescription("Description de test");
        parametre.setType(TypeParametre.TEXTE);
        parametreRepository.saveAndFlush(parametre);

        jdbcTemplate.update("update parametre set valeur_binaire = '2147483647'::oid where code = ?", code);
        entityManager.clear();

        var parametreInitialisation = parametreRepository.findInitialisationByCode(code).orElseThrow();
        assertThat(parametreInitialisation.getId()).isEqualTo(parametre.getId());
        assertThat(parametreInitialisation.getDescription()).isEqualTo("Description de test");
        assertThat(parametreInitialisation.isSocle()).isFalse();

        parametreRepository.completerPourSocle(parametreInitialisation.getId(), "Description de test");

        var parametreComplete = parametreRepository.findInitialisationByCode(code).orElseThrow();
        assertThat(parametreComplete.isSocle()).isTrue();
    }
}
