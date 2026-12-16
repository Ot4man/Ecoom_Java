package com.ekoome.authorization.mapper;

import com.ekoome.authorization.dto.response.PermissionResponse;
import com.ekoome.authorization.entity.Permission;
import org.springframework.stereotype.Component;

@Component
public class PermissionMapper {
    public PermissionResponse toResponse(Permission permission) {
        return new PermissionResponse(
                permission.getId(),
                permission.getCode(),
                permission.getName(),
                permission.getDescription()
        );
    }
}
