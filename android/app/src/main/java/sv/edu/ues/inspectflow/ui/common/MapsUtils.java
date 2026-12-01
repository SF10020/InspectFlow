package sv.edu.ues.inspectflow.ui.common;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import sv.edu.ues.inspectflow.BuildConfig;

/**
 * Integración con Google Maps.
 *
 * <p>El mapa integrado (Maps SDK for Android) solo se muestra si hay una API key configurada
 * ({@code MAPS_API_KEY} en local.properties). "Cómo llegar" abre la app de Google Maps con un
 * enlace universal y no consume ninguna API.</p>
 */
public final class MapsUtils {

    private static final String MAPS_PACKAGE = "com.google.android.apps.maps";

    private MapsUtils() {
    }

    /** true si la app se compiló con una API key de Google Maps. */
    public static boolean isMapEnabled() {
        return BuildConfig.MAPS_ENABLED;
    }

    /**
     * Abre el enlace en la app de Google Maps (o en el navegador si no está instalada).
     *
     * @return false si no hay ninguna app que pueda abrirlo.
     */
    public static boolean open(Context context, String url) {
        if (url == null) {
            return false;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.setPackage(MAPS_PACKAGE);
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException noMapsApp) {
            intent.setPackage(null);
            try {
                context.startActivity(intent);
                return true;
            } catch (ActivityNotFoundException e) {
                return false;
            }
        }
    }
}
