package chat.servidor.bd;

import java.time.LocalDateTime;

/**
 * Un mensaje guardado en la BD (de amigos o de grupo).
 *
 * @param invitacionGrupo  si es un mensaje de amigos que lleva una invitacion a
 *                         un grupo, el id de esa invitacion; si no, null
 * @param estadoInvitacion PENDIENTE, ACEPTADA o RECHAZADA; null si no hay
 *                         invitacion o el grupo ya no existe
 */
public record MensajeGuardado(long id, String remitente, String destino, String texto, LocalDateTime fecha,
        Integer invitacionGrupo, String estadoInvitacion) {

    public MensajeGuardado(long id, String remitente, String destino, String texto, LocalDateTime fecha) {
        this(id, remitente, destino, texto, fecha, null, null);
    }
}
