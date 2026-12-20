package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.HistoriqueAction;
import com.mycompany.myapp.domain.TypeSoin;
import com.mycompany.myapp.domain.User;
import com.mycompany.myapp.domain.enumeration.LienParente;
import com.mycompany.myapp.domain.enumeration.StatutDemande;
import com.mycompany.myapp.repository.DemandePriseEnChargeRepository;
import com.mycompany.myapp.repository.HistoriqueActionRepository;
import com.mycompany.myapp.web.rest.errors.BadRequestAlertException;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.openpdf.text.BadElementException;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfGState;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates the PDF "Prise en charge des soins medicaux", reproducing the official CNSS paper form.
 */
@Service
@Transactional(readOnly = true)
public class RapportDemandeService {

    private static final Logger LOG = LoggerFactory.getLogger(RapportDemandeService.class);

    private static final String ENTITY_NAME = "demandePriseEnCharge";

    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * Optional CNSS logo, printed top-left of the report. Drop a PNG/JPG file at this
     * classpath location (src/main/resources/static/content/images/logo-cnss.png) to
     * have it appear automatically; the report renders fine without it.
     */
    private static final String LOGO_CLASSPATH = "static/content/images/logo-cnss.png";

    /**
     * Les quatre categories imprimees sur l'imprime officiel, dans son ordre et avec ses
     * libelles. Elles sont reperees par le code du referentiel, pas par le libelle : celui-ci
     * peut etre reformule par l'administration sans que l'imprime change.
     */
    private static final Map<String, String> CATEGORIES_IMPRIME = new LinkedHashMap<>();

    static {
        CATEGORIES_IMPRIME.put(TypeSoin.CODE_CONSULTATIONS, "CONSULTATIONS");
        CATEGORIES_IMPRIME.put(TypeSoin.CODE_EXAMENS_MEDICAUX, "EXAMENS MEDICAUX");
        CATEGORIES_IMPRIME.put(TypeSoin.CODE_INTERVENTION_CHIRURGICALE, "INTERVENTION CHIRURGICALE");
        CATEGORIES_IMPRIME.put(TypeSoin.CODE_HOSPITALISATION, "HOSPITALISATION");
    }

    private final DemandePriseEnChargeRepository demandePriseEnChargeRepository;

    private final HistoriqueActionRepository historiqueActionRepository;

    public RapportDemandeService(
        DemandePriseEnChargeRepository demandePriseEnChargeRepository,
        HistoriqueActionRepository historiqueActionRepository
    ) {
        this.demandePriseEnChargeRepository = demandePriseEnChargeRepository;
        this.historiqueActionRepository = historiqueActionRepository;
    }

