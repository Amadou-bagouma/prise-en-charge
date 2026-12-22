package com.mycompany.myapp.service.impl;

import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.PieceJustificative;
import com.mycompany.myapp.domain.enumeration.StatutDemande;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.PieceJustificativeRepository;
import com.mycompany.myapp.service.Parametres;
import com.mycompany.myapp.service.PieceJustificativeService;
import com.mycompany.myapp.service.dto.PieceJustificativeDTO;
import com.mycompany.myapp.service.mapper.PieceJustificativeMapper;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.mycompany.myapp.domain.PieceJustificative}.
 */
@Service
@Transactional
public class PieceJustificativeServiceImpl implements PieceJustificativeService {

    private static final Logger LOG = LoggerFactory.getLogger(PieceJustificativeServiceImpl.class);

    private final PieceJustificativeRepository pieceJustificativeRepository;

    private final PieceJustificativeMapper pieceJustificativeMapper;

    private final DemandePriseEnChargeRepository demandePriseEnChargeRepository;

    private final Parametres parametres;

    private static final String ENTITY_NAME = "pieceJustificative";

    /**
     * La seule etape ou les pieces deja jointes a un dossier peuvent etre modifiees ou retirees.
     *
     * <p>Joindre une piece supplementaire reste permis a toute etape : un ajout ne retire rien a
     * ce qui a deja ete examine.
     *
     * <p>Au-dela, le dossier est soumis a l'examen de quelqu'un : en modifier les pieces
     * reviendrait a changer sous ses yeux ce sur quoi il se prononce.
     */
    private static final StatutDemande STATUT_MODIFIABLE = StatutDemande.EN_SAISIE;

