package com.mycompany.myapp.web.rest;

import com.mycompany.myapp.domain.FinDroit;
import com.mycompany.myapp.domain.enumeration.EtatFinDroit;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.repository.FinDroitRepository;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.security.SecurityUtils;
import com.mycompany.myapp.service.FinDroitService;
import com.mycompany.myapp.service.PerimetreAgent;
import com.mycompany.myapp.service.dto.DecisionFinDroitDTO;
import com.mycompany.myapp.service.dto.FinDroitDTO;
import com.mycompany.myapp.service.dto.MotifDTO;
import com.mycompany.myapp.service.dto.ReintegrationDTO;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;

/** Fins de droit des agents et des ayants droit. */
@RestController
@RequestMapping("/api")
public class FinDroitResource {

    private static final String CONSULTER =
        "hasAnyAuthority('" +
        ActionsConstants.AGENT_CONSULTER +
        "', '" +
        ActionsConstants.AYANT_DROIT_CONSULTER +
        "', '" +
        AuthoritiesConstants.ADMIN +
        "')";

    private static final String DECIDER_AGENT =
        "hasAnyAuthority('" + ActionsConstants.AGENT_CHANGER_STATUT + "', '" + AuthoritiesConstants.ADMIN + "')";

    private static final String DECIDER_AYANT_DROIT =
        "hasAnyAuthority('" + ActionsConstants.AYANT_DROIT_CHANGER_STATUT + "', '" + AuthoritiesConstants.ADMIN + "')";

    private static final String DECIDER =
        "hasAnyAuthority('" +
        ActionsConstants.AGENT_CHANGER_STATUT +
        "', '" +
        ActionsConstants.AYANT_DROIT_CHANGER_STATUT +
        "', '" +
        AuthoritiesConstants.ADMIN +
        "')";

    private final FinDroitService finDroitService;

    private final PerimetreAgent perimetreAgent;

    private final AyantDroitRepository ayantDroitRepository;

    private final FinDroitRepository finDroitRepository;

    public FinDroitResource(
        FinDroitService finDroitService,
        PerimetreAgent perimetreAgent,
        AyantDroitRepository ayantDroitRepository,
        FinDroitRepository finDroitRepository
    ) {
        this.finDroitService = finDroitService;
        this.perimetreAgent = perimetreAgent;
        this.ayantDroitRepository = ayantDroitRepository;
        this.finDroitRepository = finDroitRepository;
    }

    @PostMapping("/agents/{id}/fins-droit")
    @PreAuthorize(DECIDER_AGENT)
    public ResponseEntity<FinDroitDTO> deciderPourAgent(@PathVariable("id") Long id, @Valid @RequestBody DecisionFinDroitDTO decision) {
        perimetreAgent.exigerDansLePerimetre(id);
        return ResponseEntity.ok(finDroitService.deciderPourAgent(id, decision));
    }

    @PostMapping("/agents/{id}/reintegration")
    @PreAuthorize(DECIDER_AGENT)
    public ResponseEntity<FinDroitDTO> reintegrerAgent(
        @PathVariable("id") Long id,
        @Valid @RequestBody(required = false) ReintegrationDTO saisie
    ) {
        perimetreAgent.exigerDansLePerimetre(id);
        return ResponseEntity.ok(
            finDroitService.reintegrerAgent(id, saisie == null ? null : saisie.decision(), saisie == null ? null : saisie.motif())
        );
    }

    @GetMapping("/agents/{id}/fins-droit")
    @PreAuthorize(CONSULTER)
    public List<FinDroitDTO> historiqueAgent(@PathVariable("id") Long id) {
        perimetreAgent.exigerDansLePerimetre(id);
        return finDroitService.historiqueAgent(id);
    }

    @PostMapping("/ayant-droits/{id}/fins-droit")
    @PreAuthorize(DECIDER_AYANT_DROIT)
    public ResponseEntity<FinDroitDTO> deciderPourAyantDroit(
        @PathVariable("id") Long id,
        @Valid @RequestBody DecisionFinDroitDTO decision
    ) {
        perimetreAgent.exigerDansLePerimetre(agentIdDeAyantDroit(id));
        return ResponseEntity.ok(finDroitService.deciderPourAyantDroit(id, decision));
    }

