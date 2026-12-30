package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.Direction;
import com.mycompany.myapp.domain.EtablissementSante;
import com.mycompany.myapp.domain.PieceJustificative;
import com.mycompany.myapp.domain.Region;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.DirectionRepository;
import com.mycompany.myapp.repository.EtablissementSanteRepository;
import com.mycompany.myapp.repository.FinDroitRepository;
import com.mycompany.myapp.repository.PieceJustificativeRepository;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.ActionsConstants;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.security.SecurityUtils;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.jhipster.service.filter.LongFilter;

/**
 * Ce qu'un agent voit de l'application : son propre dossier, et rien d'autre.
 *
 * <p>Un agent connecte a son espace n'instruit pas les dossiers des autres : il consulte les
 * siens, ceux de ses ayants droit, et sa carte. Les ecrans sont les memes que ceux du personnel
 * administratif - refaire une liste d'ayants droit pour lui seul voudrait dire la maintenir deux
 * fois - mais les donnees sont bornees a son perimetre avant d'etre rendues.
 *
 * <p>Le bornage est fait au serveur et non a l'ecran. Retirer un bouton n'empeche personne
 * d'appeler un point d'entree directement, et un agent qui verrait la liste complete des agents
 * de l'institution y lirait des situations - suspension, deces - qui ne le regardent pas.
 *
 * <p>Le perimetre ne s'applique qu'a qui ne porte que l'habilitation d'espace personnel : le
 * personnel administratif, qui porte les habilitations de consultation, n'est pas borne.
 */
@Service
@Transactional(readOnly = true)
public class PerimetreAgent {

    private final UserRepository userRepository;

    private final AgentRepository agentRepository;

    private final AyantDroitRepository ayantDroitRepository;

    private final CarteBeneficiaireRepository carteBeneficiaireRepository;

    private final FinDroitRepository finDroitRepository;

    private final DirectionRepository directionRepository;

    private final DemandePriseEnChargeRepository demandePriseEnChargeRepository;

    private final PieceJustificativeRepository pieceJustificativeRepository;

    private final EtablissementSanteRepository etablissementSanteRepository;

    public PerimetreAgent(
        UserRepository userRepository,
        AgentRepository agentRepository,
        AyantDroitRepository ayantDroitRepository,
        CarteBeneficiaireRepository carteBeneficiaireRepository,
        FinDroitRepository finDroitRepository,
        DirectionRepository directionRepository,
        DemandePriseEnChargeRepository demandePriseEnChargeRepository,
        PieceJustificativeRepository pieceJustificativeRepository,
        EtablissementSanteRepository etablissementSanteRepository
    ) {
        this.etablissementSanteRepository = etablissementSanteRepository;
        this.demandePriseEnChargeRepository = demandePriseEnChargeRepository;
        this.pieceJustificativeRepository = pieceJustificativeRepository;
        this.userRepository = userRepository;
        this.agentRepository = agentRepository;
        this.ayantDroitRepository = ayantDroitRepository;
        this.carteBeneficiaireRepository = carteBeneficiaireRepository;
        this.finDroitRepository = finDroitRepository;
        this.directionRepository = directionRepository;
    }

    /**
     * Un identifiant qui ne designe aucun agent.
     *
     * <p>Sert de valeur de filtre pour un compte borne qui n'est rattache a personne : sans lui,
     * ce compte echapperait au bornage et verrait tout. Rendre une liste vide dit la verite -
     * son espace ne contient rien - la ou un refus laisserait croire a une panne.
     */
    private static final long AUCUN_AGENT = -1L;

    /**
     * Le compte connecte, servi par le cache des comptes que tout changement de droits purge.
     *
     * <p>Chaque appel verifie plusieurs fois son perimetre : relire le compte en base a chaque fois
     * faisait la moitie des requetes d'un ecran. L'entite est detachee : on n'y lit que ce que
     * {@code findOneWithAuthoritiesByLogin} charge.
     */
    private Optional<User> compteCourant() {
        return SecurityUtils.getCurrentUserLogin().flatMap(userRepository::findOneWithAuthoritiesByLogin);
    }

