package sv.edu.ues.inspectflow.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integración de la API (H2 en modo PostgreSQL + migraciones Flyway reales).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    private static final String ELECTRICAL_TEMPLATE = "b0000000-0000-0000-0000-000000000001";
    private static final String NORTH_BUILDING = "a0000000-0000-0000-0000-000000000001";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        register("Ana Pérez", "ana@test.local", "Secreta123");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@test.local\",\"password\":\"incorrecta\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerValidatesFields() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"email\":\"no-es-correo\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void catalogsAreSeededAndOnlyAdminCanEditThem() throws Exception {
        String inspector = register("Pablo Martínez", "pablo@test.local", "Secreta123");
        mvc.perform(get("/api/templates").header("Authorization", bearer(inspector)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));

        String categoryId = UUID.randomUUID().toString();
        String body = "{\"name\":\"Ambiental\",\"color\":\"#16A34A\",\"version\":0,\"clientUpdatedAt\":1}";
        mvc.perform(put("/api/categories/" + categoryId).header("Authorization", bearer(inspector))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        String admin = login("admin@test.local", "AdminPrueba123");
        mvc.perform(put("/api/categories/" + categoryId).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void inspectionLifecycleWithIdempotencyAndConflicts() throws Exception {
        String admin = login("admin@test.local", "AdminPrueba123");
        String token = register("Sofía Guerrero", "sofia@test.local", "Secreta123");
        String userId = me(token).get("id").asText();
        String inspectionId = UUID.randomUUID().toString();

        // 1) El ADMIN crea y asigna (PUT idempotente con UUID del cliente)
        Map<String, Object> dto = inspection(userId, 0, 1_000L, "PENDIENTE", List.of());
        JsonNode created = send(admin, inspectionId, dto, 201);
        assertThat(created.get("version").asLong()).isEqualTo(1);
        assertThat(created.get("status").asText()).isEqualTo("PENDIENTE");

        // 2) Reintento del mismo envío (p. ej. se perdió la respuesta): no duplica, devuelve la copia del servidor
        JsonNode retry = send(admin, inspectionId, dto, 409);
        assertThat(retry.get("current").get("id").asText()).isEqualTo(inspectionId);

        // 3) El inspector asignado responde -> pasa a EN_PROGRESO y calcula progreso (1 de 12 puntos)
        JsonNode template = templateQuestions(token);
        assertThat(template.size()).isEqualTo(12);
        List<Map<String, Object>> answers = new ArrayList<>();
        answers.add(answer(template.get(0).get("id").asText(), "CUMPLE"));
        JsonNode progress = send(token, inspectionId,
                inspection(userId, 1, 2_000L, "PENDIENTE", answers), 200);
        assertThat(progress.get("status").asText()).isEqualTo("EN_PROGRESO");
        assertThat(progress.get("progress").asInt()).isEqualTo(8);

        // 4) No se puede completar con puntos obligatorios pendientes
        send(token, inspectionId, inspection(userId, 2, 3_000L, "COMPLETADA", answers), 422);

        // 5) Completar con todas las respuestas (11 cumplen, 1 no cumple)
        for (int i = 1; i < template.size(); i++) {
            answers.add(answer(template.get(i).get("id").asText(), i == 1 ? "NO_CUMPLE" : "CUMPLE"));
        }
        JsonNode completed = send(token, inspectionId,
                inspection(userId, 2, 4_000L, "COMPLETADA", answers), 200);
        assertThat(completed.get("status").asText()).isEqualTo("COMPLETADA");
        assertThat(completed.get("progress").asInt()).isEqualTo(100);
        assertThat(completed.get("compliance").asInt()).isEqualTo(92);
        assertThat(completed.get("completedAt").isNull()).isFalse();

        // 6) Un dispositivo con una copia vieja intenta modificarla: gana el servidor (completada = inmutable)
        JsonNode conflict = send(token, inspectionId,
                inspection(userId, 1, 9_000L, "EN_PROGRESO", answers.subList(0, 1)), 409);
        assertThat(conflict.get("current").get("status").asText()).isEqualTo("COMPLETADA");

        // 7) Registro de incidencia asociada a un punto de control
        String incidentId = UUID.randomUUID().toString();
        Map<String, Object> incident = new LinkedHashMap<>();
        incident.put("inspectionId", inspectionId);
        incident.put("questionId", template.get(1).get("id").asText());
        incident.put("description", "Cableado de emergencia con aislamiento dañado");
        incident.put("priority", "ALTA");
        incident.put("version", 0);
        incident.put("clientUpdatedAt", 5_000L);
        MvcResult res = mvc.perform(put("/api/incidents/" + incidentId).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(incident)))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(json.readTree(res.getResponse().getContentAsString()).get("status").asText()).isEqualTo("ABIERTA");

        // 8) Sincronización incremental: la lista con "since" incluye los cambios
        mvc.perform(get("/api/inspections?since=1").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(inspectionId));
    }

    @Test
    void otherInspectorCannotReadForeignInspection() throws Exception {
        String admin = login("admin@test.local", "AdminPrueba123");
        String owner = register("Carlos Mendoza", "carlos@test.local", "Secreta123");
        String ownerId = me(owner).get("id").asText();
        String id = UUID.randomUUID().toString();
        send(admin, id, inspection(ownerId, 0, 1L, "PENDIENTE", List.of()), 201);

        // Caso 8: otro inspector no puede leerla ni por id ni en la lista
        String intruder = register("Miguel Ángel", "miguel@test.local", "Secreta123");
        mvc.perform(get("/api/inspections/" + id).header("Authorization", bearer(intruder)))
                .andExpect(status().isForbidden());
        MvcResult list = mvc.perform(get("/api/inspections").header("Authorization", bearer(intruder)))
                .andExpect(status().isOk()).andReturn();
        assertThat(list.getResponse().getContentAsString()).doesNotContain(id);
        // ...ni modificarla
        send(intruder, id, inspection(ownerId, 1, 2L, "PENDIENTE", List.of()), 403);
    }

    @Test
    void onlyAdminCreatesAndOnlyInspectorsReceive() throws Exception {
        String inspector = register("Laura Díaz", "laura@test.local", "Secreta123");
        String inspectorId = me(inspector).get("id").asText();
        // El inspector no puede crear inspecciones (ni para sí ni para otros)
        send(inspector, UUID.randomUUID().toString(),
                inspection(inspectorId, 0, 1L, "PENDIENTE", List.of()), 403);

        // Caso 4: el ADMIN no puede asignarse ni asignar a otro ADMIN
        String admin = login("admin@test.local", "AdminPrueba123");
        String adminId = me(admin).get("id").asText();
        send(admin, UUID.randomUUID().toString(), inspection(adminId, 0, 1L, "PENDIENTE", List.of()), 422);
    }

    @Test
    void planningWindowIsEnforcedByServerClock() throws Exception {
        String admin = login("admin@test.local", "AdminPrueba123");
        String inspectorId = me(register("Rosa Campos", "rosa@test.local", "Secreta123")).get("id").asText();
        // Caso 5: fuera de la ventana (hoy + 10 días) se rechaza
        Map<String, Object> late = inspection(inspectorId, 0, 1L, "PENDIENTE", List.of());
        late.put("scheduledAt", localDay(10));
        send(admin, UUID.randomUUID().toString(), late, 422);
        // Hoy + 8 días es el último día permitido
        Map<String, Object> limit = inspection(inspectorId, 0, 1L, "PENDIENTE", List.of());
        limit.put("scheduledAt", localDay(8));
        send(admin, UUID.randomUUID().toString(), limit, 201);
    }

    @Test
    void maxFiveInspectionsPerInspectorPerDay() throws Exception {
        String admin = login("admin@test.local", "AdminPrueba123");
        String inspectorId = me(register("Jorge Ruiz", "jorge@test.local", "Secreta123")).get("id").asText();
        long target = localDay(3);
        // Casos 1 y 2: hasta 5 en la misma fecha; la sexta se rechaza
        for (int i = 0; i < 5; i++) {
            Map<String, Object> dto = inspection(inspectorId, 0, 1L, "PENDIENTE", List.of());
            dto.put("scheduledAt", target + i * 60_000L);
            send(admin, UUID.randomUUID().toString(), dto, 201);
        }
        Map<String, Object> sixth = inspection(inspectorId, 0, 1L, "PENDIENTE", List.of());
        sixth.put("scheduledAt", target + 10 * 60_000L);
        send(admin, UUID.randomUUID().toString(), sixth, 422);
        // Caso 3: otra fecha sí se permite
        Map<String, Object> nextDay = inspection(inspectorId, 0, 1L, "PENDIENTE", List.of());
        nextDay.put("scheduledAt", localDay(4));
        send(admin, UUID.randomUUID().toString(), nextDay, 201);
    }

    // ------------------------------------------------------------------ utilidades

    private Map<String, Object> inspection(String userId, long version, long clientUpdatedAt, String status,
                                           List<Map<String, Object>> answers) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", "Inspección Eléctrica — Edificio Norte");
        m.put("templateId", ELECTRICAL_TEMPLATE);
        m.put("locationId", NORTH_BUILDING);
        m.put("assignedToId", userId);
        // Mañana: dentro de la ventana de planificación de 8 días
        m.put("scheduledAt", localDay(1));
        m.put("status", status);
        m.put("version", version);
        m.put("clientUpdatedAt", clientUpdatedAt);
        m.put("answers", answers);
        return m;
    }

    private Map<String, Object> answer(String questionId, String result) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", UUID.randomUUID().toString());
        m.put("questionId", questionId);
        m.put("result", result);
        m.put("answeredAt", 1_000L);
        return m;
    }

    private JsonNode send(String token, String id, Map<String, Object> body, int expected) throws Exception {
        MvcResult res = mvc.perform(put("/api/inspections/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().is(expected))
                .andReturn();
        return json.readTree(res.getResponse().getContentAsString());
    }

    private JsonNode templateQuestions(String token) throws Exception {
        MvcResult res = mvc.perform(get("/api/templates/" + ELECTRICAL_TEMPLATE + "/questions")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(res.getResponse().getContentAsString());
    }

    private String register(String name, String email, String password) throws Exception {
        String body = json.writeValueAsString(Map.of("fullName", name, "email", email, "password", password));
        MvcResult res = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private String login(String email, String password) throws Exception {
        String body = json.writeValueAsString(Map.of("email", email, "password", password));
        MvcResult res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private JsonNode me(String token) throws Exception {
        MvcResult res = mvc.perform(get("/api/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(res.getResponse().getContentAsString());
    }

    /** Hoy + n días a las 10:00 en la zona horaria de la operación. */
    private static long localDay(int plusDays) {
        ZoneId zone = ZoneId.of("America/El_Salvador");
        return LocalDate.now(zone).plusDays(plusDays).atTime(10, 0).atZone(zone).toInstant().toEpochMilli();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
