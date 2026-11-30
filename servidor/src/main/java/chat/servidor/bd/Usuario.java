package chat.servidor.bd;

import java.time.LocalDateTime;

/** Una fila de la tabla usuarios. */
public record Usuario(
        String usuario,
        String contrasenaHash,
        String preguntaSeguridad,
        String respuestaHash,
        int intentosFallidos,
        boolean bloqueado,
        LocalDateTime fechaBloqueo,
        LocalDateTime creadoEn,
        LocalDateTime ultimaConexion) {
}
