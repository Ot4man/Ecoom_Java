package com.ekoome.authorization.repository;

import com.ekoome.authorization.entity.RolePermission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RolePermissionRepository
        extends JpaRepository<RolePermission, UUID> {

    List<RolePermission> findAllByRole_IdAndRole_Organization_Id(
            UUID roleId,
            UUID organizationId
    );

    boolean existsByRole_IdAndPermission_IdAndRole_Organization_Id(
            UUID roleId,
            UUID permissionId,
            UUID organizationId
    );
}