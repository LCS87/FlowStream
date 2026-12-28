package com.flowstream.processing.web;

import com.flowstream.processing.dto.ProcessingDtos.BatchImportRequest;
import com.flowstream.processing.dto.ProcessingDtos.BatchJobResponse;
import com.flowstream.processing.security.AuthenticatedUser;
import com.flowstream.processing.service.BatchImportService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Importacao de lotes CSV/JSON (202 com relatorio da execucao). */
@RestController
@RequestMapping("/api/v1/batches")
public class BatchController {

    private final BatchImportService batchImportService;

    public BatchController(BatchImportService batchImportService) {
        this.batchImportService = batchImportService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','INTEGRATION_MANAGER','OPERATOR')")
    public ResponseEntity<BatchJobResponse> importBatch(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BatchImportRequest request) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        BatchJobResponse response = BatchJobResponse.from(
                batchImportService.importCsv(user.organizationId(), user.userId(), request.fileName(),
                        request.content()));
        return ResponseEntity.accepted().body(response);
    }

    @GetMapping("/{jobId}")
    public BatchJobResponse status(@AuthenticationPrincipal Jwt jwt, @PathVariable("jobId") String jobId) {
        AuthenticatedUser user = AuthenticatedUser.from(jwt);
        return BatchJobResponse.from(batchImportService.find(user.organizationId(), jobId));
    }
}
