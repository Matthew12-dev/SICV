module com.demo.VulnTrack {
    requires java.sql;
    requires java.net.http;
    requires com.google.gson;
    requires com.microsoft.sqlserver.jdbc;
    requires javafx.controls;
    requires javafx.fxml;

    opens com.demo.VulnTrack to javafx.fxml;
    exports com.demo.VulnTrack;
    exports com.demo.VulnTrack.config;
    exports com.demo.VulnTrack.repository;
    exports com.demo.VulnTrack.service;
}
