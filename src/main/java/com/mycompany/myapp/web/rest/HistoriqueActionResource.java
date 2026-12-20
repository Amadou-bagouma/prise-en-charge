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
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Objects;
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
import tech.jhipster.web.util.HeaderUtil;
import tech.jhipster.web.util.PaginationUtil;
import tech.jhipster.web.util.ResponseUtil;

/**
 * REST controller for managing {@link com.mycompany.myapp.domain.HistoriqueAction}.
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
     * {@code POST  /historique-actions} : Create a new historiqueAction.
     *
     * @param historiqueActionDTO the historiqueActionDTO to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new historiqueActionDTO, or with status {@code 400 (Bad Request)} if the historiqueAction has already an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<HistoriqueActionDTO> createHistoriqueAction(@Valid @RequestBody HistoriqueActionDTO historiqueActionDTO)
        throws URISyntaxException {
        LOG.debug("REST request to save HistoriqueAction : {}", historiqueActionDTO);
        if (historiqueActionDTO.getId() != null) {
            throw new BadRequestAlertException("A new historiqueAction cannot already have an ID", ENTITY_NAME, "idexists");
        }
        historiqueActionDTO = historiqueActionService.save(historiqueActionDTO);
        return ResponseEntity.created(new URI("/api/historique-actions/" + historiqueActionDTO.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, true, ENTITY_NAME, historiqueActionDTO.getId().toString()))
            .body(historiqueActionDTO);
    }

    /**
     * {@code PUT  /historique-actions/:id} : Updates an existing historiqueAction.
     *
     * @param id the id of the historiqueActionDTO to save.
     * @param historiqueActionDTO the historiqueActionDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated historiqueActionDTO,
     * or with status {@code 400 (Bad Request)} if the historiqueActionDTO is not valid,
     * or with status {@code 500 (Internal Server Error)} if the historiqueActionDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<HistoriqueActionDTO> updateHistoriqueAction(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody HistoriqueActionDTO historiqueActionDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to update HistoriqueAction : {}, {}", id, historiqueActionDTO);
        if (historiqueActionDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, historiqueActionDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!historiqueActionRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        historiqueActionDTO = historiqueActionService.update(historiqueActionDTO);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, historiqueActionDTO.getId().toString()))
            .body(historiqueActionDTO);
    }

    /**
     * {@code PATCH  /historique-actions/:id} : Partial updates given fields of an existing historiqueAction, field will ignore if it is null
     *
     * @param id the id of the historiqueActionDTO to save.
     * @param historiqueActionDTO the historiqueActionDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated historiqueActionDTO,
     * or with status {@code 400 (Bad Request)} if the historiqueActionDTO is not valid,
     * or with status {@code 404 (Not Found)} if the historiqueActionDTO is not found,
     * or with status {@code 500 (Internal Server Error)} if the historiqueActionDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<HistoriqueActionDTO> partialUpdateHistoriqueAction(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody HistoriqueActionDTO historiqueActionDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to partial update HistoriqueAction partially : {}, {}", id, historiqueActionDTO);
        if (historiqueActionDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, historiqueActionDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!historiqueActionRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<HistoriqueActionDTO> result = historiqueActionService.partialUpdate(historiqueActionDTO);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, historiqueActionDTO.getId().toString())
        );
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

    /**
     * {@code DELETE  /historique-actions/:id} : delete the "id" historiqueAction.
     *
     * @param id the id of the historiqueActionDTO to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<Void> deleteHistoriqueAction(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete HistoriqueAction : {}", id);
        historiqueActionService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .build();
    }
}
