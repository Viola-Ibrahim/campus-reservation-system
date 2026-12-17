package main.java.com.campus.gui;

import main.java.com.campus.catalog.composite.AbstractCatalogComposite;
import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Building;
import main.java.com.campus.catalog.composite.CatalogComponent;
import main.java.com.campus.catalog.composite.Equipment;
import main.java.com.campus.catalog.composite.Floor;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.model.CatalogOperationResult;
import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.catalog.model.ResourceUpdate;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.model.TimeSlot;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Tab 2 — Resource Catalog & Hierarchy (Member 2: Composite Building->Floor->Room->Equipment + Factory Method).
 */
public class CatalogPanel extends JPanel implements RefreshablePanel {

    private final CampusSystemFacade facade;
    private final Runnable onCatalogChanged;

    private final DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode("Campus Resource Catalog");
    private final DefaultTreeModel treeModel = new DefaultTreeModel(rootNode);
    private final JTree catalogTree = new JTree(treeModel);
    private final JTextArea detailsArea = Theme.monoArea(16, 48, false);
    private CatalogComponent selectedComponent;

    public CatalogPanel(CampusSystemFacade facade, Runnable onCatalogChanged) {
        this.facade = facade;
        this.onCatalogChanged = onCatalogChanged;
        setLayout(new BorderLayout(12, 12));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildToolbar(), BorderLayout.NORTH);

        catalogTree.setFont(Theme.FONT_BODY);
        catalogTree.setRowHeight(24);
        catalogTree.addTreeSelectionListener(e -> updateSelectedDetails());

        JPanel leftCard = Theme.cardPanel("Composite Hierarchy (Building -> Floor -> Room -> Equipment)");
        leftCard.setLayout(new BorderLayout());
        leftCard.add(Theme.wrapScroll(catalogTree), BorderLayout.CENTER);

