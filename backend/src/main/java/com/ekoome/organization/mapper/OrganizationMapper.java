package com.ekoome.organization.mapper;

import com.ekoome.organization.dto.request.CreateOrganizationRequest;
import com.ekoome.organization.dto.response.OrganizationResponse;
import com.ekoome.organization.entity.Organization;
import org.springframework.stereotype.Component;

@Component
public class OrganizationMapper {
    public Organization toEntity(CreateOrganizationRequest request) {
        Organization organization = new Organization();
        organization.setName(request.name());
        organization.setSlug(request.slug());
        organization.setDescription(request.description());
        organization.setEmail(request.email());
        organization.setPhone(request.phone());
        organization.setAddress(request.address());
        organization.setLogoUrl(request.logoUrl());
        return organization;
    }

    public OrganizationResponse toResponse(Organization organization) {
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getSlug(),
                organization.getDescription(),
                organization.getEmail(),
                organization.getPhone(),
                organization.getAddress(),
                organization.getLogoUrl(),
                organization.getStatus(),
                organization.getCreatedAt(),
                organization.getUpdatedAt()
        );
    }
}
