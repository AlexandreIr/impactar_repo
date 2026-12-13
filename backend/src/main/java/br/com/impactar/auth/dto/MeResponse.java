package br.com.impactar.auth.dto;

import java.util.UUID;

import br.com.impactar.user.Role;
import br.com.impactar.user.User;

public record MeResponse(
        UUID id,
        String name,
        String email,
        Role role,
        boolean mustChangePassword,
        String schoolName,
        String directorateName,
        /** Versão vigente do termo de uso. */
        String termsVersion,
        /** true = já aceitou a versão vigente. */
        boolean termsAccepted
) {

    public static MeResponse from(User user, String termsVersion, boolean termsAccepted) {
        return new MeResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isMustChangePassword(),
                user.getSchoolName(),
                user.getDirectorateName(),
                termsVersion,
                termsAccepted);
    }
}
