package com.mycompany.myapp.service.impl;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.enumeration.StatutAgent;
import com.mycompany.myapp.domain.enumeration.StatutValidationAgent;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.repository.AyantDroitRepository;
import com.mycompany.myapp.service.AgentService;
import com.mycompany.myapp.service.JournalActions;
import com.mycompany.myapp.service.RepercussionStatutAyantDroit;
import com.mycompany.myapp.service.dto.AgentDTO;
import com.mycompany.myapp.service.mapper.AgentMapper;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.mycompany.myapp.domain.Agent}.
 */
@Service
@Transactional
public class AgentServiceImpl implements AgentService {

    private static final Logger LOG = LoggerFactory.getLogger(AgentServiceImpl.class);

    private final AgentRepository agentRepository;

    private static final String ENTITY_NAME = "agent";

    private final AgentMapper agentMapper;

    private final AyantDroitRepository ayantDroitRepository;

    private final RepercussionStatutAyantDroit repercussion;

    private final JournalActions journal;

    public AgentServiceImpl(
        AgentRepository agentRepository,
        AgentMapper agentMapper,
        AyantDroitRepository ayantDroitRepository,
        RepercussionStatutAyantDroit repercussion,
        JournalActions journal
    ) {
        this.agentRepository = agentRepository;
        this.agentMapper = agentMapper;
        this.ayantDroitRepository = ayantDroitRepository;
        this.repercussion = repercussion;
        this.journal = journal;
    }

