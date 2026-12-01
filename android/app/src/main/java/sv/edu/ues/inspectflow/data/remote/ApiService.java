package sv.edu.ues.inspectflow.data.remote;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;
import sv.edu.ues.inspectflow.data.remote.dto.AuthResponseDto;
import sv.edu.ues.inspectflow.data.remote.dto.CategoryDto;
import sv.edu.ues.inspectflow.data.remote.dto.HealthDto;
import sv.edu.ues.inspectflow.data.remote.dto.IncidentDto;
import sv.edu.ues.inspectflow.data.remote.dto.InspectionDto;
import sv.edu.ues.inspectflow.data.remote.dto.LocationDto;
import sv.edu.ues.inspectflow.data.remote.dto.LoginRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.RegisterRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.TemplateDto;
import sv.edu.ues.inspectflow.data.remote.dto.UpdateProfileRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;

/** Contrato Retrofit de la API REST de InspectFlow. */
public interface ApiService {

    // ---- Salud ----
    @GET("api/health")
    Call<HealthDto> health();

    // ---- Autenticación / usuarios ----
    @POST("api/auth/login")
    Call<AuthResponseDto> login(@Body LoginRequestDto body);

    @POST("api/auth/register")
    Call<AuthResponseDto> register(@Body RegisterRequestDto body);

    @GET("api/auth/me")
    Call<UserDto> me();

    @PUT("api/users/me")
    Call<AuthResponseDto> updateMe(@Body UpdateProfileRequestDto body);

    @GET("api/users")
    Call<List<UserDto>> users(@Query("since") Long since);

    // ---- Categorías ----
    @GET("api/categories")
    Call<List<CategoryDto>> categories(@Query("since") Long since);

    @PUT("api/categories/{id}")
    Call<CategoryDto> putCategory(@Path("id") String id, @Body CategoryDto body);

    @DELETE("api/categories/{id}")
    Call<CategoryDto> deleteCategory(@Path("id") String id);

    // ---- Ubicaciones ----
    @GET("api/locations")
    Call<List<LocationDto>> locations(@Query("since") Long since);

    @PUT("api/locations/{id}")
    Call<LocationDto> putLocation(@Path("id") String id, @Body LocationDto body);

    @DELETE("api/locations/{id}")
    Call<LocationDto> deleteLocation(@Path("id") String id);

    // ---- Plantillas (incluyen sus preguntas) ----
    @GET("api/templates")
    Call<List<TemplateDto>> templates(@Query("since") Long since);

    @PUT("api/templates/{id}")
    Call<TemplateDto> putTemplate(@Path("id") String id, @Body TemplateDto body);

    @DELETE("api/templates/{id}")
    Call<TemplateDto> deleteTemplate(@Path("id") String id);

    // ---- Inspecciones (incluyen respuestas y observaciones) ----
    @GET("api/inspections")
    Call<List<InspectionDto>> inspections(@Query("since") Long since);

    @PUT("api/inspections/{id}")
    Call<InspectionDto> putInspection(@Path("id") String id, @Body InspectionDto body);

    @DELETE("api/inspections/{id}")
    Call<InspectionDto> deleteInspection(@Path("id") String id);

    // ---- Incidencias ----
    @GET("api/incidents")
    Call<List<IncidentDto>> incidents(@Query("since") Long since);

    @PUT("api/incidents/{id}")
    Call<IncidentDto> putIncident(@Path("id") String id, @Body IncidentDto body);

    @DELETE("api/incidents/{id}")
    Call<IncidentDto> deleteIncident(@Path("id") String id);
}
