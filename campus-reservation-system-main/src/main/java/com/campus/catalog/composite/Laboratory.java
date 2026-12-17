package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ComponentType;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;
import java.util.Set;

/**
 * Concrete Room product: campus laboratory.
 * Defaults to requiring both LAB_SAFETY training and approval/safety review before confirmation.
 */
public class Laboratory extends Room {

    private String safetyLevel;
    private String requiredTrainingName;

    public Laboratory(String id, String name, int capacity, boolean accessible, String ownership,
                      LocalTime operatingStart, LocalTime operatingEnd, Set<String> features,
                      boolean requiresTraining, boolean requiresApproval,
                      String safetyLevel, String requiredTrainingName) {
        super(id, name, capacity, accessible, ownership, operatingStart, operatingEnd,
                features, requiresTraining, requiresApproval);
        this.safetyLevel = (safetyLevel == null || safetyLevel.trim().isEmpty()) ? "STANDARD" : safetyLevel.trim();
        this.requiredTrainingName = (requiredTrainingName == null || requiredTrainingName.trim().isEmpty())
                ? "LAB_SAFETY" : requiredTrainingName.trim();
    }

    @Override
    public ComponentType getComponentType() { return ComponentType.LABORATORY; }

    @Override
    public ResourceType getResourceType() { return ResourceType.LABORATORY; }

    public synchronized String getSafetyLevel() { return safetyLevel; }

    public synchronized void setSafetyLevel(String safetyLevel) {
        if (safetyLevel != null && !safetyLevel.trim().isEmpty()) {
            this.safetyLevel = safetyLevel.trim();
        }
    }

    public synchronized String getRequiredTrainingName() { return requiredTrainingName; }

    public synchronized void setRequiredTrainingName(String requiredTrainingName) {
        if (requiredTrainingName != null && !requiredTrainingName.trim().isEmpty()) {
            this.requiredTrainingName = requiredTrainingName.trim();
        }
    }

    @Override
    protected String extraDisplayDetails() {
        return "safetyLevel=" + getSafetyLevel() + ", requiredTraining=" + getRequiredTrainingName();
    }
}
