package vn.edu.lms.community.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import vn.edu.lms.community.domain.enums.AuthorRole;
import vn.edu.lms.community.exception.ForbiddenOperationException;
import vn.edu.lms.community.exception.UnauthorizedException;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Thread-safe security utility for extracting and validating Gateway security headers
 * (X-User-Id, X-User-Roles) with support for role checking and administrator override logic.
 */
public final class SecurityUtils {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLES = "X-User-Roles";

    public static final String ROLE_STUDENT = "ROLE_STUDENT";
    public static final String ROLE_INSTRUCTOR = "ROLE_INSTRUCTOR";
    public static final String ROLE_ADMIN = "ROLE_ADMIN";

    private SecurityUtils() {
        // Private constructor for static utility class
    }

    // =========================================================================
    // Role Parsing & Inspection
    // =========================================================================

    /**
     * Parses a raw role header value into a Set of uppercase role names.
     * Supports formats: "ROLE_STUDENT,ROLE_INSTRUCTOR", "[ROLE_ADMIN]", "ROLE_STUDENT ROLE_INSTRUCTOR".
     */
    public static Set<String> parseRoles(String rolesHeader) {
        if (rolesHeader == null || rolesHeader.isBlank()) {
            return Collections.emptySet();
        }
        String cleaned = rolesHeader.replace("[", "").replace("]", "").replace("\"", "");
        return Arrays.stream(cleaned.split("[,;\\s]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toUpperCase)
                .collect(Collectors.toUnmodifiableSet());
    }

    public static boolean hasRole(String rolesHeader, String targetRole) {
        if (targetRole == null) return false;
        return parseRoles(rolesHeader).contains(targetRole.toUpperCase());
    }

    public static boolean isAdmin(String rolesHeader) {
        return hasRole(rolesHeader, ROLE_ADMIN);
    }

    public static boolean isInstructor(String rolesHeader) {
        return hasRole(rolesHeader, ROLE_INSTRUCTOR);
    }

    public static boolean isStudent(String rolesHeader) {
        return hasRole(rolesHeader, ROLE_STUDENT);
    }

    // =========================================================================
    // Role Enforcement with Admin Override Logic
    // =========================================================================

    /**
     * Enforces that the caller possesses the required role or has ROLE_ADMIN override.
     * Throws ForbiddenOperationException (HTTP 403) if neither is met.
     */
    public static void checkRole(String rolesHeader, String requiredRole) {
        if (isAdmin(rolesHeader)) {
            return; // Admin override granted
        }
        if (!hasRole(rolesHeader, requiredRole)) {
            throw new ForbiddenOperationException("Access denied: required role " + requiredRole);
        }
    }

    /**
     * Enforces that the caller is a Student or Admin.
     */
    public static void checkStudentOrAdmin(String rolesHeader) {
        checkRole(rolesHeader, ROLE_STUDENT);
    }

    /**
     * Enforces that the caller is an Instructor or Admin.
     */
    public static void checkInstructorOrAdmin(String rolesHeader) {
        checkRole(rolesHeader, ROLE_INSTRUCTOR);
    }

    /**
     * Strictly requires ROLE_ADMIN.
     */
    public static void checkAdmin(String rolesHeader) {
        if (!isAdmin(rolesHeader)) {
            throw new ForbiddenOperationException("Access denied: ROLE_ADMIN required");
        }
    }

    /**
     * Verifies that the caller owns the given resource or has ROLE_ADMIN override.
     */
    public static void checkOwnershipOrAdmin(UUID currentUserId, UUID resourceOwnerId, String rolesHeader) {
        if (isAdmin(rolesHeader)) {
            return; // Admin override granted
        }
        if (currentUserId == null || !currentUserId.equals(resourceOwnerId)) {
            throw new ForbiddenOperationException("Access denied: caller is not the owner of this resource");
        }
    }

    /**
     * Determines the domain AuthorRole for Q&A answers based on gateway roles header.
     */
    public static AuthorRole determineAuthorRole(String rolesHeader) {
        if (isInstructor(rolesHeader) || isAdmin(rolesHeader)) {
            return AuthorRole.ROLE_INSTRUCTOR;
        }
        return AuthorRole.ROLE_STUDENT;
    }

    // =========================================================================
    // Request Context Extraction (Project Loom Virtual Thread Friendly)
    // =========================================================================

    public static Optional<HttpServletRequest> getCurrentRequest() {
        return Optional.ofNullable(RequestContextHolder.getRequestAttributes())
                .filter(ServletRequestAttributes.class::isInstance)
                .map(ServletRequestAttributes.class::cast)
                .map(ServletRequestAttributes::getRequest);
    }

    /**
     * Extracts mandatory X-User-Id header from current HTTP request.
     * Throws UnauthorizedException (HTTP 401) if missing or malformed.
     */
    public static UUID getRequiredUserId() {
        return getCurrentRequest()
                .map(req -> req.getHeader(HEADER_USER_ID))
                .filter(val -> val != null && !val.isBlank())
                .map(val -> {
                    try {
                        return UUID.fromString(val.trim());
                    } catch (IllegalArgumentException e) {
                        throw new UnauthorizedException("Invalid UUID in header " + HEADER_USER_ID + ": " + val);
                    }
                })
                .orElseThrow(() -> new UnauthorizedException("Missing required header: " + HEADER_USER_ID));
    }

    public static Optional<UUID> getOptionalUserId() {
        return getCurrentRequest()
                .map(req -> req.getHeader(HEADER_USER_ID))
                .filter(val -> val != null && !val.isBlank())
                .flatMap(val -> {
                    try {
                        return Optional.of(UUID.fromString(val.trim()));
                    } catch (IllegalArgumentException e) {
                        return Optional.empty();
                    }
                });
    }

    public static String getRolesHeader() {
        return getCurrentRequest()
                .map(req -> req.getHeader(HEADER_USER_ROLES))
                .orElse("");
    }

    // =========================================================================
    // User Context Record
    // =========================================================================

    public record UserContext(UUID userId, Set<String> roles) {
        public boolean isAdmin() {
            return roles.contains(ROLE_ADMIN);
        }
        public boolean isInstructor() {
            return roles.contains(ROLE_INSTRUCTOR);
        }
        public boolean isStudent() {
            return roles.contains(ROLE_STUDENT);
        }
        public boolean hasRole(String role) {
            return role != null && roles.contains(role.toUpperCase());
        }
    }

    public static UserContext getCurrentUserContext() {
        UUID userId = getRequiredUserId();
        Set<String> roles = parseRoles(getRolesHeader());
        return new UserContext(userId, roles);
    }
}
