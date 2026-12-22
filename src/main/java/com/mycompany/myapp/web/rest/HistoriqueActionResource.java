package com.mycompany.myapp.web.rest;

import com.mycompany.myapp.repository.HistoriqueActionRepository;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.service.DemandePriseEnChargeService;
import com.mycompany.myapp.service.HistoriqueActionQueryService;
import com.mycompany.myapp.service.HistoriqueActionService;
import com.mycompany.myapp.service.JournalActions;
import com.mycompany.myapp.service.PerimetreAgent;
import com.mycompany.myapp.service.criteria.HistoriqueActionCriteria;
import com.mycompany.myapp.service.dto.DemandePriseEnChargeDTO;
import com.mycompany.myapp.service.dto.HistoriqueActionDTO;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;
import tech.jhipster.web.util.ResponseUtil;

/**
 * REST controller for reading {@link com.mycompany.myapp.domain.HistoriqueAction}.
 *
 * <p>Lecture seule, y compris pour l'administration : l'historique temoigne de ce qui a ete fait. Il est
 * ecrit par le circuit lui-meme, et une trace que l'on peut reecrire ne prouve rien.
 */
@RestController
@RequestMapping("/api/historique-actions")
public class HistoriqueActionResource {

    private static final Logger LOG = LoggerFactory.getLogger(HistoriqueActionResource.class);

    private static final String ENTITY_NAME = "historiqueAction";

    @Value("${jhipster.clientApp.name:peccnss}")
    private String applicationName;

    private final PerimetreAgent perimetreAgent;

    private final DemandePriseEnChargeService demandePriseEnChargeService;

    private final HistoriqueActionService historiqueActionService;

    private final HistoriqueActionRepository historiqueActionRepository;

    private final HistoriqueActionQueryService historiqueActionQueryService;

    public HistoriqueActionResource(
        HistoriqueActionService historiqueActionService,
        HistoriqueActionRepository historiqueActionRepository,
        HistoriqueActionQueryService historiqueActionQueryService,
        PerimetreAgent perimetreAgent,
        DemandePriseEnChargeService demandePriseEnChargeService
    ) {
        this.perimetreAgent = perimetreAgent;
        this.demandePriseEnChargeService = demandePriseEnChargeService;
        this.historiqueActionService = historiqueActionService;
        this.historiqueActionRepository = historiqueActionRepository;
        this.historiqueActionQueryService = historiqueActionQueryService;
    }

    /**
     * {@code GET  /historique-actions} : get all the Historique Actions.
     *
     * @param pageable the pagination information.
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Historique Actions in body.
     */
    @GetMapping("")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.HISTORIQUE_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<List<HistoriqueActionDTO>> getAllHistoriqueActions(
        HistoriqueActionCriteria criteria,
        @org.springdoc.core.annotations.ParameterObject Pageable pageable
    ) {
        LOG.debug("REST request to get HistoriqueActions by criteria: {}", criteria);
        // Un agent borne ne consulte le journal que dossier par dossier, et seulement des siens.
        exigerJournalDansLePerimetre(criteria);

        Page<HistoriqueActionDTO> page = historiqueActionQueryService.findByCriteria(criteria, pageable);
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }

    /**
     * {@code GET  /historique-actions/count} : count all the historiqueActions.
     *
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the count in body.
     */
    @GetMapping("/count")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.HISTORIQUE_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<Long> countHistoriqueActions(HistoriqueActionCriteria criteria) {
        LOG.debug("REST request to count HistoriqueActions by criteria: {}", criteria);
        // Un agent borne ne consulte le journal que dossier par dossier, et seulement des siens.
        exigerJournalDansLePerimetre(criteria);
        return ResponseEntity.ok().body(historiqueActionQueryService.countByCriteria(criteria));
    }

