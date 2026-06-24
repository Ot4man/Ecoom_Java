package com.ekoome.organization.entity;

import com.ekoome.common.entity.BaseEntity;
import com.ekoome.identity.entity.User;
import com.ekoome.organization.enums.MembershipStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
    name = "organization_members",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_organization_member",
            columnNames = {"user_id", "organization_id"}
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class OrganizationMember extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MembershipStatus status = MembershipStatus.INVITED;

    @Column(name = "joined_at")
    private Instant joinedAt;
}