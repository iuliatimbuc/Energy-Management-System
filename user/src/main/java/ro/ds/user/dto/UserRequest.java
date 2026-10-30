package ro.ds.user.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import ro.ds.user.model.User.Role;

@Getter
@Setter
public class UserRequest {

    @NotBlank
    @Size(min = 3, max = 50)
    private String username;

    @Size(min = 4, max = 100)
    private String password;

    @NotBlank
    @Size(max = 50)
    private String firstName;

    @NotBlank
    @Size(max = 50)
    private String lastName;

    @NotBlank
    @Size(max = 100)
    @Pattern(regexp = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
            message = "Invalid email format")
    private String email;

    @NotNull
    private Role role;
}