    /**
     * Builds the PDF report for the given demande.
     *
     * @param demandeId the id of the demande.
     * @return the PDF file content.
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

        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document(PageSize.A4, 50, 50, 40, 40);
            PdfWriter writer = PdfWriter.getInstance(document, out);
            if (!validee) {
                writer.setPageEvent(new FiligraneBrouillon());
            }
            document.open();

            Font titleFont = new Font(Font.HELVETICA, 14, Font.BOLD | Font.UNDERLINE);
            Font headerFont = new Font(Font.HELVETICA, 10, Font.BOLD);
            Font bodyFont = new Font(Font.HELVETICA, 11, Font.NORMAL);
            Font bodyBoldFont = new Font(Font.HELVETICA, 11, Font.BOLD);
            Font noteFont = new Font(Font.HELVETICA, 9, Font.ITALIC);
            Font underlineFont = new Font(Font.HELVETICA, 10, Font.BOLD | Font.UNDERLINE);
            Font footerFont = new Font(Font.HELVETICA, 7, Font.NORMAL, Color.DARK_GRAY);

            document.add(header(demande, headerFont));

            Paragraph title = new Paragraph("PRISE EN CHARGE DES SOINS MEDICAUX", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingBefore(10);
            title.setSpacingAfter(20);
            document.add(title);

            Paragraph body = new Paragraph();
            body.setFont(bodyFont);
            body.setAlignment(Element.ALIGN_JUSTIFIED);
            body.setLeading(18);
            corpsAttestation(body, demande, agent, bodyFont, bodyBoldFont);
            document.add(body);

            document.add(Chunk.NEWLINE);
            document.add(casesTypeSoin(demande.getTypeSoins(), bodyFont));

            Paragraph note = new Paragraph(
                "N/B Cette prise en charge ne concerne en aucun cas l'achat d'appareillage ou autres protheses.",
                noteFont
            );
            note.setSpacingBefore(20);
            document.add(note);

            Paragraph joindre = new Paragraph("Joindre l'original de prise en charge a la facture", underlineFont);
            joindre.setAlignment(Element.ALIGN_CENTER);
            joindre.setSpacingBefore(30);
            joindre.setSpacingAfter(40);
            document.add(joindre);

            List<HistoriqueAction> historique = historiqueActionRepository.findByDemandeIdOrderByDateActionAsc(demandeId);
            User validateurDrh = dernierValidateur(historique, "VALIDATION_DRH");
            User validateurInfirmerie = dernierValidateur(historique, "VALIDATION_INFIRMERIE");
            document.add(signatures(underlineFont, validateurInfirmerie, validateurDrh));

            document.add(pied(footerFont));

            document.close();
            return out.toByteArray();
        } catch (DocumentException e) {
            throw new IllegalStateException("Impossible de generer le rapport PDF", e);
        }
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
            Font fontFiligrane = new Font(Font.HELVETICA, 54, Font.BOLD);
            canvas.setFontAndSize(fontFiligrane.getCalculatedBaseFont(false), 54);
            canvas.showTextAligned(Element.ALIGN_CENTER, "BROUILLON", 300, 420, 45);
            canvas.endText();
            canvas.restoreState();
        }
    }

    private PdfPTable header(DemandePriseEnCharge demande, Font headerFont) {
        PdfPTable table = new PdfPTable(new float[] { 1, 2, 1 });
        table.setWidthPercentage(100);

        PdfPCell logoCell = new PdfPCell();
        logoCell.setBorder(PdfPCell.NO_BORDER);
        Image logo = logoImage();
        if (logo != null) {
            logo.scaleToFit(70, 70);
            logoCell.addElement(logo);
        }
        table.addCell(logoCell);

        PdfPCell titleCell = new PdfPCell(new Phrase("CAISSE NATIONALE DE SECURITE SOCIALE", headerFont));
        titleCell.setBorder(PdfPCell.NO_BORDER);
        titleCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        titleCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        table.addCell(titleCell);

        PdfPCell refCell = new PdfPCell(new Phrase("N° " + demande.getReference(), headerFont));
        refCell.setBorder(PdfPCell.NO_BORDER);
        refCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        refCell.setVerticalAlignment(Element.ALIGN_TOP);
        table.addCell(refCell);

        return table;
    }

    private Image logoImage() {
        try (InputStream in = new ClassPathResource(LOGO_CLASSPATH).getInputStream()) {
            return Image.getInstance(in.readAllBytes());
        } catch (IOException | BadElementException e) {
            LOG.debug("No CNSS logo found at classpath:{} - printing the report without it", LOGO_CLASSPATH);
            return null;
        }
    }

    /**
     * The user who most recently performed the given workflow action (e.g. {@code VALIDATION_DRH})
     * on this demande, or {@code null} if it hasn't reached that step (or was resoumise before
     * anyone validated it again).
     */
    private User dernierValidateur(List<HistoriqueAction> historique, String action) {
        for (int i = historique.size() - 1; i >= 0; i--) {
            HistoriqueAction entry = historique.get(i);
            if (action.equals(entry.getAction())) {
                return entry.getUtilisateur();
            }
        }
        return null;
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

    private void corpsAttestation(Paragraph body, DemandePriseEnCharge demande, Agent agent, Font normal, Font bold) {
        body.add(
            new Chunk("Je Soussigne le Directeur des Ressources Humaines de la Caisse Nationale de Securite Sociale atteste que ", normal)
        );
        body.add(new Chunk(agent.getNom() + " " + agent.getPrenom(), bold));
        body.add(new Chunk(" Mle ", normal));
        body.add(new Chunk(agent.getMatricule(), bold));
        body.add(new Chunk(" est en service a la Caisse Nationale de Securite Sociale", normal));
        // La date d'entree a la CNSS : sans date d'embauche connue, la phrase reste juste en l'omettant.
        if (agent.getDateEmbauche() != null) {
            body.add(new Chunk(" depuis le ", normal));
            body.add(new Chunk(agent.getDateEmbauche().format(FORMAT_DATE), bold));
        }
        if (agent.getFonction() != null) {
            body.add(new Chunk(" en qualite de ", normal));
            body.add(new Chunk(agent.getFonction().getLibelle(), bold));
        }
        body.add(
            new Chunk(
                ". Les soins medicaux occasionnes par lui ou sa famille sont pris en charge par la Caisse Nationale de Securite Sociale.\n\n",
                normal
            )
        );

        body.add(new Chunk("Cette prise en charge couvre les prestations medicales fournies par", normal));
        if (demande.getEtablissementSante() != null) {
            body.add(new Chunk(" (", normal));
            body.add(new Chunk(demande.getEtablissementSante().getNom(), bold));
            body.add(new Chunk(")", normal));
        }
        if (demande.getAyantDroit() != null) {
            body.add(new Chunk(" au benefice de " + lienBeneficiaire(demande.getAyantDroit().getLien()) + " ", normal));
            body.add(new Chunk(demande.getAyantDroit().getNom() + " " + demande.getAyantDroit().getPrenom(), bold));
        }
        body.add(new Chunk(".", normal));
    }

    private String lienBeneficiaire(LienParente lien) {
        if (lien == null) {
            return "son proche";
        }
        return switch (lien) {
            case ENFANT -> "son enfant";
            case ADOPTE -> "son enfant adoptif";
            case CONJOINT -> "son (sa) conjoint(e)";
            case ENFANT_EN_CHARGE -> "son enfant à charge";
        };
    }

    /**
     * Les cases a cocher de l'imprime officiel.
     *
     * <p>Les quatre categories de l'imprime sont toujours imprimees, dans l'ordre de l'imprime
     * et avec son libelle a lui, cochees ou non : une attestation doit rester superposable au
     * formulaire papier. Elles sont retrouvees par leur code, qui ne bouge pas quand
     * l'administration reformule un libelle.
     *
     * <p>Un type ajoute au referentiel depuis n'est pas dans l'imprime : il est imprime a la
     * suite, avec son libelle, plutot que passe sous silence.
     */
    private PdfPTable casesTypeSoin(Set<TypeSoin> typeSoins, Font font) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingBefore(10);
        table.getDefaultCell().setBorder(PdfPCell.NO_BORDER);
        table.getDefaultCell().setPaddingBottom(12);

        Set<String> codesDemandes = typeSoins.stream().map(TypeSoin::getCode).filter(Objects::nonNull).collect(Collectors.toSet());

        for (Map.Entry<String, String> categorie : CATEGORIES_IMPRIME.entrySet()) {
            caseACocher(table, categorie.getValue(), codesDemandes.contains(categorie.getKey()), font);
        }

        typeSoins
            .stream()
            .filter(typeSoin -> typeSoin.getCode() == null || !CATEGORIES_IMPRIME.containsKey(typeSoin.getCode()))
            .sorted(
                Comparator.comparing(TypeSoin::getOrdre, Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(
                    TypeSoin::getLibelle,
                    Comparator.nullsLast(Comparator.naturalOrder())
                )
            )
            .forEach(typeSoin -> caseACocher(table, String.valueOf(typeSoin.getLibelle()).toUpperCase(Locale.FRENCH), true, font));

        return table;
    }

    private void caseACocher(PdfPTable table, String libelle, boolean cochee, Font font) {
        Phrase phrase = new Phrase();
        phrase.add(new Chunk(cochee ? "[X] " : "[ ] ", new Font(Font.HELVETICA, 12, Font.BOLD)));
        phrase.add(new Chunk(libelle, font));
        PdfPCell cell = new PdfPCell(phrase);
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.setPaddingBottom(12);
        table.addCell(cell);
    }

    private PdfPTable signatures(Font font, User validateurInfirmerie, User validateurDrh) {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);

        table.addCell(signatureCell("VISA DU MEDECIN CNSS", validateurInfirmerie, font, false));
        table.addCell(signatureCell("LE DIRECTEUR DES RESSOURCES HUMAINES", validateurDrh, font, true));

        return table;
    }

