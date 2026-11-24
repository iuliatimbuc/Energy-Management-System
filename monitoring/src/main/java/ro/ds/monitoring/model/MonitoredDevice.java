package ro.ds.monitoring.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "devices")
@Getter
@Setter
@NoArgsConstructor
public class MonitoredDevice {

    @Id
    private Long id;

    private Long userId;

    private String name;

    private Double maxConsumption;
}