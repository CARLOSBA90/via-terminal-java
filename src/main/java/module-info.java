module com.viaterminaldaemon {
    requires javafx.controls;
    requires javafx.fxml;
    requires com.fasterxml.jackson.databind;

    // Abrimos el paquete base a FXML
    opens com.viaterminaldaemon to javafx.fxml;

    // Abrimos modelos a Jackson (reflexión para mapeo JSON ↔ Records)
    opens com.viaterminaldaemon.model to com.fasterxml.jackson.databind;

    // Abrimos controller a FXML (inyección @FXML — L-004)
    opens com.viaterminaldaemon.controller to javafx.fxml;

    // Abrimos servicio a Jackson (escritura del JSON por defecto)
    opens com.viaterminaldaemon.service to com.fasterxml.jackson.databind;

    exports com.viaterminaldaemon;
    exports com.viaterminaldaemon.model;
    exports com.viaterminaldaemon.service;
    exports com.viaterminaldaemon.exception;
}
