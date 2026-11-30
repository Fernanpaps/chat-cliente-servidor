package chat.servidor.bd;

import java.time.LocalDateTime;

/** Una invitacion a un grupo (fila de invitaciones_grupo, con el nombre del grupo). */
public record InvitacionGrupo(int id, int grupoId, String nombreGrupo, String invitado, String invitadoPor,
        String estado, LocalDateTime fecha) {

    public boolean pendiente() {
        return "PENDIENTE".equals(estado);
    }
}
