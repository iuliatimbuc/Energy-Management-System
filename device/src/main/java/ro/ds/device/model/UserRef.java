package ro.ds.device.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class UserRef {
    @Id
    private Long id;

    public UserRef(Long id) { this.id = id; }
}