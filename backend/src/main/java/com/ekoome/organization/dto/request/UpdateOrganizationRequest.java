package com.ekoome.organization.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateOrganizationRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String description,
        @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 500) String address,
        @Size(max = 500) String logoUrl
) {
}
