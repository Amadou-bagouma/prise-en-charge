package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.domain.FinDroit;
import com.mycompany.myapp.domain.enumeration.EtatFinDroit;
import com.mycompany.myapp.domain.enumeration.LienParente;
import com.mycompany.myapp.domain.enumeration.StatutAgent;
import com.mycompany.myapp.domain.enumeration.StatutAyantDroit;
import com.mycompany.myapp.domain.enumeration.StatutValidationAgent;
import com.mycompany.myapp.domain.enumeration.TypeFinDroit;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.repository.FinDroitRepository;
import com.mycompany.myapp.security.SecurityUtils;
import com.mycompany.myapp.service.dto.DecisionFinDroitDTO;
import com.mycompany.myapp.service.dto.FinDroitDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fins de droit des agents et des ayants droit.
 *
 * <p>Une fin de droit se decide avec sa cause et sa date d'effet. Si la date est atteinte, elle
 * s'applique aussitot ; sinon elle reste programmee et s'applique le jour venu (voir
 * {@link #traiterEcheances()}). L'appliquer, c'est changer le statut par le chemin habituel -
 * {@link AgentService#changerStatut} pour un agent, qui repercute sur ses ayants droit - et
 * abreger les cartes qui couraient au-dela.
 *
 * <p>Les enfants qui atteignent l'age limite, et les agents qui atteignent l'age de la retraite,
 * recoivent leur fin de droit automatiquement. Un agent detache a la CNSS fait exception : il part a
 * la retraite dans son organisme d'origine, et seul le depart a la retraite ne le concerne pas. Un agent
 * « ne vers » part au 31 decembre de l'annee (voir {@link Agent#dateRetraite}).
 */
@Service
@Transactional
public class FinDroitService {

    private static final Logger LOG = LoggerFactory.getLogger(FinDroitService.class);

    private static final String ENTITY_NAME = "finDroit";

    /** Auteur des fins de droit posees par le traitement quotidien. */
    static final String AUTEUR_SYSTEME = "systeme";

    private static final String MOTIF_DETACHE = "Détaché à la CNSS : la retraite relève de son organisme d'origine";

    static final int AGE_LIMITE_PAR_DEFAUT = 21;

    static final int ALERTE_JOURS_PAR_DEFAUT = 90;

    private static final Set<LienParente> LIENS_ENFANT = Set.of(LienParente.ENFANT, LienParente.ADOPTE);

    /** Un agent suspendu (disponibilite, detachement) part aussi a la retraite. */
    private static final Set<StatutAgent> STATUTS_AVANT_RETRAITE = Set.of(StatutAgent.ACTIF, StatutAgent.SUSPENDU);

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final FinDroitRepository finDroitRepository;
    private final AgentRepository agentRepository;
    private final AyantDroitRepository ayantDroitRepository;
    private final CarteBeneficiaireRepository carteRepository;
    private final AgentService agentService;
    private final AyantDroitService ayantDroitService;
    private final Parametres parametres;
    private final JournalActions journal;

    public FinDroitService(
        FinDroitRepository finDroitRepository,
        AgentRepository agentRepository,
        AyantDroitRepository ayantDroitRepository,
        CarteBeneficiaireRepository carteRepository,
        AgentService agentService,
        AyantDroitService ayantDroitService,
        Parametres parametres,
        JournalActions journal
    ) {
        this.finDroitRepository = finDroitRepository;
        this.agentRepository = agentRepository;
        this.ayantDroitRepository = ayantDroitRepository;
        this.carteRepository = carteRepository;
        this.agentService = agentService;
        this.ayantDroitService = ayantDroitService;
        this.parametres = parametres;
        this.journal = journal;
    }

    // ================================================================== decider

    /** Met fin au droit d'un agent, aussitot ou a la date d'effet. */
    public FinDroitDTO deciderPourAgent(Long agentId, DecisionFinDroitDTO decision) {
        Agent agent = agentRepository
            .findById(agentId)
            .orElseThrow(() -> new BadRequestAlertException("Cet agent n'existe pas", ENTITY_NAME, "agent.introuvable"));
        TypeFinDroit type = decision.type();
        if (!type.pourAgent()) {
            throw new BadRequestAlertException("« " + type.getLibelle() + " » ne s'applique pas a un agent", ENTITY_NAME, "type.invalide");
        }
        if (agent.isDetache() && type == TypeFinDroit.DEPART_RETRAITE) {
            throw new BadRequestAlertException(
                "Cet agent est detache a la CNSS : le depart a la retraite ne s'applique pas a lui",
                ENTITY_NAME,
                "retraite.detache"
            );
        }
        exigerObservationSiAutre(decision);
        if (!finDroitRepository.findDeLAgent(agentId, EtatFinDroit.PROGRAMMEE).isEmpty()) {
            throw new BadRequestAlertException(
                "Une fin de droit est deja programmee pour cet agent : annulez-la avant d'en decider une autre",
                ENTITY_NAME,
                "deja.programmee"
            );
        }
        StatutAgent statut = agent.getStatut();
        boolean couvert = statut == StatutAgent.ACTIF;
        // Un agent en disponibilite ou en detachement peut encore etre licencie, partir a la retraite ou deceder :
        // c'est la seule sortie qui ne ferme pas le dossier.
        boolean sortieDepuisSuspension = statut == StatutAgent.SUSPENDU && !type.temporaire();
        if (!couvert && !sortieDepuisSuspension) {
            throw new BadRequestAlertException(
                "Cet agent n'est plus couvert (" + statut + ") : reintegrez-le avant de decider une nouvelle fin de droit",
                ENTITY_NAME,
                "deja.sans.droit"
            );
        }

        FinDroit finDroit = nouvelle(decision);
        finDroit.setAgent(agent);
        finDroit = finDroitRepository.save(finDroit);
        journal.surBeneficiaire(JournalActions.CIBLE_AGENT, agentId, "FIN_DROIT_DECIDEE", resume(finDroit));
        if (!finDroit.getDateEffet().isAfter(aujourdhui())) {
            appliquer(finDroit);
        }
        return versDto(finDroit);
    }

    /** Met fin au droit d'un ayant droit, aussitot ou a la date d'effet. */
    public FinDroitDTO deciderPourAyantDroit(Long ayantDroitId, DecisionFinDroitDTO decision) {
        AyantDroit ayantDroit = ayantDroitRepository
            .findById(ayantDroitId)
            .orElseThrow(() -> new BadRequestAlertException("Cet ayant droit n'existe pas", ENTITY_NAME, "ayantdroit.introuvable"));
        TypeFinDroit type = decision.type();
        if (!type.pourAyantDroit()) {
            throw new BadRequestAlertException(
                "« " + type.getLibelle() + " » ne s'applique pas a un ayant droit",
                ENTITY_NAME,
                "type.invalide"
            );
        }
        exigerObservationSiAutre(decision);
        if (!finDroitRepository.findDeLAyantDroit(ayantDroitId, EtatFinDroit.PROGRAMMEE).isEmpty()) {
            throw new BadRequestAlertException(
                "Une fin de droit est deja programmee pour cet ayant droit : annulez-la avant d'en decider une autre",
                ENTITY_NAME,
                "deja.programmee"
            );
        }
        if (!couvertEnPropre(ayantDroit)) {
            throw new BadRequestAlertException(
                "Cet ayant droit n'est plus couvert (" + ayantDroit.getStatut() + ") : reintegrez-le d'abord",
                ENTITY_NAME,
                "deja.sans.droit"
            );
        }

        FinDroit finDroit = nouvelle(decision);
        finDroit.setAgent(ayantDroit.getAgent());
        finDroit.setAyantDroit(ayantDroit);
        finDroit = finDroitRepository.save(finDroit);
        journal.surBeneficiaire(JournalActions.CIBLE_AYANT_DROIT, ayantDroitId, "FIN_DROIT_DECIDEE", resume(finDroit));
        if (!finDroit.getDateEffet().isAfter(aujourdhui())) {
            appliquer(finDroit);
        }
        return versDto(finDroit);
    }

    /** Retire une fin de droit qui n'a pas encore pris effet. */
    public FinDroitDTO annuler(Long id, String motif) {
        FinDroit finDroit = finDroitRepository
            .findOneById(id)
            .orElseThrow(() -> new BadRequestAlertException("Cette fin de droit n'existe pas", ENTITY_NAME, "idnotfound"));
        if (finDroit.getEtat() != EtatFinDroit.PROGRAMMEE) {
            throw new BadRequestAlertException(
                "Seule une fin de droit programmee s'annule. Une fin de droit appliquee se leve par une reintegration.",
                ENTITY_NAME,
                "annulation.impossible"
            );
        }
        cloturer(finDroit, EtatFinDroit.ANNULEE, motif);
        journaliser(finDroit, "FIN_DROIT_ANNULEE", "Fin de droit annulee : " + resume(finDroit));
        return versDto(finDroit);
    }

    // ================================================================== reintegrer

    /**
     * Rend son droit a un agent, quelle que soit la fin de droit appliquee : disponibilite, detachement,
     * licenciement, demission, retraite anticipee... Seuls le deces et l'age de la retraite l'excluent.
     *
     * <p>Ses ayants droit retrouvent la situation qui etait la leur (voir
     * {@link RepercussionStatutAyantDroit}). Les cartes abregees ne sont pas prolongees : une
     * nouvelle carte s'etablit, comme pour tout titulaire.
     *
     * @param decision la reference de la decision de reintegration, gardee a part de l'observation.
     */
    public FinDroitDTO reintegrerAgent(Long agentId, String decision, String observation) {
        Agent agent = agentRepository
            .findById(agentId)
            .orElseThrow(() -> new BadRequestAlertException("Cet agent n'existe pas", ENTITY_NAME, "agent.introuvable"));
        if (agent.getStatut() == StatutAgent.DECEDE) {
            throw new BadRequestAlertException("Un agent decede ne se reintegre pas", ENTITY_NAME, "decede");
        }
        if (ageRetraiteAtteint(agent)) {
            throw new BadRequestAlertException(
                "Un agent qui a atteint l'age de la retraite ne peut pas etre reintegre",
                ENTITY_NAME,
                "reintegration.age.retraite"
            );
        }
        List<FinDroit> enCours = finDroitRepository
            .findDeLAgent(agentId, EtatFinDroit.APPLIQUEE)
            .stream()
            .filter(f -> f.getType() != TypeFinDroit.DECES)
            .toList();
        // Un agent remis actif sans reintegration garde une fin de droit ouverte : elle se leve ici aussi.
        if (enCours.isEmpty() && agent.getStatut() == StatutAgent.ACTIF) {
            throw new BadRequestAlertException("Cet agent est deja actif", ENTITY_NAME, "deja.actif");
        }
        if (enCours.isEmpty()) {
            throw new BadRequestAlertException(
                "Aucune fin de droit appliquee ne permet la reintegration de cet agent",
                ENTITY_NAME,
                "reintegration.sansfindroit"
            );
        }
        String motif = "Réintégration" + suffixe(observation);
        agentService.changerStatut(agentId, StatutAgent.ACTIF.name(), motif);
        // Un agent actif ne garde aucune fin de droit en cours.
        enCours.forEach(f -> {
            f.setDecisionReintegration(nettoyer(decision));
            cloturer(f, EtatFinDroit.LEVEE, motif);
        });
        return versDto(enCours.getFirst());
    }

    /** Rend son droit a un ayant droit. Refuse si son agent n'est pas lui-meme couvert. */
    public FinDroitDTO reintegrerAyantDroit(Long ayantDroitId, String observation) {
        AyantDroit ayantDroit = ayantDroitRepository
            .findById(ayantDroitId)
            .orElseThrow(() -> new BadRequestAlertException("Cet ayant droit n'existe pas", ENTITY_NAME, "ayantdroit.introuvable"));
        if (ayantDroit.getStatut() == StatutAyantDroit.ACTIF) {
            throw new BadRequestAlertException("Cet ayant droit est deja actif", ENTITY_NAME, "deja.actif");
        }
        if (ayantDroit.getStatut() == StatutAyantDroit.DECEDE) {
            throw new BadRequestAlertException("Un ayant droit decede ne se reintegre pas", ENTITY_NAME, "decede");
        }
        if (ayantDroit.getAgent() != null && ayantDroit.getAgent().getStatut() != StatutAgent.ACTIF) {
            throw new BadRequestAlertException(
                "L'agent de cet ayant droit n'est pas couvert : c'est lui qu'il faut reintegrer",
                ENTITY_NAME,
                "agent.non.couvert"
            );
        }
        if (
            LIENS_ENFANT.contains(ayantDroit.getLien()) &&
            ayantDroit.getDateNaissance() != null &&
            !ayantDroit.getDateNaissance().plusYears(ageLimite()).isAfter(aujourdhui())
        ) {
            throw new BadRequestAlertException(
                "Un enfant qui a atteint l'age limite ne peut pas etre reintegre",
                ENTITY_NAME,
                "reintegration.age.limite"
            );
        }
        String motif = "Réintégration" + suffixe(observation);
        ayantDroitService.changerStatut(ayantDroitId, StatutAyantDroit.ACTIF.name(), motif);
        Optional<FinDroit> levee = finDroitRepository.findDeLAyantDroit(ayantDroitId, EtatFinDroit.APPLIQUEE).stream().findFirst();
        levee.ifPresent(f -> cloturer(f, EtatFinDroit.LEVEE, motif));
        return levee.map(this::versDto).orElse(null);
    }

    // ================================================================== echeances

    /**
     * Applique les fins de droit dont la date est atteinte, et pose celles des agents qui ont
     * atteint l'age de la retraite et des enfants qui ont atteint l'age limite.
     *
     * <p>Rejouable sans effet de bord : une fin de droit deja appliquee ne l'est pas deux fois, un
     * enfant deja radie n'est plus selectionne.
     *
     * @return le nombre de fins de droit appliquees.
     */
    public int traiterEcheances() {
        LocalDate aujourdhui = aujourdhui();
        int appliquees = 0;
        for (FinDroit finDroit : finDroitRepository.findByEtatAndDateEffetLessThanEqualOrderByDateEffetAsc(
            EtatFinDroit.PROGRAMMEE,
            aujourdhui
        )) {
            if (retraiteSansObjet(finDroit)) {
                annulerRetraiteDuDetache(finDroit);
                continue;
            }
            appliquer(finDroit);
            appliquees++;
        }

        appliquees += mettreALaRetraite(aujourdhui);

        int age = ageLimite();
        // Nes il y a au moins « age » ans : la limite est atteinte, aujourd'hui ou avant.
        for (AyantDroit enfant : ayantDroitRepository.findEnfantsCouvertsNesEntre(
            LIENS_ENFANT,
            LocalDate.of(1900, 1, 1),
            aujourdhui.minusYears(age),
            StatutAyantDroit.ACTIF
        )) {
            if (!finDroitRepository.findDeLAyantDroit(enfant.getId(), EtatFinDroit.PROGRAMMEE).isEmpty()) {
                continue;
            }
            FinDroit finDroit = new FinDroit();
            finDroit.setType(TypeFinDroit.LIMITE_AGE);
            finDroit.setEtat(EtatFinDroit.PROGRAMMEE);
            finDroit.setDateEffet(enfant.getDateNaissance().plusYears(age));
            finDroit.setObservation("Posée automatiquement : " + age + " ans atteints le " + JOUR.format(finDroit.getDateEffet()) + ".");
            finDroit.setAgent(enfant.getAgent());
            finDroit.setAyantDroit(enfant);
            finDroit.setCreePar(AUTEUR_SYSTEME);
            finDroit.setCreeLe(Instant.now());
            finDroit = finDroitRepository.save(finDroit);
            appliquer(finDroit);
            appliquees++;
        }
        if (appliquees > 0) {
            LOG.info("{} fin(s) de droit appliquee(s) par le traitement des echeances", appliquees);
        }
        return appliquees;
    }

    /** Pose et applique le depart a la retraite des agents qui en ont atteint l'age. */
    private int mettreALaRetraite(LocalDate aujourdhui) {
        int age = ageRetraite();
        int appliquees = 0;
        for (Agent agent : agentRepository.findNesEntre(LocalDate.of(1900, 1, 1), aujourdhui.minusYears(age), STATUTS_AVANT_RETRAITE)) {
            LocalDate dateRetraite = agent.dateRetraite(age);
            if (dateRetraite == null || dateRetraite.isAfter(aujourdhui)) {
                // « Ne vers » : l'age est atteint au 1er janvier, la retraite n'est qu'au 31 decembre.
                continue;
            }
            // Une fin de droit encore programmee n'a plus d'objet, et changerait plus tard le statut d'un retraite.
            finDroitRepository
                .findDeLAgent(agent.getId(), EtatFinDroit.PROGRAMMEE)
                .forEach(f -> cloturer(f, EtatFinDroit.ANNULEE, "Remplacée par le départ à la retraite à " + age + " ans"));
            FinDroit finDroit = new FinDroit();
            finDroit.setType(TypeFinDroit.DEPART_RETRAITE);
            finDroit.setEtat(EtatFinDroit.PROGRAMMEE);
            finDroit.setDateEffet(dateRetraite);
            finDroit.setObservation("Posée automatiquement : " + echeance(agent, age, dateRetraite) + ".");
            finDroit.setAgent(agent);
            finDroit.setCreePar(AUTEUR_SYSTEME);
            finDroit.setCreeLe(Instant.now());
            finDroit = finDroitRepository.save(finDroit);
            appliquer(finDroit);
            appliquees++;
        }
        return appliquees;
    }

    /**
     * Retire a un agent la retraite que l'age lui avait value, quand sa fiche corrigee montre qu'elle ne
     * s'applique pas : detache a la CNSS, ou « ne vers » et couvert jusqu'au 31 decembre.
     *
     * <p>Une retraite programmee est annulee. Une retraite deja appliquee par le traitement automatique
     * est levee, et l'agent redevient actif avec ses ayants droit ; celle qu'une personne a decidee
     * reste en place. Sans effet sur tout autre agent.
     */
    public void leverRetraiteInjustifiee(Long agentId) {
        Agent agent = agentRepository.findById(agentId).orElse(null);
        if (agent == null) {
            return;
        }
        finDroitRepository
            .findDeLAgent(agentId, EtatFinDroit.PROGRAMMEE)
            .stream()
            .filter(FinDroitService::retraiteSansObjet)
            .forEach(this::annulerRetraiteDuDetache);
        if (agent.getStatut() != StatutAgent.RETRAITE) {
            return;
        }
        finDroitRepository
            .findDeLAgent(agentId, EtatFinDroit.APPLIQUEE)
            .stream()
            .filter(f -> retraiteInjustifiee(f) && AUTEUR_SYSTEME.equals(f.getCreePar()))
            .findFirst()
            .ifPresent(retraite -> {
                String motif = agent.isDetache()
                    ? MOTIF_DETACHE
                    : "Né(e) vers " +
                      agent.getDateNaissance().getYear() +
                      " : retraite reportée au " +
                      JOUR.format(agent.dateRetraite(ageRetraite()));
                agentService.changerStatut(agentId, StatutAgent.ACTIF.name(), motif);
                cloturer(retraite, EtatFinDroit.LEVEE, motif);
            });
    }

    private void annulerRetraiteDuDetache(FinDroit retraite) {
        cloturer(retraite, EtatFinDroit.ANNULEE, MOTIF_DETACHE);
        journaliser(retraite, "FIN_DROIT_ANNULEE", "Fin de droit annulee, agent detache a la CNSS : " + resume(retraite));
    }

    /** Vrai pour le depart a la retraite d'un agent detache a la CNSS : la regle ne le concerne pas. */
    private static boolean retraiteSansObjet(FinDroit finDroit) {
        return finDroit.getType() == TypeFinDroit.DEPART_RETRAITE && finDroit.getAgent() != null && finDroit.getAgent().isDetache();
    }

    /** Vrai aussi pour la retraite posee par le traitement automatique a une date qui n'est plus la bonne. */
    private boolean retraiteInjustifiee(FinDroit finDroit) {
        if (retraiteSansObjet(finDroit)) {
            return true;
        }
        Agent agent = finDroit.getAgent();
        return (
            finDroit.getType() == TypeFinDroit.DEPART_RETRAITE &&
            AUTEUR_SYSTEME.equals(finDroit.getCreePar()) &&
            agent != null &&
            Boolean.TRUE.equals(agent.getNeVers()) &&
            !ageRetraiteAtteint(agent)
        );
    }

    /** « 60 ans atteints le 12/03/2026 », ou « ne vers 1966, 60 ans dans l'annee : retraite au 31/12/2026 ». */
    private static String echeance(Agent agent, int age, LocalDate date) {
        return Boolean.TRUE.equals(agent.getNeVers())
            ? "né(e) vers " + agent.getDateNaissance().getYear() + ", " + age + " ans dans l'année, retraite au " + JOUR.format(date)
            : age + " ans atteints le " + JOUR.format(date);
    }

    private boolean ageRetraiteAtteint(Agent agent) {
        LocalDate dateRetraite = agent.dateRetraite(ageRetraite());
        return dateRetraite != null && !dateRetraite.isAfter(aujourdhui());
    }

    // ================================================================== lire

    @Transactional(readOnly = true)
    public List<FinDroitDTO> historiqueAgent(Long agentId) {
        return finDroitRepository.findByAgentIdOrderByDateEffetDescIdDesc(agentId).stream().map(this::versDto).toList();
    }

    @Transactional(readOnly = true)
    public List<FinDroitDTO> historiqueAyantDroit(Long ayantDroitId) {
        return finDroitRepository.findByAyantDroitIdOrderByDateEffetDescIdDesc(ayantDroitId).stream().map(this::versDto).toList();
    }

    /**
     * Les fins de droit, bornees au perimetre de l'appelant.
     *
     * @param regionId la region du compte, ou {@code null} pour une portee nationale.
     * @param agentId l'agent d'un compte borne a son espace personnel, ou {@code null}.
     */
    @Transactional(readOnly = true)
    public Page<FinDroitDTO> lister(EtatFinDroit etat, Long regionId, Long agentId, Pageable pageable) {
        Page<FinDroit> page;
        if (agentId != null) {
            page = finDroitRepository.findDeLaFamille(etat, agentId, pageable);
        } else if (regionId != null) {
            page = finDroitRepository.findDansLaRegion(etat, regionId, pageable);
        } else {
            page = etat == null ? finDroitRepository.findAllBy(pageable) : finDroitRepository.findByEtat(etat, pageable);
        }
        return page.map(this::versDto);
    }

    /** Vrai si l'agent releve du perimetre demande ; sans perimetre, tout agent en releve. */
    private static boolean dansLePerimetre(Agent agent, Long regionId, Long agentId) {
        if (agentId != null) {
            return agent != null && agentId.equals(agent.getId());
        }
        if (regionId == null) {
            return true;
        }
        return (
            agent != null &&
            agent.getDirection() != null &&
            agent.getDirection().getRegion() != null &&
            regionId.equals(agent.getDirection().getRegion().getId())
        );
    }

    /**
     * Ce qui arrive dans les prochains jours : les fins de droit programmees, les agents qui
     * vont atteindre l'age de la retraite et les enfants l'age limite (pas encore en base, ils seront poses le jour venu).
     */
    @Transactional(readOnly = true)
    public List<FinDroitDTO> aVenir(Integer jours, Long regionId, Long agentId) {
        LocalDate aujourdhui = aujourdhui();
        LocalDate horizon = aujourdhui.plusDays(jours == null || jours < 1 ? alerteJours() : jours);
        List<FinDroitDTO> resultat = new ArrayList<>();
        // Programmees, y compris celles dont la date est passee sans traitement (serveur arrete).
        finDroitRepository
            .findByEtatAndDateEffetLessThanEqualOrderByDateEffetAsc(EtatFinDroit.PROGRAMMEE, horizon)
            .stream()
            .filter(f -> !retraiteSansObjet(f) && dansLePerimetre(f.getAgent(), regionId, agentId))
            .forEach(f -> resultat.add(versDto(f)));

        int ageRetraite = ageRetraite();
        for (Agent agent : agentRepository.findNesEntre(
            // Un an de plus : « ne vers », la retraite suit l'anniversaire de douze mois.
            aujourdhui.minusYears(ageRetraite + 1L),
            horizon.minusYears(ageRetraite),
            STATUTS_AVANT_RETRAITE
        )) {
            LocalDate dateRetraite = agent.dateRetraite(ageRetraite);
            if (dateRetraite == null || dateRetraite.isBefore(aujourdhui) || dateRetraite.isAfter(horizon)) {
                continue;
            }
            boolean dejaProgrammee = resultat
                .stream()
                .anyMatch(f -> f.ayantDroitId() == null && agent.getId().equals(f.agentId()) && !f.type().temporaire());
            if (!dejaProgrammee && dansLePerimetre(agent, regionId, agentId)) {
                resultat.add(prevision(TypeFinDroit.DEPART_RETRAITE, agent, null, dateRetraite, ageRetraite));
            }
        }

        int age = ageLimite();
        for (AyantDroit enfant : ayantDroitRepository.findEnfantsCouvertsNesEntre(
            LIENS_ENFANT,
            aujourdhui.minusYears(age),
            horizon.minusYears(age),
            StatutAyantDroit.ACTIF
        )) {
            if (!dansLePerimetre(enfant.getAgent(), regionId, agentId)) {
                continue;
            }
            boolean dejaProgrammee = resultat.stream().anyMatch(f -> enfant.getId().equals(f.ayantDroitId()));
            if (!dejaProgrammee) {
                resultat.add(prevision(TypeFinDroit.LIMITE_AGE, enfant.getAgent(), enfant, enfant.getDateNaissance().plusYears(age), age));
            }
        }
        resultat.sort(Comparator.comparing(FinDroitDTO::dateEffet));
        return resultat;
    }

    /**
     * La date au-dela de laquelle une carte ne peut pas etre valable : la fin de droit
     * programmee du titulaire (et, pour un ayant droit, celle de son agent), l'age de la
     * retraite de l'agent, ou l'age limite d'un enfant. Vide si rien ne borne le droit.
     */
    @Transactional(readOnly = true)
    public Optional<LocalDate> plafondDeValidite(Agent agent, AyantDroit ayantDroit) {
        List<LocalDate> bornes = new ArrayList<>();
        if (agent != null) {
            finDroitRepository
                .findDeLAgent(agent.getId(), EtatFinDroit.PROGRAMMEE)
                .stream()
                .filter(f -> !f.getType().temporaire() && !retraiteSansObjet(f))
                .forEach(f -> bornes.add(f.getDateEffet()));
            Optional.ofNullable(agent.dateRetraite(ageRetraite())).ifPresent(bornes::add);
        }
        if (ayantDroit != null) {
            finDroitRepository.findDeLAyantDroit(ayantDroit.getId(), EtatFinDroit.PROGRAMMEE).forEach(f -> bornes.add(f.getDateEffet()));
            if (LIENS_ENFANT.contains(ayantDroit.getLien()) && ayantDroit.getDateNaissance() != null) {
                bornes.add(ayantDroit.getDateNaissance().plusYears(ageLimite()));
            }
        }
        return bornes.stream().min(Comparator.naturalOrder());
    }

    /** Refuse toute nouvelle carte si le titulaire, ou l'agent dont il depend, n'est plus couvert. */
    @Transactional(readOnly = true)
    public void exigerDroitActifPourCarte(Agent agent, AyantDroit ayantDroit) {
        if (agent == null || agent.getId() == null || agent.getStatut() != StatutAgent.ACTIF) {
            throw new BadRequestAlertException("L'agent ne dispose pas d'un droit actif", ENTITY_NAME, "carte.agent.non.couvert");
        }
        if (agent.getStatutValidation() != StatutValidationAgent.VALIDE) {
            throw new BadRequestAlertException("Le dossier de l'agent n'a pas encore ete valide", ENTITY_NAME, "agent.nonvalide");
        }
        if (!finDroitRepository.findDeLAgent(agent.getId(), EtatFinDroit.APPLIQUEE).isEmpty()) {
            throw new BadRequestAlertException("Une fin de droit est en cours pour cet agent", ENTITY_NAME, "carte.agent.non.couvert");
        }
        if (ayantDroit != null) {
            if (ayantDroit.getAgent() == null || !agent.getId().equals(ayantDroit.getAgent().getId())) {
                throw new BadRequestAlertException("L'ayant droit n'est pas rattache a cet agent", ENTITY_NAME, "carte.agent.incoherent");
            }
            if (ayantDroit.getStatut() != StatutAyantDroit.ACTIF) {
                throw new BadRequestAlertException(
                    "Cet ayant droit ne dispose pas d'un droit actif",
                    ENTITY_NAME,
                    "carte.ayant-droit.non.couvert"
                );
            }
            if (!finDroitRepository.findDeLAyantDroit(ayantDroit.getId(), EtatFinDroit.APPLIQUEE).isEmpty()) {
                throw new BadRequestAlertException(
                    "Une fin de droit est en cours pour cet ayant droit",
                    ENTITY_NAME,
                    "carte.ayant-droit.non.couvert"
                );
            }
            if (
                LIENS_ENFANT.contains(ayantDroit.getLien()) &&
                ayantDroit.getDateNaissance() != null &&
                !ayantDroit.getDateNaissance().plusYears(ageLimite()).isAfter(aujourdhui())
            ) {
                throw new BadRequestAlertException("L'enfant a atteint l'age limite de couverture", ENTITY_NAME, "carte.age.limite");
            }
        }
        Optional<LocalDate> plafond = plafondDeValidite(agent, ayantDroit);
        if (plafond.isPresent() && !plafond.orElseThrow().isAfter(aujourdhui())) {
            throw new BadRequestAlertException("Le droit de ce beneficiaire a pris fin", ENTITY_NAME, "carte.droit.expire");
        }
    }

    // ================================================================== interne

    /** Rend la fin de droit effective : statut, cartes, trace. */
    private void appliquer(FinDroit finDroit) {
        String motif = motifStatut(finDroit);
        boolean surAyantDroit = finDroit.getAyantDroit() != null;
        if (surAyantDroit) {
            AyantDroit ayantDroit = finDroit.getAyantDroit();
            if (ayantDroit.getStatut() == finDroit.getType().getStatutAyantDroit() || couvertEnPropre(ayantDroit)) {
                appliquerAyantDroit(ayantDroit, finDroit, motif);
            }
        } else {
            // Une disponibilite ou un detachement en cours est remplace par la nouvelle decision (licenciement,
            // retraite...) : sans cela, la reintegration suivante leverait la mauvaise.
            finDroitRepository
                .findDeLAgent(finDroit.getAgent().getId(), EtatFinDroit.APPLIQUEE)
                .forEach(precedente -> cloturer(precedente, EtatFinDroit.LEVEE, "Remplacée par : " + motif));
            agentService.changerStatut(finDroit.getAgent().getId(), finDroit.getType().getStatutAgent().name(), motif);
        }
        if (!finDroit.getType().temporaire()) {
            abregerCartes(finDroit);
        }
        finDroit.setEtat(EtatFinDroit.APPLIQUEE);
        finDroit.setAppliqueLe(Instant.now());
        finDroitRepository.save(finDroit);
        journaliser(finDroit, "FIN_DROIT_APPLIQUEE", "Fin de droit appliquee : " + resume(finDroit));
    }

    /**
     * Un ayant droit dont la couverture n'est suspendue que par repercussion de l'agent garde sa
     * situation propre en memoire : c'est elle qu'on change, pour que la reintegration de
     * l'agent ne le rende pas couvert a tort. Sinon, on change son statut.
     */
    private void appliquerAyantDroit(AyantDroit ayantDroit, FinDroit finDroit, String motif) {
        StatutAyantDroit cible = finDroit.getType().getStatutAyantDroit();
        if (ayantDroit.getStatut() != StatutAyantDroit.ACTIF && ayantDroit.getStatutAvantCascade() == StatutAyantDroit.ACTIF) {
            ayantDroit.setStatutAvantCascade(cible);
            ayantDroit.setMotifAvantCascade(motif);
            ayantDroitRepository.save(ayantDroit);
            return;
        }
        ayantDroitService.changerStatut(ayantDroit.getId(), cible.name(), motif);
    }

    /** Les cartes du titulaire ne courent pas au-dela de la date d'effet. */
    private void abregerCartes(FinDroit finDroit) {
        LocalDate dateEffet = finDroit.getDateEffet();
        List<CarteBeneficiaire> cartes =
            finDroit.getAyantDroit() != null
                ? carteRepository.findByAyantDroitIdOrderByDateFinValiditeDesc(finDroit.getAyantDroit().getId())
                : // Les cartes des ayants droit sont rattachees a l'agent : elles tombent avec la sienne.
                  carteRepository.findByAgentIdOrderByDateFinValiditeDesc(finDroit.getAgent().getId());
        for (CarteBeneficiaire carte : cartes) {
            if (carte.getDateFinValidite() != null && carte.getDateFinValidite().isAfter(dateEffet)) {
                LocalDate debut = carte.getDateDebutValidite();
                carte.setDateFinValidite(debut != null && debut.isAfter(dateEffet) ? debut : dateEffet);
                carteRepository.save(carte);
            }
        }
    }

    private boolean couvertEnPropre(AyantDroit ayantDroit) {
        return (
            ayantDroit.getStatut() == StatutAyantDroit.ACTIF ||
            (ayantDroit.getStatut() != StatutAyantDroit.DECEDE && ayantDroit.getStatutAvantCascade() == StatutAyantDroit.ACTIF)
        );
    }

    private FinDroit nouvelle(DecisionFinDroitDTO decision) {
        FinDroit finDroit = new FinDroit();
        finDroit.setType(decision.type());
        finDroit.setEtat(EtatFinDroit.PROGRAMMEE);
        finDroit.setDateEffet(decision.dateEffet());
        finDroit.setReference(nettoyer(decision.reference()));
        finDroit.setObservation(nettoyer(decision.observation()));
        finDroit.setCreePar(SecurityUtils.getCurrentUserLogin().orElse(AUTEUR_SYSTEME));
        finDroit.setCreeLe(Instant.now());
        return finDroit;
    }

    private void cloturer(FinDroit finDroit, EtatFinDroit etat, String motif) {
        finDroit.setEtat(etat);
        finDroit.setClotureLe(Instant.now());
        finDroit.setCloturePar(SecurityUtils.getCurrentUserLogin().orElse(AUTEUR_SYSTEME));
        finDroit.setMotifCloture(nettoyer(motif));
        finDroitRepository.save(finDroit);
    }

    private void exigerObservationSiAutre(DecisionFinDroitDTO decision) {
        if (decision.type() == TypeFinDroit.AUTRE && nettoyer(decision.observation()) == null) {
            throw new BadRequestAlertException("Precisez la cause dans l'observation", ENTITY_NAME, "observation.requise");
        }
    }

    /** Le motif porte sur le statut : « Licenciement a compter du 31/12/2026 - ref. 2026/145 ». */
    private String motifStatut(FinDroit finDroit) {
        StringBuilder motif = new StringBuilder(finDroit.getType().getLibelle())
            .append(" à compter du ")
            .append(JOUR.format(finDroit.getDateEffet()));
        if (finDroit.getReference() != null) {
            motif.append(" — réf. ").append(finDroit.getReference());
        }
        if (finDroit.getObservation() != null) {
            motif.append(" — ").append(finDroit.getObservation());
        }
        return motif.length() > 500 ? motif.substring(0, 500) : motif.toString();
    }

    private String resume(FinDroit finDroit) {
        return motifStatut(finDroit);
    }

    private void journaliser(FinDroit finDroit, String action, String description) {
        if (finDroit.getAyantDroit() != null) {
            journal.surBeneficiaire(JournalActions.CIBLE_AYANT_DROIT, finDroit.getAyantDroit().getId(), action, description);
        } else {
            journal.surBeneficiaire(JournalActions.CIBLE_AGENT, finDroit.getAgent().getId(), action, description);
        }
    }

    private FinDroitDTO prevision(TypeFinDroit type, Agent agent, AyantDroit enfant, LocalDate date, int age) {
        return new FinDroitDTO(
            null,
            type,
            type.getLibelle(),
            null,
            date,
            null,
            "Prévue : " + (enfant == null ? echeance(agent, age, date) : age + " ans atteints le " + JOUR.format(date)) + ".",
            agent == null ? null : agent.getId(),
            agent == null ? null : agent.getMatricule(),
            agent == null ? null : agent.getNom(),
            agent == null ? null : agent.getPrenom(),
            enfant == null ? null : enfant.getId(),
            enfant == null ? null : enfant.getNom(),
            enfant == null ? null : enfant.getPrenom(),
            enfant == null || enfant.getLien() == null ? null : enfant.getLien().name(),
            null,
            null,
            null,
            null,
            null,
            null,
            null
        );
    }

    private FinDroitDTO versDto(FinDroit f) {
        Agent agent = f.getAgent();
        AyantDroit ayantDroit = f.getAyantDroit();
        return new FinDroitDTO(
            f.getId(),
            f.getType(),
            f.getType().getLibelle(),
            f.getEtat(),
            f.getDateEffet(),
            f.getReference(),
            f.getObservation(),
            agent == null ? null : agent.getId(),
            agent == null ? null : agent.getMatricule(),
            agent == null ? null : agent.getNom(),
            agent == null ? null : agent.getPrenom(),
            ayantDroit == null ? null : ayantDroit.getId(),
            ayantDroit == null ? null : ayantDroit.getNom(),
            ayantDroit == null ? null : ayantDroit.getPrenom(),
            ayantDroit == null || ayantDroit.getLien() == null ? null : ayantDroit.getLien().name(),
            f.getCreePar(),
            f.getCreeLe(),
            f.getAppliqueLe(),
            f.getClotureLe(),
            f.getCloturePar(),
            f.getMotifCloture(),
            f.getDecisionReintegration()
        );
    }

    @Transactional(readOnly = true)
    public int ageLimite() {
        return parametres.entier(Parametres.AGE_LIMITE_ENFANT, AGE_LIMITE_PAR_DEFAUT);
    }

    private int ageRetraite() {
        return parametres.entier(Parametres.AGE_RETRAITE_AGENT, Parametres.AGE_RETRAITE_PAR_DEFAUT);
    }

    private int alerteJours() {
        return parametres.entier(Parametres.ALERTE_FIN_DROIT_JOURS, ALERTE_JOURS_PAR_DEFAUT);
    }

    private static LocalDate aujourdhui() {
        return LocalDate.now(ZoneId.systemDefault());
    }

    private static String nettoyer(String texte) {
        return texte == null || texte.isBlank() ? null : texte.trim();
    }

    private static String suffixe(String observation) {
        String propre = nettoyer(observation);
        return propre == null ? "" : " — " + propre;
    }
}
