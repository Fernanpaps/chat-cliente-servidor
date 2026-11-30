package chat.servidor.bd;

import java.time.LocalDateTime;

/** Un mensaje guardado en la BD (de amigos o de grupo). */
public record MensajeGuardado(long id, String remitente, String destino, String texto, LocalDateTime fecha) {
}
