package ro.ds.device.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.ds.device.dto.DeviceRequest;
import ro.ds.device.dto.DeviceResponse;
import ro.ds.device.exception.NotFoundException;
import ro.ds.device.messaging.SyncPublisher;
import ro.ds.device.model.Device;
import ro.ds.device.model.UserRef;
import ro.ds.device.repository.DeviceRepository;
import ro.ds.device.repository.UserRefRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DeviceService {

    private final DeviceRepository repo;
    private final UserRefRepository userRefs;   // copia userilor in device_db
    private final SyncPublisher sync;

    public DeviceService(DeviceRepository repo, UserRefRepository userRefs, SyncPublisher sync) {
        this.repo = repo;
        this.userRefs = userRefs;
        this.sync = sync;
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
        d = repo.save(d);
        sync.publish("device.created", deviceEvent("DEVICE_CREATED", d));
        return DeviceResponse.from(d);
    }

    @Transactional
    public DeviceResponse update(Long id, DeviceRequest req) {
        Device d = get(id);
        apply(d, req);
        d = repo.save(d);
        sync.publish("device.updated", deviceEvent("DEVICE_UPDATED", d));
        return DeviceResponse.from(d);
    }

    @Transactional
    public void delete(Long id) {
        Device d = get(id);
        repo.delete(d);
        sync.publish("device.deleted", deviceEvent("DEVICE_DELETED", d));
    }

    @Transactional
    public DeviceResponse assign(Long deviceId, Long userId) {
        // se poate asigna doar unui user care exista
        if (!userRefs.existsById(userId))
            throw new NotFoundException("User " + userId + " not found");
        Device d = get(deviceId);
        d.setUserId(userId);
        d = repo.save(d);
        sync.publish("device.updated", deviceEvent("DEVICE_UPDATED", d));
        return DeviceResponse.from(d);
    }

    @Transactional
    public DeviceResponse unassign(Long deviceId) {
        Device d = get(deviceId);
        d.setUserId(null);
        d = repo.save(d);
        sync.publish("device.updated", deviceEvent("DEVICE_UPDATED", d));
        return DeviceResponse.from(d);
    }

    // apelat din UserSyncListener la USER_CREATED
    @Transactional
    public void addUser(Long userId) {
        userRefs.save(new UserRef(userId));
    }

    // apelat din UserSyncListener la USER_DELETED
    @Transactional
    public void unassignAllFromUser(Long userId) {
        List<Device> owned = repo.findByUserId(userId);
        for (Device d : owned) {
            d.setUserId(null);
            repo.save(d);
            sync.publish("device.updated", deviceEvent("DEVICE_UPDATED", d));
        }
        if (userRefs.existsById(userId))
            userRefs.deleteById(userId);
    }

    private Map<String, Object> deviceEvent(String type, Device d) {
        Map<String, Object> e = new HashMap<>();   // HashMap pentru ca userId poate fi null
        e.put("type", type);
        e.put("deviceId", d.getId());
        e.put("userId", d.getUserId());
        e.put("name", d.getName());
        e.put("maxConsumption", d.getMaxConsumption());
        return e;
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