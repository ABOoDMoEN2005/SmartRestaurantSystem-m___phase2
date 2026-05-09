/*
 * Name: Mohammed Hammouda
 * ID: 120230487
 */
package smartrestaurantsystem;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import utils.DataManager;

public class Main extends Application {

    public static DataManager dataManager;

    @Override
    public void start(Stage primaryStage) throws Exception {
        dataManager = new DataManager();

        Parent root = FXMLLoader.load(getClass().getResource("/fxml/login.fxml"));
        primaryStage.setTitle("Smart Restaurant System");
        primaryStage.setScene(new Scene(root, 500, 450));
        primaryStage.setResizable(false);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
