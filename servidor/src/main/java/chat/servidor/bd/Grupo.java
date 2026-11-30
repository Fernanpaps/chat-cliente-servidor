package chat.servidor.bd;

import java.time.LocalDateTime;

/** Una fila de la tabla grupos. */
public record Grupo(int id, String nombre, String dueno, LocalDateTime creadoEn) {
}
