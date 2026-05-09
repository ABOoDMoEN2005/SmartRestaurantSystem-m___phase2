/*
 * Name: Mohammed Hammouda
 * ID: 120230487
 */
package controllers;

import javafx.beans.property.SimpleDoubleProperty;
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
import models.MenuItem;
import utils.AlertHelper;
import utils.DataManager;
import utils.FileHandler;
import utils.StreamService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MenuController {

    @FXML private TableView<MenuItem>            menuTableView;
    @FXML private TableColumn<MenuItem, Integer> idColumn;
    @FXML private TableColumn<MenuItem, String>  nameColumn;
    @FXML private TableColumn<MenuItem, Double>  priceColumn;
    @FXML private TableColumn<MenuItem, String>  categoryColumn;

    @FXML private TextField        nameField;
    @FXML private TextField        priceField;
    @FXML private ComboBox<String> categoryCombo;
    @FXML private ComboBox<String> filterCombo;

    @FXML private TextField        searchNameField;
    @FXML private ComboBox<String> categoryFilterCombo;
    @FXML private Button           searchButton;
    @FXML private ComboBox<String> sortPriceCombo;

    private static final String FILE_PATH    = "data/menuitems.txt";
    private static final String ALL_CATEGORY = "All";
    private static final List<String> CATEGORIES = Arrays.asList("Drinks", "Meals", "Desserts");

    // Collections: List to store MenuItem objects in memory (Phase 2)
    private final ObservableList<MenuItem> menuList     = FXCollections.observableArrayList();
    private final ObservableList<MenuItem> filteredList = FXCollections.observableArrayList();

    private DataManager dataManager     = new DataManager();
    private StreamService streamService = new StreamService();

    @FXML
    public void initialize() {
        setupColumns();
        setupCombos();
        loadFromFile();
        menuTableView.setItems(filteredList);
        listenForSelection();

        // Lambda expressions for event handling (Phase 2)
        searchButton.setOnAction(e -> handleSearch());
        sortPriceCombo.setOnAction(e -> handleSortByPrice());
    }

    private void setupColumns() {
        // Lambda expressions for cell value factories
        idColumn.setCellValueFactory(cell ->
            new SimpleIntegerProperty(cell.getValue().getId()).asObject());
        nameColumn.setCellValueFactory(cell ->
            new SimpleStringProperty(cell.getValue().getName()));
        priceColumn.setCellValueFactory(cell ->
            new SimpleDoubleProperty(cell.getValue().getPrice()).asObject());
        categoryColumn.setCellValueFactory(cell ->
            new SimpleStringProperty(cell.getValue().getCategory()));
    }

    private void setupCombos() {
        categoryCombo.getItems().addAll(CATEGORIES);
        categoryCombo.setValue("Meals");

        filterCombo.getItems().add(ALL_CATEGORY);
        filterCombo.getItems().addAll(CATEGORIES);
        filterCombo.setValue(ALL_CATEGORY);

        categoryFilterCombo.getItems().add(ALL_CATEGORY);
        categoryFilterCombo.getItems().addAll(CATEGORIES);
        categoryFilterCombo.setValue(ALL_CATEGORY);

        sortPriceCombo.getItems().add("Sort by Price");
    }

    private void listenForSelection() {
        // Lambda expression to auto-fill form on row selection
        menuTableView.getSelectionModel().selectedItemProperty()
            .addListener((obs, oldVal, newVal) -> {
                if (newVal != null) fillForm(newVal);
            });
    }

    // Search using Streams to filter by name or category (Phase 2)
    private void handleSearch() {
        String name     = searchNameField.getText().trim();
        String category = categoryFilterCombo.getValue();

        if (name.isEmpty() && (category == null || category.equals(ALL_CATEGORY))) {
            AlertHelper.showWarning("Please enter a name or select a category to search.");
            return;
        }

        dataManager.reloadMenuItems();
        List<MenuItem> results;

        boolean hasName     = !name.isEmpty();
        boolean hasCategory = category != null && !category.equals(ALL_CATEGORY);

        // Use Streams with Lambda to filter based on input combination
        if (hasName && hasCategory) {
            results = streamService.filterByName(
                streamService.filterByCategory(dataManager.getAllMenuItems(), category), name);
        } else if (hasName) {
            results = streamService.filterByName(dataManager.getAllMenuItems(), name);
        } else {
            results = streamService.filterByCategory(dataManager.getAllMenuItems(), category);
        }

        if (results.isEmpty()) {
            AlertHelper.showWarning("No menu items found matching your search.");
            return;
        }

        filteredList.clear();
        filteredList.addAll(results);
        menuTableView.refresh();
    }

    // Sort using Streams to sort menu items by price (Phase 2)
    private void handleSortByPrice() {
        if (sortPriceCombo.getValue() == null) return;

        // Use StreamService to sort using Streams + Lambda
        dataManager.reloadMenuItems();
        List<MenuItem> sorted = streamService.sortByPrice(dataManager.getAllMenuItems());

        filteredList.clear();
        filteredList.addAll(sorted);
        menuTableView.refresh();
    }

    private void loadFromFile() {
        menuList.clear();
        // Load data into List<MenuItem> collection (Phase 2)
        List<String> lines = FileHandler.readLines(FILE_PATH);
        for (String line : lines) {
            try {
                menuList.add(MenuItem.fromFileString(line));
            } catch (Exception e) {
                System.err.println("Skipping malformed line: " + line);
            }
        }
        applyFilter();
    }

    private void saveToFile() {
        List<String> lines = new ArrayList<>();
        for (MenuItem item : menuList) {
            lines.add(item.toFileString());
        }
        FileHandler.writeLines(FILE_PATH, lines);
    }

    // Stream with Lambda to filter by category (Phase 2)
    @FXML
    public void applyFilter() {
        String selected = filterCombo.getValue();
        filteredList.clear();
        if (selected == null || selected.equals(ALL_CATEGORY)) {
            filteredList.addAll(menuList);
        } else {
            menuList.stream()
                .filter(item -> item.getCategory().equalsIgnoreCase(selected))
                .forEach(filteredList::add);
        }
    }

    @FXML
    private void handleAdd() {
        if (!validateForm()) return;

        String name     = nameField.getText().trim();
        double price    = Double.parseDouble(priceField.getText().trim());
        String category = categoryCombo.getValue();

        menuList.add(new MenuItem(generateNextId(), name, price, category));
        saveToFile();
        applyFilter();
        clearForm();
        AlertHelper.showInfo("Menu item added successfully.");
    }

    @FXML
    private void handleUpdate() {
        MenuItem selected = menuTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("Please select an item to update.");
            return;
        }
        if (!validateForm()) return;

        MenuItem actual = findById(selected.getId());
        if (actual == null) return;

        actual.setName(nameField.getText().trim());
        actual.setPrice(Double.parseDouble(priceField.getText().trim()));
        actual.setCategory(categoryCombo.getValue());

        saveToFile();
        applyFilter();
        clearForm();
        AlertHelper.showInfo("Menu item updated successfully.");
    }

    @FXML
    private void handleDelete() {
        MenuItem selected = menuTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("Please select an item to delete.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setHeaderText(null);
        confirm.setContentText("Are you sure you want to delete \"" + selected.getName() + "\"?");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        // Stream with Lambda to remove by ID
        menuList.removeIf(item -> item.getId() == selected.getId());
        saveToFile();
        applyFilter();
        clearForm();
        AlertHelper.showInfo("Menu item deleted successfully.");
    }

    @FXML
    private void handleClear() {
        clearForm();
        searchNameField.clear();
        categoryFilterCombo.setValue(ALL_CATEGORY);
        loadFromFile();
        menuTableView.getSelectionModel().clearSelection();
    }

    @FXML
    private void goToDashboard() { navigateTo("/fxml/Dashboard.fxml"); }

    @FXML
    private void goToTables() { navigateTo("/fxml/Tables.fxml"); }

    @FXML
    private void goToOrders() { navigateTo("/fxml/Orders.fxml"); }

    private void navigateTo(String fxmlPath) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource(fxmlPath));
            Stage stage = (Stage) menuTableView.getScene().getWindow();
            stage.setScene(new Scene(root, 950, 620));
        } catch (Exception e) {
            e.printStackTrace();
            AlertHelper.showError("Failed to load page.");
        }
    }

    private boolean validateForm() {
        String name      = nameField.getText().trim();
        String priceText = priceField.getText().trim();
        String category  = categoryCombo.getValue();

        if (name.isEmpty() || priceText.isEmpty() || category == null) {
            AlertHelper.showWarning("Please fill in all fields.");
            return false;
        }
        if (name.length() < 2) {
            AlertHelper.showError("Item name must be at least 2 characters.");
            return false;
        }
        double price;
        try {
            price = Double.parseDouble(priceText);
        } catch (NumberFormatException e) {
            AlertHelper.showError("Price must be a valid number (e.g. 12.50).");
            return false;
        }
        if (price <= 0) { AlertHelper.showError("Price must be greater than zero."); return false; }
        return true;
    }

    // Stream with Lambda to find max ID
    private int generateNextId() {
        return menuList.stream().mapToInt(MenuItem::getId).max().orElse(0) + 1;
    }

    // Stream with Lambda to find item by ID
    private MenuItem findById(int id) {
        return menuList.stream().filter(item -> item.getId() == id).findFirst().orElse(null);
    }

    private void fillForm(MenuItem item) {
        nameField.setText(item.getName());
        priceField.setText(String.valueOf(item.getPrice()));
        categoryCombo.setValue(item.getCategory());
    }

    private void clearForm() {
        nameField.clear();
        priceField.clear();
        categoryCombo.setValue("Meals");
    }
}
