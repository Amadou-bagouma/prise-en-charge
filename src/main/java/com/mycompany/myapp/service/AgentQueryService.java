package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.*; // for static metamodels
import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.repository.AgentRepository;
import com.mycompany.myapp.service.criteria.AgentCriteria;
import com.mycompany.myapp.service.dto.AgentDTO;
import com.mycompany.myapp.service.mapper.AgentMapper;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.jhipster.service.QueryService;
import tech.jhipster.service.filter.BooleanFilter;

/**
 * Service for executing complex queries for {@link Agent} entities in the database.
 * The main input is a {@link AgentCriteria} which gets converted to {@link Specification},
 * in a way that all the filters must apply.
 * It returns a {@link Page} of {@link AgentDTO} which fulfills the criteria.
 */
@Service
@Transactional(readOnly = true)
public class AgentQueryService extends QueryService<Agent> {

    private static final Logger LOG = LoggerFactory.getLogger(AgentQueryService.class);

    private final AgentRepository agentRepository;

    private final AgentMapper agentMapper;

    public AgentQueryService(AgentRepository agentRepository, AgentMapper agentMapper) {
        this.agentRepository = agentRepository;
        this.agentMapper = agentMapper;
    }

    /**
     * Return a {@link Page} of {@link AgentDTO} which matches the criteria from the database.
     * @param criteria The object which holds all the filters, which the entities should match.
     * @param page The page, which should be returned.
     * @return the matching entities.
     */
    @Transactional(readOnly = true)
    public Page<AgentDTO> findByCriteria(AgentCriteria criteria, Pageable page) {
        return findByCriteria(criteria, page, null, false);
    }

    @Transactional(readOnly = true)
    public Page<AgentDTO> findByCriteria(AgentCriteria criteria, Pageable page, String motCle, boolean sansPhoto) {
        LOG.debug("find by criteria : {}, page: {}", criteria, page);
        final Specification<Agent> specification = createSpecification(criteria).and(specificationMotCle(motCle));
        return agentRepository
            .findAll(specification, page)
            .map(agent -> sansPhoto ? agentMapper.toDtoSansPhoto(agent) : agentMapper.toDto(agent));
    }

    /**
     * Return the number of matching entities in the database.
     * @param criteria The object which holds all the filters, which the entities should match.
     * @return the number of matching entities.
     */
    @Transactional(readOnly = true)
    public long countByCriteria(AgentCriteria criteria) {
        return countByCriteria(criteria, null);
    }

    @Transactional(readOnly = true)
    public long countByCriteria(AgentCriteria criteria, String motCle) {
        LOG.debug("count by criteria : {}", criteria);
        final Specification<Agent> specification = createSpecification(criteria).and(specificationMotCle(motCle));
        return agentRepository.count(specification);
    }

    private Specification<Agent> specificationMotCle(String motCle) {
        if (motCle == null || motCle.isBlank()) return Specification.unrestricted();
        String motif = "%" + motCle.trim().toLowerCase() + "%";
        return (root, query, builder) ->
            builder.or(
                builder.like(builder.lower(root.get(Agent_.nom)), motif),
                builder.like(builder.lower(root.get(Agent_.prenom)), motif),
                builder.like(builder.lower(root.get(Agent_.matricule)), motif)
            );
    }

    /** Les agents nes un 1er janvier pour lesquels on n'a pas dit si la date est exacte ; faux : tous les autres. */
    private static Specification<Agent> naissanceAPreciser(BooleanFilter filtre) {
        if (filtre == null || filtre.getEquals() == null) {
            return Specification.unrestricted();
        }
        return (root, query, builder) -> {
            HibernateCriteriaBuilder dates = (HibernateCriteriaBuilder) builder;
            Predicate aPreciser = builder.and(
                builder.isNotNull(root.get(Agent_.dateNaissance)),
                builder.equal(dates.month(root.get(Agent_.dateNaissance)), 1),
                builder.equal(dates.day(root.get(Agent_.dateNaissance)), 1),
                builder.isNull(root.get(Agent_.neVers))
            );
            return filtre.getEquals() ? aPreciser : builder.or(builder.isNull(root.get(Agent_.dateNaissance)), builder.not(aPreciser));
        };
    }

    /**
     * Function to convert {@link AgentCriteria} to a {@link Specification}
     * @param criteria The object which holds all the filters, which the entities should match.
     * @return the matching {@link Specification} of the entity.
     */
    protected Specification<Agent> createSpecification(AgentCriteria criteria) {
        Specification<Agent> specification = Specification.unrestricted();
        specification = specification.and((root, query, builder) -> {
            if (Long.class != query.getResultType()) {
                root.fetch(Agent_.direction, JoinType.LEFT);
                root.fetch(Agent_.gestion, JoinType.LEFT);
            }
            return null;
        });
        if (criteria != null) {
            // This has to be called first, because the distinct method returns null
            specification = specification.and(
                Specification.allOf(
                    Boolean.TRUE.equals(criteria.getDistinct()) ? distinct(criteria.getDistinct()) : Specification.unrestricted(),
                    buildRangeSpecification(criteria.getId(), Agent_.id),
                    buildSpecification(criteria.getStatut(), Agent_.statut),
                    buildStringSpecification(criteria.getMatricule(), Agent_.matricule),
                    buildStringSpecification(criteria.getNom(), Agent_.nom),
                    buildStringSpecification(criteria.getPrenom(), Agent_.prenom),
                    buildRangeSpecification(criteria.getDateNaissance(), Agent_.dateNaissance),
                    buildStringSpecification(criteria.getTelephone(), Agent_.telephone),
                    buildSpecification(criteria.getDetache(), Agent_.detache),
                    buildSpecification(criteria.getNeVers(), Agent_.neVers),
                    naissanceAPreciser(criteria.getNaissanceAPreciser()),
                    buildSpecification(criteria.getFonctionId(), root -> root.join(Agent_.fonction, JoinType.LEFT).get(Fonction_.id)),
                    buildSpecification(criteria.getDirectionId(), root -> root.join(Agent_.direction, JoinType.LEFT).get(Direction_.id)),
                    buildSpecification(criteria.getGestionId(), root -> root.join(Agent_.gestion, JoinType.LEFT).get(Gestion_.id)),
                    buildSpecification(criteria.getRegionId(), root ->
                        root.join(Agent_.direction, JoinType.LEFT).join(Direction_.region, JoinType.LEFT).get(Region_.id)
                    )
                )
            );
        }
        return specification;
    }
}