    @Override
    public AgentDTO changerStatut(Long id, String statut, String motif) {
        Agent agent = agentRepository
            .findById(id)
            .orElseThrow(() -> new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound"));
        StatutAgent nouveau = lireStatut(statut);
        exigerMotif(nouveau, motif);
        StatutAgent ancien = agent.getStatut();

        agent.setStatut(nouveau);
        agent.setDateStatut(Instant.now());
        agent.setMotifStatut(motif == null || motif.isBlank() ? null : motif.trim());
        agent = agentRepository.save(agent);

        // La couverture des ayants droit derive de celle de l'agent : elle suit, dans les deux
        // sens. Les entites sont gerees par la transaction courante, la sauvegarde explicite
        // rend seulement l'intention lisible.
        List<AyantDroit> ayantsDroit = ayantDroitRepository.findByAgentId(id);
        int repercutes = repercussion.appliquer(ayantsDroit, nouveau, agent.getMotifStatut());
        if (repercutes > 0) {
            ayantDroitRepository.saveAll(ayantsDroit);
        }

        journal.surBeneficiaire(
            JournalActions.CIBLE_AGENT,
            id,
            "CHANGEMENT_STATUT",
            "Situation portee de %s a %s. Motif : %s.%s".formatted(
                ancien,
                nouveau,
                agent.getMotifStatut() == null ? "non precise" : agent.getMotifStatut(),
                repercutes > 0 ? " Repercute sur %d ayant(s) droit.".formatted(repercutes) : ""
            )
        );

        LOG.debug("Statut de l'agent {} porte a {} ({} ayant(s) droit rattache(s))", id, nouveau, ayantsDroit.size());
        return agentMapper.toDto(agent);
    }

    /** Recopie la situation persistee sur l'entite reconstruite a partir du DTO. */
    private void reporterSituation(Agent depuis, Agent vers) {
        vers.setStatut(depuis.getStatut());
        vers.setDateStatut(depuis.getDateStatut());
        vers.setMotifStatut(depuis.getMotifStatut());
        vers.setStatutValidation(depuis.getStatutValidation());
        vers.setDateValidation(depuis.getDateValidation());
    }

    @Override
    public AgentDTO valider(Long id) {
        Agent agent = agentRepository
            .findById(id)
            .orElseThrow(() -> new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound"));
        if (agent.getStatutValidation() == StatutValidationAgent.VALIDE) {
            throw new BadRequestAlertException("Le dossier de cet agent est deja valide", ENTITY_NAME, "validation.dejafaite");
        }
        agent.setStatutValidation(StatutValidationAgent.VALIDE);
        agent.setDateValidation(Instant.now());
        journal.surBeneficiaire(JournalActions.CIBLE_AGENT, id, "VALIDATION_AGENT", "Dossier de l'agent verifie et valide.");
        return agentMapper.toDto(agentRepository.save(agent));
    }

    /** Un libelle inconnu est refuse avec la liste des valeurs admises, pas par une 500. */
    private StatutAgent lireStatut(String statut) {
        try {
            return StatutAgent.valueOf(statut.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestAlertException(
                "Statut inconnu. Valeurs admises : " +
                    Arrays.stream(StatutAgent.values()).map(Enum::name).collect(Collectors.joining(", ")),
                ENTITY_NAME,
                "statut.inconnu"
            );
        }
    }

    /**
     * Le motif est exige des que l'on retire le droit.
     *
     * <p>Le rendre facultatif reviendrait a produire des dossiers fermes sans raison consultable :
     * l'agent au guichet ne pourrait ni expliquer, ni contester.
     */
    private void exigerMotif(StatutAgent statut, String motif) {
        if (statut != StatutAgent.ACTIF && (motif == null || motif.isBlank())) {
            throw new BadRequestAlertException("Un motif est obligatoire pour retirer un agent de l'activite", ENTITY_NAME, "motif.requis");
        }
    }

    @Override
    public AgentDTO save(AgentDTO agentDTO) {
        LOG.debug("Request to save Agent : {}", agentDTO);
        Agent agent = agentMapper.toEntity(agentDTO);
        agent.setStatut(StatutAgent.ACTIF);
        agent.setStatutValidation(StatutValidationAgent.EN_SAISIE);
        agent.setDateValidation(null);
        agent = agentRepository.save(agent);
        completer(agent, false);
        return agentMapper.toDto(agent);
    }

    @Override
    public AgentDTO update(AgentDTO agentDTO) {
        LOG.debug("Request to update Agent : {}", agentDTO);
        Agent agent = agentMapper.toEntity(agentDTO);
        // La situation ne passe que par changerStatut() : sinon le formulaire de modification
        // permettrait de radier un agent sans motif et sans repercussion sur ses ayants droit.
        Optional<Agent> existant = agentRepository.findById(agentDTO.getId());
        existant.ifPresent(connu -> reporterSituation(connu, agent));
        boolean etaitDetache = existant.map(Agent::isDetache).orElse(false);
        if (agentDTO.getDetache() == null) {
            // Un appelant qui ignore le detachement ne doit pas l'effacer : l'agent serait mis a la retraite.
            agent.setDetache(etaitDetache);
            agent.setOrganismeOrigine(existant.map(Agent::getOrganismeOrigine).orElse(null));
        }
        Agent enregistre = agentRepository.save(agent);
        completer(enregistre, etaitDetache);
        return agentMapper.toDto(enregistre);
    }

    /** « Ne vers » ne qualifie qu'une date au 1er janvier : une date corrigee le rend sans objet. */
    private static void reglerNeVers(Agent agent) {
        LocalDate naissance = agent.getDateNaissance();
        if (naissance == null || naissance.getDayOfYear() != 1) {
            agent.setNeVers(null);
        }
    }

    /**
     * Remet la fiche d'accord avec elle-meme. L'organisme d'origine n'a de sens que pour un detache, et le
     * passage de l'un a l'autre laisse une trace.
     */
    private void completer(Agent agent, boolean etaitDetache) {
        reglerNeVers(agent);
        if (!agent.isDetache()) {
            agent.setOrganismeOrigine(null);
        }
        if (agent.isDetache() == etaitDetache) {
            return;
        }
        String origine =
            agent.getOrganismeOrigine() == null || agent.getOrganismeOrigine().isBlank()
                ? ""
                : " (organisme d'origine : " + agent.getOrganismeOrigine() + ")";
        journal.surBeneficiaire(
            JournalActions.CIBLE_AGENT,
            agent.getId(),
            "DETACHEMENT_CNSS",
            agent.isDetache()
                ? "Defini comme detache a la CNSS" + origine + " : la fin de droit pour retraite ne s'applique pas."
                : "N'est plus detache a la CNSS : la fin de droit pour retraite s'applique de nouveau."
        );
    }

    @Override
    public Optional<AgentDTO> partialUpdate(AgentDTO agentDTO) {
        LOG.debug("Request to partially update Agent : {}", agentDTO);

        return agentRepository
            .findById(agentDTO.getId())
            .map(existingAgent -> {
                // Meme regle que update() : la situation ne se change que par changerStatut().
                StatutAgent statutPersiste = existingAgent.getStatut();
                Instant datePersistee = existingAgent.getDateStatut();
                String motifPersiste = existingAgent.getMotifStatut();
                StatutValidationAgent validationPersistee = existingAgent.getStatutValidation();
                Instant dateValidationPersistee = existingAgent.getDateValidation();
                boolean etaitDetache = existingAgent.isDetache();
                agentMapper.partialUpdate(existingAgent, agentDTO);
                existingAgent.setStatut(statutPersiste);
                existingAgent.setDateStatut(datePersistee);
                existingAgent.setMotifStatut(motifPersiste);
                existingAgent.setStatutValidation(validationPersistee);
                existingAgent.setDateValidation(dateValidationPersistee);
                completer(existingAgent, etaitDetache);

                return existingAgent;
            })
            .map(agentRepository::save)
            .map(agentMapper::toDto);
    }

    public Page<AgentDTO> findAllWithEagerRelationships(Pageable pageable) {
        return agentRepository.findAllWithEagerRelationships(pageable).map(agentMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AgentDTO> findOne(Long id) {
        LOG.debug("Request to get Agent : {}", id);
        return agentRepository.findOneWithEagerRelationships(id).map(agentMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete Agent : {}", id);
        agentRepository.findById(id).ifPresent(agent -> {
            if (agent.getStatutValidation() == StatutValidationAgent.VALIDE) {
                throw new BadRequestAlertException(
                    "Un agent valide ne peut plus etre supprime",
                    ENTITY_NAME,
                    "validation.supprime.interdite"
                );
            }
            agentRepository.deleteById(id);
        });
    }

    @Override
    public Optional<Agent> findByMatricule(String matricule) {
        LOG.debug("Request to get Agent by matricule : {}", matricule);
        return this.agentRepository.findByMatricule(matricule);
    }
}
