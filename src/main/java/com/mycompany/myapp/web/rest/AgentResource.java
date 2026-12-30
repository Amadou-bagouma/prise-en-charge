package com.mycompany.myapp.web.rest;

import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.security.SecurityUtils;
import com.mycompany.myapp.service.AgentQueryService;
import com.mycompany.myapp.service.AgentService;
import com.mycompany.myapp.service.FinDroitService;
import com.mycompany.myapp.service.PerimetreAgent;
import com.mycompany.myapp.service.criteria.AgentCriteria;
import com.mycompany.myapp.service.dto.AgentDTO;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.service.filter.LongFilter;
import tech.jhipster.web.util.HeaderUtil;
import tech.jhipster.web.util.PaginationUtil;
import tech.jhipster.web.util.ResponseUtil;

/**
 * REST controller for managing {@link com.mycompany.myapp.domain.Agent}.
 */
@RestController
@RequestMapping("/api/agents")
public class AgentResource {

    private static final Logger LOG = LoggerFactory.getLogger(AgentResource.class);

    private static final String ENTITY_NAME = "agent";

    @Value("${jhipster.clientApp.name:peccnss}")
    private String applicationName;

    private final PerimetreAgent perimetreAgent;

    private final AgentService agentService;

    private final AgentRepository agentRepository;

    private final AgentQueryService agentQueryService;

    private final FinDroitService finDroitService;

    public AgentResource(
        AgentService agentService,
        AgentRepository agentRepository,
        AgentQueryService agentQueryService,
        PerimetreAgent perimetreAgent,
        FinDroitService finDroitService
    ) {
        this.finDroitService = finDroitService;
        this.perimetreAgent = perimetreAgent;
        this.agentService = agentService;
        this.agentRepository = agentRepository;
        this.agentQueryService = agentQueryService;
    }