    /**
     * L'agent auquel borner la reponse, present des que le compte courant est borne.
     *
     * <p>Vide seulement pour le personnel administratif, qui instruit les dossiers de tous. Un
     * compte borne rend toujours une valeur, {@link #AUCUN_AGENT} s'il n'est rattache a aucun
     * agent : l'appelant applique donc le filtre sans avoir a distinguer les deux cas, et ne peut
     * pas l'oublier.
     */
    public Optional<Long> agentDuCompteCourant() {
        if (!estBorne()) {
            return Optional.empty();
        }
        return Optional.of(compteCourant().map(User::getAgent).map(Agent::getId).orElse(AUCUN_AGENT));
    }

    /**
     * Vrai quand le compte courant n'a acces qu'a son propre espace.
     *
     * <p>Porter l'habilitation d'espace personnel ne suffit pas : un administrateur pourrait la
     * recevoir sans cesser d'etre administrateur. C'est l'absence des habilitations de
     * consultation d'ensemble qui borne.
     */
    public boolean estBorne() {
        if (!SecurityUtils.hasCurrentUserThisAuthority(ActionsConstants.ESPACE_AGENT)) {
            return false;
        }
        return !SecurityUtils.hasCurrentUserAnyOfAuthorities(
            AuthoritiesConstants.ADMIN,
            AuthoritiesConstants.VERIFICATEUR_RH,
            AuthoritiesConstants.VALIDATEUR_DRH,
            AuthoritiesConstants.VALIDATEUR_INFIRMERIE,
            ActionsConstants.DEMANDE_TOUS_AGENTS
        );
    }

    /**
     * La region a laquelle borner la lecture des agents et des ayants droit.
     *
     * <p>Qui saisit les demandes recoit des agents de tout le pays : il les voit tous, en lecture.
     * Tout le reste - etablissements, dossiers, modification d'une fiche - reste borne a sa region.
     */
    private Optional<Long> regionDesBeneficiaires() {
        return SecurityUtils.hasCurrentUserThisAuthority(ActionsConstants.DEMANDE_TOUS_AGENTS) ? Optional.empty() : regionDuCompteCourant();
    }

    /** Refuse de lire un agent, ou ce qui s'y rapporte, a qui ne le voit pas dans ses listes. */
    public void exigerBeneficiaireVisible(Long agentConcerne) {
        if (estBorne() || regionDesBeneficiaires().isPresent()) {
            exigerDansLePerimetre(agentConcerne);
        }
    }

    /**
     * Refuse l'acces a ce qui ne releve pas du perimetre du compte courant.
     *
     * <p>Le refus vaut aussi quand le compte est borne mais rattache a aucun agent : son espace
     * est alors vide, et lui rendre le dossier d'un autre serait pire que de ne rien rendre.
     *
     * @param agentConcerne l'agent auquel se rapporte ce qui est demande.
     */
    public void exigerDansLePerimetre(Long agentConcerne) {
        if (!estBorne()) {
            exigerDansLaRegion(agentConcerne);
            return;
        }
        Long sien = agentDuCompteCourant().orElse(AUCUN_AGENT);
        if (agentConcerne == null || !sien.equals(agentConcerne)) {
            throw new AccessDeniedException("Cet element ne releve pas de votre espace personnel");
        }
    }

    /**
     * Une region qui n'existe pas : valeur de filtre d'un compte qui devrait en avoir une et n'en
     * a pas. Sans elle, ce compte echapperait au bornage et verrait tout le pays.
     */
    private static final long AUCUNE_REGION = -1L;

    /**
     * La region a laquelle borner la reponse : les agents des directions de cette region, et ce
     * qui s'y rapporte (ayants droit, cartes, demandes).
     *
     * <p>Vide pour un administrateur, dont la portee est nationale, et pour un compte borne a son
     * espace personnel, dont le perimetre - son propre dossier - est deja plus etroit. Tout autre
     * compte rend une valeur, {@link #AUCUNE_REGION} s'il n'a pas de region : l'appelant applique
     * le filtre sans avoir a distinguer les cas, et ne peut pas l'oublier.
     */
    public Optional<Long> regionDuCompteCourant() {
        if (estBorne() || SecurityUtils.hasCurrentUserThisAuthority(AuthoritiesConstants.ADMIN)) {
            return Optional.empty();
        }
        return Optional.of(compteCourant().map(User::getRegion).map(Region::getId).orElse(AUCUNE_REGION));
    }

