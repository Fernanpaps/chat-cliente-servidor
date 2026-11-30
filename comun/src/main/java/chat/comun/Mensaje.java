package chat.comun;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Unidad que viaja entre cliente y servidor por el socket
 * (con ObjectOutputStream / ObjectInputStream).
 *
 * TODO PROPUESTA: los integrantes 1 (servidor) y 2 (cliente) acuerdan el
 * formato final. Si cambian algo aqui, avisen a todo el equipo porque
 * todos los modulos dependen de esta clase.
 */
public class Mensaje implements Serializable {

    private static final long serialVersionUID = 1L;

    private final TipoMensaje tipo;
    private String remitente;
    private String destinatario;
    private final Map<String, String> datos = new HashMap<>();
    private LocalDateTime fecha = LocalDateTime.now();
    private final List<Mensaje> mensajes = new ArrayList<>();

    public Mensaje(TipoMensaje tipo) {
        this.tipo = tipo;
    }

    public TipoMensaje getTipo() {
        return tipo;
    }

    public String getRemitente() {
        return remitente;
    }

    public Mensaje setRemitente(String remitente) {
        this.remitente = remitente;
        return this;
    }

    public String getDestinatario() {
        return destinatario;
    }

    public Mensaje setDestinatario(String destinatario) {
        this.destinatario = destinatario;
        return this;
    }

    /** Datos extra segun el tipo, por ejemplo "texto", "usuario", "idGrupo". */
    public String get(String clave) {
        return datos.get(clave);
    }

    public Mensaje put(String clave, String valor) {
        datos.put(clave, valor);
        return this;
    }

    /** Guarda una lista de textos (sin saltos de linea) en un solo dato. */
    public Mensaje putLista(String clave, Collection<String> valores) {
        datos.put(clave, String.join("\n", valores));
        return this;
    }

    /** Lee una lista guardada con {@link #putLista}. Si no existe, regresa una lista vacia. */
    public List<String> getLista(String clave) {
        String valor = datos.get(clave);
        if (valor == null || valor.isEmpty()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(valor.split("\n")));
    }

    public Map<String, String> getDatos() {
        return datos;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    /** Para mensajes que vienen de un historial (BD): conservar la fecha original. */
    public Mensaje setFecha(LocalDateTime fecha) {
        this.fecha = fecha;
        return this;
    }

    /** Agrega un mensaje dentro de este (por ejemplo, cada mensaje de un historial). */
    public Mensaje agregarMensaje(Mensaje mensaje) {
        mensajes.add(mensaje);
        return this;
    }

    /** Mensajes incluidos dentro de este, en orden (historiales). */
    public List<Mensaje> getMensajes() {
        return mensajes;
    }

    @Override
    public String toString() {
        return tipo + " de=" + remitente + " para=" + destinatario + " " + datos;
    }
}
