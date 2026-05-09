/*
 * Name: Mohammed Hammouda
 * ID: 120230487
 */
package controllers;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import models.RestaurantTable;
import utils.AlertHelper;
import utils.DataManager;
import utils.FileHandler;
import utils.StreamService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TablesController {

    @FXML private TableView<RestaurantTable>            tablesTableView;
    @FXML private TableColumn<RestaurantTable, Integer> idColumn;
    @FXML private TableColumn<RestaurantTable, Integer> tableNoColumn;
    @FXML private TableColumn<RestaurantTable, Integer> capacityColumn;
    @FXML private TableColumn<RestaurantTable, String>  statusColumn;

    @FXML private TextField        tableNumberField;
    @FXML private TextField        capacityField;
    @FXML private ComboBox<String> statusCombo;

    @FXML private TextField        searchField;
    @FXML private Button           searchButton;
    @FXML private ComboBox<String> sortCombo;

    private static final String FILE_PATH        = "data/tables.txt";
    private static final String STATUS_AVAILABLE = "Available";
    private static final String STATUS_OCCUPIED  = "Occupied";

    // Collection to store RestaurantTable objects in memory (Phase 2)
    private final ObservableList<RestaurantTable> tableList = FXCollections.observableArrayList();
    private final Map<Integer, String> tableStatusMap = new HashMap<>();

    private DataManager dataManager = new DataManager();
    private StreamService streamService = new StreamService();

    @FXML
    public void initialize() {
        setupColumns();
        setupStatusCombo();
        setupSortCombo();
        loadFromFile();
        tablesTableView.setItems(tableList);
        listenForSelection();

        // Lambda expressions for event handling (Phase 2)
        searchButton.setOnAction(e -> handleSearch());
        sortCombo.setOnAction(e -> handleSort());
    }

    private void setupColumns() {
        idColumn.setCellValueFactory(cell ->
            new SimpleIntegerProperty(cell.getValue().getId()).asObject());
        tableNoColumn.setCellValueFactory(cell ->
            new SimpleIntegerProperty(cell.getValue().getTableNumber()).asObject());
        capacityColumn.setCellValueFactory(cell ->
            new SimpleIntegerProperty(cell.getValue().getCapacity()).asObject());
        statusColumn.setCellValueFactory(cell ->
            new SimpleStringProperty(tableStatusMap.getOrDefault(cell.getValue().getId(), STATUS_AVAILABLE)));
    }

    private void setupStatusCombo() {
        statusCombo.getItems().addAll(STATUS_AVAILABLE, STATUS_OCCUPIED);
        statusCombo.setValue(STATUS_AVAILABLE);
    }

    private void setupSortCombo() {
        sortCombo.getItems().addAll("Sort by Capacity");
    }

    private void listenForSelection() {
        // Lambda expression to listen for row selection
        tablesTableView.getSelectionModel().selectedItemProperty()
            .addListener((obs, oldVal, newVal) -> {
                if (newVal != null) fillForm(newVal);
            });
    }

    // Search using Streams to filter tables by table number (Phase 2)
    private void handleSearch() {
        String input = searchField.getText().trim();

        if (input.isEmpty()) {
            AlertHelper.showWarning("Please enter a table number to search.");
            return;
        }

        int tableNumber;
        try {
            tableNumber = Integer.parseInt(input);
        } catch (NumberFormatException e) {
            AlertHelper.showError("Table number must be a whole number.");
            return;
        }

        // Reload data then filter using StreamService (Streams + Lambda)
        dataManager.reloadTables();
        List<RestaurantTable> results = streamService.filterByTableNumber(
            dataManager.getAllTables(), tableNumber);

        if (results.isEmpty()) {
            AlertHelper.showWarning("No tables found with number: " + tableNumber);
            return;
        }

        tableList.clear();
        tableList.addAll(results);
        tablesTableView.refresh();
    }

    // Sort using Streams to sort tables by capacity (Phase 2)
    private void handleSort() {
        if (sortCombo.getValue() == null) return;

        // Use StreamService to sort using Streams
        dataManager.reloadTables();
        List<RestaurantTable> sorted = streamService.sortByCapacity(dataManager.getAllTables());

        tableList.clear();
        tableList.addAll(sorted);
        tablesTableView.refresh();
    }

    private void loadFromFile() {
        tableList.clear();
        tableStatusMap.clear();

        // Load data into List<RestaurantTable> collection (Phase 2)
        List<String> lines = FileHandler.readLines(FILE_PATH);
        for (String line : lines) {
            String[] parts = line.split(",");
            if (parts.length < 3) continue;
            try {
                int id          = Integer.parseInt(parts[0].trim());
                int tableNumber = Integer.parseInt(parts[1].trim());
                int capacity    = Integer.parseInt(parts[2].trim());
                String status   = (parts.length >= 4) ? parts[3].trim() : STATUS_AVAILABLE;
                tableStatusMap.put(id, status);
                tableList.add(new RestaurantTable(id, tableNumber, capacity));
            } catch (NumberFormatException e) {
                System.err.println("Skipping malformed line: " + line);
            }
        }
    }

    private void saveToFile() {
        List<String> lines = new ArrayList<>();
        for (RestaurantTable t : tableList) {
            String status = tableStatusMap.getOrDefault(t.getId(), STATUS_AVAILABLE);
            lines.add(t.getId() + "," + t.getTableNumber() + "," + t.getCapacity() + "," + status);
        }
        FileHandler.writeLines(FILE_PATH, lines);
    }

    @FXML
    private void handleAdd() {
        if (!validateForm()) return;

        int tableNo   = Integer.parseInt(tableNumberField.getText().trim());
        int capacity  = Integer.parseInt(capacityField.getText().trim());
        String status = statusCombo.getValue();

        if (isDuplicateTableNumber(tableNo, -1)) {
            AlertHelper.showError("Table number already exists.");
            return;
        }

        int newId = generateNextId();
        tableStatusMap.put(newId, status);
        tableList.add(new RestaurantTable(newId, tableNo, capacity));

        saveToFile();
        tablesTableView.refresh();
        clearForm();
        AlertHelper.showInfo("Table added successfully.");
    }

    @FXML
    private void handleUpdate() {
        RestaurantTable selected = tablesTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("Please select a table to update.");
            return;
        }
        if (!validateForm()) return;

        int tableNo   = Integer.parseInt(tableNumberField.getText().trim());
        int capacity  = Integer.parseInt(capacityField.getText().trim());
        String status = statusCombo.getValue();

        if (isDuplicateTableNumber(tableNo, selected.getId())) {
            AlertHelper.showError("Another table with this number already exists.");
            return;
        }

        selected.setTableNumber(tableNo);
        selected.setCapacity(capacity);
        tableStatusMap.put(selected.getId(), status);

        saveToFile();
        tablesTableView.refresh();
        clearForm();
        AlertHelper.showInfo("Table updated successfully.");
    }

    @FXML
    private void handleDelete() {
        RestaurantTable selected = tablesTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("Please select a table to delete.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setHeaderText(null);
        confirm.setContentText("Are you sure you want to delete Table #" + selected.getTableNumber() + "?");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        tableStatusMap.remove(selected.getId());
        tableList.remove(selected);
        saveToFile();
        clearForm();
        AlertHelper.showInfo("Table deleted successfully.");
    }

    @FXML
    private void handleClear() {
        clearForm();
        searchField.clear();
        loadFromFile();
        tablesTableView.refresh();
        tablesTableView.getSelectionModel().clearSelection();
    }

    @FXML
    private void goToDashboard() { navigateTo("/fxml/Dashboard.fxml"); }

    @FXML
    private void goToMenu() { navigateTo("/fxml/Menu.fxml"); }

    @FXML
    private void goToOrders() { navigateTo("/fxml/Orders.fxml"); }

    // Lambda-based navigation helper (Phase 2)
    private void navigateTo(String fxmlPath) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource(fxmlPath));
            Stage stage = (Stage) tablesTableView.getScene().getWindow();
            stage.setScene(new Scene(root, 950, 620));
        } catch (Exception e) {
            e.printStackTrace();
            AlertHelper.showError("Failed to load page.");
        }
    }

    private boolean validateForm() {
        String tableNoText  = tableNumberField.getText().trim();
        String capacityText = capacityField.getText().trim();

        if (tableNoText.isEmpty() || capacityText.isEmpty()) {
            AlertHelper.showWarning("Please fill in all fields.");
            return false;
        }
        int tableNo, capacity;
        try {
            tableNo  = Integer.parseInt(tableNoText);
            capacity = Integer.parseInt(capacityText);
        } catch (NumberFormatException e) {
            AlertHelper.showError("Table Number and Capacity must be whole numbers.");
            return false;
        }
        if (tableNo <= 0)  { AlertHelper.showError("Table Number must be greater than zero."); return false; }
        if (capacity <= 0) { AlertHelper.showError("Capacity must be greater than zero."); return false; }
        return true;
    }

    // Stream with Lambda to check for duplicate table numbers
    private boolean isDuplicateTableNumber(int tableNo, int excludeId) {
        return tableList.stream()
            .anyMatch(t -> t.getTableNumber() == tableNo && t.getId() != excludeId);
    }

    private int generateNextId() {
        return tableList.stream().mapToInt(RestaurantTable::getId).max().orElse(0) + 1;
    }

    private void fillForm(RestaurantTable table) {
        tableNumberField.setText(String.valueOf(table.getTableNumber()));
        capacityField.setText(String.valueOf(table.getCapacity()));
        statusCombo.setValue(tableStatusMap.getOrDefault(table.getId(), STATUS_AVAILABLE));
    }

    private void clearForm() {
        tableNumberField.clear();
        capacityField.clear();
        statusCombo.setValue(STATUS_AVAILABLE);
    }
}
