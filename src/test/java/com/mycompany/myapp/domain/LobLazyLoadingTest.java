package com.mycompany.myapp.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.hibernate.engine.spi.PersistentAttributeInterceptable;
import org.junit.jupiter.api.Test;

class LobLazyLoadingTest {

    @Test
    void lobEntitiesAreEnhancedForLazyAttributeLoading() {
        assertThat(PersistentAttributeInterceptable.class.isAssignableFrom(Agent.class)).isTrue();
        assertThat(PersistentAttributeInterceptable.class.isAssignableFrom(AyantDroit.class)).isTrue();
        assertThat(PersistentAttributeInterceptable.class.isAssignableFrom(Parametre.class)).isTrue();
        assertThat(PersistentAttributeInterceptable.class.isAssignableFrom(PieceJustificative.class)).isTrue();
    }
}