        JPanel rightCard = Theme.cardPanel("Selected Component Details");
        rightCard.setLayout(new BorderLayout());
        rightCard.add(Theme.wrapScroll(detailsArea), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.45);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        refreshData();
    }

    private JPanel buildToolbar() {
        JPanel bar = Theme.cardPanel("Catalog Administration (Admin-Only — Uses Factory Method)");
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 4));

        JButton addBuildingBtn = Theme.styledButton("+ Building", Theme.PRIMARY);
        JButton addFloorBtn = Theme.styledButton("+ Floor", Theme.PRIMARY);
        JButton addResourceBtn = Theme.styledButton("+ Resource (Factory)", Theme.SUCCESS);
        JButton editBtn = Theme.styledButton("Edit Selected", Theme.SECONDARY);
        JButton maintBtn = Theme.styledButton("Schedule Maintenance", Theme.WARNING);
        JButton removeBtn = Theme.styledButton("Remove", Theme.DANGER);

        addBuildingBtn.addActionListener(e -> onAddBuilding());
        addFloorBtn.addActionListener(e -> onAddFloor());
        addResourceBtn.addActionListener(e -> onCreateResource());
        editBtn.addActionListener(e -> onEditSelected());
        maintBtn.addActionListener(e -> onScheduleMaintenance());
        removeBtn.addActionListener(e -> onRemoveSelected());

        bar.add(addBuildingBtn);
        bar.add(addFloorBtn);
        bar.add(addResourceBtn);
        bar.add(editBtn);
        bar.add(maintBtn);
        bar.add(removeBtn);
        return bar;
    }

    private void onAddBuilding() {
        JTextField idF = new JTextField("B-NEW");
        JTextField nameF = new JTextField("Innovation Center");
        JTextField addrF = new JTextField("South Campus");
        JTextField ownerF = new JTextField("Campus Facilities");
        JPanel form = new JPanel(new GridLayout(4, 2, 6, 6));
        form.add(new JLabel("Building ID:")); form.add(idF);
        form.add(new JLabel("Name:")); form.add(nameF);
        form.add(new JLabel("Address:")); form.add(addrF);
        form.add(new JLabel("Ownership:")); form.add(ownerF);

        if (JOptionPane.showConfirmDialog(this, form, "Add Building", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                Building b = new Building(idF.getText(), nameF.getText(), addrF.getText(), ownerF.getText(),
                        LocalTime.of(8, 0), LocalTime.of(22, 0));
                showResult(facade.addBuilding(b));
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onAddFloor() {
        String defaultBuilding = selectedComponent instanceof Building ? selectedComponent.getId() : "B-ENG";
        JTextField bIdF = new JTextField(defaultBuilding);
        JTextField fIdF = new JTextField("F-NEW-1");
        JTextField nameF = new JTextField("Third Floor");
        JTextField numF = new JTextField("3");
        JPanel form = new JPanel(new GridLayout(4, 2, 6, 6));
        form.add(new JLabel("Parent Building ID:")); form.add(bIdF);
        form.add(new JLabel("Floor ID:")); form.add(fIdF);
        form.add(new JLabel("Floor Name:")); form.add(nameF);
        form.add(new JLabel("Floor Number:")); form.add(numF);

        if (JOptionPane.showConfirmDialog(this, form, "Add Floor", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                Floor f = new Floor(fIdF.getText(), nameF.getText(), Integer.parseInt(numF.getText().trim()),
                        "Campus Facilities");
                showResult(facade.addFloor(bIdF.getText().trim(), f));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onCreateResource() {
        String defaultParent = selectedComponent instanceof AbstractCatalogComposite ? selectedComponent.getId() : "F-ENG-1";
        JComboBox<ResourceType> typeBox = new JComboBox<>(ResourceType.values());
        JTextField parentF = new JTextField(defaultParent);
        JTextField idF = new JTextField("R-301");
        JTextField nameF = new JTextField("AI Research Room");
        JTextField capF = new JTextField("12");
        JTextField ownerF = new JTextField("CS Department");
        JTextField featF = new JTextField("Projector, Whiteboard");
        JCheckBox accessibleBox = new JCheckBox("Wheelchair Accessible", true);
        JCheckBox standaloneBox = new JCheckBox("Standalone Top-Level (no parent)", false);

        JPanel form = new JPanel(new GridLayout(9, 2, 6, 6));
        form.add(new JLabel("Resource Type (Factory):")); form.add(typeBox);
        form.add(new JLabel("Parent ID (Floor/Room):")); form.add(parentF);
        form.add(new JLabel("Resource ID:")); form.add(idF);
        form.add(new JLabel("Name:")); form.add(nameF);
        form.add(new JLabel("Capacity:")); form.add(capF);
        form.add(new JLabel("Ownership:")); form.add(ownerF);
        form.add(new JLabel("Features (comma-sep):")); form.add(featF);
        form.add(new JLabel("Accessibility:")); form.add(accessibleBox);
        form.add(new JLabel("Placement:")); form.add(standaloneBox);

        if (JOptionPane.showConfirmDialog(this, form, "Create Resource via Factory Method",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                ResourceType type = (ResourceType) typeBox.getSelectedItem();
                ResourceSpec spec = ResourceSpec.of(idF.getText(), nameF.getText())
                        .capacity(Integer.parseInt(capF.getText().trim()))
                        .accessible(accessibleBox.isSelected())
                        .ownership(ownerF.getText());
                for (String f : featF.getText().split(",")) {
                    spec.addFeature(f);
                }
                if (type == ResourceType.EQUIPMENT && !standaloneBox.isSelected()) {
                    spec.standaloneBookable(false).category(nameF.getText());
                }
                CatalogOperationResult res = standaloneBox.isSelected()
                        ? facade.createAndAddStandaloneResource(type, spec)
                        : facade.createAndAddResource(parentF.getText().trim(), type, spec);
                showResult(res);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onEditSelected() {
        if (selectedComponent == null) {
            JOptionPane.showMessageDialog(this, "Select a Building, Floor, Room, or Equipment in the tree first.");
            return;
        }
        JTextField nameF = new JTextField(selectedComponent.getName());
        JTextField ownerF = new JTextField(selectedComponent.getOwnership());
        JTextField capF = new JTextField(String.valueOf(selectedComponent.getTotalCapacity()));
        JTextField addFeatF = new JTextField("");

        JPanel form = new JPanel(new GridLayout(4, 2, 6, 6));
        form.add(new JLabel("Name:")); form.add(nameF);
        form.add(new JLabel("Ownership:")); form.add(ownerF);
        form.add(new JLabel("Capacity (Rooms/Equip):")); form.add(capF);
        form.add(new JLabel("Add Feature:")); form.add(addFeatF);

        if (JOptionPane.showConfirmDialog(this, form, "Edit " + selectedComponent.getId(),
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                ResourceUpdate upd = ResourceUpdate.create()
                        .withName(nameF.getText())
                        .withOwnership(ownerF.getText());
                if (selectedComponent instanceof BookableResource) {
                    upd.withCapacity(Integer.parseInt(capF.getText().trim()));
                    if (!addFeatF.getText().trim().isEmpty()) {
                        upd.addFeature(addFeatF.getText().trim());
                    }
                }
                showResult(facade.editCatalogComponent(selectedComponent.getId(), upd));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onScheduleMaintenance() {
        if (selectedComponent == null) {
            JOptionPane.showMessageDialog(this, "Select a Building, Floor, Room, or Equipment first.");
            return;
        }
        JTextField dateF = new JTextField(facade.getDefaultDemoDate().toString());
        JTextField startF = new JTextField("16:00");
        JTextField endF = new JTextField("18:00");
        JPanel form = new JPanel(new GridLayout(3, 2, 6, 6));
        form.add(new JLabel("Date (YYYY-MM-DD):")); form.add(dateF);
        form.add(new JLabel("Start (HH:MM):")); form.add(startF);
        form.add(new JLabel("End (HH:MM):")); form.add(endF);

        if (JOptionPane.showConfirmDialog(this, form,
                "Schedule Maintenance on " + selectedComponent.getName() + " (Cascades if Building/Floor!)",
                JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                LocalDate d = LocalDate.parse(dateF.getText().trim());
                TimeSlot window = new TimeSlot(
                        d.atTime(LocalTime.parse(startF.getText().trim())),
                        d.atTime(LocalTime.parse(endF.getText().trim())));
                showResult(facade.scheduleMaintenance(selectedComponent.getId(), window));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Invalid date/time: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onRemoveSelected() {
        if (selectedComponent == null) {
            JOptionPane.showMessageDialog(this, "Select a component in the tree to remove.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Remove " + selectedComponent.getName() + " (" + selectedComponent.getId() + ")?",
                "Confirm Removal", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            showResult(facade.removeCatalogComponent(selectedComponent.getId()));
        }
    }

    private void showResult(CatalogOperationResult res) {
        JOptionPane.showMessageDialog(this, res.toString(),
                res.isSuccess() ? "Catalog Updated" : "Action Rejected",
                res.isSuccess() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        if (res.isSuccess()) {
            onCatalogChanged.run();
        }
    }

    private void updateSelectedDetails() {
        Object last = catalogTree.getLastSelectedPathComponent();
        if (!(last instanceof DefaultMutableTreeNode)) {
            selectedComponent = null;
            detailsArea.setText(facade.displayCatalogTree());
            return;
        }
        Object userObj = ((DefaultMutableTreeNode) last).getUserObject();
        if (!(userObj instanceof ComponentNode)) {
            selectedComponent = null;
            detailsArea.setText(facade.displayCatalogTree());
            return;
        }
        CatalogComponent c = ((ComponentNode) userObj).component;
        selectedComponent = c;

        StringBuilder sb = new StringBuilder();
        sb.append("ID              : ").append(c.getId()).append("\n");
        sb.append("Name            : ").append(c.getName()).append("\n");
        sb.append("Component Type  : ").append(c.getComponentType()).append(c.isComposite() ? " (Composite)" : " (Leaf)").append("\n");
        sb.append("Location Path   : ").append(c.getLocationPath()).append("\n");
        sb.append("Ownership       : ").append(c.getOwnership()).append("\n");
        sb.append("Total Capacity  : ").append(c.getTotalCapacity()).append("\n");
        sb.append("Accessible      : ").append(c.isAccessible()).append("\n");
        sb.append("Operating Hours : ").append(c.getOperatingStart()).append(" - ").append(c.getOperatingEnd()).append("\n");
        sb.append("Features/Equip. : ").append(c.getFeatures()).append("\n");
        if (c instanceof BookableResource) {
            BookableResource br = (BookableResource) c;
            sb.append("Standalone Book.: ").append(br.isStandaloneBookable()).append("\n");
            sb.append("Requires Train. : ").append(br.requiresTraining()).append("\n");
            sb.append("Requires Approv.: ").append(br.requiresApproval()).append("\n");
        }
        if (c instanceof Equipment) {
            Equipment eq = (Equipment) c;
            sb.append("Category        : ").append(eq.getCategory()).append("\n");
            sb.append("Serial Number   : ").append(eq.getSerialNumber()).append("\n");
            sb.append("Condition       : ").append(eq.getCondition()).append("\n");
        }
        sb.append("Maintenance     : ").append(c.getMaintenanceWindows().isEmpty() ? "None" : c.getMaintenanceWindows()).append("\n");
        sb.append("\n--- Subtree Display (Composite.display()) ---\n");
        sb.append(c.display(0));
        detailsArea.setText(sb.toString());
        detailsArea.setCaretPosition(0);
    }

    @Override
    public void refreshData() {
        rootNode.removeAllChildren();
        for (Building b : facade.getBuildings()) {
            rootNode.add(buildNode(b));
        }
        if (!facade.getStandaloneResources().isEmpty()) {
            DefaultMutableTreeNode shared = new DefaultMutableTreeNode("Standalone Shared Equipment");
            for (BookableResource r : facade.getStandaloneResources()) {
                shared.add(buildNode(r));
            }
            rootNode.add(shared);
        }
        treeModel.reload();
        for (int i = 0; i < catalogTree.getRowCount(); i++) {
            catalogTree.expandRow(i);
        }
        selectedComponent = null;
        detailsArea.setText(facade.displayCatalogTree());
        detailsArea.setCaretPosition(0);
    }

    private DefaultMutableTreeNode buildNode(CatalogComponent c) {
        DefaultMutableTreeNode node = new DefaultMutableTreeNode(new ComponentNode(c));
        if (c instanceof AbstractCatalogComposite) {
            for (CatalogComponent child : ((AbstractCatalogComposite) c).getChildren()) {
                node.add(buildNode(child));
            }
        }
        return node;
    }

    private static final class ComponentNode {
        final CatalogComponent component;
        ComponentNode(CatalogComponent component) { this.component = component; }
        @Override public String toString() {
            return "[" + component.getComponentType() + "] " + component.getName() + " (" + component.getId() + ")";
        }
    }
}
