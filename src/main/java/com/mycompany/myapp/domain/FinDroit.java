package com.mycompany.myapp.domain;

import com.mycompany.myapp.domain.enumeration.EtatFinDroit;
import com.mycompany.myapp.domain.enumeration.TypeFinDroit;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Une fin de droit, decidee pour un agent ou pour un ayant droit.
 *
 * <p>Garde la trace de la decision (cause, date d'effet, acte qui la fonde) independamment du
 * statut : le statut ne dit que l'etat present, cette table dit pourquoi et depuis quand, et
 * permet de programmer une fin de droit a une date future.
 *
 * <p>L'agent est toujours renseigne, y compris pour un ayant droit : c'est par lui qu'on
 * retrouve l'historique d'une famille.
 */
@Entity
@Table(name = "fin_droit")
public class FinDroit implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private TypeFinDroit type;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "etat", nullable = false, length = 20)
    private EtatFinDroit etat;

    @NotNull
    @Column(name = "date_effet", nullable = false)
    private LocalDate dateEffet;

    /** Le numero de l'acte (decision, arrete, acte de deces...). */
    @Column(name = "reference", length = 255)
    private String reference;

    @Column(name = "observation", length = 1000)
    private String observation;

    @NotNull
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Agent agent;

    /** Renseigne quand la fin de droit porte sur un ayant droit, vide quand elle porte sur l'agent. */
    @ManyToOne(fetch = FetchType.LAZY)
    private AyantDroit ayantDroit;

    @Column(name = "cree_par", length = 50)
    private String creePar;

    @NotNull
    @Column(name = "cree_le", nullable = false)
    private Instant creeLe;

    @Column(name = "applique_le")
    private Instant appliqueLe;

    /** Date a laquelle elle a ete annulee ou levee. */
    @Column(name = "cloture_le")
    private Instant clotureLe;

    @Column(name = "cloture_par", length = 50)
    private String cloturePar;

    @Column(name = "motif_cloture", length = 500)
    private String motifCloture;

    /** La decision qui reintegre l'agent, quand la fin de droit est levee. */
    @Column(name = "decision_reintegration", length = 255)
    private String decisionReintegration;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TypeFinDroit getType() {
        return type;
    }

    public void setType(TypeFinDroit type) {
        this.type = type;
    }

    public EtatFinDroit getEtat() {
        return etat;
    }

    public void setEtat(EtatFinDroit etat) {
        this.etat = etat;
    }

    public LocalDate getDateEffet() {
        return dateEffet;
    }

    public void setDateEffet(LocalDate dateEffet) {
        this.dateEffet = dateEffet;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public String getObservation() {
        return observation;
    }

    public void setObservation(String observation) {
        this.observation = observation;
    }

    public Agent getAgent() {
        return agent;
    }

    public void setAgent(Agent agent) {
        this.agent = agent;
    }

    public AyantDroit getAyantDroit() {
        return ayantDroit;
    }

    public void setAyantDroit(AyantDroit ayantDroit) {
        this.ayantDroit = ayantDroit;
    }

    public String getCreePar() {
        return creePar;
    }

    public void setCreePar(String creePar) {
        this.creePar = creePar;
    }

    public Instant getCreeLe() {
        return creeLe;
    }

    public void setCreeLe(Instant creeLe) {
        this.creeLe = creeLe;
    }

    public Instant getAppliqueLe() {
        return appliqueLe;
    }

    public void setAppliqueLe(Instant appliqueLe) {
        this.appliqueLe = appliqueLe;
    }

    public Instant getClotureLe() {
        return clotureLe;
    }

    public void setClotureLe(Instant clotureLe) {
        this.clotureLe = clotureLe;
    }

    public String getCloturePar() {
        return cloturePar;
    }

    public void setCloturePar(String cloturePar) {
        this.cloturePar = cloturePar;
    }

    public String getMotifCloture() {
        return motifCloture;
    }

    public void setMotifCloture(String motifCloture) {
        this.motifCloture = motifCloture;
    }

    public String getDecisionReintegration() {
        return decisionReintegration;
    }

    public void setDecisionReintegration(String decisionReintegration) {
        this.decisionReintegration = decisionReintegration;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FinDroit)) {
            return false;
        }
        return getId() != null && getId().equals(((FinDroit) o).getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "FinDroit{id=" + id + ", type=" + type + ", etat=" + etat + ", dateEffet=" + dateEffet + "}";
    }
}
