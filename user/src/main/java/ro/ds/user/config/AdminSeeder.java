package ro.ds.user.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import ro.ds.user.dto.UserRequest;
import ro.ds.user.model.User;
import ro.ds.user.repository.UserRepository;
import ro.ds.user.service.UserService;

@Component
public class AdminSeeder implements ApplicationRunner {

    private final UserService service;
    private final UserRepository repo;

    public AdminSeeder(UserService service, UserRepository repo) {
        this.service = service;
        this.repo = repo;
    }

    @Override
    public void run(ApplicationArguments args) {
        // pe alt thread, cu reincercari, pentru ca auth-service poate porni mai tarziu
        new Thread(() -> {
            for (int i = 0; i < 30; i++) {
                try {
                    if (repo.existsByUsername("admin")) return;
                    UserRequest r = new UserRequest();
                    r.setUsername("admin");
                    r.setPassword("admin123");
                    r.setFirstName("Admin");
                    r.setLastName("Admin");
                    r.setEmail("admin@ems.ro");
                    r.setRole(User.Role.ADMIN);
                    service.create(r);
                    System.out.println("Default admin created (admin / admin123)");
                    return;
                } catch (Exception e) {
                    try { Thread.sleep(3000); } catch (InterruptedException ignored) { return; }
                }
            }
        }).start();
    }
}