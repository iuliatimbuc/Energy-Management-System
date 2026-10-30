package ro.ds.device.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.ds.device.model.UserRef;

public interface UserRefRepository extends JpaRepository<UserRef, Long> {}