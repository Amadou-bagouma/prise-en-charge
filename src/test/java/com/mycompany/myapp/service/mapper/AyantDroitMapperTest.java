package com.mycompany.myapp.service.mapper;

import static com.mycompany.myapp.domain.AyantDroitAsserts.*;
import static com.mycompany.myapp.domain.AyantDroitTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AyantDroitMapperTest {

    private AyantDroitMapper ayantDroitMapper;

    @BeforeEach
    void setUp() {
        ayantDroitMapper = new AyantDroitMapperImpl();
    }

    @Test
    void shouldConvertToDtoAndBack() {
        var expected = getAyantDroitSample1();
        var actual = ayantDroitMapper.toEntity(ayantDroitMapper.toDto(expected));
        assertAyantDroitAllPropertiesEquals(expected, actual);
    }

    @Test
    void shouldLeaveOutOnlyThePhoto() {
        var ayantDroit = getAyantDroitSample1();
        ayantDroit.setPhoto(new byte[] { 1, 2, 3 });

        var dto = ayantDroitMapper.toDtoSansPhoto(ayantDroit);

        assertThat(dto.getPhoto()).isNull();
        assertThat(dto.getNom()).isEqualTo(ayantDroit.getNom());
        assertThat(ayantDroitMapper.toDto(ayantDroit).getPhoto()).isNotNull();
    }
}
