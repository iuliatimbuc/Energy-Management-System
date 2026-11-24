package ro.ds.user.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import ro.ds.user.dto.UserRequest;
import ro.ds.user.dto.UserResponse;
import ro.ds.user.exception.NotFoundException;
import ro.ds.user.messaging.SyncPublisher;
import ro.ds.user.model.User;
import ro.ds.user.repository.UserRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserService {

    private final UserRepository repo;
    private final RestClient authClient;
    private final SyncPublisher sync;

    public UserService(UserRepository repo,
                       @Value("${auth.service.url}") String authUrl,
                       SyncPublisher sync) {
        this.repo = repo;
        this.authClient = RestClient.create(authUrl);
        this.sync = sync;
    }

    public List<UserResponse> findAll() {
        return repo.findAll().stream().map(UserResponse::from).toList();
    }

    public UserResponse findById(Long id) {
        return UserResponse.from(get(id));
    }

    @Transactional
    public UserResponse create(UserRequest req) {
        if (repo.existsByUsername(req.getUsername()))
            throw new IllegalArgumentException("Username already exists");
        if (repo.existsByEmail(req.getEmail()))
            throw new IllegalArgumentException("Email already exists");
        if (req.getPassword() == null || req.getPassword().isBlank())
            throw new IllegalArgumentException("Password is required");

        User u = new User();
        apply(u, req);
        u = repo.save(u);   // aici primim id-ul generat

        // 1. credentialele (parola) in auth-service - REST, sincron
        try {
            authClient.post().uri("/auth/credentials")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(credentials(u, req.getPassword()))
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            // exceptie -> tranzactia se anuleaza, userul nu ramane in user_db
            throw new IllegalArgumentException("Could not save credentials: " + e.getMessage());
        }

        // 2. eveniment de sincronizare in RabbitMQ -> device-service isi salveaza id-ul userului
        try {
            sync.publish("user.created", userEvent("USER_CREATED", u));
        } catch (Exception e) {
            // brokerul nu e disponibil -> anulam si credentialele deja salvate (compensare)
            try {
                authClient.delete().uri("/auth/credentials/{id}", u.getId()).retrieve().toBodilessEntity();
            } catch (RestClientException ignored) { }
            throw new IllegalArgumentException("Could not publish sync event: " + e.getMessage());
        }

        return UserResponse.from(u);
    }

    @Transactional
    public UserResponse update(Long id, UserRequest req) {
        User u = get(id);
        if (repo.existsByUsernameAndIdNot(req.getUsername(), id))
            throw new IllegalArgumentException("Username already exists");
        if (repo.existsByEmailAndIdNot(req.getEmail(), id))
            throw new IllegalArgumentException("Email already exists");

        apply(u, req);
        u = repo.save(u);

        // parola noua (daca a fost schimbata) merge direct la auth-service, prin REST
        if (req.getPassword() != null && !req.getPassword().isBlank()) {
            try {
                authClient.put().uri("/auth/credentials/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(credentials(u, req.getPassword()))
                        .retrieve().toBodilessEntity();
            } catch (RestClientException e) {
                throw new IllegalArgumentException("Could not update password: " + e.getMessage());
            }
        }

        // username-ul si rolul se sincronizeaza prin eveniment
        sync.publish("user.updated", userEvent("USER_UPDATED", u));
        return UserResponse.from(u);
    }

    @Transactional
    public void delete(Long id) {
        User u = get(id);
        repo.delete(u);

        try {
            sync.publish("user.deleted", userEvent("USER_DELETED", u));
        } catch (Exception e) {
            System.err.println("Could not publish user.deleted: " + e.getMessage());
        }
    }

    private Map<String, Object> userEvent(String type, User u) {
        Map<String, Object> e = new HashMap<>();
        e.put("type", type);
        e.put("userId", u.getId());
        e.put("username", u.getUsername());
        e.put("role", u.getRole().name());
        return e;
    }

    private Map<String, Object> credentials(User u, String password) {
        Map<String, Object> body = new HashMap<>();   // HashMap pentru ca password poate fi null
        body.put("userId", u.getId());
        body.put("username", u.getUsername());
        body.put("password", password);
        body.put("role", u.getRole().name());
        return body;
    }

    private void apply(User u, UserRequest r) {
        u.setUsername(r.getUsername());
        u.setFirstName(r.getFirstName());
        u.setLastName(r.getLastName());
        u.setEmail(r.getEmail());
        u.setRole(r.getRole());
    }

    private User get(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new NotFoundException("User " + id + " not found"));
    }
}