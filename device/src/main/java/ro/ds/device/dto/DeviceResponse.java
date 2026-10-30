package ro.ds.device.dto;

import lombok.Getter;
import ro.ds.device.model.Device;

@Getter
public class DeviceResponse {
    private Long id;
    private String name;
    private String description;
    private String location;
    private Double maxConsumption;
    private Long userId;

    public static DeviceResponse from(Device d) {
        DeviceResponse r = new DeviceResponse();
        r.id = d.getId();
        r.name = d.getName();
        r.description = d.getDescription();
        r.location = d.getLocation();
        r.maxConsumption = d.getMaxConsumption();
        r.userId = d.getUserId();
        return r;
    }
}