    /**
     * La region dont le compte voit et gere les etablissements de sante.
     *
     * <p>Contrairement a {@link #regionDuCompteCourant()}, un compte d'agent est borne lui aussi :
     * il choisit un etablissement dans sa propre demande, et ne doit voir que ceux de sa region -
     * celle de son compte, ou a defaut celle de la direction de son agent. Vide pour un
     * administrateur seulement ; {@link #AUCUNE_REGION} pour un compte sans region.
     */
    public Optional<Long> regionDesEtablissements() {
        if (SecurityUtils.hasCurrentUserThisAuthority(AuthoritiesConstants.ADMIN)) {
            return Optional.empty();
        }
        Optional<User> compte = compteCourant();
        return Optional.of(
            compte
                .map(User::getRegion)
                .map(Region::getId)
                // La direction n'est pas chargee avec le compte en cache : on la lit sur la fiche de l'agent.
                .or(() ->
                    compte
                        .map(User::getAgent)
                        .map(Agent::getId)
                        .flatMap(agentRepository::findById)
                        .map(Agent::getDirection)
                        .map(Direction::getRegion)
                        .map(Region::getId)
                )
                .orElse(AUCUNE_REGION)
        );
    }

    /**
     * Refuse l'acces a un etablissement d'une autre region que celle du compte. Un etablissement
     * sans region ne releve que de l'administration, qui doit le rattacher.
     */
    public void exigerEtablissementDansLaRegion(Long etablissementId) {
        Optional<Long> region = regionDesEtablissements();
        if (etablissementId == null || region.isEmpty()) {
            return;
        }
        Long regionEtablissement = etablissementSanteRepository
            .findById(etablissementId)
            .map(EtablissementSante::getRegion)
            .map(Region::getId)
            .orElse(null);
        if (!region.orElseThrow().equals(regionEtablissement)) {
            throw new AccessDeniedException("Cet etablissement releve d'une autre region");
        }
    }

    /**
     * Refuse l'acces a ce qui se rapporte a un agent d'une autre region que celle du compte.
     *
     * <p>Sert aux fiches ouvertes par leur identifiant et aux actions sur un dossier : une adresse
     * tapee a la main ne doit pas contourner le filtre des listes. Un agent sans direction n'est
     * d'aucune region, et ne releve donc que d'un administrateur.
     *
     * @param agentConcerne l'agent auquel se rapporte ce qui est demande.
     */
    public void exigerDansLaRegion(Long agentConcerne) {
        regionDuCompteCourant().ifPresent(sienne -> {
            Long regionDeLAgent =
                agentConcerne == null
                    ? null
                    : agentRepository
                          .findById(agentConcerne)
                          .map(Agent::getDirection)
                          .map(Direction::getRegion)
                          .map(Region::getId)
                          .orElse(null);
            if (!sienne.equals(regionDeLAgent)) {
                throw new AccessDeniedException("Cet element releve d'une autre region que la votre");
            }
        });
    }

    /** Meme regle, pour ce qui se rapporte a un ayant droit : c'est la region de son agent. */
    public void exigerAyantDroitDansLaRegion(Long ayantDroitId) {
        if (ayantDroitId == null || regionDuCompteCourant().isEmpty()) {
            return;
        }
        exigerDansLaRegion(ayantDroitRepository.findById(ayantDroitId).map(AyantDroit::getAgent).map(Agent::getId).orElse(null));
    }

    /**
     * Refuse l'acces a un dossier hors du perimetre du compte : son propre dossier pour un compte
     * d'agent, sa region pour les autres. Sert a ce qui se rattache a un dossier sans en etre la
     * fiche, comme ses pieces justificatives.
     */
    public void exigerDemandeDansLePerimetre(Long demandeId) {
        if (demandeId == null || (!estBorne() && regionDuCompteCourant().isEmpty())) {
            return;
        }
        exigerDossierDansLePerimetre(demandePriseEnChargeRepository.findById(demandeId).orElse(null));
    }

    /**
     * Un dossier releve de la region ou il a ete ouvert, et non de celle de son agent : c'est elle
     * qui le controle et le valide.
     */
    private void exigerDossierDansLePerimetre(DemandePriseEnCharge demande) {
        if (estBorne()) {
            exigerDansLePerimetre(demande == null || demande.getAgent() == null ? null : demande.getAgent().getId());
            return;
        }
        Long regionDuDossier = demande == null || demande.getRegion() == null ? null : demande.getRegion().getId();
        regionDuCompteCourant().ifPresent(sienne -> {
            if (!sienne.equals(regionDuDossier)) {
                throw new AccessDeniedException("Ce dossier releve d'une autre region que la votre");
            }
        });
    }

