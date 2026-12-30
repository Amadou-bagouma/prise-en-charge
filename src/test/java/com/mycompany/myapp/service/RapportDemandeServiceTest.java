package com.mycompany.myapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.AyantDroit;
import com.mycompany.myapp.domain.CarteBeneficiaire;
import com.mycompany.myapp.domain.DemandePriseEnCharge;
import com.mycompany.myapp.domain.Direction;
import com.mycompany.myapp.domain.EtablissementSante;
import com.mycompany.myapp.domain.Fonction;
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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.core.io.ClassPathResource;

class RapportDemandeServiceTest {

    private final DemandePriseEnChargeRepository demandes = mock(DemandePriseEnChargeRepository.class);

    private final HistoriqueActionRepository historiques = mock(HistoriqueActionRepository.class);

    private final CarteBeneficiaireRepository cartes = mock(CarteBeneficiaireRepository.class);

    private final RapportDemandeService service = new RapportDemandeService(demandes, historiques, cartes);

    private final Instant creation = Instant.now().minus(2, ChronoUnit.DAYS);

    private Agent agent;

    private DemandePriseEnCharge demande;

    @BeforeEach
    void dossierValide() {
        Region region = new Region();
        region.setNom("Niamey");
        Direction direction = new Direction();
        direction.setNom("Direction de l'Informatique");
        direction.setRegion(region);
        Fonction fonction = new Fonction();
        fonction.setLibelle("Ingénieur");
        agent = new Agent();
        agent.setId(1L);
        agent.setMatricule("9999");
        agent.setNom("EXEMPLE");
        agent.setPrenom("Agent");
        agent.setDirection(direction);
        agent.setFonction(fonction);
        EtablissementSante etablissement = new EtablissementSante();
        etablissement.setNom("Clinique Exemple");

        demande = new DemandePriseEnCharge();
        demande.setId(7L);
        demande.setReference("PEC-TEST-0007");
        demande.setAgent(agent);
        demande.setEtablissementSante(etablissement);
        demande.setStatut(StatutDemande.VALIDEE);
        demande.setDateCreation(creation);
        demande.setDateEcheance(creation.plus(14, ChronoUnit.DAYS));
        demande.getTypeSoins().add(typeSoin(5L, TypeSoin.CODE_SOINS, "Soins"));
        when(demandes.findOneWithEagerRelationships(7L)).thenReturn(Optional.of(demande));
        List<HistoriqueAction> validations = List.of(
            validation("VALIDATION_INFIRMERIE", "MEDECIN"),
            validation("VALIDATION_DRH", "RESPONSABLE")
        );
        when(historiques.findByDemandeIdOrderByDateActionAsc(7L)).thenReturn(validations);
    }

    @Test
    void reprendLesRubriquesDuModeleOfficiel() throws IOException {
        // N'importe quelle image fait office de signature : elle doit tenir dans son cadre.
        byte[] image = new ClassPathResource("static/content/images/logo-cnss-rond.png").getContentAsByteArray();
        historiques.findByDemandeIdOrderByDateActionAsc(7L).forEach(trace -> trace.getUtilisateur().setSignature(image));

        assertThat(texteDuBon("agent"))
            .contains(
                "PRISE EN CHARGE DES SOINS MÉDICAUX",
                "BON N° PEC-TEST-0007",
                "Niamey, le ",
                "14 jours",
                jour(creation),
                jour(creation.plus(14, ChronoUnit.DAYS)),
                "EXEMPLE Agent",
                "Direction de l'Informatique",
                "Ingénieur",
                "Clinique Exemple",
                "CLAUSES DE VALIDITÉ",
                "surcharge annule ce bon",
                "nigérien en vigueur",
                "LE RESPONSABLE DE LA DRH",
                "MEDECIN Signataire",
                "RESPONSABLE Signataire"
            )
            .doesNotContain("BROUILLON");
    }

    @Test
    void lePatientEstLAyantDroitEtSaCarteEstCelleEnCoursDeValidite() throws IOException {
        AyantDroit enfant = new AyantDroit();
        enfant.setId(3L);
        enfant.setNom("EXEMPLE");
        enfant.setPrenom("Enfant");
        enfant.setLien(LienParente.ENFANT);
        enfant.setAgent(agent);
        demande.setAgent(null);
        demande.setAyantDroit(enfant);
        demande.getTypeSoins().add(typeSoin(4L, TypeSoin.CODE_HOSPITALISATION, "Hospitalisation"));
        demande.getTypeSoins().add(typeSoin(1100L, "KINE", "Kinésithérapie"));
        LocalDate aujourdHui = LocalDate.now();
        when(cartes.findByAyantDroitIdOrderByDateFinValiditeDesc(3L)).thenReturn(
            List.of(
                carte("NON-VALIDEE", StatutValidationCarte.EN_ATTENTE_VALIDATION_DRH_1, aujourdHui.plusYears(2)),
                carte("999931", StatutValidationCarte.VALIDEE, aujourdHui),
                carte("PERIMEE", StatutValidationCarte.VALIDEE, aujourdHui.minusDays(1))
            )
        );

        assertThat(texteDuBon("ayant-droit"))
            .contains("EXEMPLE Enfant", "999931", "Kinésithérapie")
            .doesNotContain("NON-VALIDEE", "PERIMEE");
    }

