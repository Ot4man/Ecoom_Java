package com.ekoome.authorization.repository;

import com.ekoome.authorization.entity.RolePermission;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface RolePermissionRepository
        extends JpaRepository<RolePermission, UUID> {

    @EntityGraph(attributePaths = "permission")
    List<RolePermission> findAllByRole_IdAndRole_Organization_Id(
            UUID roleId,
            UUID organizationId
    );

    @EntityGraph(attributePaths = "permission")
    List<RolePermission> findAllByRole_Organization_Id(UUID organizationId);

    @EntityGraph(attributePaths = "permission")
    List<RolePermission> findAllByRole_IdInAndRole_Organization_Id(Set<UUID> roleIds, UUID organizationId);

    @Query("""
            select distinct rp.permission.code
            from MemberRole assignment, RolePermission rp
            where assignment.role = rp.role
              and assignment.organization.id = :organizationId
              and assignment.role.organization.id = :organizationId
              and assignment.member.organization.id = :organizationId
              and assignment.member.user.id = :userId
              and assignment.member.user.status = com.ekoome.identity.enums.UserStatus.ACTIVE
              and assignment.member.status = com.ekoome.organization.enums.MembershipStatus.ACTIVE
              and assignment.organization.status = com.ekoome.organization.enums.OrganizationStatus.ACTIVE
            """)
    Set<String> findEffectiveCodes(@Param("userId") UUID userId, @Param("organizationId") UUID organizationId);

    @Query("""
            select distinct assignment.organization.id
            from MemberRole assignment, RolePermission rp
            where assignment.role = rp.role
              and assignment.role.organization = assignment.organization
              and assignment.member.organization = assignment.organization
              and assignment.member.user.id = :userId
              and assignment.member.user.status = com.ekoome.identity.enums.UserStatus.ACTIVE
              and assignment.member.status = com.ekoome.organization.enums.MembershipStatus.ACTIVE
              and assignment.organization.status = com.ekoome.organization.enums.OrganizationStatus.ACTIVE
              and rp.permission.code = :code
            """)
    Set<UUID> findAccessibleOrganizationIds(@Param("userId") UUID userId, @Param("code") String code);

    boolean existsByRole_IdAndPermission_IdAndRole_Organization_Id(
            UUID roleId,
            UUID permissionId,
            UUID organizationId
    );
}
