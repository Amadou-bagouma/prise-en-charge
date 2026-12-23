package com.mycompany.myapp.web.rest;

import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.security.SecurityUtils;
import com.mycompany.myapp.service.DemandePriseEnChargeQueryService;
import com.mycompany.myapp.service.DemandePriseEnChargeService;
import com.mycompany.myapp.service.NotificationDecisionService;
import com.mycompany.myapp.service.PerimetreAgent;
import com.mycompany.myapp.service.RapportDemandeService;
import com.mycompany.myapp.service.criteria.DemandePriseEnChargeCriteria;
import com.mycompany.myapp.service.dto.DemandePriseEnChargeDTO;
import com.mycompany.myapp.service.dto.StatutDemandeCountDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import com.mycompany.myapp.web.rest.vm.DemandeWorkflowActionVM;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.service.filter.LongFilter;
import tech.jhipster.web.util.HeaderUtil;
import tech.jhipster.web.util.PaginationUtil;
import tech.jhipster.web.util.ResponseUtil;

/**
 * REST controller for managing {@link com.mycompany.myapp.domain.DemandePriseEnCharge}.
 */
@RestController
@RequestMapping("/api/demande-prise-en-charges")
public class DemandePriseEnChargeResource {

    private static final Logger LOG = LoggerFactory.getLogger(DemandePriseEnChargeResource.class);

    private static final String ENTITY_NAME = "demandePriseEnCharge";

    @Value("${jhipster.clientApp.name:peccnss}")
    private String applicationName;

    private final PerimetreAgent perimetreAgent;

    private final DemandePriseEnChargeService demandePriseEnChargeService;

    private final DemandePriseEnChargeRepository demandePriseEnChargeRepository;

    private final DemandePriseEnChargeQueryService demandePriseEnChargeQueryService;

    private final RapportDemandeService rapportDemandeService;

    private final NotificationDecisionService notificationDecisionService;

    private final UserRepository userRepository;

    public DemandePriseEnChargeResource(
        DemandePriseEnChargeService demandePriseEnChargeService,
        DemandePriseEnChargeRepository demandePriseEnChargeRepository,
        DemandePriseEnChargeQueryService demandePriseEnChargeQueryService,
        RapportDemandeService rapportDemandeService,
        NotificationDecisionService notificationDecisionService,
        UserRepository userRepository,
        PerimetreAgent perimetreAgent
    ) {
        this.perimetreAgent = perimetreAgent;
        this.demandePriseEnChargeService = demandePriseEnChargeService;
        this.demandePriseEnChargeRepository = demandePriseEnChargeRepository;
        this.demandePriseEnChargeQueryService = demandePriseEnChargeQueryService;
        this.rapportDemandeService = rapportDemandeService;
        this.notificationDecisionService = notificationDecisionService;
        this.userRepository = userRepository;
    }

