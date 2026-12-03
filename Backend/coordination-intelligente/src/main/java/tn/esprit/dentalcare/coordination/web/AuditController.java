package tn.esprit.dentalcare.coordination.web;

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
    public List<AuditResponse> lister() {
        return auditService.lister();
    }
}
