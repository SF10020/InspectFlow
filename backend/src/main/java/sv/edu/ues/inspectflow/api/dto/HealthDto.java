package sv.edu.ues.inspectflow.api.dto;

public record HealthDto(String status, String database, long serverTime, String version) {
}