    @Test
    void unDossierIncompletSImprimeEnBrouillonSurUneSeulePage() throws IOException {
        demande.setStatut(StatutDemande.EN_SAISIE);
        demande.setDateEcheance(null);
        demande.setEtablissementSante(null);
        demande.getTypeSoins().clear();
        agent.setDirection(null);
        agent.setFonction(null);
        agent.setNom("NOM VRAIMENT TRES LONG ".repeat(12));
        when(historiques.findByDemandeIdOrderByDateActionAsc(7L)).thenReturn(List.of());

        assertThat(texteDuBon("brouillon")).contains("BROUILLON", "...................., le", "Cachet, nom et prénom du signataire");
    }

    @Test
    void laRegionEstCelleOuLaPriseEnChargeEstEtablie() throws IOException {
        Region zinder = new Region();
        zinder.setNom("Zinder");
        User gestionnaire = new User();
        gestionnaire.setRegion(zinder);
        demande.setGestionnaireCreateur(gestionnaire);
        assertThat(texteDuBon("region-du-createur")).contains("Zinder, le ").doesNotContain("Niamey, le ");

        // Ouvert par un compte national : la direction de l'agent, puis la structure sanitaire
        gestionnaire.setRegion(null);
        assertThat(texteDuBon("region-de-la-direction")).contains("Niamey, le ");
        agent.setDirection(null);
        demande.getEtablissementSante().setRegion(zinder);
        assertThat(texteDuBon("region-de-la-structure")).contains("Zinder, le ");
    }

    @Test
    void lesExamensDeLaboratoireEtLeTypeAutresOntDejaLeurCase() throws IOException {
        demande.getTypeSoins().clear();
        byte[] rienDeCoche = dessinDuBon("sans-type");
        demande.getTypeSoins().add(typeSoin(2L, "EXAMENS_LABORATOIRE", "Examens laboratoire"));
        demande.getTypeSoins().add(typeSoin(1200L, TypeSoin.CODE_AUTRES, "AUTRES"));

        assertThat(texteDuBon("examens-autres")).doesNotContain("Examens laboratoire", "AUTRES :");
        assertThat(dessinDuBon("examens-autres")).isNotEqualTo(rienDeCoche);
    }

    /** Les cases sont dessinees, pas ecrites : on compare donc le bon a celui d'un agent sans groupe. */
    @ParameterizedTest
    @EnumSource(GroupeAgent.class)
    void laCategorieSuitLeGroupeDeLAgentSeulementEnCasDHospitalisation(GroupeAgent groupe) throws IOException {
        byte[] sansGroupe = dessinDuBon("sans-groupe");
        agent.setGroupe(groupe);
        assertThat(dessinDuBon("sans-hospitalisation")).isEqualTo(sansGroupe);

        demande.getTypeSoins().add(typeSoin(4L, TypeSoin.CODE_HOSPITALISATION, "Hospitalisation"));
        byte[] avecGroupe = dessinDuBon("hospitalisation-" + groupe);
        agent.setGroupe(null);
        assertThat(avecGroupe).isNotEqualTo(dessinDuBon("hospitalisation-sans-groupe"));
    }

    @Test
    void unePriseEnChargePerimeeNeSImprimePas() {
        demande.setDateEcheance(Instant.now().minusSeconds(60));

        assertThatThrownBy(() -> service.genererRapport(7L)).isInstanceOf(BadRequestAlertException.class);
    }

    private byte[] dessinDuBon(String nom) throws IOException {
        texteDuBon(nom);
        PdfReader lecteur = new PdfReader(Files.readAllBytes(Path.of("target", "bons-exemple", nom + ".pdf")));
        try {
            return lecteur.getPageContent(1);
        } finally {
            lecteur.close();
        }
    }

    private String texteDuBon(String nom) throws IOException {
        byte[] pdf = service.genererRapport(7L);
        // Laisse sous target/ pour pouvoir comparer a l'oeil avec le modele papier.
        Files.write(Files.createDirectories(Path.of("target", "bons-exemple")).resolve(nom + ".pdf"), pdf);
        PdfReader lecteur = new PdfReader(pdf);
        try {
            assertThat(lecteur.getNumberOfPages()).isEqualTo(1);
            return new PdfTextExtractor(lecteur).getTextFromPage(1).replaceAll("\\s+", " ");
        } finally {
            lecteur.close();
        }
    }

    private static String jour(Instant instant) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy").format(instant.atZone(ZoneId.systemDefault()));
    }

    private static TypeSoin typeSoin(Long id, String code, String libelle) {
        TypeSoin typeSoin = new TypeSoin();
        typeSoin.setId(id);
        typeSoin.setCode(code);
        typeSoin.setLibelle(libelle);
        return typeSoin;
    }

    private static HistoriqueAction validation(String action, String nom) {
        User utilisateur = new User();
        utilisateur.setLogin("signataire");
        utilisateur.setLastName(nom);
        utilisateur.setFirstName("Signataire");
        HistoriqueAction trace = new HistoriqueAction();
        trace.setAction(action);
        trace.setDateAction(Instant.now());
        trace.setUtilisateur(utilisateur);
        return trace;
    }

    private static CarteBeneficiaire carte(String numero, StatutValidationCarte statut, LocalDate fin) {
        CarteBeneficiaire carte = new CarteBeneficiaire();
        carte.setNumeroCarte(numero);
        carte.setStatutValidation(statut);
        carte.setDateDebutValidite(fin.minusYears(3));
        carte.setDateFinValidite(fin);
        return carte;
    }
}
