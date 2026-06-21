package com.ekoome.authorization.entity;

import com.ekoome.common.entity.BaseEntity;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.entity.OrganizationMember;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "member_roles",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_member_role",
            columnNames = {"member_id", "role_id"}
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class MemberRole extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private OrganizationMember member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
}