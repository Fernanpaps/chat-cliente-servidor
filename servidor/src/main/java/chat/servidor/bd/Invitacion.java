package chat.servidor.bd;

import java.time.LocalDateTime;

/** Una invitacion de amistad (fila de invitaciones_amistad). */
public record Invitacion(int id, String remitente, String destinatario, String estado, LocalDateTime fecha) {

    public boolean pendiente() {
        return "PENDIENTE".equals(estado);
    }
}
