package com.mycompany.myapp.service;

import com.mycompany.myapp.config.Constants;
import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.Authority;
import com.mycompany.myapp.domain.Profil;
import com.mycompany.myapp.domain.Region;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AuthorityRepository;
import com.mycompany.myapp.repository.ProfilRepository;
import com.mycompany.myapp.repository.RegionRepository;
import com.mycompany.myapp.repository.UserRepository;
import com.mycompany.myapp.security.AuthoritiesConstants;
import com.mycompany.myapp.security.SecurityUtils;
import com.mycompany.myapp.service.dto.AdminUserDTO;
import com.mycompany.myapp.service.dto.UserDTO;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.jhipster.security.RandomUtil;

/**
 * Service class for managing users.
 */
@Service
@Transactional
public class UserService {

    private static final Logger LOG = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final AuthorityRepository authorityRepository;

    private final ProfilRepository profilRepository;

    private final AgentRepository agentRepository;

    private final RegionRepository regionRepository;

    private final CacheManager cacheManager;

    private final DemandePriseEnChargeService demandePriseEnChargeService;

    public UserService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthorityRepository authorityRepository,
        ProfilRepository profilRepository,
        AgentRepository agentRepository,
        RegionRepository regionRepository,
        CacheManager cacheManager,
        DemandePriseEnChargeService demandePriseEnChargeService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authorityRepository = authorityRepository;
        this.profilRepository = profilRepository;
        this.agentRepository = agentRepository;
        this.regionRepository = regionRepository;
        this.cacheManager = cacheManager;
        this.demandePriseEnChargeService = demandePriseEnChargeService;
    }

    public Optional<User> activateRegistration(String key) {
        return userRepository.findOneByActivationKey(key).map(user -> {
            // activate given user for the registration key.
            user.setActivated(true);
            user.setActivationKey(null);
            this.clearUserCaches(user);
            LOG.info("Compte {} active par son titulaire", user.getLogin());
            return user;
        });
    }

    public Optional<User> completePasswordReset(String newPassword, String key) {
        return userRepository
            .findOneByResetKey(key)
            .filter(user -> user.getResetDate().isAfter(Instant.now().minus(1, ChronoUnit.DAYS)))
            .map(user -> {
                user.setPassword(passwordEncoder.encode(newPassword));
                user.setResetKey(null);
                user.setResetDate(null);
                user.setMustChangePassword(false);
                this.clearUserCaches(user);
                LOG.info("Mot de passe du compte {} redefini par lien de reinitialisation", user.getLogin());
                return user;
            });
    }

    public Optional<User> requestPasswordReset(String mail) {
        return userRepository
            .findOneByEmailIgnoreCase(mail)
            .filter(User::isActivated)
            .map(user -> {
                user.setResetKey(RandomUtil.generateResetKey());
                user.setResetDate(Instant.now());
                this.clearUserCaches(user);
                LOG.info("Reinitialisation du mot de passe demandee pour le compte {}", user.getLogin());
                return user;
            });
    }

    public User registerUser(AdminUserDTO userDTO, String password) {
        userRepository.findOneByLogin(userDTO.getLogin().toLowerCase()).ifPresent(existingUser -> {
            boolean removed = removeNonActivatedUser(existingUser);
            if (!removed) {
                throw new UsernameAlreadyUsedException();
            }
        });
        userRepository.findOneByEmailIgnoreCase(userDTO.getEmail()).ifPresent(existingUser -> {
            boolean removed = removeNonActivatedUser(existingUser);
            if (!removed) {
                throw new EmailAlreadyUsedException();
            }
        });
        User newUser = new User();
        String encryptedPassword = passwordEncoder.encode(password);
        newUser.setLogin(userDTO.getLogin().toLowerCase());
        // new user gets initially a generated password
        newUser.setPassword(encryptedPassword);
        newUser.setFirstName(userDTO.getFirstName());
        newUser.setLastName(userDTO.getLastName());
        if (userDTO.getEmail() != null) {
            newUser.setEmail(userDTO.getEmail().toLowerCase());
        }
        newUser.setImageUrl(userDTO.getImageUrl());
        newUser.setLangKey(userDTO.getLangKey());
        // new user is not active
        newUser.setActivated(false);
        // new user gets registration key
        newUser.setActivationKey(RandomUtil.generateActivationKey());
        // A self-registering caller must never choose their own profil/authorities: whatever
        // userDTO.getProfil()/getAuthorities() might contain (e.g. an attempt to self-grant
        // ROLE_ADMIN) is ignored, and the default profil is force-assigned instead.
        Profil profilParDefaut = profilRepository
            .findOneWithAuthoritiesByNom(ProfilRepository.PROFIL_PAR_DEFAUT)
            .orElseThrow(() ->
                new IllegalStateException("Le profil par defaut '" + ProfilRepository.PROFIL_PAR_DEFAUT + "' est introuvable")
            );
        newUser.setProfil(profilParDefaut);
        newUser.setAuthorities(new HashSet<>(profilParDefaut.getAuthorities()));
        userRepository.save(newUser);
        this.clearUserCaches(newUser);
        LOG.info("Compte {} cree par inscription, en attente d'activation", newUser.getLogin());
        return newUser;
    }

    private boolean removeNonActivatedUser(User existingUser) {
        if (existingUser.isActivated()) {
            return false;
        }
        userRepository.delete(existingUser);
        userRepository.flush();
        this.clearUserCaches(existingUser);
        return true;
    }

    public User createUser(AdminUserDTO userDTO) {
        User user = new User();
        user.setLogin(userDTO.getLogin().toLowerCase());
        user.setFirstName(userDTO.getFirstName());
        user.setLastName(userDTO.getLastName());
        // Une adresse vide est enregistree comme absente : deux chaines vides se ressemblent
        // au regard de la contrainte d'unicite, deux absences ne se comparent pas.
        user.setEmail(courrielNormalise(userDTO.getEmail()));
        user.setImageUrl(userDTO.getImageUrl());
        user.setSignature(userDTO.getSignature());
        user.setSignatureContentType(userDTO.getSignatureContentType());
        if (userDTO.getLangKey() == null) {
            user.setLangKey(Constants.DEFAULT_LANGUAGE); // default language
        } else {
            user.setLangKey(userDTO.getLangKey());
        }
        if (StringUtils.isNotBlank(userDTO.getPassword())) {
            // An admin set an initial password directly: skip the reset-key/email flow and require
            // the user to change it on their first login.
            user.setPassword(passwordEncoder.encode(userDTO.getPassword()));
            user.setMustChangePassword(true);
        } else {
            user.setPassword(passwordEncoder.encode(RandomUtil.generatePassword()));
            user.setResetKey(RandomUtil.generateResetKey());
            user.setResetDate(Instant.now());
        }
        user.setActivated(true);
        Profil profil = resolveProfilOrThrow(userDTO);
        user.setProfil(profil);
        user.setAgent(resoudreAgent(userDTO, null));
        user.setRegion(resoudreRegion(userDTO, profil, user.getAgent()));
        Set<String> nouvellesAutorites = profil.getAuthorities().stream().map(Authority::getName).collect(Collectors.toSet());
        user.setAuthorities(new HashSet<>(profil.getAuthorities()));
        userRepository.save(user);
        this.clearUserCaches(user);
        LOG.info("Compte {} cree avec le profil {}", user.getLogin(), profil.getNom());
        return user;
    }

    /**
     * Resolves the profil an admin selected when creating or updating a user, throwing a clean 400
     * if none was given or it does not exist - a profil is mandatory for every user.
     */
    private Profil resolveProfilOrThrow(AdminUserDTO userDTO) {
        if (userDTO.getProfil() == null || userDTO.getProfil().getId() == null) {
            throw new BadRequestAlertException("Le profil est obligatoire", "userManagement", "profil.obligatoire");
        }
        return profilRepository
            .findOneWithAuthoritiesById(userDTO.getProfil().getId())
            .orElseThrow(() -> new BadRequestAlertException("Profil introuvable", "userManagement", "profil.introuvable"));
    }

    /**
     * L'agent dont ce compte est l'acces personnel, s'il en est un.
     *
     * <p>Facultatif : un compte sans agent est celui du personnel administratif, qui instruit les
     * dossiers des autres. Le rattachement est verifie plutot que pris au mot : un identifiant
     * inexistant poserait un espace personnel qui ne montrerait jamais rien, sans que rien ne
     * l'explique.
     *
     * <p>Unique : un agent n'a qu'un acces. Deux comptes pour la meme personne rendraient son
     * historique illisible, et l'on ne saurait plus lequel a agi.
     *
     * @param userDTO le compte tel que l'administration l'a saisi.
     * @param compteCourant l'identifiant du compte modifie, ou {@code null} a la creation.
     */
    private Agent resoudreAgent(AdminUserDTO userDTO, Long compteCourant) {
        if (userDTO.getAgent() == null || userDTO.getAgent().getId() == null) {
            return null;
        }
        Long agentId = userDTO.getAgent().getId();
        Agent agent = agentRepository
            .findById(agentId)
            .orElseThrow(() -> new BadRequestAlertException("Agent introuvable", "userManagement", "agent.introuvable"));
        userRepository
            .findOneByAgentId(agentId)
            .filter(deja -> !deja.getId().equals(compteCourant))
            .ifPresent(deja -> {
                throw new BadRequestAlertException(
                    "Cet agent a deja un acces : le compte " + deja.getLogin(),
                    "userManagement",
                    "agent.dejarattache"
                );
            });
        return agent;
    }

    /**
     * La region du compte, qui borne ce qu'il voit.
     *
     * <p>Un compte rattache a un agent prend la region de la direction de l'agent : la saisir a
     * la main permettrait de les faire diverger, et l'agent verrait alors un perimetre qui n'est
     * pas le sien. Ce n'est que si l'agent n'a pas de direction qu'on retombe sur la saisie.
     *
     * <p>Obligatoire pour tous les comptes, sauf ceux dont le profil porte l'administration :
     * leur portee est nationale. Un compte sans region ne verrait aucun dossier, sans que rien ne
     * le lui explique - mieux vaut le refuser a la saisie.
     */
    private Region resoudreRegion(AdminUserDTO userDTO, Profil profil, Agent agent) {
        if (agent != null && agent.getDirection() != null && agent.getDirection().getRegion() != null) {
            return agent.getDirection().getRegion();
        }
        Region choisie = null;
        if (userDTO.getRegion() != null && userDTO.getRegion().getId() != null) {
            choisie = regionRepository
                .findById(userDTO.getRegion().getId())
                .orElseThrow(() -> new BadRequestAlertException("Region introuvable", "userManagement", "region.introuvable"));
        }
        boolean estAdministrateur = profil
            .getAuthorities()
            .stream()
            .anyMatch(a -> AuthoritiesConstants.ADMIN.equals(a.getName()));
        if (choisie == null && !estAdministrateur) {
            throw new BadRequestAlertException("La region est obligatoire", "userManagement", "region.obligatoire");
        }
        return choisie;
    }

    /**
     * Update all information for a specific user, and return the modified user.
     *
     * @param userDTO user to update.
     * @return updated user.
     */
    public Optional<AdminUserDTO> updateUser(AdminUserDTO userDTO) {
        return Optional.of(userRepository.findById(userDTO.getId()))
            .filter(Optional::isPresent)
            .map(Optional::get)
            .map(user -> {
                this.clearUserCaches(user);
                user.setLogin(userDTO.getLogin().toLowerCase());
                user.setFirstName(userDTO.getFirstName());
                user.setLastName(userDTO.getLastName());
                if (userDTO.getEmail() != null) {
                    user.setEmail(userDTO.getEmail().toLowerCase());
                }
                user.setImageUrl(userDTO.getImageUrl());
                user.setSignature(userDTO.getSignature());
                user.setSignatureContentType(userDTO.getSignatureContentType());
                user.setActivated(userDTO.isActivated());
                user.setLangKey(userDTO.getLangKey());
                Profil profil = resolveProfilOrThrow(userDTO);
                String ancienProfil = user.getProfil() == null ? "aucun" : user.getProfil().getNom();
                user.setProfil(profil);
                user.setAgent(resoudreAgent(userDTO, user.getId()));
                user.setRegion(resoudreRegion(userDTO, profil, user.getAgent()));
                Set<Authority> managedAuthorities = user.getAuthorities();
                managedAuthorities.clear();
                managedAuthorities.addAll(profil.getAuthorities());
                userRepository.save(user);
                this.clearUserCaches(user);
                LOG.info(
                    "Compte {} modifie : profil {} (avant : {}), {}",
                    user.getLogin(),
                    profil.getNom(),
                    ancienProfil,
                    user.isActivated() ? "ouvert" : "ferme"
                );
                return user;
            })
            .map(AdminUserDTO::new);
    }

    /**
     * Donne un mot de passe provisoire a un compte, et exige son changement a la connexion.
     *
     * <p>Le mot de passe est rendu en clair a l'appelant, une seule fois : il n'est stocke nulle
     * part sous cette forme, et personne ne pourra le relire. C'est a l'administrateur de le
     * remettre a l'interesse.
     *
     * <p>Le drapeau {@code mustChangePassword} est pose : sans lui, un mot de passe connu de
     * deux personnes resterait valable indefiniment, et l'on ne saurait plus qui a agi sous ce
     * compte. {@code MustChangePasswordFilter} bloque tout le reste de l'application tant que le
     * changement n'est pas fait.
     *
     * @param login le compte a depanner.
     * @return le mot de passe provisoire, en clair.
     */
    @Transactional
    public String reinitialiserMotDePasse(String login) {
        User user = userRepository
            .findOneByLogin(login.toLowerCase())
            .orElseThrow(() -> new BadRequestAlertException("Ce compte n'existe pas", "userManagement", "idnotfound"));
        String provisoire = RandomUtil.generatePassword();
        user.setPassword(passwordEncoder.encode(provisoire));
        user.setMustChangePassword(true);
        // Une demande de reinitialisation en cours n'a plus d'objet : la laisser ouverte
        // permettrait de revenir sur ce que l'administration vient de decider.
        user.setResetKey(null);
        user.setResetDate(null);
        userRepository.save(user);
        this.clearUserCaches(user);
        LOG.info("Mot de passe reinitialise pour le compte {}", login);
        return provisoire;
    }

    /**
     * Ouvre ou ferme un compte.
     *
     * <p>Fermer un compte ne le supprime pas : les dossiers qu'il a instruits gardent leur
     * auteur, et l'historique reste lisible. C'est la difference avec la suppression, qui
     * n'existe que pour un compte cree par erreur.
     *
     * @param login le compte vise.
     * @param actif vrai pour ouvrir l'acces, faux pour le fermer.
     * @return le compte mis a jour.
     */
    @Transactional
    public AdminUserDTO changerActivation(String login, boolean actif) {
        // Un administrateur qui se ferme son propre compte se met dehors, et personne d'autre ne
        // peut forcement le rouvrir : le geste est refuse plutot que regrette.
        if (
            !actif &&
            SecurityUtils.getCurrentUserLogin()
                .filter(courant -> courant.equalsIgnoreCase(login))
                .isPresent()
        ) {
            throw new BadRequestAlertException("Vous ne pouvez pas fermer votre propre compte", "userManagement", "activation.soi-meme");
        }
        User user = userRepository
            .findOneByLogin(login.toLowerCase())
            .orElseThrow(() -> new BadRequestAlertException("Ce compte n'existe pas", "userManagement", "idnotfound"));
        user.setActivated(actif);
        userRepository.save(user);
        this.clearUserCaches(user);
        LOG.info("Compte {} {}", login, actif ? "ouvert" : "ferme");
        return new AdminUserDTO(user);
    }

    /** L'adresse en minuscules, ou {@code null} si elle est absente ou vide. */
    private static String courrielNormalise(String courriel) {
        return courriel == null || courriel.isBlank() ? null : courriel.toLowerCase();
    }

    public void deleteUser(String login) {
        userRepository.findOneByLogin(login).ifPresent(user -> {
            userRepository.delete(user);
            this.clearUserCaches(user);
            LOG.info("Compte {} supprime", user.getLogin());
        });
    }

    /**
     * Update basic information (first name, last name, email, language) for the current user.
     *
     * @param firstName first name of user.
     * @param lastName  last name of user.
     * @param email     email id of user.
     * @param langKey   language key.
     * @param imageUrl  image URL of user.
     */
    public void updateUser(String firstName, String lastName, String email, String langKey, String imageUrl) {
        SecurityUtils.getCurrentUserLogin()
            .flatMap(userRepository::findOneByLogin)
            .ifPresent(user -> {
                user.setFirstName(firstName);
                user.setLastName(lastName);
                if (email != null) {
                    user.setEmail(email.toLowerCase());
                }
                user.setLangKey(langKey);
                user.setImageUrl(imageUrl);
                userRepository.save(user);
                this.clearUserCaches(user);
                LOG.info("Informations personnelles du compte {} modifiees", user.getLogin());
            });
    }

    @Transactional
    public void changePassword(String currentClearTextPassword, String newPassword) {
        SecurityUtils.getCurrentUserLogin()
            .flatMap(userRepository::findOneByLogin)
            .ifPresent(user -> {
                String currentEncryptedPassword = user.getPassword();
                if (!passwordEncoder.matches(currentClearTextPassword, currentEncryptedPassword)) {
                    throw new InvalidPasswordException();
                }
                String encryptedPassword = passwordEncoder.encode(newPassword);
                user.setPassword(encryptedPassword);
                user.setMustChangePassword(false);
                this.clearUserCaches(user);
                LOG.info("Mot de passe du compte {} change par son titulaire", user.getLogin());
            });
    }

    @Transactional(readOnly = true)
    public Page<AdminUserDTO> getAllManagedUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(AdminUserDTO::new);
    }

    /** Les comptes repondant a la recherche, ou tous si elle est vide. */
    @Transactional(readOnly = true)
    public Page<AdminUserDTO> rechercherComptes(String recherche, Pageable pageable) {
        if (recherche == null || recherche.isBlank()) {
            return getAllManagedUsers(pageable);
        }
        String fragment = recherche.trim();
        return userRepository
            .findAllByLoginContainingIgnoreCaseOrFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
                fragment,
                fragment,
                fragment,
                pageable
            )
            .map(AdminUserDTO::new);
    }

    @Transactional(readOnly = true)
    public Page<UserDTO> getAllPublicUsers(Pageable pageable) {
        return userRepository.findAllByIdNotNullAndActivatedIsTrue(pageable).map(UserDTO::new);
    }

    @Transactional(readOnly = true)
    public Optional<User> getUserWithAuthoritiesByLogin(String login) {
        return userRepository.findOneWithAuthoritiesByLogin(login);
    }

    @Transactional(readOnly = true)
    public Optional<User> getUserWithAuthorities() {
        return SecurityUtils.getCurrentUserLogin().flatMap(userRepository::findOneWithAuthoritiesByLogin);
    }

    /**
     * Not activated users should be automatically deleted after 3 days.
     * <p>
     * This is scheduled to get fired every day, at 01:00 (am).
     */
    @Scheduled(cron = "0 0 1 * * ?")
    public void removeNotActivatedUsers() {
        userRepository
            .findAllByActivatedIsFalseAndActivationKeyIsNotNullAndCreatedDateBefore(Instant.now().minus(3, ChronoUnit.DAYS))
            .forEach(user -> {
                LOG.debug("Deleting not activated user {}", user.getLogin());
                userRepository.delete(user);
                this.clearUserCaches(user);
            });
    }

    /**
     * Gets a list of all the authorities.
     * @return a list of all the authorities.
     */
    @Transactional(readOnly = true)
    public List<String> getAuthorities() {
        return authorityRepository.findAll().stream().map(Authority::getName).toList();
    }

    private void clearUserCaches(User user) {
        CacheComptes.purger(cacheManager, user);
    }
}
