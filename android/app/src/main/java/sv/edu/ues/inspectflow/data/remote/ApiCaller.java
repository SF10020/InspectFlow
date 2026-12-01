package sv.edu.ues.inspectflow.data.remote;

import com.google.gson.Gson;

import java.io.IOException;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;
import sv.edu.ues.inspectflow.data.remote.dto.ApiErrorDto;

/** Ejecuta llamadas Retrofit de forma síncrona y traduce errores HTTP a {@link RemoteException}. */
public final class ApiCaller {

    private final Gson gson;

    public ApiCaller(Gson gson) {
        this.gson = gson;
    }

    public <T> T execute(Call<T> call) throws RemoteException {
        try {
            Response<T> response = call.execute();
            if (response.isSuccessful()) {
                T body = response.body();
                if (body == null) {
                    throw new RemoteException(RemoteException.Kind.SERVER, response.code(), "Respuesta vacía del servidor");
                }
                return body;
            }
            throw toException(response, parseError(response));
        } catch (IOException e) {
            throw new RemoteException(RemoteException.Kind.NETWORK, "No se pudo conectar con el servidor", e);
        }
    }

    /** Igual que {@link #execute} pero interpreta el 409 como conflicto resuelto por el servidor. */
    public <T> RemoteWriteResult<T> executeWrite(Call<T> call, Class<T> type) throws RemoteException {
        try {
            Response<T> response = call.execute();
            if (response.isSuccessful() && response.body() != null) {
                return RemoteWriteResult.applied(response.body());
            }
            ApiErrorDto error = parseError(response);
            if (response.code() == 409 && error != null && error.current != null && !error.current.isJsonNull()) {
                T serverCopy = gson.fromJson(error.current, type);
                return RemoteWriteResult.conflict(serverCopy, error.message);
            }
            throw toException(response, error);
        } catch (IOException e) {
            throw new RemoteException(RemoteException.Kind.NETWORK, "No se pudo conectar con el servidor", e);
        }
    }

    private ApiErrorDto parseError(Response<?> response) {
        ResponseBody body = response.errorBody();
        if (body == null) {
            return null;
        }
        try {
            return gson.fromJson(body.charStream(), ApiErrorDto.class);
        } catch (RuntimeException e) {
            return null;
        } finally {
            body.close();
        }
    }

    private RemoteException toException(Response<?> response, ApiErrorDto error) {
        int code = response.code();
        String message = error != null && error.message != null ? error.message : defaultMessage(code);
        RemoteException.Kind kind;
        if (code == 401) {
            kind = RemoteException.Kind.UNAUTHORIZED;
        } else if (code == 403) {
            kind = RemoteException.Kind.FORBIDDEN;
        } else if (code == 404) {
            kind = RemoteException.Kind.NOT_FOUND;
        } else if (code == 400 || code == 409 || code == 422) {
            kind = RemoteException.Kind.VALIDATION;
        } else {
            kind = RemoteException.Kind.SERVER;
        }
        return new RemoteException(kind, code, message);
    }

    private static String defaultMessage(int code) {
        if (code == 401) {
            return "Tu sesión expiró. Inicia sesión nuevamente.";
        }
        if (code == 403) {
            return "No tienes permisos para esta operación";
        }
        if (code >= 500) {
            return "El servidor no está disponible en este momento";
        }
        return "Solicitud rechazada por el servidor (" + code + ")";
    }
}
