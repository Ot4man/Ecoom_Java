package com.ekoome.organization.mapper;

import com.ekoome.identity.entity.User;
import com.ekoome.organization.dto.response.OrganizationMemberResponse;
import com.ekoome.organization.entity.OrganizationMember;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

@Component
public class OrganizationMemberMapper {
    /**
     * The service must make the user profile and organization identifier available
     * within a transaction or through its fetch strategy, and supply role IDs for that organization.
     */
    public OrganizationMemberResponse toResponse(OrganizationMember member, Set<UUID> roleIds) {
        User user = member.getUser();
        return new OrganizationMemberResponse(
                member.getId(),
                user.getId(),
                member.getOrganization().getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                member.getStatus(),
                Set.copyOf(roleIds),
                member.getJoinedAt(),
                member.getCreatedAt(),
                member.getUpdatedAt()
        );
    }
}
