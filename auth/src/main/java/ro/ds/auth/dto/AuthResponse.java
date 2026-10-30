package ro.ds.auth.dto;

public record AuthResponse(String token, Long userId, String username, String role) {}