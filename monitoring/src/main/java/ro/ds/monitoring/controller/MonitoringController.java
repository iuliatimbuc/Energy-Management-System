package ro.ds.monitoring.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import ro.ds.monitoring.dto.HourlyValue;
import ro.ds.monitoring.service.MonitoringService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/monitoring")
@Tag(name = "Monitorizare", description = "Consumul de energie pe ore. Necesita token JWT.")
public class MonitoringController {

    private final MonitoringService service;

    public MonitoringController(MonitoringService service) { this.service = service; }

    @Operation(summary = "Consumul total pe ore al unui utilizator, pentru o zi",
            description = "Suma tuturor dispozitivelor utilizatorului. Returneaza 24 de valori (ora 0-23, kWh). ADMIN sau CLIENT-ul respectiv.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "24 de valori orare"),
            @ApiResponse(responseCode = "400", description = "Data invalida"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Nu ai voie sa vezi datele acestui utilizator")
    })
    @GetMapping("/user/{userId}")
    public List<HourlyValue> userDay(
            @Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId,
            @Parameter(description = "Ziua (yyyy-MM-dd)", example = "2026-11-17")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.userDay(userId, date);
    }

    @Operation(summary = "Consumul pe ore al unui dispozitiv al utilizatorului, pentru o zi",
            description = "Returneaza 24 de valori (ora 0-23, kWh). ADMIN sau CLIENT-ul proprietar.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "24 de valori orare"),
            @ApiResponse(responseCode = "400", description = "Data invalida"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Nu ai voie sa vezi datele acestui utilizator"),
            @ApiResponse(responseCode = "404", description = "Dispozitivul nu exista sau nu apartine utilizatorului")
    })
    @GetMapping("/user/{userId}/devices/{deviceId}")
    public List<HourlyValue> deviceDay(
            @Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId,
            @Parameter(description = "Id-ul dispozitivului", example = "1") @PathVariable Long deviceId,
            @Parameter(description = "Ziua (yyyy-MM-dd)", example = "2026-11-17")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.deviceDay(userId, deviceId, date);
    }
}