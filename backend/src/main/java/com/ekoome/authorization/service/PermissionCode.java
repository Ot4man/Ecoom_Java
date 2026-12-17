package com.ekoome.authorization.service;

/** System-defined tenant permissions use uppercase RESOURCE_ACTION codes. */
public enum PermissionCode {
    ORGANIZATION_READ,
    ORGANIZATION_UPDATE,
    MEMBER_READ,
    MEMBER_INVITE,
    MEMBER_MANAGE,
    ROLE_READ,
    ROLE_CREATE,
    ROLE_UPDATE,
    ROLE_DELETE,
    ROLE_ASSIGN,
    PERMISSION_READ,
    PERMISSION_ASSIGN
}
