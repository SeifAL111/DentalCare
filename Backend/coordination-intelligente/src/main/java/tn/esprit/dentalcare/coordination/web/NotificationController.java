package tn.esprit.dentalcare.coordination.web;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.dentalcare.coordination.dto.CoordinationDtos.NotificationResponse;
import tn.esprit.dentalcare.coordination.service.NotificationService;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @GetMapping
    @ApiResponse(responseCode = "200", description = "Messages écrits pour les patients, ou pour un seul patient")
    public List<NotificationResponse> lister(@RequestParam(required = false) String patientId) {
        return service.lister(patientId);
    }
}
