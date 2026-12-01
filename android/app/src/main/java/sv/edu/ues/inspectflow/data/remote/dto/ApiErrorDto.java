package sv.edu.ues.inspectflow.data.remote.dto;

import com.google.gson.JsonElement;

import java.util.Map;

/** Formato de error de la API. En un 409, "current" trae la versión vigente del servidor. */
public class ApiErrorDto {
    public Long timestamp;
    public Integer status;
    public String error;
    public String message;
    public String path;
    public Map<String, String> fieldErrors;
    public JsonElement current;
}
