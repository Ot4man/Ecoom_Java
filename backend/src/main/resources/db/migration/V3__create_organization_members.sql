CREATE TABLE organization_members (
    id UUID PRIMARY KEY,

    user_id UUID NOT NULL,
    organization_id UUID NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'INVITED',
    joined_at TIMESTAMPTZ,

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_member_user
        FOREIGN KEY (user_id)
        REFERENCES users(id),

    CONSTRAINT fk_member_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations(id),

    CONSTRAINT uk_organization_member
        UNIQUE (user_id, organization_id),

    CONSTRAINT uk_member_tenant
        UNIQUE (id, organization_id),

    CONSTRAINT chk_membership_status CHECK (
        status IN ('INVITED', 'ACTIVE', 'INACTIVE', 'SUSPENDED')
    )
);

CREATE INDEX idx_members_organization
    ON organization_members(organization_id);