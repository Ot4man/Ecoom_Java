CREATE TABLE role_permissions (
    id UUID PRIMARY KEY,

    role_id UUID NOT NULL,
    permission_id UUID NOT NULL,

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_role_permission_role
        FOREIGN KEY (role_id)
        REFERENCES roles(id),

    CONSTRAINT fk_role_permission_permission
        FOREIGN KEY (permission_id)
        REFERENCES permissions(id),

    CONSTRAINT uk_role_permission
        UNIQUE (role_id, permission_id)
);

CREATE TABLE member_roles (
    id UUID PRIMARY KEY,

    member_id UUID NOT NULL,
    role_id UUID NOT NULL,
    organization_id UUID NOT NULL,

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_member_role_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations(id),

    CONSTRAINT fk_member_role_member
        FOREIGN KEY (member_id, organization_id)
        REFERENCES organization_members(id, organization_id),

    CONSTRAINT fk_member_role_role
        FOREIGN KEY (role_id, organization_id)
        REFERENCES roles(id, organization_id),

    CONSTRAINT uk_member_role
        UNIQUE (member_id, role_id)
);

CREATE INDEX idx_member_roles_organization
    ON member_roles(organization_id);

CREATE INDEX idx_member_roles_role
    ON member_roles(role_id);

CREATE INDEX idx_role_permissions_permission
    ON role_permissions(permission_id);