    /**
     * Les types de fichier acceptes comme piece justificative.
     *
     * <p>Une liste fermee, et non une liste d'extensions interdites : ce qui n'est pas
     * explicitement prevu est refuse, plutot que de laisser passer tout ce a quoi on n'a pas
     * pense. Les formats retenus sont ceux qu'un guichet recoit reellement - une photographie
     * d'ordonnance, un PDF scanne, un document bureautique.
     */
    private static final Set<String> TYPES_ACCEPTES = Set.of(
        "image/jpeg",
        "image/png",
        "image/webp",
        "image/heic",
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    /** Taille maximale d'une piece. Au-dela, c'est un scan a reprendre, pas une piece a joindre. */
    private static final long TAILLE_MAX_MO_PAR_DEFAUT = 10L;

    /** La taille maximale en vigueur, lue au referentiel. */
    private long tailleMaxOctets() {
        return parametres.entier(Parametres.TAILLE_MAX_PIECE_MO, (int) TAILLE_MAX_MO_PAR_DEFAUT) * 1024L * 1024L;
    }

    /**
     * Refuse un fichier dont le type n'est pas prevu, ou trop lourd.
     *
     * <p>Le controle est ici et pas seulement dans le navigateur : l'attribut {@code accept}
     * d'un champ de fichier est une commodite d'affichage, il n'empeche rien.
     */
    private void exigerFichierRecevable(PieceJustificativeDTO piece) {
        if (piece.getContenu() == null || piece.getContenu().length == 0) {
            return;
        }
        String type = piece.getContenuContentType();
        if (type == null || !TYPES_ACCEPTES.contains(type.toLowerCase(Locale.ROOT))) {
            throw new BadRequestAlertException(
                "Ce type de fichier n'est pas accepte (%s). Formats admis : image, PDF ou document Word.".formatted(
                    type == null ? "type inconnu" : type
                ),
                ENTITY_NAME,
                "piece.typerefuse"
            );
        }
        if (piece.getContenu().length > tailleMaxOctets()) {
            throw new BadRequestAlertException(
                "Ce fichier depasse la taille maximale de %d Mo.".formatted(tailleMaxOctets() / (1024 * 1024)),
                ENTITY_NAME,
                "piece.troplourd"
            );
        }
        // La taille est calculee ici et non prise du client : elle sert a afficher les listes
        // sans rapatrier les contenus, et une valeur annoncee ne vaut rien.
        piece.setTailleFichier((long) piece.getContenu().length);
    }

    public PieceJustificativeServiceImpl(
        PieceJustificativeRepository pieceJustificativeRepository,
        PieceJustificativeMapper pieceJustificativeMapper,
        DemandePriseEnChargeRepository demandePriseEnChargeRepository,
        Parametres parametres
    ) {
        this.parametres = parametres;
        this.pieceJustificativeRepository = pieceJustificativeRepository;
        this.pieceJustificativeMapper = pieceJustificativeMapper;
        this.demandePriseEnChargeRepository = demandePriseEnChargeRepository;
    }

    /**
     * Le dossier auquel une piece est rattachee, qui doit exister quel que soit son statut.
     */
    private DemandePriseEnCharge exigerDossier(Long demandeId) {
        if (demandeId == null) {
            throw new BadRequestAlertException("Une piece doit etre rattachee a un dossier", ENTITY_NAME, "demande.requise");
        }
        return demandePriseEnChargeRepository
            .findById(demandeId)
            .orElseThrow(() -> new BadRequestAlertException("Dossier introuvable", ENTITY_NAME, "demande.introuvable"));
    }

    /**
     * Refuse de modifier ou de retirer une piece d'un dossier qui n'est plus en saisie.
     *
     * <p>Le dossier est relu en base : le client envoie l'objet complet, et rien ne l'empecherait
     * d'y declarer un statut complaisant.
     */
    private void exigerDossierEnSaisie(Long demandeId) {
        DemandePriseEnCharge demande = exigerDossier(demandeId);
        if (demande.getStatut() != STATUT_MODIFIABLE) {
            throw new BadRequestAlertException(
                "Le dossier %s n'est plus en saisie (%s) : ses pieces ne peuvent plus etre modifiees.".formatted(
                    demande.getReference(),
                    demande.getStatut()
                ),
                ENTITY_NAME,
                "piece.dossierverrouille"
            );
        }
    }

    private String normaliserNaturePiece(String nature, DemandePriseEnCharge demande) {
        nature = nature == null || nature.isBlank() ? null : nature.trim();

        Set<String> piecesRequises =
            demande.getTypeSoins() == null
                ? Set.of()
                : demande
                      .getTypeSoins()
                      .stream()
                      .filter(typeSoin -> typeSoin.getPiecesRequises() != null)
                      .flatMap(typeSoin -> typeSoin.getPiecesRequises().stream())
                      .filter(pieceRequise -> pieceRequise != null && !pieceRequise.isBlank())
                      .map(String::trim)
                      .collect(Collectors.toSet());

        if (!piecesRequises.isEmpty() && (nature == null || !piecesRequises.contains(nature))) {
            throw new BadRequestAlertException(
                nature == null
                    ? "La piece doit etre classee dans une categorie requise : " + String.join(", ", piecesRequises)
                    : "La categorie de piece « " +
                          nature +
                          " » n'est pas requise pour ce dossier. Categories admises : " +
                          String.join(", ", piecesRequises),
                ENTITY_NAME,
                "piece.natureinvalide"
            );
        }
        return nature;
    }

    /**
     * Garde le document deja depose quand la mise a jour n'en apporte pas de nouveau.
     *
     * <p>L'enregistrement remplace la piece entiere : un appel qui ne change que le nom, sans
     * renvoyer le contenu, effacerait le fichier sans que personne ne l'ait demande.
     *
     * <p>Appele apres le controle du fichier recu : un document accepte hier ne doit pas empecher
     * de renommer la piece si la taille maximale a ete abaissee depuis.
     */
    private void conserverDocument(PieceJustificative existante, PieceJustificativeDTO miseAJour) {
        boolean sansNouveauFichier = miseAJour.getContenu() == null || miseAJour.getContenu().length == 0;
        if (sansNouveauFichier && existante.getContenu() != null) {
            miseAJour.setContenu(existante.getContenu());
            miseAJour.setContenuContentType(existante.getContenuContentType());
            miseAJour.setTailleFichier(existante.getTailleFichier());
        }
    }

    private void exigerMemeDossier(Long demandeOrigineId, Long demandeCibleId) {
        if (demandeCibleId != null && !Objects.equals(demandeOrigineId, demandeCibleId)) {
            throw new BadRequestAlertException(
                "Une piece ne peut pas etre deplacee vers un autre dossier",
                ENTITY_NAME,
                "demande.incompatible"
            );
        }
    }

    @Override
    public PieceJustificativeDTO save(PieceJustificativeDTO pieceJustificativeDTO) {
        LOG.debug("Request to save PieceJustificative : {}", pieceJustificativeDTO);
        DemandePriseEnCharge demande = exigerDossier(
            pieceJustificativeDTO.getDemande() == null ? null : pieceJustificativeDTO.getDemande().getId()
        );
        pieceJustificativeDTO.setNaturePiece(normaliserNaturePiece(pieceJustificativeDTO.getNaturePiece(), demande));
        exigerFichierRecevable(pieceJustificativeDTO);
        PieceJustificative pieceJustificative = pieceJustificativeMapper.toEntity(pieceJustificativeDTO);
        pieceJustificative = pieceJustificativeRepository.save(pieceJustificative);
        return pieceJustificativeMapper.toDto(pieceJustificative);
    }

    @Override
    public PieceJustificativeDTO update(PieceJustificativeDTO pieceJustificativeDTO) {
        LOG.debug("Request to update PieceJustificative : {}", pieceJustificativeDTO);
        // Le dossier d'origine est verifie, pas seulement celui que le client annonce : sinon il
        // suffirait de rattacher la piece a un autre dossier pour contourner le verrou.
        Optional<PieceJustificative> existante = pieceJustificativeRepository.findById(pieceJustificativeDTO.getId());
        existante.ifPresent(piece -> {
            Long demandeOrigineId = piece.getDemande() == null ? null : piece.getDemande().getId();
            exigerDossierEnSaisie(demandeOrigineId);
            exigerMemeDossier(
                demandeOrigineId,
                pieceJustificativeDTO.getDemande() == null ? null : pieceJustificativeDTO.getDemande().getId()
            );
        });
        DemandePriseEnCharge demande = exigerDossier(
            pieceJustificativeDTO.getDemande() == null ? null : pieceJustificativeDTO.getDemande().getId()
        );
        pieceJustificativeDTO.setNaturePiece(normaliserNaturePiece(pieceJustificativeDTO.getNaturePiece(), demande));
        exigerFichierRecevable(pieceJustificativeDTO);
        existante.ifPresent(piece -> conserverDocument(piece, pieceJustificativeDTO));
        PieceJustificative pieceJustificative = pieceJustificativeMapper.toEntity(pieceJustificativeDTO);
        pieceJustificative = pieceJustificativeRepository.save(pieceJustificative);
        return pieceJustificativeMapper.toDto(pieceJustificative);
    }

    @Override
    public Optional<PieceJustificativeDTO> partialUpdate(PieceJustificativeDTO pieceJustificativeDTO) {
        LOG.debug("Request to partially update PieceJustificative : {}", pieceJustificativeDTO);

        return pieceJustificativeRepository
            .findById(pieceJustificativeDTO.getId())
            .map(existingPieceJustificative -> {
                Long demandeOrigineId =
                    existingPieceJustificative.getDemande() == null ? null : existingPieceJustificative.getDemande().getId();
                exigerDossierEnSaisie(demandeOrigineId);
                exigerMemeDossier(
                    demandeOrigineId,
                    pieceJustificativeDTO.getDemande() == null ? null : pieceJustificativeDTO.getDemande().getId()
                );
                pieceJustificativeMapper.partialUpdate(existingPieceJustificative, pieceJustificativeDTO);
                existingPieceJustificative.setNaturePiece(
                    normaliserNaturePiece(existingPieceJustificative.getNaturePiece(), existingPieceJustificative.getDemande())
                );

                return existingPieceJustificative;
            })
            .map(pieceJustificativeRepository::save)
            .map(pieceJustificativeMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PieceJustificativeDTO> findAll(Pageable pageable) {
        LOG.debug("Request to get all PieceJustificatives");
        return pieceJustificativeRepository.findAll(pageable).map(pieceJustificativeMapper::toDto);
    }

    public Page<PieceJustificativeDTO> findAllWithEagerRelationships(Pageable pageable) {
        return pieceJustificativeRepository.findAllWithEagerRelationships(pageable).map(pieceJustificativeMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PieceJustificativeDTO> findAllByDemande(Long demandeId, Pageable pageable) {
        LOG.debug("Request to get PieceJustificatives of demande : {}", demandeId);
        return pieceJustificativeRepository.findAllByDemandeId(demandeId, pageable).map(pieceJustificativeMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PieceJustificativeDTO> findAllDansLaRegion(Long regionId, Pageable pageable) {
        return pieceJustificativeRepository.findAllDansLaRegion(regionId, pageable).map(pieceJustificativeMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PieceJustificativeDTO> findAllDeLAgent(Long agentId, Pageable pageable) {
        return pieceJustificativeRepository.findAllDeLAgent(agentId, pageable).map(pieceJustificativeMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PieceJustificativeDTO> findOne(Long id) {
        LOG.debug("Request to get PieceJustificative : {}", id);
        return pieceJustificativeRepository.findOneWithEagerRelationships(id).map(pieceJustificativeMapper::toDto);
    }

    @Override
    public void delete(Long id) {
        LOG.debug("Request to delete PieceJustificative : {}", id);
        // Retirer une piece d'un dossier deja soumis reviendrait a retirer au controleur une
        // partie de ce sur quoi il se prononce, sans qu'il en soit averti.
        pieceJustificativeRepository
            .findById(id)
            .ifPresent(piece -> exigerDossierEnSaisie(piece.getDemande() == null ? null : piece.getDemande().getId()));
        pieceJustificativeRepository.deleteById(id);
    }
}
