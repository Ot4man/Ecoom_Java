package com.ekoome.organization.dto.request;

import jakarta.validation.constraints.*;

import java.util.Set;
import java.util.UUID;

public record InviteMemberRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email address")
        @Size(max = 255)
        String email,

        @NotEmpty(message = "At least one role is required")
        Set<@NotNull UUID> roleIds

) {
}