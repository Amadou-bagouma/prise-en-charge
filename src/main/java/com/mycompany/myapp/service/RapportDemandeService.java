package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.Direction;
import com.mycompany.myapp.domain.EtablissementSante;
import com.mycompany.myapp.domain.HistoriqueAction;
import com.mycompany.myapp.domain.Region;
import com.mycompany.myapp.domain.TypeSoin;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.domain.enumeration.GroupeAgent;
import com.mycompany.myapp.domain.enumeration.LienParente;
import com.mycompany.myapp.domain.enumeration.StatutDemande;
import com.mycompany.myapp.domain.enumeration.StatutValidationCarte;
import com.mycompany.myapp.repository.CarteBeneficiaireRepository;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.HistoriqueActionRepository;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.openpdf.text.BadElementException;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfGState;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compose le bon « Prise en charge des soins medicaux », d'apres le modele officiel CNSS
 * (« MODELE PC CNSS », decembre 2026).
 *
 * <p>Le modele est un formulaire a cadres fixes sur une seule page. Il est donc dessine a des
 * positions fixes, relevees sur le modele, plutot que coule en paragraphes : un nom trop long se
 * resserre dans sa case, il ne deplace jamais les cadres. Toutes les ordonnees de cette classe se
 * comptent en points <em>depuis le haut</em> de la page.
 */
@Service
@Transactional(readOnly = true)
public class RapportDemandeService {

    private static final Logger LOG = LoggerFactory.getLogger(RapportDemandeService.class);

    private static final String ENTITY_NAME = "demandePriseEnCharge";

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Logo facultatif : le bon se compose sans lui s'il manque. */
    private static final String LOGO_CLASSPATH = "static/content/images/logo-cnss-rond.png";

    /** Les types de soin qui ont leur propre case ; tout autre type coche « AUTRES ». */
    private static final Set<String> CODES_IMPRIME = Set.of(
        TypeSoin.CODE_CONSULTATIONS,
        TypeSoin.CODE_SOINS,
        TypeSoin.CODE_HOSPITALISATION,
        TypeSoin.CODE_INTERVENTION_CHIRURGICALE,
        TypeSoin.CODE_AUTRES
    );

    private static final float HAUTEUR_PAGE = PageSize.A4.getHeight();

    /** Bords gauche et droit des cadres. */
    private static final float GAUCHE = 50.4f;
    private static final float DROITE = 566.8f;

    /** Debut et fin du texte a l'interieur des cadres. */
    private static final float TEXTE_GAUCHE = 54.4f;
    private static final float TEXTE_DROITE = 561f;

    private static final float TAILLE_SECTION = 10.8f;
    private static final float TAILLE_TEXTE = 10f;
    private static final float TAILLE_MINIMALE = 6f;

    private static final Color FOND_TITRE = new Color(0xDE, 0xEA, 0xF6);
    private static final Color FOND_QUALITE = new Color(0xF8, 0xFA, 0xFC);
    private static final Color FILET = new Color(0xCB, 0xD5, 0xE1);
    private static final Color BLEU_SECTION = new Color(0x00, 0x20, 0x60);
    private static final Color BLEU_TITRE = new Color(0x0B, 0x39, 0x54);
    private static final Color BLEU_VALIDITE = new Color(0x44, 0x72, 0xC4);
    private static final Color BORD_VALIDITE = new Color(0x5B, 0x9B, 0xD5);
    private static final Color BORD_CADRE = new Color(0x17, 0x2C, 0x51);
    private static final Color TEXTE = new Color(0x1F, 0x29, 0x37);
    private static final Color TEXTE_CLAUSE = new Color(0x37, 0x41, 0x51);
    private static final Color ROUGE = new Color(0xEE, 0x00, 0x00);
    private static final Color ROUGE_TEXTE = new Color(0x7F, 0x1D, 0x1D);
    private static final Color GRIS = new Color(0xAE, 0xAA, 0xAA);

    private static final BaseFont NORMAL = police(Font.NORMAL);
    private static final BaseFont GRAS = police(Font.BOLD);
    private static final BaseFont ITALIQUE = police(Font.ITALIC);
    private static final BaseFont GRAS_ITALIQUE = police(Font.BOLDITALIC);

    private final DemandePriseEnChargeRepository demandePriseEnChargeRepository;

    private final HistoriqueActionRepository historiqueActionRepository;

    private final CarteBeneficiaireRepository carteBeneficiaireRepository;