    /**
     * Refuse a un agent borne le journal d'un dossier qui n'est pas le sien.
     *
     * <p>Le filtre par dossier est exige plutot qu'impose : un journal sans dossier est celui de
     * toute l'institution, et le borner a ses seuls dossiers demanderait une jointure que le
     * critere ne sait pas exprimer. Le refus dit ce qui manque.
     */
    private void exigerJournalDansLePerimetre(HistoriqueActionCriteria criteria) {
        Long demandeId = criteria.getDemandeId() == null ? null : criteria.getDemandeId().getEquals();
        if (!perimetreAgent.estBorne()) {
            // Hors administration, le journal ne montre que ce qui releve de la region du compte.
            perimetreAgent.filtreRegion().ifPresent(criteria::setRegionId);
            // Le journal d'un dossier suit la regle du dossier : il ne s'ouvre que dans sa region.
            if (demandeId != null && perimetreAgent.regionDuCompteCourant().isPresent()) {
                demandePriseEnChargeService
                    .findOne(demandeId)
                    .ifPresent(dossier ->
                        perimetreAgent.exigerDansLaRegion(dossier.getAgent() == null ? null : dossier.getAgent().getId())
                    );
            }
            return;
        }
        if (demandeId == null) {
            throw new AccessDeniedException("Le journal ne se consulte que dossier par dossier");
        }
        DemandePriseEnChargeDTO dossier = demandePriseEnChargeService
            .findOne(demandeId)
            .orElseThrow(() -> new AccessDeniedException("Ce dossier ne releve pas de votre espace personnel"));
        perimetreAgent.exigerDansLePerimetre(dossier.getAgent() == null ? null : dossier.getAgent().getId());
    }

    /**
     * Une action ouverte par son identifiant suit la meme regle que la liste : son dossier, ou le
     * beneficiaire qu'elle vise, doit relever de la region du compte. Une action qui ne vise ni
     * l'un ni l'autre releve de l'administration.
     */
    private void exigerActionDansLaRegion(HistoriqueActionDTO action) {
        if (perimetreAgent.regionDuCompteCourant().isEmpty()) {
            return;
        }
        if (action.getDemande() != null && action.getDemande().getId() != null) {
            demandePriseEnChargeService
                .findOne(action.getDemande().getId())
                .ifPresent(dossier -> perimetreAgent.exigerDansLaRegion(dossier.getAgent() == null ? null : dossier.getAgent().getId()));
        } else if (JournalActions.CIBLE_AGENT.equals(action.getCibleType())) {
            perimetreAgent.exigerDansLaRegion(action.getCibleId());
        } else if (JournalActions.CIBLE_AYANT_DROIT.equals(action.getCibleType())) {
            perimetreAgent.exigerAyantDroitDansLaRegion(action.getCibleId());
        } else {
            throw new AccessDeniedException("Cette action releve de l'administration");
        }
    }

    /**
     * {@code GET  /historique-actions/:id} : get the "id" historiqueAction.
     *
     * @param id the id of the historiqueActionDTO to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the historiqueActionDTO, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.HISTORIQUE_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<HistoriqueActionDTO> getHistoriqueAction(@PathVariable("id") Long id) {
        LOG.debug("REST request to get HistoriqueAction : {}", id);
        Optional<HistoriqueActionDTO> historiqueActionDTO = historiqueActionService.findOne(id);
        if (historiqueActionDTO.isPresent()) {
            HistoriqueActionDTO action = historiqueActionDTO.orElseThrow();
            if (perimetreAgent.estBorne()) {
                // Un agent borne n'ouvre que le journal de ses propres dossiers.
                Long demandeId = action.getDemande() == null ? null : action.getDemande().getId();
                HistoriqueActionCriteria criteria = new HistoriqueActionCriteria();
                criteria.demandeId().setEquals(demandeId);
                exigerJournalDansLePerimetre(criteria);
            } else {
                exigerActionDansLaRegion(action);
            }
        }
        return ResponseUtil.wrapOrNotFound(historiqueActionDTO);
    }
}