    @PostMapping("/ayant-droits/{id}/reintegration")
    @PreAuthorize(DECIDER_AYANT_DROIT)
    public ResponseEntity<FinDroitDTO> reintegrerAyantDroit(
        @PathVariable("id") Long id,
        @Valid @RequestBody(required = false) MotifDTO motif
    ) {
        perimetreAgent.exigerDansLePerimetre(agentIdDeAyantDroit(id));
        return ResponseEntity.ok(finDroitService.reintegrerAyantDroit(id, motif == null ? null : motif.motif()));
    }

    @GetMapping("/ayant-droits/{id}/fins-droit")
    @PreAuthorize(CONSULTER)
    public List<FinDroitDTO> historiqueAyantDroit(@PathVariable("id") Long id) {
        perimetreAgent.exigerDansLePerimetre(agentIdDeAyantDroit(id));
        return finDroitService.historiqueAyantDroit(id);
    }

    @PostMapping("/fins-droit/{id}/annulation")
    @PreAuthorize(DECIDER)
    public ResponseEntity<FinDroitDTO> annuler(@PathVariable("id") Long id, @Valid @RequestBody(required = false) MotifDTO motif) {
        finDroitRepository.findOneById(id).ifPresent(fin -> {
            exigerDroitDeDecider(fin);
            perimetreAgent.exigerDansLePerimetre(agentIdDeFinDroit(fin));
        });
        return ResponseEntity.ok(finDroitService.annuler(id, motif == null ? null : motif.motif()));
    }

    @GetMapping("/fins-droit/a-venir")
    @PreAuthorize(CONSULTER)
    public List<FinDroitDTO> aVenir(@RequestParam(name = "jours", required = false) Integer jours) {
        // Meme perimetre que les fiches : la region du compte, ou le seul agent d'un espace personnel.
        return finDroitService.aVenir(
            jours,
            perimetreAgent.regionDuCompteCourant().orElse(null),
            perimetreAgent.agentDuCompteCourant().orElse(null)
        );
    }

    @GetMapping("/fins-droit")
    @PreAuthorize(CONSULTER)
    public ResponseEntity<List<FinDroitDTO>> lister(
        @RequestParam(name = "etat", required = false) EtatFinDroit etat,
        @org.springdoc.core.annotations.ParameterObject Pageable pageable
    ) {
        Page<FinDroitDTO> page = finDroitService.lister(
            etat,
            perimetreAgent.regionDuCompteCourant().orElse(null),
            perimetreAgent.agentDuCompteCourant().orElse(null),
            pageable
        );
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }

    @GetMapping("/fins-droit/age-limite")
    @PreAuthorize(CONSULTER)
    public int ageLimite() {
        return finDroitService.ageLimite();
    }

    /**
     * Annuler demande le meme droit que decider : celui des agents pour un agent, celui des ayants
     * droit pour un ayant droit. L'annotation, qui ne sait pas encore de qui il s'agit, admet les deux.
     */
    private static void exigerDroitDeDecider(FinDroit fin) {
        String droit = fin.getAyantDroit() == null ? ActionsConstants.AGENT_CHANGER_STATUT : ActionsConstants.AYANT_DROIT_CHANGER_STATUT;
        if (!SecurityUtils.hasCurrentUserAnyOfAuthorities(droit, AuthoritiesConstants.ADMIN)) {
            throw new AccessDeniedException("L'utilisateur courant n'a pas l'autorite " + droit);
        }
    }

    /** L'agent dont releve une fin de droit : le sien, ou celui de l'ayant droit qu'elle vise. */
    private Long agentIdDeFinDroit(FinDroit fin) {
        if (fin.getAgent() != null) {
            return fin.getAgent().getId();
        }
        return fin.getAyantDroit() == null ? null : agentIdDeAyantDroit(fin.getAyantDroit().getId());
    }

    private Long agentIdDeAyantDroit(Long ayantDroitId) {
        return ayantDroitRepository
            .findById(ayantDroitId)
            .map(ayantDroit -> ayantDroit.getAgent() == null ? null : ayantDroit.getAgent().getId())
            .orElse(null);
    }

    /** Lance le traitement des echeances sans attendre la nuit. */
    @PostMapping("/fins-droit/traitement")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public Map<String, Integer> traiter() {
        return Map.of("appliquees", finDroitService.traiterEcheances());
    }
}
