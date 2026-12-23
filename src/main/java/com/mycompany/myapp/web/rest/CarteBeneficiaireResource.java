package com.mycompany.myapp.web.rest;

import com.mycompany.myapp.domain.enumeration.StatutValidationCarte;
import com.mycompany.myapp.domain.enumeration.TypeBeneficiaire;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.service.CarteBeneficiaireQueryService;
import com.mycompany.myapp.service.CarteBeneficiaireService;
import com.mycompany.myapp.service.ImpressionCartesService;
import com.mycompany.myapp.service.PerimetreAgent;
import com.mycompany.myapp.service.PremieresCartesService;
import com.mycompany.myapp.service.VisasCartesService;
import com.mycompany.myapp.service.criteria.CarteBeneficiaireCriteria;
import com.mycompany.myapp.service.dto.CarteBeneficiaireDTO;
import com.mycompany.myapp.service.dto.CarteImpressionDTO;
import com.mycompany.myapp.service.dto.CartesAViserDTO;
import com.mycompany.myapp.service.dto.LotCartesDTO;
import com.mycompany.myapp.service.dto.PremieresCartesDTO;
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
 * REST controller for managing {@link com.mycompany.myapp.domain.CarteBeneficiaire}.
 */
@RestController
@RequestMapping("/api/carte-beneficiaires")
public class CarteBeneficiaireResource {

    private static final Logger LOG = LoggerFactory.getLogger(CarteBeneficiaireResource.class);

    private static final String ENTITY_NAME = "carteBeneficiaire";

    @Value("${jhipster.clientApp.name:peccnss}")
    private String applicationName;

    private final PerimetreAgent perimetreAgent;

    private final CarteBeneficiaireService carteBeneficiaireService;

    private final CarteBeneficiaireRepository carteBeneficiaireRepository;

    private final CarteBeneficiaireQueryService carteBeneficiaireQueryService;

    private final ImpressionCartesService impressionCartesService;

    private final PremieresCartesService premieresCartesService;

    private final VisasCartesService visasCartesService;

    public CarteBeneficiaireResource(
        CarteBeneficiaireService carteBeneficiaireService,
        CarteBeneficiaireRepository carteBeneficiaireRepository,
        CarteBeneficiaireQueryService carteBeneficiaireQueryService,
        PerimetreAgent perimetreAgent,
        ImpressionCartesService impressionCartesService,
        PremieresCartesService premieresCartesService,
        VisasCartesService visasCartesService
    ) {
        this.visasCartesService = visasCartesService;
        this.premieresCartesService = premieresCartesService;
        this.impressionCartesService = impressionCartesService;
        this.perimetreAgent = perimetreAgent;
        this.carteBeneficiaireService = carteBeneficiaireService;
        this.carteBeneficiaireRepository = carteBeneficiaireRepository;
        this.carteBeneficiaireQueryService = carteBeneficiaireQueryService;
    }