    /**
     * Un dossier porte des informations de sante : un gestionnaire ordinaire ne voit que les
     * siens, ceux qu'il a ouverts ou qui lui sont assignes.
     *
     * <p>Y echappent ceux dont la fonction est d'examiner les dossiers des autres :
     * l'administrateur, les deux validateurs, et le controleur RH - sans quoi l'etape de
     * verification serait impossible a executer, la tache lui etant adressee alors que le
     * dossier lui serait refuse.
     *
     * @return {@code null} pour « aucune restriction », sinon l'identifiant auquel se limiter.
     */
    private Long restrictToUserIdUnlessAdminOrValidateur() {
        // Un agent ne saisit pas ses propres dossiers : le restreindre a ceux dont il est
        // l'auteur lui rendrait un espace vide. C'est le perimetre par agent qui le borne.
        if (perimetreAgent.estBorne()) {
            return null;
        }
        if (
            SecurityUtils.hasCurrentUserAnyOfAuthorities(
                AuthoritiesConstants.ADMIN,
                AuthoritiesConstants.VERIFICATEUR_RH,
                AuthoritiesConstants.VALIDATEUR_DRH,
                AuthoritiesConstants.VALIDATEUR_INFIRMERIE
            )
        ) {
            return null;
        }
        return SecurityUtils.getCurrentUserLogin()
            .flatMap(userRepository::findOneWithAuthoritiesByLogin)
            .map(User::getId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current user could not be found"));
    }

    /**
     * Refuse d'agir sur une demande dont l'agent releve d'une autre region que celle du compte.
     *
     * <p>Les listes sont deja bornees a la region ; ce controle couvre les adresses tapees a la
     * main et les actions du circuit, qui designent le dossier par son seul identifiant.
     */
    private void exigerDemandeDansLaRegion(Long id) {
        if (id == null || perimetreAgent.regionDuCompteCourant().isEmpty()) {
            return;
        }
        demandePriseEnChargeRepository
            .findById(id)
            .ifPresent(demande -> perimetreAgent.exigerDansLaRegion(demande.getAgent() == null ? null : demande.getAgent().getId()));
    }

    /**
     * Throws if the current user may not see the given demande, applying the same rule as
     * {@link #restrictToUserIdUnlessAdminOrValidateur()}.
     */
    private void checkCanViewDemande(DemandePriseEnChargeDTO demande) {
        if (perimetreAgent.estBorne()) {
            perimetreAgent.exigerDansLePerimetre(demande.getAgent() == null ? null : demande.getAgent().getId());
            return;
        }
        perimetreAgent.exigerDansLaRegion(demande.getAgent() == null ? null : demande.getAgent().getId());
        Long restrictToUserId = restrictToUserIdUnlessAdminOrValidateur();
        if (restrictToUserId == null) {
            return;
        }
        boolean estAuteur = demande.getGestionnaireCreateur() != null && restrictToUserId.equals(demande.getGestionnaireCreateur().getId());
        boolean estAssigne = demande.getAssigneA() != null && restrictToUserId.equals(demande.getAssigneA().getId());
        if (!estAuteur && !estAssigne) {
            throw new AccessDeniedException("Cette demande n'est ni creee par, ni assignee a l'utilisateur courant");
        }
    }

    /**
     * {@code POST  /demande-prise-en-charges} : Create a new demandePriseEnCharge.
     *
     * @param demandePriseEnChargeDTO the demandePriseEnChargeDTO to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new demandePriseEnChargeDTO, or with status {@code 400 (Bad Request)} if the demandePriseEnCharge has already an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_CREER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<DemandePriseEnChargeDTO> createDemandePriseEnCharge(
        @Valid @RequestBody DemandePriseEnChargeDTO demandePriseEnChargeDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to save DemandePriseEnCharge : {}", demandePriseEnChargeDTO);
        perimetreAgent.exigerDansLaRegion(demandePriseEnChargeDTO.getAgent() == null ? null : demandePriseEnChargeDTO.getAgent().getId());
        exigerEtablissementDeLaRegion(demandePriseEnChargeDTO);
        if (demandePriseEnChargeDTO.getId() != null) {
            throw new BadRequestAlertException("A new demandePriseEnCharge cannot already have an ID", ENTITY_NAME, "idexists");
        }
        demandePriseEnChargeDTO = demandePriseEnChargeService.save(demandePriseEnChargeDTO);
        return ResponseEntity.created(new URI("/api/demande-prise-en-charges/" + demandePriseEnChargeDTO.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, true, ENTITY_NAME, demandePriseEnChargeDTO.getId().toString()))
            .body(demandePriseEnChargeDTO);
    }

    /**
     * {@code PUT  /demande-prise-en-charges/:id} : Updates an existing demandePriseEnCharge.
     *
     * @param id the id of the demandePriseEnChargeDTO to save.
     * @param demandePriseEnChargeDTO the demandePriseEnChargeDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated demandePriseEnChargeDTO,
     * or with status {@code 400 (Bad Request)} if the demandePriseEnChargeDTO is not valid,
     * or with status {@code 500 (Internal Server Error)} if the demandePriseEnChargeDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_MODIFIER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<DemandePriseEnChargeDTO> updateDemandePriseEnCharge(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody DemandePriseEnChargeDTO demandePriseEnChargeDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to update DemandePriseEnCharge : {}, {}", id, demandePriseEnChargeDTO);
        exigerDemandeDansLaRegion(id);
        perimetreAgent.exigerDansLaRegion(demandePriseEnChargeDTO.getAgent() == null ? null : demandePriseEnChargeDTO.getAgent().getId());
        exigerEtablissementDeLaRegion(demandePriseEnChargeDTO);
        if (demandePriseEnChargeDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, demandePriseEnChargeDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!demandePriseEnChargeRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        demandePriseEnChargeDTO = demandePriseEnChargeService.update(demandePriseEnChargeDTO);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, demandePriseEnChargeDTO.getId().toString()))
            .body(demandePriseEnChargeDTO);
    }

    /**
     * {@code PATCH  /demande-prise-en-charges/:id} : Partial updates given fields of an existing demandePriseEnCharge, field will ignore if it is null
     *
     * @param id the id of the demandePriseEnChargeDTO to save.
     * @param demandePriseEnChargeDTO the demandePriseEnChargeDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated demandePriseEnChargeDTO,
     * or with status {@code 400 (Bad Request)} if the demandePriseEnChargeDTO is not valid,
     * or with status {@code 404 (Not Found)} if the demandePriseEnChargeDTO is not found,
     * or with status {@code 500 (Internal Server Error)} if the demandePriseEnChargeDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_MODIFIER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<DemandePriseEnChargeDTO> partialUpdateDemandePriseEnCharge(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody DemandePriseEnChargeDTO demandePriseEnChargeDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to partial update DemandePriseEnCharge partially : {}, {}", id, demandePriseEnChargeDTO);
        exigerDemandeDansLaRegion(id);
        exigerEtablissementDeLaRegion(demandePriseEnChargeDTO);
        if (demandePriseEnChargeDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, demandePriseEnChargeDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!demandePriseEnChargeRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<DemandePriseEnChargeDTO> result = demandePriseEnChargeService.partialUpdate(demandePriseEnChargeDTO);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, demandePriseEnChargeDTO.getId().toString())
        );
    }

    /**
     * {@code GET  /demande-prise-en-charges} : get all the Demande Prise En Charges.
     *
     * @param pageable the pagination information.
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Demande Prise En Charges in body.
     */
    @GetMapping("")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<List<DemandePriseEnChargeDTO>> getAllDemandePriseEnCharges(
        DemandePriseEnChargeCriteria criteria,
        @org.springdoc.core.annotations.ParameterObject Pageable pageable
    ) {
        LOG.debug("REST request to get DemandePriseEnCharges by criteria: {}", criteria);
        // Un agent connecte a son espace ne voit que ses dossiers et ceux de ses ayants droit :
        // le critere est impose apres celui de l'appelant, pour qu'il ne puisse pas l'elargir.
        perimetreAgent.agentDuCompteCourant().ifPresent(sien -> {
            LongFilter siens = new LongFilter();
            siens.setEquals(sien);
            criteria.setAgentId(siens);
        });
        // Hors administration, un compte ne voit que sa region : meme regle, meme moment.
        perimetreAgent.filtreRegion().ifPresent(criteria::setRegionId);

        Page<DemandePriseEnChargeDTO> page = demandePriseEnChargeQueryService.findByCriteria(
            criteria,
            pageable,
            restrictToUserIdUnlessAdminOrValidateur()
        );
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }

    /**
     * {@code GET  /demande-prise-en-charges/count} : count all the demandePriseEnCharges.
     *
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the count in body.
     */
    @GetMapping("/count")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<Long> countDemandePriseEnCharges(DemandePriseEnChargeCriteria criteria) {
        LOG.debug("REST request to count DemandePriseEnCharges by criteria: {}", criteria);
        // Un agent connecte a son espace ne voit que ses dossiers et ceux de ses ayants droit :
        // le critere est impose apres celui de l'appelant, pour qu'il ne puisse pas l'elargir.
        perimetreAgent.agentDuCompteCourant().ifPresent(sien -> {
            LongFilter siens = new LongFilter();
            siens.setEquals(sien);
            criteria.setAgentId(siens);
        });
        // Hors administration, un compte ne voit que sa region : meme regle, meme moment.
        perimetreAgent.filtreRegion().ifPresent(criteria::setRegionId);
        return ResponseEntity.ok().body(
            demandePriseEnChargeQueryService.countByCriteria(criteria, restrictToUserIdUnlessAdminOrValidateur())
        );
    }

    @GetMapping("/pilotage")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<List<StatutDemandeCountDTO>> getPilotageDemandes(@RequestParam Instant dateDebut, @RequestParam Instant dateFin) {
        if (dateDebut.isAfter(dateFin)) {
            throw new BadRequestAlertException("La date de début doit précéder la date de fin", ENTITY_NAME, "dateperiode.invalide");
        }
        return ResponseEntity.ok(
            demandePriseEnChargeQueryService.compterParStatutEtPerimetre(
                dateDebut,
                dateFin,
                restrictToUserIdUnlessAdminOrValidateur(),
                perimetreAgent.agentDuCompteCourant().orElse(null),
                perimetreAgent.regionDuCompteCourant().orElse(null)
            )
        );
    }

    /**
     * {@code GET  /demande-prise-en-charges/:id} : get the "id" demandePriseEnCharge.
     *
     * @param id the id of the demandePriseEnChargeDTO to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the demandePriseEnChargeDTO, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<DemandePriseEnChargeDTO> getDemandePriseEnCharge(@PathVariable("id") Long id) {
        LOG.debug("REST request to get DemandePriseEnCharge : {}", id);
        Optional<DemandePriseEnChargeDTO> demandePriseEnChargeDTO = demandePriseEnChargeService.findOne(id);
        demandePriseEnChargeDTO.ifPresent(this::checkCanViewDemande);
        return ResponseUtil.wrapOrNotFound(demandePriseEnChargeDTO);
    }

    /**
     * {@code DELETE  /demande-prise-en-charges/:id} : delete the "id" demandePriseEnCharge.
     *
     * @param id the id of the demandePriseEnChargeDTO to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_SUPPRIMER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<Void> deleteDemandePriseEnCharge(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        demandePriseEnChargeService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .build();
    }

    /**
     * {@code POST  /demande-prise-en-charges/:id/soumettre} : soumet au controle RH un dossier
     * encore en saisie.
     *
     * @param id le dossier a soumettre.
     * @return {@link ResponseEntity} avec le statut {@code 200 (OK)} et le dossier mis a jour.
     */
    @PostMapping("/{id}/soumettre")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_SOUMETTRE + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<DemandePriseEnChargeDTO> soumettreDemandePriseEnCharge(@PathVariable("id") Long id) {
        LOG.debug("REST request to soumettre DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        DemandePriseEnChargeDTO result = demandePriseEnChargeService.soumettre(id);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .body(result);
    }

    /**
     * {@code POST  /demande-prise-en-charges/:id/verifier} : declare le controle RH fait.
     *
     * @param id le dossier controle.
     * @param actionVM l'observation du controleur, facultative.
     * @return {@link ResponseEntity} avec le statut {@code 200 (OK)} et le dossier mis a jour.
     */
    @PostMapping("/{id}/verifier")
    @PreAuthorize(
        "hasAnyAuthority('" +
            ActionsConstants.DEMANDE_VERIFIER +
            "', '" +
            AuthoritiesConstants.VERIFICATEUR_RH +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<DemandePriseEnChargeDTO> verifierDemandePriseEnCharge(
        @PathVariable("id") Long id,
        @RequestBody(required = false) DemandeWorkflowActionVM actionVM
    ) {
        LOG.debug("REST request to verifier DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        String commentaire = actionVM != null ? actionVM.getCommentaire() : null;
        DemandePriseEnChargeDTO result = demandePriseEnChargeService.verifier(id, commentaire);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .body(result);
    }

    /**
     * {@code POST  /demande-prise-en-charges/:id/valider} : validates the current workflow step (DRH, then
     * infirmerie du personnel) of the "id" demandePriseEnCharge.
     *
     * @param id the id of the demandePriseEnChargeDTO to validate.
     * @param actionVM an optional comment to record in the history.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated demandePriseEnChargeDTO.
     */
    @PostMapping("/{id}/valider")
    @PreAuthorize(
        "hasAnyAuthority('" +
            ActionsConstants.DEMANDE_VALIDER_DRH +
            "', '" +
            ActionsConstants.DEMANDE_VALIDER_INFIRMERIE +
            "', '" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "', '" +
            AuthoritiesConstants.VALIDATEUR_INFIRMERIE +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<DemandePriseEnChargeDTO> validerDemandePriseEnCharge(
        @PathVariable("id") Long id,
        @RequestBody(required = false) DemandeWorkflowActionVM actionVM
    ) {
        LOG.debug("REST request to valider DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        String commentaire = actionVM != null ? actionVM.getCommentaire() : null;
        DemandePriseEnChargeDTO result = demandePriseEnChargeService.valider(id, commentaire);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .body(result);
    }

    /**
     * {@code POST  /demande-prise-en-charges/:id/rejeter} : rejects the current workflow step of the "id"
     * demandePriseEnCharge and returns it to its author for correction.
     *
     * @param id the id of the demandePriseEnChargeDTO to reject.
     * @param actionVM the mandatory rejection reason (in {@code commentaire}).
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated demandePriseEnChargeDTO.
     */
    @PostMapping("/{id}/rejeter")
    @PreAuthorize(
        "hasAnyAuthority('" +
            ActionsConstants.DEMANDE_RETOURNER +
            "', '" +
            AuthoritiesConstants.VERIFICATEUR_RH +
            "', '" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "', '" +
            AuthoritiesConstants.VALIDATEUR_INFIRMERIE +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<DemandePriseEnChargeDTO> rejeterDemandePriseEnCharge(
        @PathVariable("id") Long id,
        @RequestBody DemandeWorkflowActionVM actionVM
    ) {
        LOG.debug("REST request to rejeter DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        DemandePriseEnChargeDTO result = demandePriseEnChargeService.rejeter(id, actionVM.getCommentaire());
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .body(result);
    }

    /**
     * {@code POST  /demande-prise-en-charges/:id/rejeter-definitivement} : refuse le dossier.
     *
     * <p>A distinguer de {@code /rejeter}, qui le retourne pour correction. Ici le dossier est
     * clos : l'agent recoit une notification de decision, editable en PDF.
     *
     * @param id le dossier a refuser.
     * @param actionVM le motif, obligatoire.
     * @return {@link ResponseEntity} avec le statut {@code 200 (OK)} et le dossier mis a jour.
     */
    @PostMapping("/{id}/rejeter-definitivement")
    @PreAuthorize(
        "hasAnyAuthority('" +
            ActionsConstants.DEMANDE_REJETER +
            "', '" +
            AuthoritiesConstants.VERIFICATEUR_RH +
            "', '" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "', '" +
            AuthoritiesConstants.VALIDATEUR_INFIRMERIE +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<DemandePriseEnChargeDTO> rejeterDefinitivementDemandePriseEnCharge(
        @PathVariable("id") Long id,
        @RequestBody DemandeWorkflowActionVM actionVM
    ) {
        LOG.debug("REST request to reject definitively DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        DemandePriseEnChargeDTO result = demandePriseEnChargeService.rejeterDefinitivement(id, actionVM.getCommentaire());
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .body(result);
    }

    /**
     * {@code POST  /demande-prise-en-charges/:id/resoumettre} : resubmits a {@code RETOURNEE} demandePriseEnCharge,
     * sending it back to the 1st validation step (infirmerie). Only the original author may do this.
     *
     * @param id the id of the demandePriseEnChargeDTO to resubmit.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated demandePriseEnChargeDTO.
     */
    @PostMapping("/{id}/resoumettre")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_RESOUMETTRE + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<DemandePriseEnChargeDTO> resoumettreDemandePriseEnCharge(@PathVariable("id") Long id) {
        LOG.debug("REST request to resoumettre DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        DemandePriseEnChargeDTO result = demandePriseEnChargeService.resoumettre(id);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .body(result);
    }

    /**
     * {@code GET  /demande-prise-en-charges/:id/rapport} : downloads the PDF report for the "id" demandePriseEnCharge,
     * which must be in the {@code VALIDEE} state.
     *
     * @param id the id of the demandePriseEnChargeDTO to report on.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the PDF file.
     */
    @GetMapping("/{id}/rapport")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_IMPRIMER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<byte[]> getRapportDemandePriseEnCharge(@PathVariable("id") Long id) {
        LOG.debug("REST request to get the PDF rapport for DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        demandePriseEnChargeService.findOne(id).ifPresent(this::checkCanViewDemande);
        byte[] rapport = rapportDemandeService.genererRapport(id);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment()
                    .filename("rapport-" + id + ".pdf")
                    .build()
                    .toString()
            )
            .body(rapport);
    }

    /**
     * {@code GET  /demande-prise-en-charges/:id/notification} : la notification de decision
     * remise a l'agent, en PDF.
     *
     * <p>Disponible des qu'une decision a ete prise, favorable ou non - a la difference de
     * l'imprime de prise en charge, qui ne s'edite que pour un dossier valide. Un refus sans
     * document opposable ne se conteste pas.
     *
     * @param id le dossier concerne.
     * @return le PDF de la notification.
     */
    @GetMapping("/{id}/notification")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.DEMANDE_NOTIFIER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<byte[]> getNotificationDecision(@PathVariable("id") Long id) {
        LOG.debug("REST request to get the decision notice for DemandePriseEnCharge : {}", id);
        exigerDemandeDansLaRegion(id);
        demandePriseEnChargeService.findOne(id).ifPresent(this::checkCanViewDemande);
        byte[] notification = notificationDecisionService.genererNotification(id);
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment()
                    .filename("notification-" + id + ".pdf")
                    .build()
                    .toString()
            )
            .body(notification);
    }

    /**
     * Une demande ne s'adresse qu'a un etablissement de la region du compte : le formulaire ne
     * propose que ceux-la, et une requete composee a la main ne doit pas en choisir un autre.
     */
    private void exigerEtablissementDeLaRegion(DemandePriseEnChargeDTO demande) {
        if (demande.getEtablissementSante() != null) {
            perimetreAgent.exigerEtablissementDansLaRegion(demande.getEtablissementSante().getId());
        }
    }
}
