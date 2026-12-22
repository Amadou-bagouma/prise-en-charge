package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.PieceJustificative;
import com.mycompany.myapp.domain.enumeration.StatutDemande;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.PieceJustificativeRepository;
import com.mycompany.myapp.service.dto.DemandePriseEnChargeDTO;
import com.mycompany.myapp.service.dto.PieceJustificativeDTO;
import com.mycompany.myapp.service.impl.PieceJustificativeServiceImpl;
import com.mycompany.myapp.service.mapper.PieceJustificativeMapper;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Sur un dossier soumis, joindre une piece reste permis ; modifier ou retirer une piece ne l'est plus. */
class PieceJustificativeServiceTest {

    private final PieceJustificativeRepository pieces = mock(PieceJustificativeRepository.class);
    private final PieceJustificativeMapper mapper = mock(PieceJustificativeMapper.class);
    private final DemandePriseEnChargeRepository demandes = mock(DemandePriseEnChargeRepository.class);
    private final PieceJustificativeServiceImpl service = new PieceJustificativeServiceImpl(pieces, mapper, demandes, null);

    private final DemandePriseEnCharge dossier = new DemandePriseEnCharge();
    private final PieceJustificative piece = new PieceJustificative();
    private final PieceJustificativeDTO dto = new PieceJustificativeDTO();

    @BeforeEach
    void preparer() {
        dossier.setId(1L);
        dossier.setStatut(StatutDemande.EN_VERIFICATION_RH);
        piece.setId(2L);
        piece.setDemande(dossier);
        DemandePriseEnChargeDTO dossierDTO = new DemandePriseEnChargeDTO();
        dossierDTO.setId(1L);
        dto.setDemande(dossierDTO);
        when(demandes.findById(1L)).thenReturn(Optional.of(dossier));
        when(pieces.findById(2L)).thenReturn(Optional.of(piece));
        when(mapper.toEntity(dto)).thenReturn(piece);
        when(pieces.save(piece)).thenReturn(piece);
        when(mapper.toDto(piece)).thenReturn(dto);
    }

    @ParameterizedTest
    @EnumSource(StatutDemande.class)
    void unePieceSeJointQuelQueSoitLeStatut(StatutDemande statut) {
        dossier.setStatut(statut);

        assertThat(service.save(dto)).isSameAs(dto);
        verify(pieces).save(piece);
    }

    @Test
    void unePieceNeSeJointPasSansDossier() {
        dto.setDemande(null);

        assertThatThrownBy(() -> service.save(dto)).isInstanceOf(BadRequestAlertException.class);
        verify(pieces, never()).save(any());
    }

    @Test
    void unePieceDunDossierSoumisNeSeModifiePas() {
        dto.setId(2L);

        assertThatThrownBy(() -> service.update(dto)).isInstanceOf(BadRequestAlertException.class);
        assertThatThrownBy(() -> service.partialUpdate(dto)).isInstanceOf(BadRequestAlertException.class);
        verify(pieces, never()).save(any());
    }

    @Test
    void unePieceDunDossierSoumisNeSeRetirePas() {
        assertThatThrownBy(() -> service.delete(2L)).isInstanceOf(BadRequestAlertException.class);
        verify(pieces, never()).deleteById(any());
    }
}
