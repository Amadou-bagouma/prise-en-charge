package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.*; // for static metamodels
import com.mycompany.myapp.domain.HistoriqueAction;
import com.mycompany.myapp.repository.HistoriqueActionRepository;
import com.mycompany.myapp.service.criteria.HistoriqueActionCriteria;
import com.mycompany.myapp.service.dto.HistoriqueActionDTO;
import com.mycompany.myapp.service.mapper.HistoriqueActionMapper;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.jhipster.service.QueryService;

/**
 * Service for executing complex queries for {@link HistoriqueAction} entities in the database.
 * The main input is a {@link HistoriqueActionCriteria} which gets converted to {@link Specification},
 * in a way that all the filters must apply.
 * It returns a {@link Page} of {@link HistoriqueActionDTO} which fulfills the criteria.
 */
@Service
@Transactional(readOnly = true)
public class HistoriqueActionQueryService extends QueryService<HistoriqueAction> {

    private static final Logger LOG = LoggerFactory.getLogger(HistoriqueActionQueryService.class);

    private final HistoriqueActionRepository historiqueActionRepository;

    private final HistoriqueActionMapper historiqueActionMapper;

    public HistoriqueActionQueryService(
        HistoriqueActionRepository historiqueActionRepository,
        HistoriqueActionMapper historiqueActionMapper
    ) {
        this.historiqueActionRepository = historiqueActionRepository;
        this.historiqueActionMapper = historiqueActionMapper;
    }

    /**
     * Return a {@link Page} of {@link HistoriqueActionDTO} which matches the criteria from the database.
     * @param criteria The object which holds all the filters, which the entities should match.
     * @param page The page, which should be returned.
     * @return the matching entities.
     */
    @Transactional(readOnly = true)
    public Page<HistoriqueActionDTO> findByCriteria(HistoriqueActionCriteria criteria, Pageable page) {
        LOG.debug("find by criteria : {}, page: {}", criteria, page);
        final Specification<HistoriqueAction> specification = createSpecification(criteria);
        return historiqueActionRepository.findAll(specification, page).map(historiqueActionMapper::toDto);
    }

    /**
     * Return the number of matching entities in the database.
     * @param criteria The object which holds all the filters, which the entities should match.
     * @return the number of matching entities.
     */
    @Transactional(readOnly = true)
    public long countByCriteria(HistoriqueActionCriteria criteria) {
        LOG.debug("count by criteria : {}", criteria);
        final Specification<HistoriqueAction> specification = createSpecification(criteria);
        return historiqueActionRepository.count(specification);
    }

    /**
     * Function to convert {@link HistoriqueActionCriteria} to a {@link Specification}
     * @param criteria The object which holds all the filters, which the entities should match.
     * @return the matching {@link Specification} of the entity.
     */
    protected Specification<HistoriqueAction> createSpecification(HistoriqueActionCriteria criteria) {
        Specification<HistoriqueAction> specification = Specification.unrestricted();
        specification = specification.and((root, query, builder) -> {
            if (Long.class != query.getResultType()) {
                root.fetch(HistoriqueAction_.demande, JoinType.LEFT);
                root.fetch(HistoriqueAction_.utilisateur, JoinType.LEFT);
            }
            return null;
        });
        if (criteria != null) {
            // This has to be called first, because the distinct method returns null
            specification = specification.and(
                Specification.allOf(
                    Boolean.TRUE.equals(criteria.getDistinct()) ? distinct(criteria.getDistinct()) : Specification.unrestricted(),
                    buildRangeSpecification(criteria.getId(), HistoriqueAction_.id),
                    buildStringSpecification(criteria.getAction(), HistoriqueAction_.action),
                    buildStringSpecification(criteria.getCibleType(), HistoriqueAction_.cibleType),
                    buildRangeSpecification(criteria.getCibleId(), HistoriqueAction_.cibleId),
                    buildStringSpecification(criteria.getDescription(), HistoriqueAction_.description),
                    buildRangeSpecification(criteria.getDateAction(), HistoriqueAction_.dateAction),
                    buildSpecification(criteria.getDemandeId(), root ->
                        root.join(HistoriqueAction_.demande, JoinType.LEFT).get(DemandePriseEnCharge_.id)
                    ),
                    buildSpecification(criteria.getUtilisateurId(), root ->
                        root.join(HistoriqueAction_.utilisateur, JoinType.LEFT).get(User_.id)
                    )
                )
            );
            if (criteria.getRegionId() != null && criteria.getRegionId().getEquals() != null) {
                specification = specification.and(dansLaRegion(criteria.getRegionId().getEquals()));
            }
        }
        return specification;
    }

    /**
     * Les actions qui relevent d'une region : celles d'un dossier dont l'agent y releve, et celles
     * qui visent directement un agent ou un ayant droit de cette region.
     *
     * <p>Les actions qui ne visent ni dossier ni beneficiaire - comptes, profils, referentiels -
     * relevent de l'administration et n'apparaissent donc qu'a elle.
     */
    private static Specification<HistoriqueAction> dansLaRegion(Long regionId) {
        return (root, query, builder) -> {
            Path<Long> regionDuDossier = root
                .join(HistoriqueAction_.demande, JoinType.LEFT)
                .join(DemandePriseEnCharge_.agent, JoinType.LEFT)
                .join(Agent_.direction, JoinType.LEFT)
                .join(Direction_.region, JoinType.LEFT)
                .get(Region_.id);

            Subquery<Long> agents = query.subquery(Long.class);
            Root<Agent> agent = agents.from(Agent.class);
            agents
                .select(agent.get(Agent_.id))
                .where(builder.equal(agent.join(Agent_.direction).join(Direction_.region).get(Region_.id), regionId));

            Subquery<Long> ayantsDroit = query.subquery(Long.class);
            Root<AyantDroit> ayantDroit = ayantsDroit.from(AyantDroit.class);
            ayantsDroit
                .select(ayantDroit.get(AyantDroit_.id))
                .where(
                    builder.equal(
                        ayantDroit.join(AyantDroit_.agent).join(Agent_.direction).join(Direction_.region).get(Region_.id),
                        regionId
                    )
                );

            return builder.or(
                builder.equal(regionDuDossier, regionId),
                builder.and(
                    builder.equal(root.get(HistoriqueAction_.cibleType), JournalActions.CIBLE_AGENT),
                    root.get(HistoriqueAction_.cibleId).in(agents)
                ),
                builder.and(
                    builder.equal(root.get(HistoriqueAction_.cibleType), JournalActions.CIBLE_AYANT_DROIT),
                    root.get(HistoriqueAction_.cibleId).in(ayantsDroit)
                )
            );
        };
    }
}
