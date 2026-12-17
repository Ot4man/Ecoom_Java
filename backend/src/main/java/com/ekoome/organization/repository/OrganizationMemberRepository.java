package com.ekoome.organization.repository;

import com.ekoome.organization.entity.OrganizationMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationMemberRepository
        extends JpaRepository<OrganizationMember, UUID> {

    @EntityGraph(attributePaths = {"user", "organization"})
    Optional<OrganizationMember> findByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );

    @EntityGraph(attributePaths = {"user", "organization"})
    List<OrganizationMember> findAllByUser_Id(UUID userId);

    @EntityGraph(attributePaths = {"user", "organization"})
    List<OrganizationMember> findAllByOrganization_Id(
            UUID organizationId
    );

    boolean existsByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );

    @EntityGraph(attributePaths = {"user", "organization"})
    Optional<OrganizationMember> findByIdAndOrganization_Id(UUID id, UUID organizationId);
}
