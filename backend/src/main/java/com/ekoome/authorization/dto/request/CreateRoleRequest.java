package com.ekoome.authorization.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRoleRequest(

        @NotBlank(message = "Role name is required")
        @Size(max = 100)
        String name,

        @Size(max = 255)
        String description

) {
}