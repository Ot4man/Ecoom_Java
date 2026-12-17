package com.ekoome.authorization.repository;

import com.ekoome.authorization.entity.MemberRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemberRoleRepository
        extends JpaRepository<MemberRole, UUID> {

    @EntityGraph(attributePaths = "role")
    List<MemberRole> findAllByMember_IdAndOrganization_Id(
            UUID memberId,
            UUID organizationId
    );

    @EntityGraph(attributePaths = "role")
    List<MemberRole> findAllByOrganization_Id(UUID organizationId);

    Optional<MemberRole> findByMember_IdAndRole_IdAndOrganization_Id(
            UUID memberId, UUID roleId, UUID organizationId);

    boolean existsByRole_IdAndOrganization_Id(UUID roleId, UUID organizationId);

    boolean existsByMember_IdAndRole_IdAndOrganization_Id(
            UUID memberId,
            UUID roleId,
            UUID organizationId
    );
}
