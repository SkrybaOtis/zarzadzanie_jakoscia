/** FRONTEND module: JavaFX windows on top of the backend. */
module com.example.servicedesk.frontend {
        requires javafx.controls;
        requires com.example.servicedesk.backend;

        // JavaFX must be able to create ServiceDeskApp -> export the package with it.
        // No "opens ... to javafx.base": we do not use PropertyValueFactory (reflection).
        exports com.example.frontend;
}
