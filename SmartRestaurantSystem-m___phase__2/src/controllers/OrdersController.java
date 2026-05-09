/*
 * Name: Mohammed Hammouda
 * ID: 120230487
 */
package controllers;

import javafx.application.Platform;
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
import models.Order;
import utils.AlertHelper;
import utils.DataManager;
import utils.FileHandler;
import utils.StreamService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrdersController {

    @FXML private ComboBox<String>            tableCombo;
    @FXML private ComboBox<String>            menuCombo;
    @FXML private TextField                   quantityField;
    @FXML private ComboBox<String>            statusCombo;
    @FXML private Label                       billLabel;

    @FXML private TableView<Order>            ordersTable;
    @FXML private TableColumn<Order, Integer> colId;
    @FXML private TableColumn<Order, String>  colTable;
    @FXML private TableColumn<Order, String>  colItem;
    @FXML private TableColumn<Order, Integer> colQuantity;
    @FXML private TableColumn<Order, Double>  colPrice;
    @FXML private TableColumn<Order, String>  colStatus;

    @FXML private TextField        tableIdField;
    @FXML private Button           searchOrderButton;
    @FXML private ComboBox<String> sortOrderCombo;

    private static final String TABLES_FILE  = "data/tables.txt";
    private static final String MENU_FILE    = "data/menuitems.txt";
    private static final String ORDERS_FILE  = "data/orders.txt";

    private static final String STATUS_PENDING   = "Pending";
    private static final String STATUS_PREPARING = "Preparing";
    private static final String STATUS_SERVED    = "Served";
    private static final String STATUS_CANCELLED = "Cancelled";

    // Collection to store Order objects in memory (Phase 2)
    private final ObservableList<Order> ordersList = FXCollections.observableArrayList();

    private final Map<Integer, String> tableDisplayMap = new HashMap<>();
    private final Map<Integer, String> itemNameMap     = new HashMap<>();
    private final Map<Integer, Double> itemPriceMap    = new HashMap<>();
    private final Map<String, Integer> tableKeyMap     = new HashMap<>();
    private final Map<String, Integer> itemKeyMap      = new HashMap<>();

    private DataManager dataManager     = new DataManager();
    private StreamService streamService = new StreamService();

    private Thread refreshThread;
    private volatile boolean running = true;

    @FXML
    public void initialize() {
        setupColumns();
        setupStatusCombo();
        setupSortCombo();
        loadTablesIntoCombo();
        loadMenuIntoCombo();
        loadOrdersFromFile();
        ordersTable.setItems(ordersList);
        listenForSelection();
        startRefreshThread();

        // Lambda expressions for event handling (Phase 2)
        searchOrderButton.setOnAction(e -> handleSearchOrders());
        sortOrderCombo.setOnAction(e -> handleSortOrders());
    }

    private void setupColumns() {
        // Lambda expressions for cell value factories
        colId.setCellValueFactory(cell ->
            new SimpleIntegerProperty(cell.getValue().getId()).asObject());
        colTable.setCellValueFactory(cell ->
            new SimpleStringProperty(tableDisplayMap.getOrDefault(cell.getValue().getTableId(), "Table ?")));
        colItem.setCellValueFactory(cell ->
            new SimpleStringProperty(itemNameMap.getOrDefault(cell.getValue().getItemId(), "Unknown")));
        colQuantity.setCellValueFactory(cell ->
            new SimpleIntegerProperty(cell.getValue().getQuantity()).asObject());
        colPrice.setCellValueFactory(cell -> {
            double price = itemPriceMap.getOrDefault(cell.getValue().getItemId(), 0.0);
            return new SimpleDoubleProperty(price * cell.getValue().getQuantity()).asObject();
        });
        colStatus.setCellValueFactory(cell ->
            new SimpleStringProperty(cell.getValue().getStatus()));
    }

    private void setupStatusCombo() {
        statusCombo.getItems().addAll(STATUS_PENDING, STATUS_PREPARING, STATUS_SERVED, STATUS_CANCELLED);
        statusCombo.setValue(STATUS_PENDING);
    }

    private void setupSortCombo() {
        sortOrderCombo.getItems().addAll("Sort by Quantity", "Sort by Status");
    }

    private void listenForSelection() {
        // Lambda expression to auto-fill form on row selection
        ordersTable.getSelectionModel().selectedItemProperty()
            .addListener((obs, oldVal, newVal) -> {
                if (newVal != null) fillFormFromOrder(newVal);
            });
    }

    // Search using Streams to filter orders by status or table ID (Phase 2)
    private void handleSearchOrders() {
        String tableIdText = tableIdField.getText().trim();
        String status      = statusCombo.getValue();

        boolean hasTableId = !tableIdText.isEmpty();
        boolean hasStatus  = status != null && !status.equals(STATUS_PENDING);

        if (!hasTableId && !hasStatus) {
            AlertHelper.showWarning("Please enter a Table ID or select a status to search.");
            return;
        }

        // Reload data then apply Streams + Lambda filtering
        dataManager.reloadOrders();
        List<Order> results = dataManager.getAllOrders();

        if (hasTableId) {
            int tableId;
            try {
                tableId = Integer.parseInt(tableIdText);
            } catch (NumberFormatException e) {
                AlertHelper.showError("Table ID must be a whole number.");
                return;
            }
            // Stream with Lambda to filter by table ID
            results = streamService.filterByTableId(results, tableId);
        }

        if (hasStatus) {
            // Stream with Lambda to filter by status
            results = streamService.filterByStatus(results, status);
        }

        if (results.isEmpty()) {
            AlertHelper.showWarning("No orders found matching your search.");
            return;
        }

        ordersList.clear();
        ordersList.addAll(results);
        ordersTable.refresh();
    }

    // Sort using Streams to sort orders by quantity or status (Phase 2)
    private void handleSortOrders() {
        String selected = sortOrderCombo.getValue();
        if (selected == null) return;

        dataManager.reloadOrders();
        List<Order> sorted;

        // Use StreamService to sort using Streams + Lambda
        if (selected.equals("Sort by Quantity")) {
            sorted = streamService.sortByQuantity(dataManager.getAllOrders());
        } else {
            sorted = streamService.sortByStatus(dataManager.getAllOrders());
        }

        ordersList.clear();
        ordersList.addAll(sorted);
        ordersTable.refresh();
    }

    private void startRefreshThread() {
        running = true;
        refreshThread = new Thread(() -> {
            while (running) {
                try {
                    Thread.sleep(5000);
                    if (running) {
                        // Lambda inside Platform.runLater for thread-safe UI update
                        Platform.runLater(() -> refreshOrders());
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        });
        refreshThread.setDaemon(true);
        refreshThread.setName("OrdersRefreshThread");
        refreshThread.start();
    }

    private void stopRefreshThread() {
        running = false;
        if (refreshThread != null) refreshThread.interrupt();
    }

    private void refreshOrders() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        loadOrdersFromFile();
        ordersTable.refresh();
        if (selected != null) {
            // Stream with Lambda to re-select same row after refresh
            ordersList.stream()
                .filter(o -> o.getId() == selected.getId())
                .findFirst()
                .ifPresent(o -> ordersTable.getSelectionModel().select(o));
        }
    }

    private void loadTablesIntoCombo() {
        tableCombo.getItems().clear();
        tableDisplayMap.clear();
        tableKeyMap.clear();

        List<String> lines = FileHandler.readLines(TABLES_FILE);
        for (String line : lines) {
            String[] parts = line.split(",");
            if (parts.length < 2) continue;
            try {
                int id     = Integer.parseInt(parts[0].trim());
                int number = Integer.parseInt(parts[1].trim());
                String display = "Table " + number;
                tableDisplayMap.put(id, display);
                tableKeyMap.put(display, id);
                tableCombo.getItems().add(display);
            } catch (NumberFormatException e) {
                System.err.println("Skipping: " + line);
            }
        }
    }

    private void loadMenuIntoCombo() {
        menuCombo.getItems().clear();
        itemNameMap.clear();
        itemPriceMap.clear();
        itemKeyMap.clear();

        // Load data into memory using List (Phase 2)
        List<String> lines = FileHandler.readLines(MENU_FILE);
        for (String line : lines) {
            try {
                MenuItem item  = MenuItem.fromFileString(line);
                String display = item.getName() + " - $" + item.getPrice();
                itemNameMap.put(item.getId(), item.getName());
                itemPriceMap.put(item.getId(), item.getPrice());
                itemKeyMap.put(display, item.getId());
                menuCombo.getItems().add(display);
            } catch (Exception e) {
                System.err.println("Skipping: " + line);
            }
        }
    }

    private void loadOrdersFromFile() {
        ordersList.clear();
        // Load data into List<Order> collection (Phase 2)
        List<String> lines = FileHandler.readLines(ORDERS_FILE);
        for (String line : lines) {
            try {
                ordersList.add(Order.fromFileString(line));
            } catch (Exception e) {
                System.err.println("Skipping: " + line);
            }
        }
    }

    private void saveToFile() {
        List<String> lines = new ArrayList<>();
        for (Order o : ordersList) {
            lines.add(o.toFileString());
        }
        FileHandler.writeLines(ORDERS_FILE, lines);
    }

    @FXML
    private void addOrder() {
        if (!validateForm()) return;

        String tableKey = tableCombo.getValue();
        String menuKey  = menuCombo.getValue();
        int quantity    = Integer.parseInt(quantityField.getText().trim());
        String status   = statusCombo.getValue();

        int tableId = tableKeyMap.get(tableKey);
        int itemId  = itemKeyMap.get(menuKey);
        int newId   = generateNextId();

        ordersList.add(new Order(newId, tableId, itemId, quantity, status));
        saveToFile();
        ordersTable.refresh();
        clearForm();
        AlertHelper.showInfo("Order added successfully.");
    }

    @FXML
    private void updateOrder() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("Please select an order to update.");
            return;
        }
        if (!validateForm()) return;

        String tableKey = tableCombo.getValue();
        String menuKey  = menuCombo.getValue();
        int quantity    = Integer.parseInt(quantityField.getText().trim());
        String status   = statusCombo.getValue();

        for (Order o : ordersList) {
            if (o.getId() == selected.getId()) {
                ordersList.set(ordersList.indexOf(o),
                    new Order(o.getId(), tableKeyMap.get(tableKey),
                              itemKeyMap.get(menuKey), quantity, status));
                break;
            }
        }

        saveToFile();
        ordersTable.refresh();
        clearForm();
        AlertHelper.showInfo("Order updated successfully.");
    }

    @FXML
    private void deleteOrder() {
        Order selected = ordersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            AlertHelper.showWarning("Please select an order to delete.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setHeaderText(null);
        confirm.setContentText("Are you sure you want to delete Order #" + selected.getId() + "?");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;

        ordersList.remove(selected);
        saveToFile();
        clearForm();
        AlertHelper.showInfo("Order deleted successfully.");
    }

    // Stream with Lambda to calculate bill for selected table
    @FXML
    private void calculateBill() {
        String tableKey = tableCombo.getValue();
        if (tableKey == null) {
            AlertHelper.showWarning("Please select a table first.");
            return;
        }

        int tableId = tableKeyMap.get(tableKey);

        // Use Stream + Lambda to sum total price of non-cancelled orders
        double total = ordersList.stream()
            .filter(o -> o.getTableId() == tableId && !o.getStatus().equals(STATUS_CANCELLED))
            .mapToDouble(o -> itemPriceMap.getOrDefault(o.getItemId(), 0.0) * o.getQuantity())
            .sum();

        billLabel.setText(String.format("Bill: $%.2f", total));
    }

    @FXML
    private void clearForm() {
        tableCombo.setValue(null);
        menuCombo.setValue(null);
        quantityField.clear();
        statusCombo.setValue(STATUS_PENDING);
        billLabel.setText("Bill: $0.00");
        tableIdField.clear();
        ordersTable.getSelectionModel().clearSelection();
        loadOrdersFromFile();
        ordersTable.refresh();
    }

    @FXML
    private void goDashboard() { stopRefreshThread(); navigateTo("/fxml/Dashboard.fxml"); }

    @FXML
    private void goTables() { stopRefreshThread(); navigateTo("/fxml/Tables.fxml"); }

    @FXML
    private void goMenu() { stopRefreshThread(); navigateTo("/fxml/Menu.fxml"); }

    private void navigateTo(String fxmlPath) {
        try {
            Parent root = FXMLLoader.load(getClass().getResource(fxmlPath));
            Stage stage = (Stage) ordersTable.getScene().getWindow();
            stage.setScene(new Scene(root, 950, 620));
        } catch (Exception e) {
            e.printStackTrace();
            AlertHelper.showError("Failed to load page.");
        }
    }

    private boolean validateForm() {
        if (tableCombo.getValue() == null || menuCombo.getValue() == null
                || quantityField.getText().trim().isEmpty()) {
            AlertHelper.showWarning("Please fill in all fields.");
            return false;
        }
        try {
            int q = Integer.parseInt(quantityField.getText().trim());
            if (q <= 0) { AlertHelper.showError("Quantity must be greater than zero."); return false; }
        } catch (NumberFormatException e) {
            AlertHelper.showError("Quantity must be a whole number.");
            return false;
        }
        return true;
    }

    // Stream with Lambda to generate next ID
    private int generateNextId() {
        return ordersList.stream().mapToInt(Order::getId).max().orElse(0) + 1;
    }

    private void fillFormFromOrder(Order order) {
        String tableDisplay = tableDisplayMap.getOrDefault(order.getTableId(), null);
        if (tableDisplay != null) tableCombo.setValue(tableDisplay);

        String itemName = itemNameMap.getOrDefault(order.getItemId(), null);
        if (itemName != null) {
            double price = itemPriceMap.getOrDefault(order.getItemId(), 0.0);
            menuCombo.setValue(itemName + " - $" + price);
        }

        quantityField.setText(String.valueOf(order.getQuantity()));
        statusCombo.setValue(order.getStatus());
        if (tableDisplay != null) calculateBill();
    }
}
