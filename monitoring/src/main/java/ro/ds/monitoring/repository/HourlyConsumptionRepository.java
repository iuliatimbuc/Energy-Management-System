package ro.ds.monitoring.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.ds.monitoring.model.HourlyConsumption;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HourlyConsumptionRepository extends JpaRepository<HourlyConsumption, Long> {

    Optional<HourlyConsumption> findByDeviceIdAndHourStart(Long deviceId, LocalDateTime hourStart);

    List<HourlyConsumption> findByDeviceIdInAndHourStartGreaterThanEqualAndHourStartLessThan(
            Collection<Long> deviceIds, LocalDateTime from, LocalDateTime to);

    void deleteByDeviceId(Long deviceId);
}