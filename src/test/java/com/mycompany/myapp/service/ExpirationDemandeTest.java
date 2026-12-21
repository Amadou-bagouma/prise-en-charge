package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.HistoriqueAction;
import com.mycompany.myapp.domain.enumeration.StatutDemande;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.HistoriqueActionRepository;
import com.mycompany.myapp.repository.TacheRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ExpirationDemandeTest {

    private final DemandePriseEnChargeRepository demandeRepository = mock(DemandePriseEnChargeRepository.class);

    private final TacheRepository tacheRepository = mock(TacheRepository.class);

    private final HistoriqueActionRepository historiqueRepository = mock(HistoriqueActionRepository.class);

    private final ExpirationDemande expirationDemande = new ExpirationDemande(demandeRepository, tacheRepository, historiqueRepository);

    @Test
    void recordsTheStatusTransitionWhenTheDossierExpires() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(8L);
        demande.setStatut(StatutDemande.EN_SAISIE);
        when(demandeRepository.findById(8L)).thenReturn(Optional.of(demande));
        when(demandeRepository.save(demande)).thenReturn(demande);
        when(tacheRepository.findByDemandeIdAndStatutNotIn(eq(8L), anyList())).thenReturn(List.of());

        expirationDemande.constater(8L);

        ArgumentCaptor<HistoriqueAction> capture = ArgumentCaptor.forClass(HistoriqueAction.class);
        verify(historiqueRepository).save(capture.capture());
        assertThat(capture.getValue().getAction()).isEqualTo("EXPIRATION");
        assertThat(capture.getValue().getStatutPrecedent()).isEqualTo("EN_SAISIE");
        assertThat(capture.getValue().getStatutNouveau()).isEqualTo("EXPIREE");
    }

    @Test
    void doesNotWriteDuplicateHistoryForAnAlreadyExpiredDossier() {
        DemandePriseEnCharge demande = new DemandePriseEnCharge();
        demande.setId(8L);
        demande.setStatut(StatutDemande.EXPIREE);
        when(demandeRepository.findById(8L)).thenReturn(Optional.of(demande));

        expirationDemande.constater(8L);

        verify(historiqueRepository, never()).save(any(HistoriqueAction.class));
        verify(tacheRepository, never()).findByDemandeIdAndStatutNotIn(eq(8L), anyList());
    }
}
