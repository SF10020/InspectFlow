package sv.edu.ues.inspectflow;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.data.sync.SyncScheduler;

public class InspectFlowApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ServiceLocator locator = ServiceLocator.get(this);
        // Tema claro / oscuro elegido por el usuario (por defecto, el del sistema).
        AppCompatDelegate.setDefaultNightMode(locator.session().getNightMode());
        if (locator.session().isLoggedIn()) {
            SyncScheduler.schedulePeriodic(this);
        }
    }
}
