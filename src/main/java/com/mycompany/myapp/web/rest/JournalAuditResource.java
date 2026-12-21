package com.mycompany.myapp.web.rest;

import com.mycompany.myapp.service.JournalAuditService;
import com.mycompany.myapp.service.dto.JournalAuditDTO;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tech.jhipster.web.util.PaginationUtil;

/** Read-only endpoint for the administrator audit journal. */
@RestController
@RequestMapping("/api/journaux-audit")
public class JournalAuditResource {

    private final JournalAuditService journalAuditService;

    public JournalAuditResource(JournalAuditService journalAuditService) {
        this.journalAuditService = journalAuditService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<List<JournalAuditDTO>> getAllJournalAudits(@org.springdoc.core.annotations.ParameterObject Pageable pageable) {
        Page<JournalAuditDTO> page = journalAuditService.findAll(pageable);
        HttpHeaders headers = PaginationUtil.generatePaginationHttpHeaders(ServletUriComponentsBuilder.fromCurrentRequest(), page);
        return ResponseEntity.ok().headers(headers).body(page.getContent());
    }
}
