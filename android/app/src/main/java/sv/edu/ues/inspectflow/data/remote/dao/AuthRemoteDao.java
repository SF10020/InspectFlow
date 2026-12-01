package sv.edu.ues.inspectflow.data.remote.dao;

import sv.edu.ues.inspectflow.data.remote.RemoteException;
import sv.edu.ues.inspectflow.data.remote.dto.AuthResponseDto;
import sv.edu.ues.inspectflow.data.remote.dto.HealthDto;
import sv.edu.ues.inspectflow.data.remote.dto.UpdateProfileRequestDto;
import sv.edu.ues.inspectflow.data.remote.dto.UserDto;

/**
 * Patrón DAO - operaciones remotas de autenticación y perfil.
 * Implementaciones: {@code firestore.AuthFirebaseDao} (Firebase Authentication + Firestore) y
 * {@code rest.AuthRestDao} (API REST con JWT).
 */
public interface AuthRemoteDao {

    AuthResponseDto login(String email, String password) throws RemoteException;

    AuthResponseDto register(String fullName, String email, String password) throws RemoteException;

    UserDto me() throws RemoteException;

    AuthResponseDto updateProfile(UpdateProfileRequestDto request) throws RemoteException;

    HealthDto health() throws RemoteException;

    /**
     * Envía un correo para restablecer la contraseña (Firebase Authentication).
     * La API REST no lo soporta: el restablecimiento lo hace un administrador.
     */
    default void sendPasswordReset(String email) throws RemoteException {
        throw new RemoteException(RemoteException.Kind.VALIDATION, 501,
                "El restablecimiento de contraseña lo realiza el administrador del sistema.");
    }

    /** Cierra la sesión remota (Firebase). La API REST no guarda sesión en el servidor. */
    default void logout() {
    }
}
