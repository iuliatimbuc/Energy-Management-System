package ro.ds.monitoring.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.ds.monitoring.model.MonitoredDevice;

import java.util.List;

public interface MonitoredDeviceRepository extends JpaRepository<MonitoredDevice, Long> {
    List<MonitoredDevice> findByUserId(Long userId);
}