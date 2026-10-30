package ro.ds.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ro.ds.user.dto.UserRequest;
import ro.ds.user.dto.UserResponse;
import ro.ds.user.service.UserService;

import java.util.List;

@RestController
@RequestMapping("/users")
@Tag(name = "Utilizatori", description = "Gestionarea utilizatorilor (CRUD). Necesita token JWT.")
public class UserController {

    private final UserService service;

    public UserController(UserService service) { this.service = service; }

    @Operation(summary = "Lista tuturor utilizatorilor", description = "Returneaza toti utilizatorii. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Lista de utilizatori"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN")
    })
    @GetMapping
    public List<UserResponse> getAll() { return service.findAll(); }

    @Operation(summary = "Utilizator dupa id", description = "ADMIN, sau CLIENT-ul care isi cere propriul profil.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilizatorul gasit"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Nu ai voie sa vezi acest utilizator"),
            @ApiResponse(responseCode = "404", description = "Utilizatorul nu exista")
    })
    @GetMapping("/{id}")
    public UserResponse getById(@Parameter(description = "Id-ul utilizatorului", example = "1") @PathVariable Long id) {
        return service.findById(id);
    }

    @Operation(summary = "Creare utilizator",
            description = "Creeaza utilizatorul, il inregistreaza in device-service si salveaza credentialele in auth-service. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Utilizator creat"),
            @ApiResponse(responseCode = "400", description = "Date invalide sau username/email deja existent"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN")
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody UserRequest req) { return service.create(req); }

    @Operation(summary = "Modificare utilizator",
            description = "Modifica datele si credentialele utilizatorului. Parola goala inseamna ca ramane cea veche. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilizator modificat"),
            @ApiResponse(responseCode = "400", description = "Date invalide sau username/email deja existent"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN"),
            @ApiResponse(responseCode = "404", description = "Utilizatorul nu exista")
    })
    @PutMapping("/{id}")
    public UserResponse update(@Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long id,
                               @Valid @RequestBody UserRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Stergere utilizator",
            description = "Sterge utilizatorul, ii elibereaza dispozitivele si ii sterge credentialele. Doar ADMIN.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Utilizator sters"),
            @ApiResponse(responseCode = "401", description = "Token lipsa sau invalid"),
            @ApiResponse(responseCode = "403", description = "Utilizatorul nu este ADMIN"),
            @ApiResponse(responseCode = "404", description = "Utilizatorul nu exista")
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long id) {
        service.delete(id);
    }
}