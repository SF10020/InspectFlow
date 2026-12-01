package sv.edu.ues.inspectflow.ui.catalogs;

import java.util.Objects;

/** Elemento genérico para mostrar ubicaciones, categorías o plantillas en una lista. */
public class CatalogItem {
    public final String id;
    public final String title;
    public final String subtitle;
    public final boolean pendingSync;
    public final String color;

    public CatalogItem(String id, String title, String subtitle, boolean pendingSync, String color) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.pendingSync = pendingSync;
        this.color = color;
    }

    boolean sameContent(CatalogItem o) {
        return Objects.equals(title, o.title) && Objects.equals(subtitle, o.subtitle)
                && pendingSync == o.pendingSync && Objects.equals(color, o.color);
    }
}
