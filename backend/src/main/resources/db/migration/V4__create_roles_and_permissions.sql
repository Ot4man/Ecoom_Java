CREATE TABLE permissions (
    id UUID PRIMARY KEY,

    code VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255),

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE roles (
    id UUID PRIMARY KEY,

    name VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    organization_id UUID NOT NULL,

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_role_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations(id),

    CONSTRAINT uk_role_organization
        UNIQUE (name, organization_id),

    CONSTRAINT uk_role_tenant
        UNIQUE (id, organization_id)
);

CREATE INDEX idx_roles_organization
    ON roles(organization_id);