    /**
     * {@code POST  /carte-beneficiaires} : Create a new carteBeneficiaire.
     *
     * @param carteBeneficiaireDTO the carteBeneficiaireDTO to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new carteBeneficiaireDTO, or with status {@code 400 (Bad Request)} if the carteBeneficiaire has already an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    /**
     * {@code POST  /carte-beneficiaires/generer} : etablit une carte pour un beneficiaire.
     *
     * <p>Rien n'est demande que le beneficiaire : le numero, la periode de validite et la date
     * d'emission sont poses par le serveur. C'est le geste qu'on accomplit depuis la fiche d'un
     * agent ou d'un ayant droit, sans passer par un formulaire.
     *
     * @param typeBeneficiaire {@code AGENT} ou {@code AYANT_DROIT}.
     * @param beneficiaireId l'agent ou l'ayant droit concerne.
     * @return {@link ResponseEntity} avec le statut {@code 201 (Created)} et la carte etablie.
     */
    @PostMapping("/generer")
    @PreAuthorize(
        "hasAuthority('" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "') and hasAnyAuthority('" +
            ActionsConstants.CARTE_CREER +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<CarteBeneficiaireDTO> genererCarteBeneficiaire(
        @RequestParam("typeBeneficiaire") TypeBeneficiaire typeBeneficiaire,
        @RequestParam("beneficiaireId") Long beneficiaireId
    ) throws URISyntaxException {
        LOG.debug("REST request to generate CarteBeneficiaire for {} {}", typeBeneficiaire, beneficiaireId);
        if (typeBeneficiaire == TypeBeneficiaire.AYANT_DROIT) {
            perimetreAgent.exigerAyantDroitDansLaRegion(beneficiaireId);
        } else {
            perimetreAgent.exigerDansLaRegion(beneficiaireId);
        }
        CarteBeneficiaireDTO carte = carteBeneficiaireService.generer(typeBeneficiaire, beneficiaireId);
        return ResponseEntity.created(new URI("/api/carte-beneficiaires/" + carte.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, true, ENTITY_NAME, carte.getId().toString()))
            .body(carte);
    }

    /**
     * {@code GET /carte-beneficiaires/premieres-cartes} : ce que l'etablissement groupe produirait.
     *
     * @param regionId la region ; facultative pour un compte regional, qui n'a que la sienne.
     */
    @GetMapping("/premieres-cartes")
    @PreAuthorize(
        "hasAuthority('" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "') and hasAnyAuthority('" +
            ActionsConstants.CARTE_CREER +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public PremieresCartesDTO getApercuPremieresCartes(@RequestParam(name = "regionId", required = false) Long regionId) {
        LOG.debug("REST request to preview first CarteBeneficiaires of region {}", regionId);
        return premieresCartesService.apercu(regionId);
    }

    /**
     * {@code POST /carte-beneficiaires/premieres-cartes} : etablit un lot de premieres cartes.
     *
     * @param regionId la region ; facultative pour un compte regional, qui n'a que la sienne.
     * @param apres le repere rendu par le lot precedent.
     */
    @PostMapping("/premieres-cartes")
    @PreAuthorize(
        "hasAuthority('" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "') and hasAnyAuthority('" +
            ActionsConstants.CARTE_CREER +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public LotCartesDTO etablirPremieresCartes(
        @RequestParam(name = "regionId", required = false) Long regionId,
        @RequestParam(name = "apres", defaultValue = "0") Long apres
    ) {
        LOG.debug("REST request to generate first CarteBeneficiaires of region {} after {}", regionId, apres);
        return premieresCartesService.etablir(regionId, apres);
    }

    /**
     * {@code POST /carte-beneficiaires/:id/duplicata} : etablit le duplicata d'une carte perdue.
     *
     * @param id la carte perdue.
     * @param motif ce qui est arrive, conserve au journal.
     * @return {@link ResponseEntity} avec le statut {@code 201 (Created)} et le duplicata.
     */
    @PostMapping("/{id}/duplicata")
    @PreAuthorize(
        "hasAuthority('" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "') and hasAnyAuthority('" +
            ActionsConstants.CARTE_CREER +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<CarteBeneficiaireDTO> dupliquerCarteBeneficiaire(@PathVariable("id") Long id, @RequestParam("motif") String motif)
        throws URISyntaxException {
        LOG.debug("REST request to duplicate CarteBeneficiaire {}", id);
        perimetreAgent.exigerCarteDansLaRegion(id);
        CarteBeneficiaireDTO duplicata = carteBeneficiaireService.dupliquer(id, motif);
        return ResponseEntity.created(new URI("/api/carte-beneficiaires/" + duplicata.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, true, ENTITY_NAME, duplicata.getId().toString()))
            .body(duplicata);
    }

    /**
     * {@code GET /carte-beneficiaires/visas-region} : les cartes d'une region que ce compte peut viser.
     *
     * @param regionId la region ; facultative pour un compte regional, qui n'a que la sienne.
     */
    @GetMapping("/visas-region")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.CARTE_VALIDER_DRH_1 + "', '" + ActionsConstants.CARTE_VALIDER_DRH_2 + "')")
    public List<CartesAViserDTO> getCartesAViser(@RequestParam(name = "regionId", required = false) Long regionId) {
        LOG.debug("REST request to count CarteBeneficiaires to validate in region {}", regionId);
        return visasCartesService.apercu(regionId);
    }

    /** {@code POST /carte-beneficiaires/visas-region} : donne un visa a un lot de cartes d'une region. */
    @PostMapping("/visas-region")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.CARTE_VALIDER_DRH_1 + "', '" + ActionsConstants.CARTE_VALIDER_DRH_2 + "')")
    public LotCartesDTO viserCartesDeLaRegion(
        @RequestParam(name = "regionId", required = false) Long regionId,
        @RequestParam("etape") StatutValidationCarte etape,
        @RequestParam("derniere") Long derniere,
        @RequestParam(name = "apres", defaultValue = "0") Long apres
    ) {
        LOG.debug("REST request to validate CarteBeneficiaires of region {} at step {}", regionId, etape);
        return visasCartesService.viser(regionId, etape, derniere, apres);
    }

    /** {@code POST /carte-beneficiaires/:id/valider} : valide l'etape de workflow courante. */
    @PostMapping("/{id}/valider")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.CARTE_VALIDER_DRH_1 + "', '" + ActionsConstants.CARTE_VALIDER_DRH_2 + "')")
    public ResponseEntity<CarteBeneficiaireDTO> validerCarteBeneficiaire(@PathVariable("id") Long id) {
        LOG.debug("REST request to validate CarteBeneficiaire : {}", id);
        perimetreAgent.exigerCarteDansLaRegion(id);
        return ResponseEntity.ok(carteBeneficiaireService.valider(id));
    }

    @PostMapping("")
    @PreAuthorize(
        "hasAuthority('" +
            AuthoritiesConstants.VALIDATEUR_DRH +
            "') and hasAnyAuthority('" +
            ActionsConstants.CARTE_CREER +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<CarteBeneficiaireDTO> createCarteBeneficiaire(@Valid @RequestBody CarteBeneficiaireDTO carteBeneficiaireDTO)
        throws URISyntaxException {
        LOG.debug("REST request to save CarteBeneficiaire : {}", carteBeneficiaireDTO);
        perimetreAgent.exigerDansLaRegion(carteBeneficiaireDTO.getAgent() == null ? null : carteBeneficiaireDTO.getAgent().getId());
        if (carteBeneficiaireDTO.getId() != null) {
            throw new BadRequestAlertException("A new carteBeneficiaire cannot already have an ID", ENTITY_NAME, "idexists");
        }
        carteBeneficiaireDTO = carteBeneficiaireService.save(carteBeneficiaireDTO);
        return ResponseEntity.created(new URI("/api/carte-beneficiaires/" + carteBeneficiaireDTO.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, true, ENTITY_NAME, carteBeneficiaireDTO.getId().toString()))
            .body(carteBeneficiaireDTO);
    }

    /**
     * {@code PUT  /carte-beneficiaires/:id} : Updates an existing carteBeneficiaire.
     *
     * @param id the id of the carteBeneficiaireDTO to save.
     * @param carteBeneficiaireDTO the carteBeneficiaireDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated carteBeneficiaireDTO,
     * or with status {@code 400 (Bad Request)} if the carteBeneficiaireDTO is not valid,
     * or with status {@code 500 (Internal Server Error)} if the carteBeneficiaireDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.CARTE_MODIFIER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<CarteBeneficiaireDTO> updateCarteBeneficiaire(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody CarteBeneficiaireDTO carteBeneficiaireDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to update CarteBeneficiaire : {}, {}", id, carteBeneficiaireDTO);
        perimetreAgent.exigerCarteDansLaRegion(id);
        if (carteBeneficiaireDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, carteBeneficiaireDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!carteBeneficiaireRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        carteBeneficiaireDTO = carteBeneficiaireService.update(carteBeneficiaireDTO);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, carteBeneficiaireDTO.getId().toString()))
            .body(carteBeneficiaireDTO);
    }

    /**
     * {@code PATCH  /carte-beneficiaires/:id} : Partial updates given fields of an existing carteBeneficiaire, field will ignore if it is null
     *
     * @param id the id of the carteBeneficiaireDTO to save.
     * @param carteBeneficiaireDTO the carteBeneficiaireDTO to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated carteBeneficiaireDTO,
     * or with status {@code 400 (Bad Request)} if the carteBeneficiaireDTO is not valid,
     * or with status {@code 404 (Not Found)} if the carteBeneficiaireDTO is not found,
     * or with status {@code 500 (Internal Server Error)} if the carteBeneficiaireDTO couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.CARTE_MODIFIER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<CarteBeneficiaireDTO> partialUpdateCarteBeneficiaire(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody CarteBeneficiaireDTO carteBeneficiaireDTO
    ) throws URISyntaxException {
        LOG.debug("REST request to partial update CarteBeneficiaire partially : {}, {}", id, carteBeneficiaireDTO);
        perimetreAgent.exigerCarteDansLaRegion(id);
        if (carteBeneficiaireDTO.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, carteBeneficiaireDTO.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!carteBeneficiaireRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<CarteBeneficiaireDTO> result = carteBeneficiaireService.partialUpdate(carteBeneficiaireDTO);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, true, ENTITY_NAME, carteBeneficiaireDTO.getId().toString())
        );
    }

    /**
     * {@code GET  /carte-beneficiaires} : get all the Carte Beneficiaires.
     *
     * @param pageable the pagination information.
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Carte Beneficiaires in body.
     */
    @GetMapping("")
    @PreAuthorize(
        "hasAnyAuthority('" +
            ActionsConstants.CARTE_CONSULTER +
            "', '" +
            ActionsConstants.CARTE_VALIDER_DRH_1 +
            "', '" +
            ActionsConstants.CARTE_VALIDER_DRH_2 +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<List<CarteBeneficiaireDTO>> getAllCarteBeneficiaires(
        CarteBeneficiaireCriteria criteria,
        @org.springdoc.core.annotations.ParameterObject Pageable pageable,
        @RequestParam(required = false) String validite,
        @RequestParam(required = false) String statutValidation
    ) {
        LOG.debug("REST request to get CarteBeneficiaires by criteria: {}", criteria);
        // Un agent connecte a son espace ne voit que ce qui le concerne : le critere est impose
        // ici, apres celui que l'appelant a pu envoyer, de sorte qu'il ne puisse pas l'elargir.
        perimetreAgent.agentDuCompteCourant().ifPresent(sien -> {
            LongFilter siens = new LongFilter();
            siens.setEquals(sien);
            criteria.setAgentId(siens);
        });
        // Hors administration, un compte ne voit que sa region : meme regle, meme moment.
        perimetreAgent.filtreRegion().ifPresent(criteria::setRegionId);

        Page<CarteBeneficiaireDTO> page = carteBeneficiaireQueryService.findByCriteria(criteria, pageable, validite, statutValidation);
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }

    /**
     * {@code GET  /carte-beneficiaires/count} : count all the carteBeneficiaires.
     *
     * @param criteria the criteria which the requested entities should match.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the count in body.
     */
    @GetMapping("/count")
    @PreAuthorize(
        "hasAnyAuthority('" +
            ActionsConstants.CARTE_CONSULTER +
            "', '" +
            ActionsConstants.CARTE_VALIDER_DRH_1 +
            "', '" +
            ActionsConstants.CARTE_VALIDER_DRH_2 +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<Long> countCarteBeneficiaires(
        CarteBeneficiaireCriteria criteria,
        @RequestParam(required = false) String validite,
        @RequestParam(required = false) String statutValidation
    ) {
        LOG.debug("REST request to count CarteBeneficiaires by criteria: {}", criteria);
        // Un agent connecte a son espace ne voit que ce qui le concerne : le critere est impose
        // ici, apres celui que l'appelant a pu envoyer, de sorte qu'il ne puisse pas l'elargir.
        perimetreAgent.agentDuCompteCourant().ifPresent(sien -> {
            LongFilter siens = new LongFilter();
            siens.setEquals(sien);
            criteria.setAgentId(siens);
        });
        // Hors administration, un compte ne voit que sa region : meme regle, meme moment.
        perimetreAgent.filtreRegion().ifPresent(criteria::setRegionId);
        return ResponseEntity.ok().body(carteBeneficiaireQueryService.countByCriteria(criteria, validite, statutValidation));
    }

    /**
     * {@code GET /carte-beneficiaires/impression-region} : un lot des cartes a imprimer d'une region.
     *
     * @param regionId la region ; facultative pour un compte regional, qui n'a que la sienne.
     */
    @GetMapping("/impression-region")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.CARTE_IMPRIMER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<List<CarteImpressionDTO>> getCartesImprimablesDeLaRegion(
        @RequestParam(name = "regionId", required = false) Long regionId,
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "50") int size
    ) {
        LOG.debug("REST request to get printable CarteBeneficiaires of region {}", regionId);
        Page<CarteImpressionDTO> lot = impressionCartesService.cartesDeLaRegion(regionId, page, size);
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), lot);
        return ResponseEntity.ok().headers(headers).body(lot.getContent());
    }

    /**
     * {@code GET  /carte-beneficiaires/:id} : get the "id" carteBeneficiaire.
     *
     * @param id the id of the carteBeneficiaireDTO to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the carteBeneficiaireDTO, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    @PreAuthorize(
        "hasAnyAuthority('" +
            ActionsConstants.CARTE_CONSULTER +
            "', '" +
            ActionsConstants.CARTE_VALIDER_DRH_1 +
            "', '" +
            ActionsConstants.CARTE_VALIDER_DRH_2 +
            "', '" +
            AuthoritiesConstants.ADMIN +
            "')"
    )
    public ResponseEntity<CarteBeneficiaireDTO> getCarteBeneficiaire(@PathVariable("id") Long id) {
        LOG.debug("REST request to get CarteBeneficiaire : {}", id);
        // Une adresse tapee a la main ne doit pas ouvrir la fiche d'un autre.
        carteBeneficiaireService
            .findOne(id)
            .ifPresent(carte -> perimetreAgent.exigerDansLePerimetre(carte.getAgent() == null ? null : carte.getAgent().getId()));
        Optional<CarteBeneficiaireDTO> carteBeneficiaireDTO = carteBeneficiaireService.findOne(id);
        return ResponseUtil.wrapOrNotFound(carteBeneficiaireDTO);
    }

    /**
     * {@code DELETE  /carte-beneficiaires/:id} : delete the "id" carteBeneficiaire.
     *
     * @param id the id of the carteBeneficiaireDTO to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('" + ActionsConstants.CARTE_SUPPRIMER + "', '" + AuthoritiesConstants.ADMIN + "')")
    public ResponseEntity<Void> deleteCarteBeneficiaire(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete CarteBeneficiaire : {}", id);
        perimetreAgent.exigerCarteDansLaRegion(id);
        carteBeneficiaireService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, true, ENTITY_NAME, id.toString()))
            .build();
    }
}
