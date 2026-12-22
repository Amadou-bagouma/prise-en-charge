package com.mycompany.myapp.service.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.PieceJustificative;
import com.mycompany.myapp.domain.TypeSoin;
import com.mycompany.myapp.domain.enumeration.StatutDemande;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.PieceJustificativeRepository;
import com.mycompany.myapp.service.Parametres;
import com.mycompany.myapp.service.dto.DemandePriseEnChargeDTO;
import com.mycompany.myapp.service.dto.PieceJustificativeDTO;
import com.mycompany.myapp.service.mapper.PieceJustificativeMapper;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PieceJustificativeServiceImplTest {

    @Mock
    private PieceJustificativeRepository pieceJustificativeRepository;

    @Mock
    private PieceJustificativeMapper pieceJustificativeMapper;

    @Mock
    private DemandePriseEnChargeRepository demandePriseEnChargeRepository;

    @Mock
    private Parametres parametres;

    private PieceJustificativeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PieceJustificativeServiceImpl(
            pieceJustificativeRepository,
            pieceJustificativeMapper,
            demandePriseEnChargeRepository,
            parametres
        );
    }

    @Test
    void shouldRejectAnUnconfiguredCategoryWhenCreatingAPiece() {
        DemandePriseEnCharge demande = demandeWithRequiredPieces();
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));

        assertThatThrownBy(() -> service.save(piece("Autre")))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("piece")
            .hasMessageContaining("requise");
    }

    @Test
    void shouldRejectAnUnconfiguredCategoryWhenUpdatingAPiece() {
        DemandePriseEnCharge demande = demandeWithRequiredPieces();
        PieceJustificativeDTO piece = piece("Autre");
        piece.setId(12L);
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));
        when(pieceJustificativeRepository.findById(12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(piece))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("requise");
    }

    @Test
    void shouldRejectAnUnconfiguredCategoryWhenPartiallyUpdatingAPiece() {
        DemandePriseEnCharge demande = demandeWithRequiredPieces();
        PieceJustificative existing = new PieceJustificative();
        existing.setDemande(demande);
        PieceJustificativeDTO patch = piece("Autre");
        patch.setId(12L);
        when(pieceJustificativeRepository.findById(12L)).thenReturn(Optional.of(existing));
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));

        assertThatThrownBy(() -> service.partialUpdate(patch))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("requise");
    }

    @Test
    void shouldTrimAndAcceptAConfiguredCategory() {
        DemandePriseEnCharge demande = demandeWithRequiredPieces();
        PieceJustificative entity = new PieceJustificative();
        PieceJustificativeDTO piece = piece("  Ordonnance  ");
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));
        when(pieceJustificativeMapper.toEntity(piece)).thenReturn(entity);
        when(pieceJustificativeRepository.save(entity)).thenReturn(entity);
        when(pieceJustificativeMapper.toDto(entity)).thenReturn(new PieceJustificativeDTO());

        service.save(piece);

        org.assertj.core.api.Assertions.assertThat(piece.getNaturePiece()).isEqualTo("Ordonnance");
        verify(pieceJustificativeRepository).save(entity);
    }

    @Test
    void shouldAllowAnUnclassifiedPieceWhenNoRequirementIsConfigured() {
        DemandePriseEnCharge demande = demandeWithRequiredPieces();
        demande.setTypeSoins(Set.of(new TypeSoin()));
        PieceJustificative entity = new PieceJustificative();
        PieceJustificativeDTO piece = piece(null);
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));
        when(pieceJustificativeMapper.toEntity(piece)).thenReturn(entity);
        when(pieceJustificativeRepository.save(entity)).thenReturn(entity);
        when(pieceJustificativeMapper.toDto(entity)).thenReturn(new PieceJustificativeDTO());

        service.save(piece);

        verify(pieceJustificativeRepository).save(entity);
    }

    @Test
    void shouldKeepTheStoredDocumentWhenTheUpdateBringsNone() {
        DemandePriseEnCharge demande = demandeWithRequiredPieces();
        byte[] document = { 1, 2, 3 };
        PieceJustificative existing = new PieceJustificative();
        existing.setDemande(demande);
        existing.setContenu(document);
        existing.setContenuContentType("application/pdf");
        existing.setTailleFichier(3L);
        PieceJustificativeDTO piece = piece("Ordonnance");
        piece.setId(12L);
        PieceJustificative entity = new PieceJustificative();
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));
        when(pieceJustificativeRepository.findById(12L)).thenReturn(Optional.of(existing));
        when(pieceJustificativeMapper.toEntity(piece)).thenReturn(entity);
        when(pieceJustificativeRepository.save(entity)).thenReturn(entity);

        service.update(piece);

        org.assertj.core.api.Assertions.assertThat(piece.getContenu()).isEqualTo(document);
        org.assertj.core.api.Assertions.assertThat(piece.getContenuContentType()).isEqualTo("application/pdf");
        org.assertj.core.api.Assertions.assertThat(piece.getTailleFichier()).isEqualTo(3L);
    }

    @ParameterizedTest
    @EnumSource(value = StatutDemande.class, names = "EN_SAISIE", mode = EnumSource.Mode.EXCLUDE)
    void shouldNeitherUpdateNorDeleteAPieceOnceTheRequestIsNoLongerBeingEntered(StatutDemande statut) {
        DemandePriseEnCharge demande = demandeWithRequiredPieces();
        demande.setStatut(statut);
        PieceJustificative existing = new PieceJustificative();
        existing.setDemande(demande);
        PieceJustificativeDTO piece = piece("Ordonnance");
        piece.setId(12L);
        when(demandePriseEnChargeRepository.findById(1L)).thenReturn(Optional.of(demande));
        when(pieceJustificativeRepository.findById(12L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.update(piece))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("en saisie");
        assertThatThrownBy(() -> service.partialUpdate(piece))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("en saisie");
        assertThatThrownBy(() -> service.delete(12L))
            .isInstanceOf(BadRequestAlertException.class)
            .hasMessageContaining("en saisie");

        verify(pieceJustificativeRepository, never()).save(any());
        verify(pieceJustificativeRepository, never()).deleteById(any());
    }

    private DemandePriseEnCharge demandeWithRequiredPieces() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(1L);
        demande.setStatut(StatutDemande.EN_SAISIE);
        demande.setTypeSoins(Set.of(new TypeSoin().piecesRequises(List.of("Ordonnance", "Résultats d'examens"))));
        return demande;
    }

    private PieceJustificativeDTO piece(String naturePiece) {
        PieceJustificativeDTO piece = new PieceJustificativeDTO();
        piece.setNaturePiece(naturePiece);
        DemandePriseEnChargeDTO demande = new DemandePriseEnChargeDTO();
        demande.setId(1L);
        piece.setDemande(demande);
        return piece;
    }
}
