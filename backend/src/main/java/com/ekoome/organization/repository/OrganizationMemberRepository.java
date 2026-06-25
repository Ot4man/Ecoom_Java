package com.ekoome.organization.repository;

import com.ekoome.organization.entity.OrganizationMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationMemberRepository
        extends JpaRepository<OrganizationMember, UUID> {

    Optional<OrganizationMember> findByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );

    List<OrganizationMember> findAllByUser_Id(UUID userId);

    List<OrganizationMember> findAllByOrganization_Id(
            UUID organizationId
    );

    boolean existsByUser_IdAndOrganization_Id(
            UUID userId,
            UUID organizationId
    );
}