    /**
     * {@code POST  /agents} : Create a new agent.
     *
     * @param agentDTO the agentDTO to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new agentDTO, or with status {@code 400 (Bad Request)} if the agent has already an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_CREER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<AgentDTO> createAgent(@Valid @RequestBody AgentDTO agentDTO) throws URISyntaxException {
        LOG.debug("REST request to save Agent : {}", agentDTO);
        perimetreAgent.exigerDirectionDansLaRegion(agentDTO.getDirection() == null ? null : agentDTO.getDirection().getId());
        if (agentDTO.getId() != null) {
            throw new BadRequestAlertException("A new agent cannot already have an ID", ENTITY_NAME, "idexists");
        }
        agentDTO = agentService.save(agentDTO);
        return ResponseEntity.created(new URI("/api/agents/" + agentDTO.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, true, ENTITY_NAME, agentDTO.getId().toString()))
            .body(agentDTO);
    }

    /** {@code PUT /agents/:id/valider} : approuve le dossier de l'agent apres controle RH. */
    @PutMapping("/{id}/valider")
    @PreAuthorize("hasAnyAuthority('" + AuthoritiesConstants.VERIFICATEUR_RH + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<AgentDTO> validerAgent(@PathVariable("id") Long id) {
        LOG.debug("REST request to validate Agent : {}", id);
        // Valider un dossier est un geste sur ce dossier : il suit le meme perimetre que sa modification.
        perimetreAgent.exigerDansLaRegion(id);
        AgentDTO misAJour = agentService.valider(id);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .body(misAJour);
    }

    /**
     * {@code PUT  /agents/:id} : Updates an existing agent.
     *
     * @param id the id of the agentDTO to save.
     * @param agentDTO the agentDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated agentDTO,
     * or with status {@code 400 (Bad Request)} if the agentDTO is not valid,
     * or with status {@code 500 (Internal Server Error)} if the agentDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_MODIFIER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<AgentDTO> updateAgent(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody AgentDTO agentDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to update Agent : {}, {}", id, agentDTO);
        perimetreAgent.exigerDansLaRegion(id);
        perimetreAgent.exigerDirectionDansLaRegion(agentDTO.getDirection() == null ? null : agentDTO.getDirection().getId());
        if (agentDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, agentDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!agentRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        agentDTO = sansRetraiteInjustifiee(agentService.update(agentDTO));
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, agentDTO.getId().toString()))
            .body(agentDTO);
    }

    /**
     * Un agent defini comme detache a la CNSS, ou comme « ne vers », perd la retraite posee trop tot.
     *
     * <p>C'est lui rendre des droits : il faut pouvoir changer la situation d'un agent. Sans ce droit, la
     * fiche est enregistree et la reintegration reste a faire par qui l'a.
     */
    private AgentDTO sansRetraiteInjustifiee(AgentDTO agent) {
        if (
            (!Boolean.TRUE.equals(agent.getDetache()) && !Boolean.TRUE.equals(agent.getNeVers())) ||
            !SecurityUtils.hasCurrentUserAnyOfAuthorities(ActionsConstants.AGENT_CHANGER_STATUT, AuthoritiesConstants.ADMIN)
        ) {
            return agent;
        }
        finDroitService.leverRetraiteInjustifiee(agent.getId());
        return agentService.findOne(agent.getId()).orElse(agent);
    }

    /**
     * {@code PUT  /agents/:id/statut} : refuse les changements directs de situation.
     *
     * <p>La situation ne peut changer que par le workflow de fin de droit, qui conserve les motifs,
     * les repercutions sur les ayants droit et les cartes beneficiaires.
     *
     * @param id l'agent concerne.
     * @return cette operation est refusee afin d'imposer le workflow de fin de droit.
     */
    @PutMapping("/{id}/statut")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_CHANGER_STATUT + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<AgentDTO> changerStatut(@PathVariable("id") Long id) {
        throw new BadRequestAlertException(
            "Utilisez le workflow de fin de droit pour modifier la situation d'un agent",
            ENTITY_NAME,
            "findroit.workflow.requis"
        );
    }

    /**
     * {@code PATCH  /agents/:id} : Partial updates given fields of an existing agent, field will ignore if it is null
     *
     * @param id the id of the agentDTO to save.
     * @param agentDTO the agentDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated agentDTO,
     * or with status {@code 400 (Bad Request)} if the agentDTO is not valid,
     * or with status {@code 404 (Not Found)} if the agentDTO is not found,
     * or with status {@code 500 (Internal Server Error)} if the agentDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_MODIFIER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<AgentDTO> partialUpdateAgent(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody AgentDTO agentDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to partial update Agent partially : {}, {}", id, agentDTO);
        perimetreAgent.exigerDansLaRegion(id);
        if (agentDTO.getDirection() != null) {
            perimetreAgent.exigerDirectionDansLaRegion(agentDTO.getDirection().getId());
        }
        if (agentDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, agentDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!agentRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<AgentDTO> result = agentService.partialUpdate(agentDTO).map(this::sansRetraiteInjustifiee);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, agentDTO.getId().toString())
        );
    }

    /**
     * {@code GET  /agents} : get all the Agents.
     *
     * @param pageable the pagination information.
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Agents in body.
     */
    @GetMapping("")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<List<AgentDTO>> getAllAgents(
        AgentCriteria criteria,
        @org.springdoc.core.annotations.ParameterObject Pageable pageable,
        @RequestParam(required = false) String motCle,
        // Une liste ne montre pas les photos : les envoyer alourdit chaque page, et plus encore un export.
        @RequestParam(defaultValue = "false") boolean sansPhoto
    ) {
        LOG.debug("REST request to get Agents by criteria: {}", criteria);
        // Un agent connecte a son espace ne voit que ce qui le concerne : le critere est impose
        // ici, apres celui que l'appelant a pu envoyer, de sorte qu'il ne puisse pas l'elargir.
        perimetreAgent.agentDuCompteCourant().ifPresent(sien -> {
            LongFilter siens = new LongFilter();
            siens.setEquals(sien);
            criteria.setId(siens);
        });
        // Hors administration, un compte ne voit que sa region, sauf s'il ouvre des demandes pour tout agent.
        perimetreAgent.filtreRegionBeneficiaires().ifPresent(criteria::setRegionId);

        Page<AgentDTO> page = agentQueryService.findByCriteria(criteria, pageable, motCle, sansPhoto);
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }

    /**
     * {@code GET  /agents/count} : count all the agents.
     *
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the count in body.
     */
    @GetMapping("/count")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<Long> countAgents(AgentCriteria criteria, @RequestParam(required = false) String motCle) {
        LOG.debug("REST request to count Agents by criteria: {}", criteria);
        // Un agent connecte a son espace ne voit que ce qui le concerne : le critere est impose
        // ici, apres celui que l'appelant a pu envoyer, de sorte qu'il ne puisse pas l'elargir.
        perimetreAgent.agentDuCompteCourant().ifPresent(sien -> {
            LongFilter siens = new LongFilter();
            siens.setEquals(sien);
            criteria.setId(siens);
        });
        // Hors administration, un compte ne voit que sa region, sauf s'il ouvre des demandes pour tout agent.
        perimetreAgent.filtreRegionBeneficiaires().ifPresent(criteria::setRegionId);
        return ResponseEntity.ok().body(agentQueryService.countByCriteria(criteria, motCle));
    }

    /**
     * {@code GET  /agents/:id} : get the "id" agent.
     *
     * @param id the id of the agentDTO to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the agentDTO, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_CONSULTER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<AgentDTO> getAgent(@PathVariable("id") Long id) {
        LOG.debug("REST request to get Agent : {}", id);
        // Une adresse tapee a la main ne doit pas ouvrir la fiche d'un autre.
        perimetreAgent.exigerBeneficiaireVisible(id);
        Optional<AgentDTO> agentDTO = agentService.findOne(id);
        return ResponseUtil.wrapOrNotFound(agentDTO);
    }

    /**
     * {@code DELETE  /agents/:id} : delete the "id" agent.
     *
     * @param id the id of the agentDTO to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.AGENT_SUPPRIMER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<Void> deleteAgent(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete Agent : {}", id);
        perimetreAgent.exigerDansLaRegion(id);
        agentService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .build();
    }
}
