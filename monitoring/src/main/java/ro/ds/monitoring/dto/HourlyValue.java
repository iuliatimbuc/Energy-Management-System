package ro.ds.monitoring.dto;

// o bara din grafic: ora (0-23) si energia consumata in acea ora (kWh)
public record HourlyValue(int hour, double energy) {}