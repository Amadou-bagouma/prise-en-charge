package com.mycompany.myapp.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.mycompany.myapp.domain.enumeration.GroupeAgent;
import com.mycompany.myapp.domain.enumeration.Sexe;
import com.mycompany.myapp.domain.enumeration.StatutAgent;
import com.mycompany.myapp.domain.enumeration.StatutValidationAgent;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Month;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;

/**
 * A Agent.
 */
@Entity
@Table(name = "agent")
@Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
@SuppressWarnings("common-java:DuplicatedBlocks")
public class Agent extends AbstractAuditingEntity<Long> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @NotNull
    @Column(name = "matricule", nullable = false, unique = true)
    private String matricule;

    @NotNull
    @Column(name = "nom", nullable = false)
    private String nom;

    @NotNull
    @Column(name = "prenom", nullable = false)
    private String prenom;

    @Column(name = "date_naissance")
    private LocalDate dateNaissance;

    @Size(max = 255)
    @Column(name = "lieu_naissance", length = 255)
    private String lieuNaissance;

    @Enumerated(EnumType.STRING)
    @Column(name = "sexe")
    private Sexe sexe;

    @Enumerated(EnumType.STRING)
    @Column(name = "groupe")
    private GroupeAgent groupe;

    @Column(name = "date_embauche")
    private LocalDate dateEmbauche;

    @Column(name = "telephone")
    private String telephone;

    @Column(name = "personne_a_contacter")
    private String personneAContacter;

    @Column(name = "groupe_sanguin", length = 3)
    private String groupeSanguin;

    @ManyToOne(fetch = FetchType.LAZY)
    private Fonction fonction;

    @Lob
    @Column(name = "photo")
    private byte[] photo;

    @Column(name = "photo_content_type")
    private String photoContentType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JsonIgnoreProperties(value = { "region" }, allowSetters = true)
    private Direction direction;

    @ManyToOne(fetch = FetchType.LAZY)
    private Gestion gestion;

    /**
     * Situation au regard de la couverture medicale. Jamais nulle : un dossier sans situation
     * connue laisserait le guichet decider au cas par cas.
     */
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false)
    private StatutAgent statut = StatutAgent.ACTIF;

    /** Date du dernier changement de situation. */
    @Column(name = "date_statut")
    private Instant dateStatut;

    /**
     * Motif du dernier changement. Exige des que l'on sort de ACTIF : une radiation sans raison
     * ecrite est incontestable au guichet et inexplicable six mois plus tard.
     */
    @Column(name = "motif_statut", length = 500)
    private String motifStatut;

    /** Etat du dossier de l'agent dans le circuit de validation. */
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "statut_validation", nullable = false)
    private StatutValidationAgent statutValidation = StatutValidationAgent.EN_SAISIE;

    /** Date a laquelle le dossier de l'agent a ete valide. */
    @Column(name = "date_validation")
    private Instant dateValidation;

    /**
     * Pour une date de naissance au 1er janvier : vrai si l'agent est « ne vers » cette annee, dont seul
     * l'an est connu, faux s'il est reellement ne ce jour-la, absent tant que ce n'est pas precise.
     */
    @Column(name = "ne_vers")
    private Boolean neVers;

    /**
     * Agent d'un autre organisme venu servir a la CNSS. Il part a la retraite dans son organisme
     * d'origine : la fin de droit pour retraite ne s'applique pas a lui. A ne pas confondre avec
     * la fin de droit DETACHEMENT, qui vise un agent de la CNSS parti servir ailleurs.
     */
    @Column(name = "detache", nullable = false)
    private boolean detache;

    /** L'organisme d'ou vient un agent detache a la CNSS. */
    @Column(name = "organisme_origine", length = 255)
    private String organismeOrigine;

    // jhipster-needle-entity-add-field - JHipster will add fields here

    public Long getId() {
        return this.id;
    }

    public Agent id(Long id) {
        this.setId(id);
        return this;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getMatricule() {
        return this.matricule;
    }

    public Agent matricule(String matricule) {
        this.setMatricule(matricule);
        return this;
    }

    public void setMatricule(String matricule) {
        this.matricule = matricule;
    }

    public String getNom() {
        return this.nom;
    }

    public Agent nom(String nom) {
        this.setNom(nom);
        return this;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return this.prenom;
    }

    public Agent prenom(String prenom) {
        this.setPrenom(prenom);
        return this;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public LocalDate getDateNaissance() {
        return this.dateNaissance;
    }

    public Agent dateNaissance(LocalDate dateNaissance) {
        this.setDateNaissance(dateNaissance);
        return this;
    }

    public void setDateNaissance(LocalDate dateNaissance) {
        this.dateNaissance = dateNaissance;
    }

    public String getLieuNaissance() {
        return this.lieuNaissance;
    }

    public Agent lieuNaissance(String lieuNaissance) {
        this.setLieuNaissance(lieuNaissance);
        return this;
    }

    public void setLieuNaissance(String lieuNaissance) {
        this.lieuNaissance = lieuNaissance;
    }

    public Sexe getSexe() {
        return this.sexe;
    }

    public Agent sexe(Sexe sexe) {
        this.setSexe(sexe);
        return this;
    }

    public void setSexe(Sexe sexe) {
        this.sexe = sexe;
    }

    public GroupeAgent getGroupe() {
        return this.groupe;
    }

    public Agent groupe(GroupeAgent groupe) {
        this.setGroupe(groupe);
        return this;
    }

    public void setGroupe(GroupeAgent groupe) {
        this.groupe = groupe;
    }

    public LocalDate getDateEmbauche() {
        return this.dateEmbauche;
    }

    public Agent dateEmbauche(LocalDate dateEmbauche) {
        this.setDateEmbauche(dateEmbauche);
        return this;
    }

    public void setDateEmbauche(LocalDate dateEmbauche) {
        this.dateEmbauche = dateEmbauche;
    }

    public String getTelephone() {
        return this.telephone;
    }

    public Agent telephone(String telephone) {
        this.setTelephone(telephone);
        return this;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    public String getPersonneAContacter() {
        return this.personneAContacter;
    }

    public Agent personneAContacter(String personneAContacter) {
        this.setPersonneAContacter(personneAContacter);
        return this;
    }

    public void setPersonneAContacter(String personneAContacter) {
        this.personneAContacter = personneAContacter;
    }

    public String getGroupeSanguin() {
        return this.groupeSanguin;
    }

    public Agent groupeSanguin(String groupeSanguin) {
        this.setGroupeSanguin(groupeSanguin);
        return this;
    }

    public void setGroupeSanguin(String groupeSanguin) {
        this.groupeSanguin = groupeSanguin;
    }

    public Fonction getFonction() {
        return this.fonction;
    }

    public Agent fonction(Fonction fonction) {
        this.setFonction(fonction);
        return this;
    }

    public void setFonction(Fonction fonction) {
        this.fonction = fonction;
    }

    public byte[] getPhoto() {
        return this.photo;
    }

    public Agent photo(byte[] photo) {
        this.setPhoto(photo);
        return this;
    }

    public void setPhoto(byte[] photo) {
        this.photo = photo;
    }

    public String getPhotoContentType() {
        return this.photoContentType;
    }

    public Agent photoContentType(String photoContentType) {
        this.setPhotoContentType(photoContentType);
        return this;
    }

    public void setPhotoContentType(String photoContentType) {
        this.photoContentType = photoContentType;
    }

    public Direction getDirection() {
        return this.direction;
    }

    public void setDirection(Direction direction) {
        this.direction = direction;
    }

    public Agent direction(Direction direction) {
        this.setDirection(direction);
        return this;
    }

    public Gestion getGestion() {
        return this.gestion;
    }

    public void setGestion(Gestion gestion) {
        this.gestion = gestion;
    }

    public Agent gestion(Gestion gestion) {
        this.setGestion(gestion);
        return this;
    }

    public StatutAgent getStatut() {
        return this.statut;
    }

    public void setStatut(StatutAgent statut) {
        this.statut = statut;
    }

    public Agent statut(StatutAgent statut) {
        this.setStatut(statut);
        return this;
    }

    public Instant getDateStatut() {
        return this.dateStatut;
    }

    public void setDateStatut(Instant dateStatut) {
        this.dateStatut = dateStatut;
    }

    public Agent dateStatut(Instant dateStatut) {
        this.setDateStatut(dateStatut);
        return this;
    }

    public String getMotifStatut() {
        return this.motifStatut;
    }

    public void setMotifStatut(String motifStatut) {
        this.motifStatut = motifStatut;
    }

    public Agent motifStatut(String motifStatut) {
        this.setMotifStatut(motifStatut);
        return this;
    }

    public StatutValidationAgent getStatutValidation() {
        return statutValidation;
    }

    public void setStatutValidation(StatutValidationAgent statutValidation) {
        this.statutValidation = statutValidation;
    }

    public Agent statutValidation(StatutValidationAgent statutValidation) {
        this.setStatutValidation(statutValidation);
        return this;
    }

    public Instant getDateValidation() {
        return dateValidation;
    }

    public void setDateValidation(Instant dateValidation) {
        this.dateValidation = dateValidation;
    }

    public Boolean getNeVers() {
        return neVers;
    }

    public void setNeVers(Boolean neVers) {
        this.neVers = neVers;
    }

    /**
     * Le jour ou l'agent part a la retraite, ou {@code null} si la regle ne le concerne pas : detache a la
     * CNSS, ou date de naissance inconnue.
     *
     * <p>« Ne vers » une annee, il est enregistre au 1er janvier alors qu'il a pu naitre jusqu'en decembre :
     * sa retraite est reportee au 31 decembre, pour ne pas lui retirer de mois de couverture.
     */
    public LocalDate dateRetraite(int age) {
        if (detache || dateNaissance == null) {
            return null;
        }
        LocalDate anniversaire = dateNaissance.plusYears(age);
        return Boolean.TRUE.equals(neVers) ? LocalDate.of(anniversaire.getYear(), Month.DECEMBER, 31) : anniversaire;
    }

    public boolean isDetache() {
        return detache;
    }

    public void setDetache(boolean detache) {
        this.detache = detache;
    }

    public String getOrganismeOrigine() {
        return organismeOrigine;
    }

    public void setOrganismeOrigine(String organismeOrigine) {
        this.organismeOrigine = organismeOrigine;
    }

    // jhipster-needle-entity-add-getters-setters - JHipster will add getters and setters here

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Agent)) {
            return false;
        }
        return getId() != null && getId().equals(((Agent) o).getId());
    }

    @Override
    public int hashCode() {
        // see https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/
        return getClass().hashCode();
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "Agent{" +
            "id=" + getId() +
            ", matricule='" + getMatricule() + "'" +
            ", nom='" + getNom() + "'" +
            ", prenom='" + getPrenom() + "'" +
            ", dateNaissance='" + getDateNaissance() + "'" +
            ", lieuNaissance='" + getLieuNaissance() + "'" +
            ", sexe='" + getSexe() + "'" +
            ", groupe='" + getGroupe() + "'" +
            ", dateEmbauche='" + getDateEmbauche() + "'" +
            ", telephone='" + getTelephone() + "'" +
            ", personneAContacter='" + getPersonneAContacter() + "'" +
            ", groupeSanguin='" + getGroupeSanguin() + "'" +
            ", statut='" + getStatut() + "'" +
            ", detache='" + isDetache() + "'" +
            "}";
    }
}
