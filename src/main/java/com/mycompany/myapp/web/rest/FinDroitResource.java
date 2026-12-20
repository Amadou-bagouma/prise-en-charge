package com.mycompany.myapp.web.rest;

import com.mycompany.myapp.domain.enumeration.EtatFinDroit;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.service.FinDroitService;
import com.mycompany.myapp.service.PerimetreAgent;
import com.mycompany.myapp.service.dto.DecisionFinDroitDTO;
import com.mycompany.myapp.service.dto.FinDroitDTO;
import com.mycompany.myapp.service.dto.MotifDTO;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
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

    /** Une fin de droit se decide dans la region de l'agent : meme perimetre que sa fiche. */
    private final PerimetreAgent perimetreAgent;

    public FinDroitResource(FinDroitService finDroitService, PerimetreAgent perimetreAgent) {
        this.finDroitService = finDroitService;
        this.perimetreAgent = perimetreAgent;
    }

    @PostMapping("/agents/{id}/fins-droit")
    @PreAuthorize(DECIDER_AGENT)
    public ResponseEntity<FinDroitDTO> deciderPourAgent(@PathVariable("id") Long id, @Valid @RequestBody DecisionFinDroitDTO decision) {
        perimetreAgent.exigerDansLaRegion(id);
        return ResponseEntity.ok(finDroitService.deciderPourAgent(id, decision));
    }

    @PostMapping("/agents/{id}/reintegration")
    @PreAuthorize(DECIDER_AGENT)
    public ResponseEntity<FinDroitDTO> reintegrerAgent(@PathVariable("id") Long id, @Valid @RequestBody(required = false) MotifDTO motif) {
        perimetreAgent.exigerDansLaRegion(id);
        return ResponseEntity.ok(finDroitService.reintegrerAgent(id, motif == null ? null : motif.motif()));
    }

    @GetMapping("/agents/{id}/fins-droit")
    @PreAuthorize(CONSULTER)
    public List<FinDroitDTO> historiqueAgent(@PathVariable("id") Long id) {
        perimetreAgent.exigerDansLaRegion(id);
        return finDroitService.historiqueAgent(id);
    }

    @PostMapping("/ayant-droits/{id}/fins-droit")
    @PreAuthorize(DECIDER_AYANT_DROIT)
    public ResponseEntity<FinDroitDTO> deciderPourAyantDroit(
        @PathVariable("id") Long id,
        @Valid @RequestBody DecisionFinDroitDTO decision
    ) {
        perimetreAgent.exigerAyantDroitDansLaRegion(id);
        return ResponseEntity.ok(finDroitService.deciderPourAyantDroit(id, decision));
    }

    @PostMapping("/ayant-droits/{id}/reintegration")
    @PreAuthorize(DECIDER_AYANT_DROIT)
    public ResponseEntity<FinDroitDTO> reintegrerAyantDroit(
        @PathVariable("id") Long id,
        @Valid @RequestBody(required = false) MotifDTO motif
    ) {
        perimetreAgent.exigerAyantDroitDansLaRegion(id);
        return ResponseEntity.ok(finDroitService.reintegrerAyantDroit(id, motif == null ? null : motif.motif()));
    }

    @GetMapping("/ayant-droits/{id}/fins-droit")
    @PreAuthorize(CONSULTER)
    public List<FinDroitDTO> historiqueAyantDroit(@PathVariable("id") Long id) {
        perimetreAgent.exigerAyantDroitDansLaRegion(id);
        return finDroitService.historiqueAyantDroit(id);
    }

    @PostMapping("/fins-droit/{id}/annulation")
    @PreAuthorize(DECIDER)
    public ResponseEntity<FinDroitDTO> annuler(@PathVariable("id") Long id, @Valid @RequestBody(required = false) MotifDTO motif) {
        perimetreAgent.exigerFinDroitDansLaRegion(id);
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

    /** Lance le traitement des echeances sans attendre la nuit. */
    @PostMapping("/fins-droit/traitement")
    @PreAuthorize("hasAuthority('" + AuthoritiesConstants.ADMIN + "')")
    public Map<String, Integer> traiter() {
        return Map.of("appliquees", finDroitService.traiterEcheances());
    }
}