    private PdfPCell signatureCell(String libelle, User validateur, Font font, boolean centree) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(PdfPCell.NO_BORDER);
        cell.setMinimumHeight(70);
        // In composite mode the cell's own alignment is ignored: each element carries its own.
        Paragraph titre = new Paragraph(libelle, font);
        titre.setAlignment(centree ? Element.ALIGN_CENTER : Element.ALIGN_LEFT);
        cell.addElement(titre);
        Image signature = signatureImage(validateur);
        if (signature != null) {
            signature.scaleToFit(120, 50);
            signature.setSpacingBefore(4);
            signature.setAlignment(centree ? Image.MIDDLE : Image.LEFT);
            cell.addElement(signature);
        }
        return cell;
    }

    private Paragraph pied(Font footerFont) {
        Paragraph footer = new Paragraph();
        footer.setFont(footerFont);
        footer.setAlignment(Element.ALIGN_CENTER);
        footer.setSpacingBefore(30);
        footer.add("BP: 225 Niamey - Niger - tel : +227 20 73 35 17 / +227 20 73 35 18 - Fax : +227 20 73 42 44 - Email: cnss@intnet.ne\n");
        footer.add("Comptes Bancaires - BCEAO : 002618200 / 00120001 - ECOBANK : 01000029043012\n");
        footer.add("SONIBANK : 006401001 0251 4021 30 - BOA : 0115953002");
        return footer;
    }
}
