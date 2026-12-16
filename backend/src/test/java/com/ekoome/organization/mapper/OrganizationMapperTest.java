package com.ekoome.organization.mapper;

import com.ekoome.organization.dto.request.CreateOrganizationRequest;
import com.ekoome.organization.dto.response.OrganizationResponse;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.enums.OrganizationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrganizationMapperTest {

    private final OrganizationMapper mapper = new OrganizationMapper();

    @Test
    void mapsCreationFieldsAndPreservesPersistenceDefaults() {
        Organization organization = mapper.toEntity(new CreateOrganizationRequest(
                "Acme", "acme", "Description", "team@example.test", "555-0100", "Main St", "/logo.png"));

        assertEquals(new OrganizationResponse(null, "Acme", "acme", "Description",
                "team@example.test", "555-0100", "Main St", "/logo.png",
                OrganizationStatus.ACTIVE, null, null), mapper.toResponse(organization));
    }

    @Test
    void mapsPersistedIdentifierStatusAndAuditTimestamps() {
        Organization organization = new Organization();
        UUID id = UUID.randomUUID();
        Instant created = Instant.parse("2026-01-01T00:00:00Z");
        Instant updated = created.plusSeconds(1);
        ReflectionTestUtils.setField(organization, "id", id);
        ReflectionTestUtils.setField(organization, "createdAt", created);
        ReflectionTestUtils.setField(organization, "updatedAt", updated);
        organization.setStatus(OrganizationStatus.SUSPENDED);

        assertEquals(new OrganizationResponse(id, null, null, null, null, null, null, null,
                OrganizationStatus.SUSPENDED, created, updated), mapper.toResponse(organization));
    }
}
