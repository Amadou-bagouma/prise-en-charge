package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.repository.ComptePremieresCartes;
import com.mycompany.myapp.repository.TitulaireCarte;
import com.mycompany.myapp.service.dto.LotCartesDTO;
import com.mycompany.myapp.service.dto.PremieresCartesDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * Etablit, pour toute une region, la premiere carte des agents et de leurs ayants droit.
 *
 * <p>Chaque carte passe par {@link CarteBeneficiaireService#generer} : memes refus, meme numero et
 * memes deux visas DRH que si elle etait etablie depuis la fiche du titulaire. Qui a deja eu une
 * carte, meme expiree, n'est pas concerne : son renouvellement reste un geste individuel.
 *
 * <p>Volontairement sans transaction d'ensemble : chaque carte a la sienne, pour qu'un refus
 * n'annule pas les cartes voisines. Un traitement interrompu se reprend sans doublon.
 */
@Service
public class PremieresCartesService {

    private static final Logger LOG = LoggerFactory.getLogger(PremieresCartesService.class);

    /** Le nombre d'agents par lot, chacun avec ses ayants droit : une requete reste ainsi breve. */
    static final int AGENTS_PAR_LOT = 25;

    private final AgentRepository agentRepository;
    private final AyantDroitRepository ayantDroitRepository;
    private final CarteBeneficiaireService carteService;
    private final ImpressionCartesService impressionCartesService;

    public PremieresCartesService(
        AgentRepository agentRepository,
        AyantDroitRepository ayantDroitRepository,
        CarteBeneficiaireService carteService,
        ImpressionCartesService impressionCartesService
    ) {
        this.agentRepository = agentRepository;
        this.ayantDroitRepository = ayantDroitRepository;
        this.carteService = carteService;
        this.impressionCartesService = impressionCartesService;
    }

    /** Ce qui sera etabli, a montrer avant de confirmer. */
    public PremieresCartesDTO apercu(Long regionId) {
        Long region = impressionCartesService.regionCiblee(regionId);
        List<ComptePremieresCartes> agents = agentRepository.compterSansCarte(region);
        List<ComptePremieresCartes> ayantsDroit = ayantDroitRepository.compterSansCarte(region);
        List<ComptePremieresCartes> tous = Stream.concat(agents.stream(), ayantsDroit.stream()).toList();
        return new PremieresCartesDTO(
            somme(agents, ComptePremieresCartes::getValide),
            somme(ayantsDroit, ComptePremieresCartes::getValide),
            somme(tous, compte -> compte.getValide() && !compte.getAvecPhoto()),
            somme(tous, compte -> !compte.getValide())
        );
    }

    /**
     * Etablit un lot de cartes, chaque agent avant ses ayants droit.
     *
     * <p>Un lot a la fois : deux comptes qui lanceraient la meme region ensemble etabliraient
     * sinon chacun une carte aux memes personnes.
     *
     * @param apres le repere rendu par le lot precedent, ou 0 pour commencer.
     */
    public synchronized LotCartesDTO etablir(Long regionId, Long apres) {
        Long region = impressionCartesService.regionCiblee(regionId);
        List<Long> familles = agentRepository.findFamillesSansPremiereCarte(
            region,
            apres == null ? 0L : apres,
            PageRequest.of(0, AGENTS_PAR_LOT)
        );
        if (familles.isEmpty()) {
            return new LotCartesDTO(0, List.of(), null);
        }

        List<LotCartesDTO.Refus> refus = new ArrayList<>();
        int etablies = 0;
        for (TitulaireCarte agent : agentRepository.findSansCarte(familles)) {
            etablies += etablir(TypeBeneficiaire.AGENT, agent, refus);
        }
        for (TitulaireCarte ayantDroit : ayantDroitRepository.findSansCarte(familles)) {
            etablies += etablir(TypeBeneficiaire.AYANT_DROIT, ayantDroit, refus);
        }
        LOG.info("Premieres cartes de la region {} : {} etablie(s), {} refus", region, etablies, refus.size());
        return new LotCartesDTO(etablies, refus, familles.size() < AGENTS_PAR_LOT ? null : familles.getLast());
    }

    private int etablir(TypeBeneficiaire type, TitulaireCarte titulaire, List<LotCartesDTO.Refus> refus) {
        try {
            carteService.generer(type, titulaire.getId());
            return 1;
        } catch (BadRequestAlertException refusee) {
            // Age limite atteint, fin de droit en cours... : la regle est la meme qu'a l'unite.
            refus.add(LotCartesDTO.Refus.de(titulaire, refusee));
            return 0;
        }
    }

    private static long somme(List<ComptePremieresCartes> comptes, Predicate<ComptePremieresCartes> filtre) {
        return comptes.stream().filter(filtre).mapToLong(ComptePremieresCartes::getNombre).sum();
    }
}
