package sv.edu.ues.inspectflow.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Locale;

/** Punto en el mapa de las ubicaciones y enlace "Cómo llegar" (Google Maps). */
public class GeoLocationTest {

    @Test
    public void sinPuntoEsValido() {
        assertTrue(GeoLocation.isValid(null, null));
        assertFalse(GeoLocation.hasPoint(null, null));
    }

    @Test
    public void unaSolaCoordenadaNoEsValida() {
        assertFalse(GeoLocation.isValid(13.7, null));
        assertFalse(GeoLocation.isValid(null, -89.2));
    }

    @Test
    public void coordenadasFueraDeRango() {
        assertFalse(GeoLocation.isValid(90.5, 0.0));
        assertFalse(GeoLocation.isValid(-90.5, 0.0));
        assertFalse(GeoLocation.isValid(0.0, 180.5));
        assertFalse(GeoLocation.isValid(Double.NaN, 0.0));
        assertTrue(GeoLocation.isValid(13.6929, -89.2182));
    }

    @Test
    public void rutaUsaPuntoDecimalSinImportarElIdioma() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("es", "SV"));
            assertEquals("https://www.google.com/maps/dir/?api=1&destination=13.692900,-89.218200",
                    GeoLocation.directionsUrl(13.6929, -89.2182, "ignorada si hay punto"));
            assertEquals("13.69290, -89.21820", GeoLocation.format(13.6929, -89.2182));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void sinPuntoSeBuscaPorDireccion() {
        assertEquals("https://www.google.com/maps/search/?api=1&query=Av.+Roosevelt+%231%2C+San+Salvador",
                GeoLocation.directionsUrl(null, null, "Av. Roosevelt #1, San Salvador"));
    }

    @Test
    public void sinPuntoNiDireccionNoHayEnlace() {
        assertNull(GeoLocation.directionsUrl(null, null, null));
        assertNull(GeoLocation.directionsUrl(null, null, "   "));
    }
}
