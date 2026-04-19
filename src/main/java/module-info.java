module com.viaterminaldaemon {
    requires javafx.controls;
    requires javafx.fxml;
    requires com.fasterxml.jackson.databind;

    // Abrimos el paquete base a FXML
    opens com.viaterminaldaemon to javafx.fxml;
    
    // Abrimos controladores a FXML (para inyecciones @FXML)
    // opens com.viaterminaldaemon.controller to javafx.fxml;
    
    // Abrimos modelos a Jackson (para mapeo JSON)
    // opens com.viaterminaldaemon.model to com.fasterxml.jackson.databind;

    exports com.viaterminaldaemon;
}
