package ro.ds.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import ro.ds.auth.dto.*;
import ro.ds.auth.exception.UnauthorizedException;
import ro.ds.auth.model.Credential;
import ro.ds.auth.repository.CredentialRepository;

import java.util.HashMap;
import java.util.Map;

@Service
public class AuthService {

    private final CredentialRepository repo;
    private final JwtService jwt;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final RestClient userClient;

    public AuthService(CredentialRepository repo, JwtService jwt,
                       @Value("${user.service.url}") String userUrl) {
        this.repo = repo;
        this.jwt = jwt;
        this.userClient = RestClient.create(userUrl);
    }

    public AuthResponse login(LoginRequest r) {
        Credential c = repo.findByUsername(r.username())
                .filter(x -> encoder.matches(r.password(), x.getPassword()))
                .orElseThrow(() -> new UnauthorizedException("Invalid username or password"));
        return new AuthResponse(jwt.generate(c), c.getUserId(), c.getUsername(), c.getRole().name());
    }

    // register: creeaza profilul in user-service (care apoi ne trimite credentialele), apoi face login
    public AuthResponse register(RegisterRequest r) {
        if (repo.existsByUsername(r.username()))
            throw new IllegalArgumentException("Username already exists");

        Map<String, Object> body = new HashMap<>();
        body.put("username", r.username());
        body.put("password", r.password());
        body.put("firstName", r.firstName());
        body.put("lastName", r.lastName());
        body.put("email", r.email());
        body.put("role", "CLIENT");
        try {
            userClient.post().uri("/users")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw new IllegalArgumentException(extractError(e.getResponseBodyAsString()));
        }
        return login(new LoginRequest(r.username(), r.password()));
    }

    @Transactional
    public void createCredential(CredentialRequest r) {
        if (repo.existsByUsername(r.username()))
            throw new IllegalArgumentException("Username already exists");
        Credential c = new Credential();
        c.setUserId(r.userId());
        c.setUsername(r.username());
        c.setPassword(encoder.encode(r.password()));
        c.setRole(Credential.Role.valueOf(r.role()));
        repo.save(c);
    }

    @Transactional
    public void updateCredential(Long userId, CredentialRequest r) {
        Credential c = repo.findByUserId(userId).orElseGet(Credential::new);
        c.setUserId(userId);
        c.setUsername(r.username());
        c.setRole(Credential.Role.valueOf(r.role()));
        if (r.password() != null && !r.password().isBlank())
            c.setPassword(encoder.encode(r.password()));
        if (c.getPassword() == null)
            throw new IllegalArgumentException("Password is required");
        repo.save(c);
    }

    @Transactional
    public void deleteCredential(Long userId) {
        repo.findByUserId(userId).ifPresent(repo::delete);
    }

    private String extractError(String body) {
        return body.replaceAll(".*\"error\"\\s*:\\s*\"([^\"]*)\".*", "$1");
    }

    // apelat din UserSyncListener la USER_UPDATED
    @Transactional
    public void syncUser(Long userId, String username, String role) {
        repo.findByUserId(userId).ifPresent(c -> {
            c.setUsername(username);
            c.setRole(Credential.Role.valueOf(role));
            repo.save(c);
        });
    }
}