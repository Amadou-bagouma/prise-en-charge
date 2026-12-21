package com.mycompany.myapp.service;

import com.mycompany.myapp.domain.JournalAudit;
import com.mycompany.myapp.repository.JournalAuditRepository;
import com.mycompany.myapp.security.SecurityUtils;
import com.mycompany.myapp.service.dto.JournalAuditDTO;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Writes audit records independently from the business transaction and exposes them read-only. */
@Service
public class JournalAuditService {

    private final JournalAuditRepository journalAuditRepository;

    public JournalAuditService(JournalAuditRepository journalAuditRepository) {
        this.journalAuditRepository = journalAuditRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void enregistrer(String methodeHttp, String ressource, String identifiantRessource, int statutHttp, String adresseIp) {
        JournalAudit journalAudit = new JournalAudit(
            Instant.now(),
            SecurityUtils.getCurrentUserLogin().orElse(null),
            methodeHttp,
            ressource,
            identifiantRessource,
            statutHttp,
            adresseIp
        );
        journalAuditRepository.save(journalAudit);
    }

    @Transactional(readOnly = true)
    public Page<JournalAuditDTO> findAll(Pageable pageable) {
        return journalAuditRepository.findAll(pageable).map(this::toDto);
    }

    private JournalAuditDTO toDto(JournalAudit journalAudit) {
        return new JournalAuditDTO(
            journalAudit.getId(),
            journalAudit.getDateAction(),
            journalAudit.getUtilisateur(),
            journalAudit.getMethodeHttp(),
            journalAudit.getRessource(),
            journalAudit.getIdentifiantRessource(),
            journalAudit.getStatutHttp(),
            journalAudit.getAdresseIp()
        );
    }
}