    /**
     * La region qui traitera un dossier ouvert par le compte courant : la sienne. Un compte sans
     * region, comme l'administration, laisse le dossier a la region de l'agent.
     */
    public Optional<Region> regionDuNouveauDossier(Long agentId) {
        Optional<Long> regionDuCompte = regionDesEtablissements().filter(region -> region != AUCUNE_REGION);
        if (regionDuCompte.isPresent()) {
            return regionDuCompte.map(id -> {
                Region region = new Region();
                region.setId(id);
                return region;
            });
        }
        return Optional.ofNullable(agentId).flatMap(agentRepository::findById).map(Agent::getDirection).map(Direction::getRegion);
    }

    /** Meme regle, pour une piece justificative : c'est le perimetre de son dossier. */
    public void exigerPieceDansLePerimetre(Long pieceId) {
        if (pieceId == null || (!estBorne() && regionDuCompteCourant().isEmpty())) {
            return;
        }
        exigerDossierDansLePerimetre(pieceJustificativeRepository.findById(pieceId).map(PieceJustificative::getDemande).orElse(null));
    }

    /** Meme regle, pour une carte : c'est la region de l'agent qui la porte. */
    public void exigerCarteDansLaRegion(Long carteId) {
        if (carteId == null || regionDuCompteCourant().isEmpty()) {
            return;
        }
        exigerDansLaRegion(carteBeneficiaireRepository.findById(carteId).map(CarteBeneficiaire::getAgent).map(Agent::getId).orElse(null));
    }

    /** Meme regle, pour une fin de droit : celle de l'agent, ou de l'agent de l'ayant droit. */
    public void exigerFinDroitDansLaRegion(Long finDroitId) {
        if (finDroitId == null || regionDuCompteCourant().isEmpty()) {
            return;
        }
        exigerDansLaRegion(
            finDroitRepository
                .findById(finDroitId)
                .map(fin -> fin.getAgent() != null ? fin.getAgent() : fin.getAyantDroit() == null ? null : fin.getAyantDroit().getAgent())
                .map(Agent::getId)
                .orElse(null)
        );
    }

    /**
     * Refuse de placer un agent dans une direction d'une autre region.
     *
     * <p>Sans ce controle, un compte pourrait creer un agent hors de sa region, ou y deplacer l'un
     * des siens, et le faire sortir de son propre perimetre - ou entrer dans celui d'un autre.
     * Un agent sans direction ne releverait d'aucune region : il est refuse de meme.
     */
    public void exigerDirectionDansLaRegion(Long directionId) {
        regionDuCompteCourant().ifPresent(sienne -> {
            Long regionDeLaDirection =
                directionId == null
                    ? null
                    : directionRepository.findById(directionId).map(Direction::getRegion).map(Region::getId).orElse(null);
            if (!sienne.equals(regionDeLaDirection)) {
                throw new AccessDeniedException("Cette direction releve d'une autre region que la votre");
            }
        });
    }

    /**
     * Refuse d'agir, hors administration, sur une direction d'une autre region que celle du compte.
     *
     * <p>La direction d'un agent decide de la region qui voit son dossier : pouvoir rattacher une
     * direction a une autre region reviendrait a deplacer tous ses agents, et a se donner acces aux leurs.
     */
    public void exigerRegionDuCompte(Long regionId) {
        regionDesEtablissements().ifPresent(sienne -> {
            if (!sienne.equals(regionId)) {
                throw new AccessDeniedException("Cette direction releve d'une autre region que la votre");
            }
        });
    }

    /** Le filtre de region a imposer aux criteres, ou rien pour un compte a portee nationale. */
    public Optional<LongFilter> filtreRegion() {
        return regionDuCompteCourant().map(PerimetreAgent::egalA);
    }

    /** Le meme filtre pour lire les agents et les ayants droit : rien pour qui les voit tous. */
    public Optional<LongFilter> filtreRegionBeneficiaires() {
        return regionDesBeneficiaires().map(PerimetreAgent::egalA);
    }

    private static LongFilter egalA(Long region) {
        LongFilter filtre = new LongFilter();
        filtre.setEquals(region);
        return filtre;
    }
}
