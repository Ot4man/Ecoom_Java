package com.ekoome.organization.dto.request;

import jakarta.validation.constraints.*;

public record CreateOrganizationRequest(

        @NotBlank(message = "Organization name is required")
        @Size(max = 150)
        String name,

        @NotBlank(message = "Slug is required")
        @Size(max = 150)
        @Pattern(
            regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$",
            message = "Slug format is invalid"
        )
        String slug,

        @Size(max = 500)
        String description,

        @Email(message = "Invalid email address")
        @Size(max = 255)
        String email,

        @Size(max = 30)
        String phone,

        @Size(max = 500)
        String address,

        @Size(max = 500)
        String logoUrl

) {
}