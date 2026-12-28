package tn.esprit.dentalcare.coordination.web;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.AuditResponse;
import tn.esprit.dentalcare.coordination.service.AuditService;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    @GetMapping
    @ApiResponse(responseCode = "200", description = "Journal, du plus récent au plus ancien")
    public List<AuditResponse> lister() {
        return auditService.lister();
    }
}
