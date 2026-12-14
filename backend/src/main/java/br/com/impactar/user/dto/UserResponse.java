package br.com.impactar.user.dto;

import java.time.Instant;
import java.util.UUID;

import br.com.impactar.organization.School;
import br.com.impactar.user.Role;
import br.com.impactar.user.User;

public record UserResponse(
        UUID id,
        String name,
        String email,
        Role role,
        boolean active,
        boolean mustChangePassword,
        String functionalId,
        UUID schoolId,
        String schoolName,
        String directorateName,
        Instant createdAt
) {

    public static UserResponse from(User user) {
        School school = user.getSchool();
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.isMustChangePassword(),
                user.getFunctionalId(),
                school == null ? null : school.getId(),
                user.getSchoolName(),
                user.getDirectorateName(),
                user.getCreatedAt());
    }
}
