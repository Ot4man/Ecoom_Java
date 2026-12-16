package com.ekoome.authorization.repository;

import com.ekoome.authorization.entity.MemberRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MemberRoleRepository
        extends JpaRepository<MemberRole, UUID> {

    List<MemberRole> findAllByMember_IdAndOrganization_Id(
            UUID memberId,
            UUID organizationId
    );

    boolean existsByMember_IdAndRole_IdAndOrganization_Id(
            UUID memberId,
            UUID roleId,
            UUID organizationId
    );
}