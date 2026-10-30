package ro.ds.device.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.ds.device.model.Device;

import java.util.List;

public interface DeviceRepository extends JpaRepository<Device, Long> {

    List<Device> findByUserId(Long userId);

    @Modifying
    @Query("UPDATE Device d SET d.userId = null WHERE d.userId = :userId")
    void unassignAllFromUser(@Param("userId") Long userId);
}