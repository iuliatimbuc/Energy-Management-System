package ro.ds.user.dto;

import lombok.Getter;
import ro.ds.user.model.User;
import ro.ds.user.model.User.Role;

@Getter
public class UserResponse {
    private Long id;
    private String username;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;

    public static UserResponse from(User u) {
        UserResponse r = new UserResponse();
        r.id = u.getId();
        r.username = u.getUsername();
        r.firstName = u.getFirstName();
        r.lastName = u.getLastName();
        r.email = u.getEmail();
        r.role = u.getRole();
        return r;
    }
}