package main.java.com.campus.catalog.composite;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * COMPOSITE pattern — Abstract Composite container.
 * Holds child {@link CatalogComponent} instances and implements recursive tree operations
 * (lookup, display, feature aggregation, capacity aggregation, bookable collection).
 */
public abstract class AbstractCatalogComposite extends AbstractCatalogComponent {

    private final List<CatalogComponent> children = new CopyOnWriteArrayList<>();

    protected AbstractCatalogComposite(String id, String name, String ownership,
                                       LocalTime operatingStart, LocalTime operatingEnd) {
        super(id, name, ownership, operatingStart, operatingEnd);
    }

    @Override
    public boolean isComposite() { return true; }

    public List<CatalogComponent> getChildren() {
        return Collections.unmodifiableList(new ArrayList<>(children));
    }

    /** Subclasses may override to restrict allowed child types (e.g. Room only holds Equipment). */
    protected void validateChild(CatalogComponent child) {
        if (child == null) {
            throw new IllegalArgumentException("Child component must not be null");
        }
        if (child == this || isAncestorOf(child, this)) {
            throw new IllegalArgumentException("Cycle detected: cannot add " + child.getId() + " under " + getId());
        }
    }

    private static boolean isAncestorOf(CatalogComponent possibleAncestor, CatalogComponent node) {
        CatalogComponent cursor = node.getParent();
        while (cursor != null) {
            if (cursor == possibleAncestor || cursor.getId().equals(possibleAncestor.getId())) {
                return true;
            }
            cursor = cursor.getParent();
        }
        return false;
    }

    public void addChild(CatalogComponent child) {
        validateChild(child);
        if (children.contains(child)) {
            throw new IllegalArgumentException("Component " + child.getId() + " is already inside " + getId());
        }
        if (child.getParent() instanceof AbstractCatalogComposite) {
            ((AbstractCatalogComposite) child.getParent()).removeChild(child.getId());
        }
        children.add(child);
        if (child instanceof AbstractCatalogComponent) {
            ((AbstractCatalogComponent) child).setParent(this);
        }
    }

    public boolean removeChild(String childId) {
        if (childId == null) return false;
        for (CatalogComponent child : children) {
            if (child.getId().equals(childId)) {
                children.remove(child);
                if (child instanceof AbstractCatalogComponent) {
                    ((AbstractCatalogComponent) child).setParent(null);
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public int getTotalCapacity() {
        int sum = 0;
        for (CatalogComponent child : children) {
            sum += child.getTotalCapacity();
        }
        return sum;
    }

    @Override
    public Set<String> getFeatures() {
        Set<String> all = new LinkedHashSet<>();
        for (CatalogComponent child : children) {
            all.addAll(child.getFeatures());
        }
        return Collections.unmodifiableSet(all);
    }

    @Override
    public boolean isAccessible() {
        for (CatalogComponent child : children) {
            if (child.isAccessible()) return true;
        }
        return false;
    }

    @Override
    public Optional<CatalogComponent> findById(String targetId) {
        if (targetId == null) return Optional.empty();
        if (getId().equals(targetId)) {
            return Optional.of(this);
        }
        for (CatalogComponent child : children) {
            Optional<CatalogComponent> found = child.findById(targetId);
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    @Override
    public List<BookableResource> getAllBookableResources() {
        List<BookableResource> result = new ArrayList<>();
        for (CatalogComponent child : children) {
            result.addAll(child.getAllBookableResources());
        }
        return result;
    }

    protected String displayChildren(int childIndent) {
        StringBuilder sb = new StringBuilder();
        for (CatalogComponent child : children) {
            sb.append("\n").append(child.display(childIndent));
        }
        return sb.toString();
    }
}
