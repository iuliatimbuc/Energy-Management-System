package ro.ds.device.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.ds.device.dto.DeviceRequest;
import ro.ds.device.dto.DeviceResponse;
import ro.ds.device.exception.NotFoundException;
import ro.ds.device.model.Device;
import ro.ds.device.model.UserRef;
import ro.ds.device.repository.DeviceRepository;
import ro.ds.device.repository.UserRefRepository;

import java.util.List;

@Service
public class DeviceService {

    private final DeviceRepository repo;
    private final UserRefRepository userRefs;   // copia userilor in device_db

    public DeviceService(DeviceRepository repo, UserRefRepository userRefs) {
        this.repo = repo;
        this.userRefs = userRefs;
    }

    public List<DeviceResponse> findAll() {
        return repo.findAll().stream().map(DeviceResponse::from).toList();
    }

    public DeviceResponse findById(Long id) {
        return DeviceResponse.from(get(id));
    }

    public List<DeviceResponse> findByUser(Long userId) {
        return repo.findByUserId(userId).stream().map(DeviceResponse::from).toList();
    }

    @Transactional
    public DeviceResponse create(DeviceRequest req) {
        Device d = new Device();
        apply(d, req);
        return DeviceResponse.from(repo.save(d));
    }

    @Transactional
    public DeviceResponse update(Long id, DeviceRequest req) {
        Device d = get(id);
        apply(d, req);
        return DeviceResponse.from(repo.save(d));
    }

    @Transactional
    public void delete(Long id) {
        repo.delete(get(id));
    }

    @Transactional
    public DeviceResponse assign(Long deviceId, Long userId) {
        // se poate asigna doar unui user care exista
        if (!userRefs.existsById(userId))
            throw new NotFoundException("User " + userId + " not found");
        Device d = get(deviceId);
        d.setUserId(userId);
        return DeviceResponse.from(repo.save(d));
    }

    @Transactional
    public DeviceResponse unassign(Long deviceId) {
        Device d = get(deviceId);
        d.setUserId(null);
        return DeviceResponse.from(repo.save(d));
    }

    // apelat de user-service cand se creeaza un user nou
    @Transactional
    public void addUser(Long userId) {
        userRefs.save(new UserRef(userId));
    }

    // apelat de user-service cand se sterge un user
    @Transactional
    public void unassignAllFromUser(Long userId) {
        repo.unassignAllFromUser(userId);
        if (userRefs.existsById(userId))
            userRefs.deleteById(userId);
    }

    private void apply(Device d, DeviceRequest r) {
        d.setName(r.getName());
        d.setDescription(r.getDescription());
        d.setLocation(r.getLocation());
        d.setMaxConsumption(r.getMaxConsumption());
    }

    private Device get(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new NotFoundException("Device " + id + " not found"));
    }
}