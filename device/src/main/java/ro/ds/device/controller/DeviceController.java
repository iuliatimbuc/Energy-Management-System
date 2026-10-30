package ro.ds.device.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ro.ds.device.dto.DeviceRequest;
import ro.ds.device.dto.DeviceResponse;
import ro.ds.device.service.DeviceService;

import java.util.List;

@RestController
@RequestMapping("/devices")
@Tag(name = "Dispozitive", description = "Gestionarea dispozitivelor (CRUD) si asocierea lor cu utilizatorii. Necesita token JWT.")
public class DeviceController {

    private final DeviceService service;

    public DeviceController(DeviceService service) { this.service = service; }

    @Operation(summary = "Lista tuturor dispozitivelor", description = "Returneaza toate dispozitivele. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de dispozitive"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN")
    })
    @GetMapping
    public List<DeviceResponse> getAll() { return service.findAll(); }

    @Operation(summary = "Dispozitiv dupa id", description = "Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dispozitivul gasit"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN"),
            @ApiResponse(responseCode = "404", description = "Dispozitivul nu exista")
    })
    @GetMapping("/{id}")
    public DeviceResponse getById(@Parameter(description = "Id-ul dispozitivului", example = "1") @PathVariable Long id) {
        return service.findById(id);
    }

    @Operation(summary = "Dispozitivele unui utilizator (pagina client)",
            description = "Returneaza dispozitivele asignate unui utilizator. ADMIN, sau CLIENT-ul care isi cere propriile dispozitive.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista dispozitivelor utilizatorului (poate fi goala)"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "CLIENT-ul cere dispozitivele altui utilizator")
    })
    @GetMapping("/user/{userId}")
    public List<DeviceResponse> getByUser(@Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId) {
        return service.findByUser(userId);
    }

    @Operation(summary = "Creare dispozitiv", description = "Creeaza un dispozitiv nou, neasignat. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Dispozitiv creat"),
            @ApiResponse(responseCode = "400", description = "Date invalide (ex: lipseste numele, maxConsumption <= 0)"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN")
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DeviceResponse create(@Valid @RequestBody DeviceRequest req) { return service.create(req); }

    @Operation(summary = "Modificare dispozitiv",
            description = "Modifica numele, descrierea, locatia si consumul maxim. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dispozitiv modificat"),
            @ApiResponse(responseCode = "400", description = "Date invalide"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN"),
            @ApiResponse(responseCode = "404", description = "Dispozitivul nu exista")
    })
    @PutMapping("/{id}")
    public DeviceResponse update(@Parameter(description = "Id-ul dispozitivului", example = "1") @PathVariable Long id,
                                 @Valid @RequestBody DeviceRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Stergere dispozitiv", description = "Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Dispozitiv sters"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN"),
            @ApiResponse(responseCode = "404", description = "Dispozitivul nu exista")
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Id-ul dispozitivului", example = "1") @PathVariable Long id) {
        service.delete(id);
    }

    @Operation(summary = "Asignare dispozitiv unui utilizator",
            description = "Leaga dispozitivul de un utilizator. Un dispozitiv apartine cel mult unui utilizator. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dispozitiv asignat"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN"),
            @ApiResponse(responseCode = "404", description = "Dispozitivul sau utilizatorul nu exista")
    })
    @PutMapping("/{deviceId}/assign/{userId}")
    public DeviceResponse assign(@Parameter(description = "Id-ul dispozitivului", example = "1") @PathVariable Long deviceId,
                                 @Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId) {
        return service.assign(deviceId, userId);
    }

    @Operation(summary = "Eliberare dispozitiv", description = "Dispozitivul ramane fara utilizator. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dispozitiv eliberat"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN"),
            @ApiResponse(responseCode = "404", description = "Dispozitivul nu exista")
    })
    @PutMapping("/{deviceId}/unassign")
    public DeviceResponse unassign(@Parameter(description = "Id-ul dispozitivului", example = "1") @PathVariable Long deviceId) {
        return service.unassign(deviceId);
    }

    // ---- interne: apelate de user-service ----

    @Operation(summary = "[intern] Elibereaza toate dispozitivele unui utilizator sters",
            description = "Apelat de user-service cand se sterge un utilizator.")
    @ApiResponse(responseCode = "204", description = "Dispozitive eliberate")
    @DeleteMapping("/user/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unassignAll(@Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId) {
        service.unassignAllFromUser(userId);
    }

    @Operation(summary = "[intern] Inregistreaza un utilizator nou in device-service",
            description = "Apelat de user-service cand se creeaza un utilizator.")
    @ApiResponse(responseCode = "201", description = "Id utilizator inregistrat")
    @PostMapping("/users/{userId}")
    @ResponseStatus(HttpStatus.CREATED)
    public void addUser(@Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId) {
        service.addUser(userId);
    }
}