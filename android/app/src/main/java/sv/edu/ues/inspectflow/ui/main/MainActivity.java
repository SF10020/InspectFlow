package sv.edu.ues.inspectflow.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import sv.edu.ues.inspectflow.R;
import sv.edu.ues.inspectflow.data.session.SessionManager;
import sv.edu.ues.inspectflow.data.sync.SyncScheduler;
import sv.edu.ues.inspectflow.databinding.ActivityMainBinding;
import sv.edu.ues.inspectflow.di.ServiceLocator;
import sv.edu.ues.inspectflow.ui.auth.AuthActivity;

/** Contenedor principal: navegación inferior (Inicio, Inspecciones, Sincronizar, Perfil). */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private SessionManager session;
    private boolean online = true;
    private boolean offlineMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ServiceLocator locator = ServiceLocator.get();
        session = locator.session();
        if (!session.isLoggedIn()) {
            openAuth(this);
            finish();
            return;
        }
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.mainNavHost);
        if (host == null) {
            return;
        }
        NavController navController = host.getNavController();
        NavigationUI.setupWithNavController(binding.bottomNav, navController);
        // Tocar de nuevo una pestaña regresa a su pantalla raíz.
        binding.bottomNav.setOnItemReselectedListener(item -> navController.popBackStack(item.getItemId(), false));

        locator.network().online().observe(this, value -> {
            online = value == null || value;
            updateConnectivityBanner();
        });
        session.offlineMode().observe(this, value -> {
            offlineMode = value != null && value;
            updateConnectivityBanner();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (session != null && session.isLoggedIn()) {
            SyncScheduler.requestSync(this);
        }
    }

    private void updateConnectivityBanner() {
        if (offlineMode) {
            binding.bannerConnectivity.setText(R.string.banner_offline_mode);
            binding.bannerConnectivity.setVisibility(View.VISIBLE);
        } else if (!online) {
            binding.bannerConnectivity.setText(R.string.banner_offline);
            binding.bannerConnectivity.setVisibility(View.VISIBLE);
        } else {
            binding.bannerConnectivity.setVisibility(View.GONE);
        }
    }

    /** Selecciona una pestaña de la barra inferior (p. ej. "Ver todas" en el Dashboard). */
    public void selectTab(int destinationId) {
        binding.bottomNav.setSelectedItemId(destinationId);
    }

    /** Abre la pantalla de acceso limpiando la pila de actividades. */
    public static void openAuth(android.app.Activity from) {
        Intent intent = new Intent(from, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        from.startActivity(intent);
    }
}
