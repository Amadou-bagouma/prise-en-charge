package com.mycompany.myapp.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.Order;

/**
 * Les profils types reprennent des habilitations de metier : si celles-ci sont creees apres eux,
 * une installation neuve pose un « Verificateur RH » sans le droit de verifier.
 */
class OrdreInitialisationTest {

    @Test
    void lesHabilitationsPrecedentLesProfilsQuiPrecedentLesBoites() {
        int habilitations = ordre(InitialisationHabilitations.class);
        int profils = ordre(InitData.class);
        int boites = ordre(BoiteReceptionInitialiseur.class);

        assertThat(habilitations).isLessThan(profils);
        assertThat(profils).isLessThan(boites);
    }

    /** L'ordre tel que Spring le lit : sur la methode qui ecoute, jamais sur sa classe. */
    private static int ordre(Class<?> initialiseur) {
        for (var methode : initialiseur.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(methode, EventListener.class)) {
                Order ordre = AnnotatedElementUtils.findMergedAnnotation(methode, Order.class);
                assertThat(ordre).as("@Order sur %s.%s", initialiseur.getSimpleName(), methode.getName()).isNotNull();
                return ordre.value();
            }
        }
        throw new AssertionError("Aucun ecouteur dans " + initialiseur.getSimpleName());
    }
}
