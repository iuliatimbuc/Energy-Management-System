package ro.ds.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ro.ds.auth.dto.*;
import ro.ds.auth.service.AuthService;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autentificare", description = "Login, inregistrare si gestionarea credentialelor")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) { this.service = service; }

    @Operation(summary = "Login", description = "Verifica username-ul si parola si returneaza un token JWT.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Autentificare reusita: token, userId, username, role"),
            @ApiResponse(responseCode = "400", description = "Date lipsa sau invalide"),
            @ApiResponse(responseCode = "401", description = "Username sau parola gresita")
    })
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) { return service.login(req); }

    @Operation(summary = "Inregistrare", description = "Creeaza un cont nou de tip CLIENT si returneaza un token JWT.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cont creat: token, userId, username, role"),
            @ApiResponse(responseCode = "400", description = "Date invalide sau username/email deja existent")
    })
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) { return service.register(req); }

    // ---- interne: NU sunt expuse prin gateway, le apeleaza doar user-service ----

    @Operation(summary = "[intern] Creare credentiale", description = "Apelat de user-service la crearea unui utilizator.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Credentiale create"),
            @ApiResponse(responseCode = "400", description = "Username deja existent")
    })
    @PostMapping("/credentials")
    @ResponseStatus(HttpStatus.CREATED)
    public void create(@RequestBody CredentialRequest req) { service.createCredential(req); }

    @Operation(summary = "[intern] Modificare credentiale", description = "Apelat de user-service la modificarea unui utilizator.")
    @ApiResponse(responseCode = "200", description = "Credentiale modificate")
    @PutMapping("/credentials/{userId}")
    public void update(@Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId,
                       @RequestBody CredentialRequest req) {
        service.updateCredential(userId, req);
    }

    @Operation(summary = "[intern] Stergere credentiale", description = "Apelat de user-service la stergerea unui utilizator.")
    @ApiResponse(responseCode = "204", description = "Credentiale sterse")
    @DeleteMapping("/credentials/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Id-ul utilizatorului", example = "2") @PathVariable Long userId) {
        service.deleteCredential(userId);
    }
}