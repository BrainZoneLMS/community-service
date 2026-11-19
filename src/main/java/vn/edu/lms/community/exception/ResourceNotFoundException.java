package vn.edu.lms.community.exception;

import java.util.UUID;

public class ResourceNotFoundException extends RuntimeException {

    private final String resourceName;
    private final UUID resourceId;

    public ResourceNotFoundException(String message) {
        super(message);
        this.resourceName = null;
        this.resourceId = null;
    }

    public ResourceNotFoundException(String resourceName, UUID resourceId) {
        super(String.format("%s with id [%s] not found.", resourceName, resourceId));
        this.resourceName = resourceName;
        this.resourceId = resourceId;
    }

    public String getResourceName() {
        return resourceName;
    }

    public UUID getResourceId() {
        return resourceId;
    }
}
