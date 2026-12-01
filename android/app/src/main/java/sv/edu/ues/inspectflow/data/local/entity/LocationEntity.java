package sv.edu.ues.inspectflow.data.local.entity;

import androidx.room.Entity;

@Entity(tableName = "locations")
public class LocationEntity extends SyncableEntity {
    public String name;
    public String address;
    public String description;
    /** Punto de referencia para llegar (p. ej. "Frente al parque central"). */
    public String reference;
    /** Coordenadas del marcador en el mapa (null si no se ha marcado). */
    public Double latitude;
    public Double longitude;
}