    public RapportDemandeService(
        DemandePriseEnChargeRepository demandePriseEnChargeRepository,
        HistoriqueActionRepository historiqueActionRepository,
        CarteBeneficiaireRepository carteBeneficiaireRepository
    ) {
        this.demandePriseEnChargeRepository = demandePriseEnChargeRepository;
        this.historiqueActionRepository = historiqueActionRepository;
        this.carteBeneficiaireRepository = carteBeneficiaireRepository;
    }

    /**
     * Compose le bon de prise en charge d'un dossier.
     *
     * @param demandeId le dossier ; tant qu'il n'est pas valide, le bon porte « BROUILLON ».
     * @return le PDF.
     */
    public byte[] genererRapport(Long demandeId) {
        DemandePriseEnCharge demande = demandePriseEnChargeRepository
            .findOneWithEagerRelationships(demandeId)
            .orElseThrow(() -> new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound"));
        boolean validee = demande.getStatut() == StatutDemande.VALIDEE;
        // Une prise en charge accordee reste valable un temps limite : passe ce terme, l'imprime
        // ne doit plus pouvoir etre produit. L'editer quand meme reviendrait a remettre a
        // l'interesse un document que le prestataire refusera, sans qu'il sache pourquoi.
        Instant terme = demande.getDateEcheance();
        if (validee && terme != null && Instant.now().isAfter(terme)) {
            throw new BadRequestAlertException(
                "Cette prise en charge a depasse son delai de validite et ne peut plus etre imprimee.",
                ENTITY_NAME,
                "rapport.expiree"
            );
        }
        Agent agent = resolveAgent(demande);
        List<HistoriqueAction> historique = historiqueActionRepository.findByDemandeIdOrderByDateActionAsc(demandeId);

        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 0, 0, 0, 0);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            if (!validee) {
                writer.setPageEvent(new FiligraneBrouillon());
            }
            document.open();
            // Tout est pose directement sur la page : sans cela OpenPDF la croirait vide.
            writer.setPageEmpty(false);
            PdfContentByte page = writer.getDirectContent();

            entete(page, demande, agent, derniereAction(historique, "VALIDATION_DRH"));
            titre(page, demande);
            sectionAgent(page, agent);
            sectionBeneficiaire(page, demande, agent);
            sectionPrestations(page, demande, agent);
            sectionClauses(page);
            cadreSignature(
                page,
                49.7f,
                220,
                dernierValidateur(historique, "VALIDATION_INFIRMERIE"),
                "LE RESPONSABLE DU SERVICE",
                "MEDICAL DU PERSONNEL"
            );
            cadreSignature(page, 382, 563.5f, dernierValidateur(historique, "VALIDATION_DRH"), "LE RESPONSABLE DE LA DRH");

            document.close();
            return out.toByteArray();
        } catch (DocumentException e) {
            throw new IllegalStateException("Impossible de generer le rapport PDF", e);
        }
    }

    // ------------------------------------------------------------------ parties du bon

    private void entete(PdfContentByte page, DemandePriseEnCharge demande, Agent agent, HistoriqueAction accord) {
        ecrire(page, "REPUBLIQUE DU NIGER", 52.4f, 49.5f, GRAS, 11, Color.BLACK);
        Image logo = logoImage();
        if (logo != null) {
            logo.scaleToFit(84, 77);
            poserImage(page, logo, 60, 53.5f);
        }

        String region = regionDEtablissement(demande, agent);
        // La date du bon est celle de l'accord de la DRH ; un brouillon n'en a pas encore.
        String date = accord == null ? "-".repeat(30) : date(accord.getDateAction()).format(FORMAT_DATE);
        ecrireAjuste(page, region + ", le " + date, 373.5f, 49.5f, 187, ITALIQUE, 11, Color.BLACK);
        ecrireAjuste(page, "BON N° " + demande.getReference(), 373.5f, 76, 187, GRAS_ITALIQUE, 11, TEXTE);
    }

    private void titre(PdfContentByte page, DemandePriseEnCharge demande) throws DocumentException {
        page.saveState();
        page.setColorFill(FOND_TITRE);
        page.setColorStroke(Color.BLACK);
        page.setLineWidth(1);
        page.roundRectangle(65.2f, HAUTEUR_PAGE - 167.8f, 463.6f, 28.5f, 4.5f);
        page.fillStroke();
        page.restoreState();
        ecrireCentre(page, "PRISE EN CHARGE DES SOINS MÉDICAUX", 297, 158.2f, GRAS, 12.8f, BLEU_TITRE);

        remplir(page, 141, 168.1f, 451.5f, 186.8f, FOND_TITRE);
        cadre(page, 141, 168.1f, 451.5f, 186.8f, BORD_VALIDITE, 1);
        Font normal = new Font(NORMAL, 8.8f, Font.NORMAL, BLEU_VALIDITE);
        Font gras = new Font(GRAS, 8.8f, Font.NORMAL, BLEU_VALIDITE);
        Paragraph validite = new Paragraph();
        validite.setAlignment(Element.ALIGN_CENTER);
        validite.setLeading(10);
        // Le cartouche n'est pas centre sur les cadres : on ramene le texte en son milieu.
        validite.setIndentationRight(TEXTE_GAUCHE + TEXTE_DROITE - 141 - 451.5f);
        LocalDate debut = date(demande.getDateCreation());
        LocalDate fin = date(demande.getDateEcheance());
        if (debut == null || fin == null) {
            validite.add(new Chunk("Durée de validité non renseignée", normal));
        } else {
            validite.add(new Chunk("Valable ", normal));
            validite.add(new Chunk(ChronoUnit.DAYS.between(debut, fin) + " jours", gras));
            validite.add(new Chunk(" : du ", normal));
            validite.add(new Chunk(debut.format(FORMAT_DATE), gras));
            validite.add(new Chunk(" au ", normal));
            validite.add(new Chunk(fin.format(FORMAT_DATE), gras));
            validite.add(new Chunk(" inclus", normal));
        }
        colonne(page, 171.3f, 186.8f, validite);
    }

    private void sectionAgent(PdfContentByte page, Agent agent) {
        bandeau(page, 204.5f, 226.1f);
        filet(page, GAUCHE, 255.2f, DROITE, 255.2f);
        filet(page, 149, 226.1f, 149, 255.2f);
        filet(page, 354.5f, 255.2f, 354.5f, 285);
        cadre(page, GAUCHE, 204.5f, DROITE, 285, Color.BLACK, 1.4f);

        titreSection(page, "I.", "IDENTIFICATION DE L'AGENT (ASSURÉ PRINCIPAL)", 218.8f);
        champ(page, "Matricule :", agent.getMatricule(), TEXTE_GAUCHE, 243.8f, 146);
        champ(page, "Nom et Prénoms :", nomComplet(agent.getNom(), agent.getPrenom()), 154.3f, 243.8f, TEXTE_DROITE);
        String direction = agent.getDirection() == null ? null : agent.getDirection().getNom();
        champ(page, "Direction / Service :", direction, TEXTE_GAUCHE, 272.8f, 351);
        String poste = agent.getFonction() == null ? null : agent.getFonction().getLibelle();
        champ(page, "Poste :", poste, 360, 272.8f, TEXTE_DROITE);
    }

    private void sectionBeneficiaire(PdfContentByte page, DemandePriseEnCharge demande, Agent agent) {
        AyantDroit ayantDroit = demande.getAyantDroit();
        LienParente lien = ayantDroit == null ? null : ayantDroit.getLien();

        bandeau(page, 286.5f, 308.3f);
        remplir(page, GAUCHE, 308.3f, DROITE, 330, FOND_QUALITE);
        filet(page, GAUCHE, 308.3f, DROITE, 308.3f);
        filet(page, GAUCHE, 330, DROITE, 330);
        filet(page, GAUCHE, 354.6f, DROITE, 354.6f);
        cadre(page, GAUCHE, 286.5f, DROITE, 375, Color.BLACK, 1.4f);

        titreSection(page, "II.", "IDENTIFICATION DU BENEFICIAIRE", 301);
        ecrire(page, "Qualité du bénéficiaire :", TEXTE_GAUCHE, 322.5f, GRAS, TAILLE_TEXTE, TEXTE);
        caseACocher(page, "Agent lui-même", ayantDroit == null, 181, 322.5f, NORMAL, TEXTE);
        caseACocher(page, "Epouse", lien == LienParente.CONJOINT, 282, 322.5f, NORMAL, TEXTE);
        boolean enfant = lien == LienParente.ENFANT || lien == LienParente.ADOPTE || lien == LienParente.ENFANT_EN_CHARGE;
        caseACocher(page, "Enfant à charge", enfant, 350, 322.5f, NORMAL, TEXTE);

        String patient =
            ayantDroit == null ? nomComplet(agent.getNom(), agent.getPrenom()) : nomComplet(ayantDroit.getNom(), ayantDroit.getPrenom());
        champ(page, "Nom et Prénom du patient :", patient, TEXTE_GAUCHE, 345.8f, TEXTE_DROITE);
        champ(page, "N° Carte de soins :", numeroCarte(ayantDroit, agent), TEXTE_GAUCHE, 368.3f, 300);
    }

    private void sectionPrestations(PdfContentByte page, DemandePriseEnCharge demande, Agent agent) {
        Set<TypeSoin> typeSoins = demande.getTypeSoins();
        Set<String> codes = typeSoins.stream().map(TypeSoin::getCode).filter(Objects::nonNull).collect(Collectors.toSet());
        // Un type ajoute au referentiel par l'administration n'a pas de case a lui : il est
        // nomme en face de « AUTRES » plutot que passe sous silence.
        String autres = typeSoins
            .stream()
            .filter(
                typeSoin -> typeSoin.getCode() == null || !(CODES_IMPRIME.contains(typeSoin.getCode()) || estExamen(typeSoin.getCode()))
            )
            .sorted(Comparator.comparing(TypeSoin::getOrdre, Comparator.nullsLast(Comparator.naturalOrder())))
            .map(TypeSoin::getLibelle)
            .filter(Objects::nonNull)
            .collect(Collectors.joining(", "));

        bandeau(page, 383.5f, 405.9f);
        filet(page, GAUCHE, 405.9f, DROITE, 405.9f);
        filet(page, GAUCHE, 426.4f, DROITE, 426.4f);
        cadre(page, GAUCHE, 383.5f, DROITE, 552.8f, Color.BLACK, 1.4f);

        titreSection(page, "III.", "ÉTABLISSEMENT SANITAIRE ET NATURE DES PRESTATIONS AUTORISÉES", 398.6f);
        String structure = demande.getEtablissementSante() == null ? null : demande.getEtablissementSante().getNom();
        champ(page, "STRUCTURE SANITAIRE :", structure, TEXTE_GAUCHE, 419.5f, TEXTE_DROITE);
        String consigne = "Nature des prestations couvertes (cocher impérativement la ou les cases autorisées) :";
        ecrire(page, consigne, TEXTE_GAUCHE, 440, GRAS, 9.6f, TEXTE);

        caseTypeSoin(page, "CONSULTATIONS", codes.contains(TypeSoin.CODE_CONSULTATIONS), 78, 461);
        caseTypeSoin(page, "SOINS", codes.contains(TypeSoin.CODE_SOINS), 78, 483);
        caseTypeSoin(page, "EXAMENS", codes.stream().anyMatch(RapportDemandeService::estExamen), 316.5f, 461);
        caseTypeSoin(page, "INTERVENTION CHIRURGICALE", codes.contains(TypeSoin.CODE_INTERVENTION_CHIRURGICALE), 316.5f, 483);
        float finAutres = caseTypeSoin(page, "AUTRES", !autres.isEmpty() || codes.contains(TypeSoin.CODE_AUTRES), 316.5f, 505);
        if (!autres.isEmpty()) {
            ecrireAjuste(page, ": " + autres, finAutres + 3, 505, TEXTE_DROITE - finAutres - 3, NORMAL, TAILLE_TEXTE, TEXTE);
        }

        cadre(page, 57, 494.1f, 210.8f, 537.6f, BORD_CADRE, 1);
        float finHospitalisation = caseTypeSoin(page, "HOSPITALISATION", codes.contains(TypeSoin.CODE_HOSPITALISATION), 78, 509.8f);
        trait(page, 89.5f, 511.4f, finHospitalisation, 511.4f, BLEU_TITRE, 0.7f);
        // La categorie d'hospitalisation suit le groupe de l'agent, y compris pour ses ayants droit.
        // Sans hospitalisation demandee, ou sans groupe connu, aucune n'est cochee.
        GroupeAgent groupe = codes.contains(TypeSoin.CODE_HOSPITALISATION) ? agent.getGroupe() : null;
        caseTypeSoin(page, "CAT 1", groupe == GroupeAgent.GROUPE_I, 65.5f, 531.8f);
        caseTypeSoin(page, "CAT 2", groupe == GroupeAgent.GROUPE_II, 113.5f, 531.8f);
        caseTypeSoin(page, "CAT 3", groupe == GroupeAgent.GROUPE_III, 161.5f, 531.8f);
    }

    private void sectionClauses(PdfContentByte page) throws DocumentException {
        bandeau(page, 552.8f, 577.7f);
        trait(page, GAUCHE, 552.8f, DROITE, 552.8f, Color.BLACK, 1.4f);
        trait(page, GAUCHE, 552.8f, GAUCHE, 660, Color.BLACK, 1.4f);
        trait(page, DROITE, 552.8f, DROITE, 660, Color.BLACK, 1.4f);
        ecrire(page, "IV.", TEXTE_GAUCHE, 568.5f, GRAS, TAILLE_SECTION, BLEU_SECTION);
        String intitule = "CLAUSES DE VALIDITÉ, EXIGENCES DE CONTRÔLE ET EXCLUSIONS (À L'ATTENTION DE LA STRUCTURE SANITAIRE)";
        ecrireAjuste(page, intitule, 72, 568.5f, TEXTE_DROITE - 72, GRAS, 9.5f, BLEU_TITRE);

        Font normal = new Font(NORMAL, 9, Font.NORMAL, TEXTE_CLAUSE);
        Font gras = new Font(GRAS, 9, Font.NORMAL, TEXTE);
        Font italique = new Font(ITALIQUE, 9, Font.NORMAL, TEXTE_CLAUSE);
        colonne(
            page,
            579,
            660,
            puce(
                new Chunk("Contrôle obligatoire : ", gras),
                new Chunk("Exiger la Carte de Soins CNSS valide (", normal),
                new Chunk("NB : ", gras),
                new Chunk(
                    "Pour les nouveaux nés, exigez le carnet de naissance + la carte de soin du parent). " +
                        "Rejet systématique pour tout enfant ayant atteint 21 ans révolus.",
                    normal
                )
            ),
            puce(new Chunk("Exclusions : ", gras), new Chunk("Sont exclus les appareillages et prothèses.", normal)),
            puce(
                new Chunk("Facturation", gras),
                new Chunk(" : Joindre à la facture certifiée, ", normal),
                new Chunk("l'original signé et cacheté du bon + la copie de la carte de soins", gras),
                new Chunk(" (", normal),
                new Chunk("toute rature ou surcharge annule ce bon).", italique)
            )
        );

        cadre(page, GAUCHE, 660.3f, DROITE, 703, ROUGE, 1);
        Paragraph avertissement = new Paragraph();
        avertissement.setLeading(10.8f);
        Font alerte = new Font(GRAS_ITALIQUE, 7.2f, Font.NORMAL, ROUGE_TEXTE);
        avertissement.add(new Chunk("NB : Ce bon est strictement personnel et incessible. ", alerte));
        avertissement.add(
            new Chunk(
                "Tout usage frauduleux, falsification, contrefaçon, prêt ou cession du présent bon de prise en charge à un tiers " +
                    "non ayant droit, ainsi que toute fausse déclaration ou surfacturation complice, expose ses auteurs et complices " +
                    "aux sanctions disciplinaires prévues par le Statut du Personnel de la CNSS et aux poursuites pénales " +
                    "conformément aux dispositions du Code Pénal nigérien en vigueur.",
                new Font(ITALIQUE, 7.2f, Font.NORMAL, ROUGE_TEXTE)
            )
        );
        colonne(page, 660.5f, 703, avertissement);
    }

    private void cadreSignature(PdfContentByte page, float gauche, float droite, User signataire, String... titre) {
        cadre(page, gauche, 715.8f, droite, 815.5f, BORD_CADRE, 1);
        float milieu = (gauche + droite) / 2;
        float y = 730.5f;
        for (String ligne : titre) {
            ecrireCentre(page, ligne, milieu, y, GRAS, TAILLE_TEXTE, BLEU_TITRE);
            float demi = GRAS.getWidthPoint(ligne, TAILLE_TEXTE) / 2;
            trait(page, milieu - demi, y + 1.6f, milieu + demi, y + 1.6f, BLEU_TITRE, 0.7f);
            y += 15.5f;
        }
        if (signataire == null) {
            ecrireCentre(page, "Cachet, nom et prénom du signataire", milieu, 795, ITALIQUE, 8.8f, GRIS);
            return;
        }
        Image signature = signatureImage(signataire);
        if (signature != null) {
            signature.scaleToFit(120, 44);
            poserImage(page, signature, milieu - signature.getScaledWidth() / 2, 752);
        }
        String nom = nomComplet(signataire.getLastName(), signataire.getFirstName());
        String affiche = nom.isEmpty() ? signataire.getLogin() : nom;
        ecrireCentre(page, affiche, milieu, 808.5f, NORMAL, tailleAjustee(affiche, droite - gauche - 10, NORMAL, 9), TEXTE);
    }

    // ------------------------------------------------------------------ donnees du dossier

    /**
     * La region ou la prise en charge est etablie : celle du compte qui a ouvert le dossier.
     *
     * <p>Un compte a portee nationale n'en a pas : c'est alors la region de la direction de l'agent,
     * puis celle de la structure sanitaire. Sans aucune, des pointilles a completer a la main.
     */
    private static String regionDEtablissement(DemandePriseEnCharge demande, Agent agent) {
        Optional<User> createur = Optional.ofNullable(demande.getGestionnaireCreateur());
        return createur
            .map(User::getRegion)
            // Un agent qui a fait sa demande lui-meme n'a pas de region sur son compte, mais sur sa direction.
            .or(() -> createur.map(User::getAgent).map(Agent::getDirection).map(Direction::getRegion))
            .or(() -> Optional.ofNullable(agent.getDirection()).map(Direction::getRegion))
            .or(() -> Optional.ofNullable(demande.getEtablissementSante()).map(EtablissementSante::getRegion))
            .map(Region::getNom)
            .filter(nom -> !nom.isBlank())
            .orElse(".".repeat(20));
    }

    /**
     * Le numero de la carte du patient : celle qui est validee et en cours de validite. Le bon
     * demande au prestataire d'exiger une carte valide, il ne peut pas en citer une perimee.
     */
    private String numeroCarte(AyantDroit ayantDroit, Agent agent) {
        List<CarteBeneficiaire> cartes =
            ayantDroit == null
                ? carteBeneficiaireRepository.findByAgentIdOrderByDateFinValiditeDesc(agent.getId())
                : carteBeneficiaireRepository.findByAyantDroitIdOrderByDateFinValiditeDesc(ayantDroit.getId());
        LocalDate aujourdHui = LocalDate.now(ZoneId.systemDefault());
        return cartes
            .stream()
            // La carte d'un ayant droit peut aussi designer son agent : ce n'est pas celle de l'agent.
            .filter(carte -> ayantDroit != null || carte.getAyantDroit() == null)
            .filter(carte -> carte.getStatutValidation() == StatutValidationCarte.VALIDEE)
            .filter(carte -> !carte.getDateDebutValidite().isAfter(aujourdHui) && !carte.getDateFinValidite().isBefore(aujourdHui))
            .map(CarteBeneficiaire::getNumeroCarte)
            .findFirst()
            .orElse(null);
    }

    /**
     * Le modele n'a qu'une case « EXAMENS », quand l'administration en distingue parfois plusieurs
     * (medicaux, laboratoire, imagerie) : tous les codes de cette famille la cochent.
     */
    private static boolean estExamen(String code) {
        return code.startsWith("EXAMEN");
    }

    private static String nomComplet(String nom, String prenom) {
        return Stream.of(nom == null ? "" : nom, prenom == null ? "" : prenom)
            .filter(partie -> !partie.isBlank())
            .map(String::trim)
            .collect(Collectors.joining(" "));
    }

    private static LocalDate date(Instant instant) {
        return instant == null ? null : LocalDate.ofInstant(instant, ZoneId.systemDefault());
    }

    /** La derniere trace de cette action (ex. {@code VALIDATION_DRH}), ou {@code null}. */
    private static HistoriqueAction derniereAction(List<HistoriqueAction> historique, String action) {
        return historique
            .stream()
            .filter(trace -> action.equals(trace.getAction()))
            .reduce((premiere, derniere) -> derniere)
            .orElse(null);
    }

    private static User dernierValidateur(List<HistoriqueAction> historique, String action) {
        HistoriqueAction trace = derniereAction(historique, action);
        return trace == null ? null : trace.getUtilisateur();
    }

    private Image logoImage() {
        try (InputStream in = new ClassPathResource(LOGO_CLASSPATH).getInputStream()) {
            return Image.getInstance(in.readAllBytes());
        } catch (IOException | BadElementException e) {
            LOG.debug("No CNSS logo found at classpath:{} - printing the report without it", LOGO_CLASSPATH);
            return null;
        }
    }

    private Image signatureImage(User validateur) {
        if (validateur == null || validateur.getSignature() == null) {
            return null;
        }
        try {
            Image image = ImagesPdf.lire(validateur.getSignature());
            if (image == null) {
                LOG.warn(
                    "La signature de {} ({}) est dans un format illisible : elle n'apparait pas sur la prise en charge",
                    validateur.getLogin(),
                    validateur.getSignatureContentType()
                );
            }
            return image;
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not render the signature of user {} on the rapport", validateur.getLogin(), e);
            return null;
        }
    }

    /**
     * The agent this demande is ultimately about: the agent directly, or the agent of the ayant
     * droit. Throws a clean 400 rather than letting a {@code NullPointerException} surface as a 500
     * mid-way through building the PDF when neither is resolvable (e.g. an ayant droit whose own
     * agent link was since removed).
     */
    private Agent resolveAgent(DemandePriseEnCharge demande) {
        if (demande.getAgent() != null) {
            return demande.getAgent();
        }
        if (demande.getAyantDroit() != null && demande.getAyantDroit().getAgent() != null) {
            return demande.getAyantDroit().getAgent();
        }
        throw new BadRequestAlertException(
            "Impossible de determiner l'agent beneficiaire de cette demande",
            ENTITY_NAME,
            "rapport.agentintrouvable"
        );
    }

    /** Superpose un filigrane discret sur chaque page des prises en charge non validées. */
    private static final class FiligraneBrouillon extends PdfPageEventHelper {

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            PdfGState transparence = new PdfGState();
            transparence.setFillOpacity(0.18f);
            canvas.saveState();
            canvas.setGState(transparence);
            canvas.beginText();
            canvas.setColorFill(new Color(160, 35, 35));
            canvas.setFontAndSize(GRAS, 54);
            canvas.showTextAligned(Element.ALIGN_CENTER, "BROUILLON", 300, 420, 45);
            canvas.endText();
            canvas.restoreState();
        }
    }

    // ------------------------------------------------------------------ outils de dessin

    private static BaseFont police(int style) {
        return new Font(Font.HELVETICA, TAILLE_TEXTE, style).getCalculatedBaseFont(false);
    }

    private static void ecrire(PdfContentByte page, String texte, float x, float y, BaseFont police, float taille, Color couleur) {
        poserTexte(page, Element.ALIGN_LEFT, texte, x, y, police, taille, couleur);
    }

    private static void ecrireCentre(PdfContentByte page, String texte, float x, float y, BaseFont police, float taille, Color couleur) {
        poserTexte(page, Element.ALIGN_CENTER, texte, x, y, police, taille, couleur);
    }

    private static void poserTexte(
        PdfContentByte page,
        int alignement,
        String texte,
        float x,
        float y,
        BaseFont police,
        float taille,
        Color couleur
    ) {
        page.beginText();
        page.setColorFill(couleur);
        page.setFontAndSize(police, taille);
        page.showTextAligned(alignement, texte, x, HAUTEUR_PAGE - y, 0);
        page.endText();
    }

    /** La taille a laquelle ce texte tient dans la largeur donnee, sans descendre sous le lisible. */
    private static float tailleAjustee(String texte, float largeur, BaseFont police, float taille) {
        float occupee = police.getWidthPoint(texte, taille);
        return occupee <= largeur ? taille : Math.max(TAILLE_MINIMALE, (taille * largeur) / occupee);
    }

    /** Ecrit le texte sans deborder : il se resserre d'abord, et n'est abrege qu'en dernier recours. */
    private static void ecrireAjuste(
        PdfContentByte page,
        String texte,
        float x,
        float y,
        float largeur,
        BaseFont police,
        float taille,
        Color couleur
    ) {
        float ajustee = tailleAjustee(texte, largeur, police, taille);
        String affiche = texte;
        while (affiche.length() > 2 && police.getWidthPoint(affiche, ajustee) > largeur + 0.1f) {
            affiche = affiche.substring(0, affiche.length() - 2) + "…";
        }
        ecrire(page, affiche, x, y, police, ajustee, couleur);
    }

    /** Un libelle et sa valeur ; sans valeur, des pointilles a completer a la main. */
    private static void champ(PdfContentByte page, String libelle, String valeur, float x, float y, float finX) {
        ecrire(page, libelle, x, y, GRAS, TAILLE_TEXTE, TEXTE);
        float debut = x + GRAS.getWidthPoint(libelle, TAILLE_TEXTE) + 4;
        if (valeur == null || valeur.isBlank()) {
            int points = (int) ((finX - debut) / NORMAL.getWidthPoint(".", 8));
            ecrire(page, ".".repeat(Math.max(0, points)), debut, y, NORMAL, 8, TEXTE);
            return;
        }
        ecrireAjuste(page, valeur.trim(), debut, y, finX - debut, NORMAL, TAILLE_TEXTE, Color.BLACK);
    }

    private static float caseTypeSoin(PdfContentByte page, String libelle, boolean cochee, float x, float y) {
        return caseACocher(page, libelle, cochee, x, y, GRAS, BLEU_TITRE);
    }

    /** Dessine une case et son libelle ; rend l'abscisse de fin du libelle. */
    private static float caseACocher(
        PdfContentByte page,
        String libelle,
        boolean cochee,
        float x,
        float y,
        BaseFont police,
        Color couleur
    ) {
        float cote = 7.6f;
        float bas = y + 0.4f;
        cadre(page, x, bas - cote, x + cote, bas, couleur, 0.8f);
        if (cochee) {
            trait(page, x + 1.4f, bas - cote + 1.4f, x + cote - 1.4f, bas - 1.4f, couleur, 1.5f);
            trait(page, x + 1.4f, bas - 1.4f, x + cote - 1.4f, bas - cote + 1.4f, couleur, 1.5f);
        }
        ecrire(page, libelle, x + 11.5f, y, police, TAILLE_TEXTE, couleur);
        return x + 11.5f + police.getWidthPoint(libelle, TAILLE_TEXTE);
    }

    private static void titreSection(PdfContentByte page, String numero, String libelle, float y) {
        ecrire(page, numero, TEXTE_GAUCHE, y, GRAS, TAILLE_SECTION, BLEU_SECTION);
        ecrire(page, libelle, 72, y, GRAS, TAILLE_SECTION, BLEU_SECTION);
    }

    private static void bandeau(PdfContentByte page, float haut, float bas) {
        remplir(page, GAUCHE, haut, DROITE, bas, FOND_TITRE);
    }

    private static void remplir(PdfContentByte page, float gauche, float haut, float droite, float bas, Color fond) {
        page.saveState();
        page.setColorFill(fond);
        page.rectangle(gauche, HAUTEUR_PAGE - bas, droite - gauche, bas - haut);
        page.fill();
        page.restoreState();
    }

    private static void cadre(PdfContentByte page, float gauche, float haut, float droite, float bas, Color bord, float epaisseur) {
        page.saveState();
        page.setColorStroke(bord);
        page.setLineWidth(epaisseur);
        page.rectangle(gauche, HAUTEUR_PAGE - bas, droite - gauche, bas - haut);
        page.stroke();
        page.restoreState();
    }

    private static void filet(PdfContentByte page, float x1, float y1, float x2, float y2) {
        trait(page, x1, y1, x2, y2, FILET, 0.5f);
    }

    private static void trait(PdfContentByte page, float x1, float y1, float x2, float y2, Color couleur, float epaisseur) {
        page.saveState();
        page.setColorStroke(couleur);
        page.setLineWidth(epaisseur);
        page.moveTo(x1, HAUTEUR_PAGE - y1);
        page.lineTo(x2, HAUTEUR_PAGE - y2);
        page.stroke();
        page.restoreState();
    }

    private static void poserImage(PdfContentByte page, Image image, float gauche, float haut) {
        image.setAbsolutePosition(gauche, HAUTEUR_PAGE - haut - image.getScaledHeight());
        page.addImage(image);
    }

    private static Paragraph puce(Chunk... morceaux) {
        Paragraph paragraphe = new Paragraph();
        paragraphe.setLeading(13.8f);
        paragraphe.setIndentationLeft(8.2f);
        paragraphe.setFirstLineIndent(-8.2f);
        paragraphe.add(new Chunk("•  ", new Font(NORMAL, 9, Font.NORMAL, TEXTE)));
        for (Chunk morceau : morceaux) {
            paragraphe.add(morceau);
        }
        return paragraphe;
    }

    /** Coule des paragraphes sur la largeur des cadres, entre deux hauteurs. */
    private static void colonne(PdfContentByte page, float haut, float bas, Paragraph... paragraphes) throws DocumentException {
        ColumnText colonne = new ColumnText(page);
        colonne.setSimpleColumn(TEXTE_GAUCHE, HAUTEUR_PAGE - bas, TEXTE_DROITE, HAUTEUR_PAGE - haut);
        for (Paragraph paragraphe : paragraphes) {
            colonne.addElement(paragraphe);
        }
        colonne.go();
    }
}
