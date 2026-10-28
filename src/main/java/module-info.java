module com.demo.demotest {
    requires java.sql;
    requires com.microsoft.sqlserver.jdbc;
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires com.dlsc.formsfx;

    opens com.demo.demotest to javafx.fxml;
    exports com.demo.demotest;
}
