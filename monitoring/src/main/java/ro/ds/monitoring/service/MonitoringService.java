package ro.ds.monitoring.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.ds.monitoring.dto.HourlyValue;
import ro.ds.monitoring.exception.NotFoundException;
import ro.ds.monitoring.messaging.NotificationPublisher;
import ro.ds.monitoring.model.HourlyConsumption;
import ro.ds.monitoring.model.MonitoredDevice;
import ro.ds.monitoring.repository.HourlyConsumptionRepository;
import ro.ds.monitoring.repository.MonitoredDeviceRepository;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class MonitoringService {

    private final MonitoredDeviceRepository devices;
    private final HourlyConsumptionRepository hourly;
    private final ZoneId zone;
    private final NotificationPublisher notifications;

    public MonitoringService(MonitoredDeviceRepository devices,
                             HourlyConsumptionRepository hourly,
                             @Value("${monitoring.zone}") String zone,
                             NotificationPublisher notifications) {
        this.devices = devices;
        this.hourly = hourly;
        this.zone = ZoneId.of(zone);
        this.notifications = notifications;
    }

    @Transactional
    public void saveDevice(Long id, Long userId, String name, Double maxConsumption) {
        MonitoredDevice d = devices.findById(id).orElseGet(MonitoredDevice::new);
        d.setId(id);
        d.setUserId(userId);
        d.setName(name);
        d.setMaxConsumption(maxConsumption);
        devices.save(d);
    }

    @Transactional
    public void deleteDevice(Long id) {
        hourly.deleteByDeviceId(id);
        devices.deleteById(id);
    }

    @Transactional
    public void addMeasurement(long deviceId, long timestampMillis, double value) {
        MonitoredDevice device = devices.findById(deviceId).orElse(null);
        if (device == null) {
            System.out.println("[DATA] unknown device " + deviceId + " -> measurement ignored");
            return;
        }
        // ora careia ii apartine masuratoarea, ex: 10:10 -> 10:00
        LocalDateTime hourStart = LocalDateTime
                .ofInstant(Instant.ofEpochMilli(timestampMillis), zone)
                .truncatedTo(ChronoUnit.HOURS);

        HourlyConsumption h = hourly.findByDeviceIdAndHourStart(deviceId, hourStart)
                .orElseGet(() -> {
                    HourlyConsumption n = new HourlyConsumption();
                    n.setDeviceId(deviceId);
                    n.setHourStart(hourStart);
                    n.setEnergy(0.0);
                    return n;
                });
        double before = h.getEnergy();
        h.setEnergy(before + value);
        hourly.save(h);

        System.out.printf("[DATA] device %d, hour %s -> total %.3f kWh%n", deviceId, hourStart, h.getEnergy());

        //consumul orei a depasit maximul -> notificare
        // o singura data pe ora, in momentul depasirii, doar daca device-ul are proprietar
        Double max = device.getMaxConsumption();
        if (max != null && device.getUserId() != null && before <= max && h.getEnergy() > max) {
            notifications.overconsumption(device, hourStart, h.getEnergy());
        }
    }

    // consumul pe ore al unui singur device al userului
    public List<HourlyValue> deviceDay(Long userId, Long deviceId, LocalDate date) {
        MonitoredDevice d = devices.findById(deviceId)
                .orElseThrow(() -> new NotFoundException("Device " + deviceId + " not found"));
        if (!userId.equals(d.getUserId()))
            throw new NotFoundException("Device " + deviceId + " not found for user " + userId);
        return day(List.of(deviceId), date);
    }

    // consumul total pe ore al tuturor device-urilor userului
    public List<HourlyValue> userDay(Long userId, LocalDate date) {
        List<Long> ids = devices.findByUserId(userId).stream().map(MonitoredDevice::getId).toList();
        return day(ids, date);
    }

    // intoarce mereu 24 de valori (ora 0..23)
    private List<HourlyValue> day(List<Long> deviceIds, LocalDate date) {
        double[] perHour = new double[24];
        if (!deviceIds.isEmpty()) {
            LocalDateTime from = date.atStartOfDay();
            LocalDateTime to = from.plusDays(1);
            for (HourlyConsumption h : hourly
                    .findByDeviceIdInAndHourStartGreaterThanEqualAndHourStartLessThan(deviceIds, from, to)) {
                perHour[h.getHourStart().getHour()] += h.getEnergy();
            }
        }
        List<HourlyValue> result = new ArrayList<>();
        for (int i = 0; i < 24; i++) result.add(new HourlyValue(i, Math.round(perHour[i] * 1000) / 1000.0));
        return result;
    }
}