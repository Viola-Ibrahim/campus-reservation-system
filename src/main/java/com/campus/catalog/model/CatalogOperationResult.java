package main.java.com.campus.catalog.model;

import main.java.com.campus.catalog.composite.CatalogComponent;

/**
 * Outcome of a catalog administration operation (add / edit / remove / schedule maintenance).
 * Mirrors Member 3's OperationResult style so the GUI gets clear feedback on success or rejection.
 */
public final class CatalogOperationResult {

    private final boolean success;
    private final String message;
    private final CatalogComponent component;

    private CatalogOperationResult(boolean success, String message, CatalogComponent component) {
        this.success = success;
        this.message = message;
        this.component = component;
    }

    public static CatalogOperationResult success(String message, CatalogComponent component) {
        return new CatalogOperationResult(true, message, component);
    }

    public static CatalogOperationResult failure(String message) {
        return new CatalogOperationResult(false, message, null);
    }

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public CatalogComponent getComponent() { return component; }

    @Override
    public String toString() {
        return (success ? "OK: " : "REJECTED: ") + message;
    }
}
