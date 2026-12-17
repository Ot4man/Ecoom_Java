package com.ekoome;

import com.ekoome.authorization.dto.request.AssignPermissionsRequest;
import com.ekoome.authorization.dto.request.AssignRoleRequest;
import com.ekoome.authorization.dto.request.CreateRoleRequest;
import com.ekoome.authorization.repository.MemberRoleRepository;
import com.ekoome.authorization.repository.RolePermissionRepository;
import com.ekoome.authorization.repository.RoleRepository;
import com.ekoome.authorization.service.AuthorizationService;
import com.ekoome.authorization.service.RoleService;
import com.ekoome.common.exception.ConflictException;
import com.ekoome.identity.entity.User;
import com.ekoome.identity.enums.UserStatus;
import com.ekoome.identity.repository.UserRepository;
import com.ekoome.organization.dto.request.CreateOrganizationRequest;
import com.ekoome.organization.entity.Organization;
import com.ekoome.organization.enums.MembershipStatus;
import com.ekoome.organization.enums.OrganizationStatus;
import com.ekoome.organization.repository.OrganizationMemberRepository;
import com.ekoome.organization.repository.OrganizationRepository;
import com.ekoome.organization.service.OrganizationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ServicePersistenceTests {

    @Autowired private UserRepository users;
    @Autowired private OrganizationRepository organizations;
    @Autowired private OrganizationMemberRepository members;
    @Autowired private RoleRepository roles;
    @Autowired private MemberRoleRepository assignments;
    @Autowired private RolePermissionRepository rolePermissions;
    @Autowired private OrganizationService organizationService;
    @Autowired private AuthorizationService authorization;
    @Autowired private RoleService roleService;
    @Autowired private TransactionTemplate transactions;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void rollsBackAllOwnerBootstrapWritesWithTheTransaction() {
        UUID actor = createUser();
        var request = request();
        long[] before = {organizations.count(), members.count(), roles.count(), assignments.count(), rolePermissions.count()};

        assertThrows(IllegalStateException.class, () -> transactions.executeWithoutResult(status -> {
            var created = organizationService.createOrganization(actor, request);
            assertTrue(authorization.hasPermission(actor, created.id(), "ROLE_ASSIGN"));
            throw new IllegalStateException("Force rollback after bootstrap");
        }));

        assertTrue(organizations.findBySlug(request.slug()).isEmpty());
        assertArrayEquals(before, new long[] {
                organizations.count(), members.count(), roles.count(), assignments.count(), rolePermissions.count()
        });
    }

    @Test
    void postgresEnforcesUniqueSlugAndCompositeTenantForeignKey() {
        UUID actor = createUser();
        var request = request();
        UUID tenant = organizationService.createOrganization(actor, request).id();
        UUID otherTenant = organizationService.createOrganization(actor, request()).id();
        var duplicate = new Organization();
        duplicate.setName("Duplicate");
        duplicate.setSlug(request.slug());
        assertThrows(DataIntegrityViolationException.class, () -> organizations.saveAndFlush(duplicate));

        UUID member = members.findByUser_IdAndOrganization_Id(actor, tenant).orElseThrow().getId();
        UUID foreignRole = roles.findByNameAndOrganization_Id("OWNER", otherTenant).orElseThrow().getId();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                insert into member_roles (id, member_id, role_id, organization_id, created_at, updated_at)
                values (?, ?, ?, ?, current_timestamp, current_timestamp)
                """, UUID.randomUUID(), member, foreignRole, tenant));
    }

    @Test
    void concurrentAssignmentsAllowExactlyOneWriteAndKeepPermissionsScoped() throws Exception {
        UUID actor = createUser();
        UUID tenant = organizationService.createOrganization(actor, request()).id();
        UUID member = members.findByUser_IdAndOrganization_Id(actor, tenant).orElseThrow().getId();
        UUID role = roleService.createRole(actor, tenant, new CreateRoleRequest("Reader", null)).id();
        var start = new CountDownLatch(1);
        Callable<Boolean> assign = () -> {
            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Concurrent assignment did not start");
            }
            try {
                roleService.assignRole(actor, tenant, member, new AssignRoleRequest(role));
                return true;
            } catch (ConflictException exception) {
                return false;
            }
        };

        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(assign);
            var second = pool.submit(assign);
            start.countDown();
            assertNotEquals(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        }
        assertEquals(2, assignments.findAllByMember_IdAndOrganization_Id(member, tenant).size());
        assertTrue(authorization.getEffectivePermissions(actor, UUID.randomUUID()).isEmpty());
    }

    @Test
    void permissionQueryCombinesMultipleRolesAndChecksAllThreeStatuses() {
        UUID actor = createUser();
        UUID tenant = organizationService.createOrganization(actor, request()).id();
        UUID guest = createUser();
        UUID member = UUID.randomUUID();
        jdbc.update("""
                insert into organization_members
                    (id, user_id, organization_id, status, joined_at, created_at, updated_at)
                values (?, ?, ?, 'ACTIVE', current_timestamp, current_timestamp, current_timestamp)
                """, member, guest, tenant);
        addPermissionRole(actor, tenant, member, "Member reader", "MEMBER_READ");
        addPermissionRole(actor, tenant, member, "Role reader", "ROLE_READ");

        assertEquals(Set.of("MEMBER_READ", "ROLE_READ"), authorization.getEffectivePermissions(guest, tenant));
        changeStatus("organization_members", member, MembershipStatus.SUSPENDED.name());
        assertTrue(authorization.getEffectivePermissions(guest, tenant).isEmpty());
        changeStatus("organization_members", member, MembershipStatus.ACTIVE.name());
        changeStatus("users", guest, UserStatus.INACTIVE.name());
        assertTrue(authorization.getEffectivePermissions(guest, tenant).isEmpty());
        changeStatus("users", guest, UserStatus.ACTIVE.name());
        changeStatus("organizations", tenant, OrganizationStatus.SUSPENDED.name());
        assertTrue(authorization.getEffectivePermissions(guest, tenant).isEmpty());
    }

    private void addPermissionRole(UUID actor, UUID tenant, UUID member, String name, String code) {
        UUID role = roleService.createRole(actor, tenant, new CreateRoleRequest(name, null)).id();
        UUID permission = jdbc.queryForObject("select id from permissions where code = ?", UUID.class, code);
        roleService.replacePermissions(actor, tenant, role,
                new AssignPermissionsRequest(Set.of(permission)));
        roleService.assignRole(actor, tenant, member, new AssignRoleRequest(role));
    }

    private void changeStatus(String table, UUID id, String status) {
        jdbc.update("update " + table + " set status = ? where id = ?", status, id);
    }

    private UUID createUser() {
        var user = new User();
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setStatus(UserStatus.ACTIVE);
        return users.saveAndFlush(user).getId();
    }

    private CreateOrganizationRequest request() {
        return new CreateOrganizationRequest("Acme", "acme-" + UUID.randomUUID(), null, null, null, null, null);
    }
}
