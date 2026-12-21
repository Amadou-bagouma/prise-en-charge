package com.mycompany.myapp.service.dto;

import com.mycompany.myapp.config.Constants;
import com.mycompany.myapp.domain.Agent;
import com.mycompany.myapp.domain.Authority;
import com.mycompany.myapp.domain.Profil;
import com.mycompany.myapp.domain.Region;
import com.mycompany.myapp.domain.User;
import jakarta.validation.constraints.*;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A DTO representing a user, with his authorities.
 */
public class AdminUserDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    @NotBlank
    @Pattern(regexp = Constants.LOGIN_REGEX)
    @Size(min = 1, max = 50)
    private String login;

    @Size(max = 50)
    private String firstName;

    @Size(max = 50)
    private String lastName;

    /**
     * Le courriel du compte, facultatif.
     *
     * <p>Tous les agents n'en ont pas, et l'exiger obligeait a en inventer un. Sans adresse, la
     * reinitialisation du mot de passe passe par l'administration plutot que par un envoi.
     */
    @Email
    @Size(min = 5, max = 254)
    private String email;

    @Size(max = 256)
    private String imageUrl;

    /**
     * Signature image of a DRH/infirmerie validator, printed on the demande's PDF report.
     */
    private byte[] signature;

    private String signatureContentType;

    private boolean activated = false;

    /**
     * Initial password set by an admin when creating a user (instead of the default random
     * password + email reset link). Write-only: never populated from a {@link User}, and ignored
     * outside of user creation. Bounds mirror {@code ManagedUserVM.PASSWORD_MIN_LENGTH/MAX_LENGTH}.
     */
    @Size(min = 8, max = 100)
    private String password;

    /**
     * The profil (bundle of authorities) to assign this user. Mandatory when an admin creates or
     * updates a user (see {@code UserService}); ignored - and always overridden server-side - on
     * public self-registration, where a caller must never be able to pick their own authorities.
     */
    private ProfilDTO profil;

    /**
     * L'agent dont ce compte est l'acces personnel, s'il en est un.
     *
     * <p>Facultatif : la plupart des comptes sont ceux du personnel administratif, qui instruit
     * les dossiers des autres sans etre lui-meme beneficiaire. Renseigne, il decide de ce que
     * l'espace personnel montre - voir {@code PerimetreAgent}.
     */
    private AgentDTO agent;

    /**
     * La region du compte, qui borne ce qu'il voit - voir {@code PerimetreAgent}.
     *
     * <p>Obligatoire sauf pour un administrateur. Pour un compte rattache a un agent, celle que
     * l'on envoie est ignoree : c'est la region de la direction de l'agent qui s'applique.
     */
    private RegionDTO region;

    private boolean mustChangePassword = false;

    @Size(min = 2, max = 10)
    private String langKey;

    private String createdBy;

    private Instant createdDate;

    private String lastModifiedBy;

    private Instant lastModifiedDate;

    private Set<String> authorities;

    public AdminUserDTO() {
        // Empty constructor needed for Jackson.
    }

    public AdminUserDTO(User user) {
        this.id = user.getId();
        this.login = user.getLogin();
        this.firstName = user.getFirstName();
        this.lastName = user.getLastName();
        this.email = user.getEmail();
        this.activated = user.isActivated();
        this.mustChangePassword = user.isMustChangePassword();
        this.imageUrl = user.getImageUrl();
        this.signature = user.getSignature();
        this.signatureContentType = user.getSignatureContentType();
        this.langKey = user.getLangKey();
        this.createdBy = user.getCreatedBy();
        this.createdDate = user.getCreatedDate();
        this.lastModifiedBy = user.getLastModifiedBy();
        this.lastModifiedDate = user.getLastModifiedDate();
        this.authorities = user.getAuthorities().stream().map(Authority::getName).collect(Collectors.toSet());
        this.profil = toProfilDTO(user.getProfil());
        this.agent = toAgentDTO(user.getAgent());
        this.region = toRegionDTO(user.getRegion());
    }

    private static RegionDTO toRegionDTO(Region region) {
        if (region == null) {
            return null;
        }
        RegionDTO dto = new RegionDTO();
        dto.setId(region.getId());
        dto.setNom(region.getNom());
        return dto;
    }

    /**
     * L'agent, reduit a ce qui l'identifie.
     *
     * <p>Ni sa direction, ni sa situation, ni ses ayants droit : la fiche du compte sert a
     * choisir un agent, pas a le consulter. Les charger rapatrierait un dossier entier pour
     * afficher un matricule.
     */
    private static AgentDTO toAgentDTO(Agent agent) {
        if (agent == null) {
            return null;
        }
        AgentDTO dto = new AgentDTO();
        dto.setId(agent.getId());
        dto.setMatricule(agent.getMatricule());
        dto.setNom(agent.getNom());
        dto.setPrenom(agent.getPrenom());
        return dto;
    }

    private static ProfilDTO toProfilDTO(Profil profil) {
        if (profil == null) {
            return null;
        }
        ProfilDTO dto = new ProfilDTO();
        dto.setId(profil.getId());
        dto.setNom(profil.getNom());
        dto.setDescription(profil.getDescription());
        dto.setAuthorities(profil.getAuthorities().stream().map(Authority::getName).collect(Collectors.toSet()));
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public byte[] getSignature() {
        return signature;
    }

    public void setSignature(byte[] signature) {
        this.signature = signature;
    }

    public String getSignatureContentType() {
        return signatureContentType;
    }

    public void setSignatureContentType(String signatureContentType) {
        this.signatureContentType = signatureContentType;
    }

    public boolean isActivated() {
        return activated;
    }

    public void setActivated(boolean activated) {
        this.activated = activated;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public void setMustChangePassword(boolean mustChangePassword) {
        this.mustChangePassword = mustChangePassword;
    }

    public String getLangKey() {
        return langKey;
    }

    public void setLangKey(String langKey) {
        this.langKey = langKey;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(Instant createdDate) {
        this.createdDate = createdDate;
    }

    public String getLastModifiedBy() {
        return lastModifiedBy;
    }

    public void setLastModifiedBy(String lastModifiedBy) {
        this.lastModifiedBy = lastModifiedBy;
    }

    public Instant getLastModifiedDate() {
        return lastModifiedDate;
    }

    public void setLastModifiedDate(Instant lastModifiedDate) {
        this.lastModifiedDate = lastModifiedDate;
    }

    public Set<String> getAuthorities() {
        return authorities;
    }

    public void setAuthorities(Set<String> authorities) {
        this.authorities = authorities;
    }

    public ProfilDTO getProfil() {
        return profil;
    }

    public void setProfil(ProfilDTO profil) {
        this.profil = profil;
    }

    public AgentDTO getAgent() {
        return agent;
    }

    public void setAgent(AgentDTO agent) {
        this.agent = agent;
    }

    public RegionDTO getRegion() {
        return region;
    }

    public void setRegion(RegionDTO region) {
        this.region = region;
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "AdminUserDTO{" +
            "login='" + login + '\'' +
            ", firstName='" + firstName + '\'' +
            ", lastName='" + lastName + '\'' +
            ", email='" + email + '\'' +
            ", imageUrl='" + imageUrl + '\'' +
            ", activated=" + activated +
            ", mustChangePassword=" + mustChangePassword +
            ", langKey='" + langKey + '\'' +
            ", createdBy=" + createdBy +
            ", createdDate=" + createdDate +
            ", lastModifiedBy='" + lastModifiedBy + '\'' +
            ", lastModifiedDate=" + lastModifiedDate +
            ", authorities=" + authorities +
            ", profil=" + (profil == null ? null : profil.getNom()) +
            ", agent=" + (agent == null ? null : agent.getMatricule()) +
            "}";
    }
}
