package main.java.com.campus.gui;

/** Common contract for all GUI tabs so the MainFrame can refresh active views after any change. */
public interface RefreshablePanel {

    void refreshData();
}
