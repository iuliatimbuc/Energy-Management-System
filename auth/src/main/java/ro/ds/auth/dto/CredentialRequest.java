package ro.ds.auth.dto;

// folosit intern de user-service ca sa sincronizeze credentialele
public record CredentialRequest(Long userId, String username, String password, String role) {}