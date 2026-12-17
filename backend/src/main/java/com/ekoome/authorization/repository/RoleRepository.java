package com.ekoome.authorization.repository;

import com.ekoome.authorization.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    List<Role> findAllByOrganization_Id(UUID organizationId);

    List<Role> findAllByIdInAndOrganization_Id(Set<UUID> ids, UUID organizationId);

    Optional<Role> findByIdAndOrganization_Id(
            UUID id,
            UUID organizationId
    );

    Optional<Role> findByNameAndOrganization_Id(
            String name,
            UUID organizationId
    );

    boolean existsByNameAndOrganization_Id(
            String name,
            UUID organizationId
    );
}
