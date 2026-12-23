package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.enumeration.StatutValidationCarte;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.repository.CartesAViser;
import com.mycompany.myapp.repository.TitulaireCarte;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.SecurityUtils;
import com.mycompany.myapp.service.dto.CartesAViserDTO;
import com.mycompany.myapp.service.dto.LotCartesDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Donne un visa DRH a toutes les cartes d'une region qui l'attendent.
 *
 * <p>Une etape a la fois, avec le droit qui lui est propre : le visa groupe epargne les clics, il
 * ne fond pas les deux controles en un. Chaque carte passe par
 * {@link CarteBeneficiaireService#valider}, avec ses refus et sa trace au journal.
 *
 * <p>Volontairement sans transaction d'ensemble, pour qu'un refus n'annule pas les visas voisins.
 */
@Service
public class VisasCartesService {

    private static final Logger LOG = LoggerFactory.getLogger(VisasCartesService.class);

    static final int CARTES_PAR_LOT = 50;

    private final CarteBeneficiaireRepository carteRepository;
    private final CarteBeneficiaireService carteService;
    private final ImpressionCartesService impressionCartesService;

    public VisasCartesService(
        CarteBeneficiaireRepository carteRepository,
        CarteBeneficiaireService carteService,
        ImpressionCartesService impressionCartesService
    ) {
        this.carteRepository = carteRepository;
        this.carteService = carteService;
        this.impressionCartesService = impressionCartesService;
    }

    /** Les visas que ce compte peut donner dans la region, avec le nombre de cartes qui les attendent. */
    public List<CartesAViserDTO> apercu(Long regionId) {
        Long region = impressionCartesService.regionCiblee(regionId);
        List<CartesAViser> enAttente = carteRepository.compterAViser(region, aujourdhui());
        return Stream.of(StatutValidationCarte.EN_ATTENTE_VALIDATION_DRH_1, StatutValidationCarte.EN_ATTENTE_VALIDATION_DRH_2)
            .filter(VisasCartesService::peutViser)
            .map(etape ->
                enAttente
                    .stream()
                    .filter(cartes -> cartes.getEtape() == etape)
                    .findFirst()
                    .map(cartes -> new CartesAViserDTO(etape, cartes.getNombre(), cartes.getSansPhoto(), cartes.getDerniere()))
                    .orElseGet(() -> new CartesAViserDTO(etape, 0, 0, null))
            )
            .toList();
    }

    /**
     * Donne le visa de cette etape a un lot de cartes.
     *
     * @param derniere la derniere carte annoncee : ce qui a ete etabli depuis n'est pas vise sans avoir ete vu.
     * @param apres le repere rendu par le lot precedent, ou 0 pour commencer.
     */
    public LotCartesDTO viser(Long regionId, StatutValidationCarte etape, Long derniere, Long apres) {
        if (!peutViser(etape)) {
            throw new AccessDeniedException("Ce visa n'est pas de votre ressort");
        }
        Long region = impressionCartesService.regionCiblee(regionId);
        List<TitulaireCarte> cartes = carteRepository.findAViser(
            region,
            etape,
            aujourdhui(),
            apres,
            derniere,
            PageRequest.of(0, CARTES_PAR_LOT)
        );
        List<LotCartesDTO.Refus> refus = new ArrayList<>();
        for (TitulaireCarte carte : cartes) {
            try {
                carteService.valider(carte.getId(), etape);
            } catch (BadRequestAlertException refusee) {
                refus.add(LotCartesDTO.Refus.de(carte, refusee));
            }
        }
        LOG.info("Visa {} de la region {} : {} carte(s), {} refus", etape, region, cartes.size() - refus.size(), refus.size());
        return new LotCartesDTO(cartes.size() - refus.size(), refus, cartes.size() < CARTES_PAR_LOT ? null : cartes.getLast().getId());
    }

    private static boolean peutViser(StatutValidationCarte etape) {
        return switch (etape) {
            case EN_ATTENTE_VALIDATION_DRH_1 -> SecurityUtils.hasCurrentUserAnyOfAuthorities(ActionsConstants.CARTE_VALIDER_DRH_1);
            case EN_ATTENTE_VALIDATION_DRH_2 -> SecurityUtils.hasCurrentUserAnyOfAuthorities(ActionsConstants.CARTE_VALIDER_DRH_2);
            case VALIDEE -> false;
        };
    }

    private static LocalDate aujourdhui() {
        return LocalDate.now(ZoneId.systemDefault());
    }
}
