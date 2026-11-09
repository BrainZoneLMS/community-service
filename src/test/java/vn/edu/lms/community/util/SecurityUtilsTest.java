package vn.edu.lms.community.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.edu.lms.community.domain.enums.AuthorRole;
import vn.edu.lms.community.exception.ForbiddenOperationException;
import vn.edu.lms.community.exception.UnauthorizedException;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityUtilsTest {

    @Test
    @DisplayName("parseRoles should correctly parse comma and whitespace separated roles")
    void testParseRoles() {
        Set<String> roles = SecurityUtils.parseRoles("ROLE_STUDENT, ROLE_INSTRUCTOR");
        assertThat(roles).containsExactlyInAnyOrder("ROLE_STUDENT", "ROLE_INSTRUCTOR");

        Set<String> bracketed = SecurityUtils.parseRoles("[ROLE_ADMIN]");
        assertThat(bracketed).containsExactly("ROLE_ADMIN");

        Set<String> empty = SecurityUtils.parseRoles("");
        assertThat(empty).isEmpty();
    }

    @Test
    @DisplayName("checkRole should allow student when student role present")
    void testCheckRole_StudentAllowed() {
        SecurityUtils.checkStudentOrAdmin("ROLE_STUDENT");
    }

    @Test
    @DisplayName("checkRole should allow student or instructor when admin override present")
    void testCheckRole_AdminOverride() {
        SecurityUtils.checkStudentOrAdmin("ROLE_ADMIN");
        SecurityUtils.checkInstructorOrAdmin("ROLE_ADMIN");
    }

    @Test
    @DisplayName("checkRole should throw ForbiddenOperationException when required role missing")
    void testCheckRole_ThrowsForbidden() {
        assertThatThrownBy(() -> SecurityUtils.checkInstructorOrAdmin("ROLE_STUDENT"))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("ROLE_INSTRUCTOR");
    }

    @Test
    @DisplayName("checkOwnershipOrAdmin should allow owner or admin")
    void testCheckOwnership() {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();

        // Owner matches
        SecurityUtils.checkOwnershipOrAdmin(ownerId, ownerId, "ROLE_STUDENT");

        // Admin override
        SecurityUtils.checkOwnershipOrAdmin(otherId, ownerId, "ROLE_ADMIN");

        // Non-owner without admin
        assertThatThrownBy(() -> SecurityUtils.checkOwnershipOrAdmin(otherId, ownerId, "ROLE_STUDENT"))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    @DisplayName("determineAuthorRole returns ROLE_INSTRUCTOR for instructors and admins")
    void testDetermineAuthorRole() {
        assertThat(SecurityUtils.determineAuthorRole("ROLE_INSTRUCTOR")).isEqualTo(AuthorRole.ROLE_INSTRUCTOR);
        assertThat(SecurityUtils.determineAuthorRole("ROLE_ADMIN")).isEqualTo(AuthorRole.ROLE_INSTRUCTOR);
        assertThat(SecurityUtils.determineAuthorRole("ROLE_STUDENT")).isEqualTo(AuthorRole.ROLE_STUDENT);
    }

    @Test
    @DisplayName("getRequiredUserId extracts UUID from request context")
    void testGetRequiredUserId_FromContext() {
        UUID expectedId = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-User-Id", expectedId.toString());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        try {
            UUID actualId = SecurityUtils.getRequiredUserId();
            assertThat(actualId).isEqualTo(expectedId);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    @Test
    @DisplayName("getRequiredUserId throws UnauthorizedException when header is missing")
    void testGetRequiredUserId_MissingHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        try {
            assertThatThrownBy(SecurityUtils::getRequiredUserId)
                    .isInstanceOf(UnauthorizedException.class);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }
}
