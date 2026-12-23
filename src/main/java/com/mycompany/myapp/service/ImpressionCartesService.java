package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.service.dto.CarteImpressionDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les cartes a imprimer pour toute une region : celles des agents et de leurs ayants droit.
 *
 * <p>Seules sortent les cartes qui attestent d'un droit aujourd'hui : validees par les deux visas
 * DRH, en cours de validite, d'un titulaire actif. Un retraite, un agent en detachement ou en
 * disponibilite, et leurs ayants droit, n'y figurent donc pas.
 */
@Service
@Transactional(readOnly = true)
public class ImpressionCartesService {

    /** Les photos voyagent avec les cartes : un lot plus grand peserait trop lourd. */
    static final int TAILLE_LOT_MAX = 50;

    private final CarteBeneficiaireRepository carteRepository;
    private final PerimetreAgent perimetreAgent;

    public ImpressionCartesService(CarteBeneficiaireRepository carteRepository, PerimetreAgent perimetreAgent) {
        this.carteRepository = carteRepository;
        this.perimetreAgent = perimetreAgent;
    }

    /**
     * Un lot de cartes de la region, chaque agent suivi de ses ayants droit.
     *
     * @param regionId la region voulue. Un compte regional n'a que la sienne ; l'administration,
     *     de portee nationale, doit en designer une.
     */
    public Page<CarteImpressionDTO> cartesDeLaRegion(Long regionId, int page, int taille) {
        Long region = regionCiblee(regionId);
        PageRequest lot = PageRequest.of(Math.max(page, 0), Math.min(Math.max(taille, 1), TAILLE_LOT_MAX));
        return carteRepository.findImprimablesDeLaRegion(region, LocalDate.now(ZoneId.systemDefault()), lot).map(this::versImpression);
    }

    /** La region sur laquelle ce compte peut agir : la sienne, ou celle que designe l'administration. */
    public Long regionCiblee(Long regionId) {
        // Un agent porte le droit d'imprimer, mais pour sa seule carte.
        if (perimetreAgent.estBorne()) {
            throw new AccessDeniedException("Les cartes d'une region ne sont pas ouvertes a l'espace personnel");
        }
        Long region = perimetreAgent.regionDuCompteCourant().orElse(regionId);
        if (region == null) {
            throw new BadRequestAlertException("Choisissez une region", "carteBeneficiaire", "impression.region");
        }
        if (regionId != null && !regionId.equals(region)) {
            throw new AccessDeniedException("Cette region n'est pas la votre");
        }
        return region;
    }

    private CarteImpressionDTO versImpression(CarteBeneficiaire carte) {
        Agent agent = carte.getAgent();
        AyantDroit ayantDroit = carte.getAyantDroit();
        boolean pourAgent = ayantDroit == null;
        return new CarteImpressionDTO(
            carte.getId(),
            carte.getNumeroCarte(),
            carte.getTypeBeneficiaire(),
            carte.getDateDebutValidite(),
            carte.getDateFinValidite(),
            pourAgent ? agent.getNom() : ayantDroit.getNom(),
            pourAgent ? agent.getPrenom() : ayantDroit.getPrenom(),
            pourAgent && agent.getFonction() != null ? agent.getFonction().getLibelle() : null,
            pourAgent ? agent.getDateNaissance() : ayantDroit.getDateNaissance(),
            // L'ayant droit n'a pas de telephone : sa carte porte celui de son agent.
            agent.getTelephone(),
            pourAgent ? agent.getPhoto() : ayantDroit.getPhoto(),
            pourAgent ? agent.getPhotoContentType() : ayantDroit.getPhotoContentType()
        );
    }
}
