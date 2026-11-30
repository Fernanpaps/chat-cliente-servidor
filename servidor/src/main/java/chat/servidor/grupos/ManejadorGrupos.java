package chat.servidor.grupos;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import chat.servidor.bd.AmistadDAO;
import chat.servidor.bd.Grupo;
import chat.servidor.bd.GrupoDAO;
import chat.servidor.bd.InvitacionGrupo;
import chat.servidor.bd.Usuario;
import chat.servidor.bd.UsuarioDAO;
import chat.servidor.chatamigos.ManejadorChatAmigos;
import chat.servidor.log.Bitacora;
import chat.servidor.red.ConexionCliente;
import chat.servidor.red.Conexiones;
import chat.servidor.red.Servidor;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Administracion de grupos.
 *
 * <h2>Reglas</h2>
 * <ul>
 * <li>Un grupo es un conjunto de AMIGOS: el dueno solo puede invitar a sus amigos.</li>
 * <li>Un grupo necesita minimo {@value #MINIMO} integrantes. Cuentan los miembros
 *     Y las invitaciones pendientes. Por eso al crearlo hay que invitar al menos a 2.</li>
 * <li>Si en algun momento quedan menos de 3 (alguien rechaza, sale o lo sacan),
 *     el grupo se borra con todo y sus mensajes.</li>
 * <li>Solo se invita a AMIGOS del que invita, y la invitacion llega como mensaje
 *     en el chat de amigos (ademas de la ventana de grupos).</li>
 * <li>Solo el dueno invita, saca miembros, cambia el nombre o borra el grupo.</li>
 * <li>Si el dueno sale, el grupo pasa al miembro mas antiguo.</li>
 * </ul>
 *
 * <h2>Protocolo (peticiones; todas responden OK o ERROR)</h2>
 * <ul>
 * <li><b>CREAR_GRUPO</b> {nombre, invitados (lista)} → OK {grupo}</li>
 * <li><b>AGREGAR_MIEMBRO</b> {grupo, usuario}: el dueno invita a alguien mas</li>
 * <li><b>RESPUESTA_GRUPO</b> {id, aceptar}: el invitado acepta o rechaza</li>
 * <li><b>ELIMINAR_MIEMBRO</b> {grupo, usuario}: el dueno saca a un miembro o cancela su invitacion</li>
 * <li><b>RENOMBRAR_GRUPO</b> {grupo, nombre} · <b>ELIMINAR_GRUPO</b> {grupo} · <b>SALIR_GRUPO</b> {grupo}</li>
 * <li><b>LISTA_GRUPOS</b> {} → OK; en {@link Mensaje#getMensajes()} van los grupos
 *     (tipo LISTA_GRUPOS: grupo, nombre, dueno, miembros, pendientes) y las
 *     invitaciones recibidas (tipo INVITACION_GRUPO: id, grupo, nombre, invitadoPor).</li>
 * </ul>
 * Cada vez que un grupo cambia, el servidor manda LISTA_GRUPOS {aviso} a los
 * afectados que esten conectados para que actualicen su ventana.
 */
public class ManejadorGrupos {

    public static final int MINIMO = 3;
    public static final int MAX_NOMBRE = 50;

    private final UsuarioDAO usuarios;
    private final GrupoDAO grupos;
    private final AmistadDAO amistades;
    private final ManejadorChatAmigos chatAmigos;
    private Conexiones conexiones;

    /**
     * @param amistades  para revisar que solo se invite a amigos
     * @param chatAmigos para mandar la invitacion por el chat de amigos
     */
    public ManejadorGrupos(UsuarioDAO usuarios, GrupoDAO grupos, AmistadDAO amistades, ManejadorChatAmigos chatAmigos) {
        this.usuarios = usuarios;
        this.grupos = grupos;
        this.amistades = amistades;
        this.chatAmigos = chatAmigos;
    }

    public void registrarEn(Servidor servidor) {
        conexiones = servidor.getConexiones();
        servidor.getEnrutador().registrar(TipoMensaje.CREAR_GRUPO, this::crear);
        servidor.getEnrutador().registrar(TipoMensaje.AGREGAR_MIEMBRO, this::agregar);
        servidor.getEnrutador().registrar(TipoMensaje.RESPUESTA_GRUPO, this::responder);
        servidor.getEnrutador().registrar(TipoMensaje.ELIMINAR_MIEMBRO, this::eliminarMiembro);
        servidor.getEnrutador().registrar(TipoMensaje.RENOMBRAR_GRUPO, this::renombrar);
        servidor.getEnrutador().registrar(TipoMensaje.ELIMINAR_GRUPO, this::eliminarGrupo);
        servidor.getEnrutador().registrar(TipoMensaje.SALIR_GRUPO, this::salir);
        servidor.getEnrutador().registrar(TipoMensaje.LISTA_GRUPOS, this::lista);
    }

    // ------------------------------------------------------------ crear e invitar

    synchronized void crear(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        String nombre = limpiarNombre(m.get("nombre"));
        String error = validarNombre(nombre);
        if (error != null) {
            conexion.responderError(m, error);
            return;
        }
        Set<String> invitados = new LinkedHashSet<>();
        for (String escrito : m.getLista("invitados")) {
            if (escrito.isBlank()) {
                continue;
            }
            Optional<Usuario> u = usuarios.buscar(escrito.trim());
            if (u.isEmpty()) {
                conexion.responderError(m, "El usuario " + escrito.trim() + " no existe");
                return;
            }
            String invitado = u.get().usuario();
            if (invitado.equals(yo)) {
                continue;
            }
            if (!amistades.sonAmigos(yo, invitado)) {
                conexion.responderError(m, "Solo puedes invitar a tus amigos: " + invitado + " no es tu amigo");
                return;
            }
            invitados.add(invitado);
        }
        if (invitados.size() < MINIMO - 1) {
            conexion.responderError(m, "Un grupo necesita mínimo " + MINIMO
                    + " integrantes: tú y al menos " + (MINIMO - 1) + " invitados");
            return;
        }

        int id = grupos.crear(nombre, yo, new ArrayList<>(invitados));
        Bitacora.registrar("GRUPOS", yo, "Creó el grupo '" + nombre + "' (id " + id + ") e invitó a " + invitados);
        for (String invitado : invitados) {
            invitarPorChat(yo, invitado, id, nombre);
        }
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK).put("grupo", String.valueOf(id)));
    }

    synchronized void agregar(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Optional<Grupo> g = grupoDelDueno(conexion, m);
        if (g.isEmpty()) {
            return;
        }
        String escrito = m.get("usuario") == null ? "" : m.get("usuario").trim();
        Optional<Usuario> u = escrito.isEmpty() ? Optional.empty() : usuarios.buscar(escrito);
        if (u.isEmpty()) {
            conexion.responderError(m, escrito.isEmpty() ? "Escribe a quién quieres invitar"
                    : "El usuario " + escrito + " no existe");
            return;
        }
        String otro = u.get().usuario();
        int id = g.get().id();
        if (grupos.esMiembro(id, otro)) {
            conexion.responderError(m, otro + " ya está en el grupo");
            return;
        }
        if (grupos.tieneInvitacionPendiente(id, otro)) {
            conexion.responderError(m, otro + " ya tiene una invitación pendiente");
            return;
        }
        if (!amistades.sonAmigos(yo, otro)) {
            conexion.responderError(m, "Solo puedes invitar a tus amigos: " + otro + " no es tu amigo");
            return;
        }
        grupos.invitar(id, otro, yo);
        Bitacora.registrar("GRUPOS", yo, "Invitó a " + otro + " al grupo '" + g.get().nombre() + "'");
        invitarPorChat(yo, otro, id, g.get().nombre());
        avisarATodos(afectados(id), null, otro + " fue invitado a '" + g.get().nombre() + "'");
        conexion.responderOk(m);
    }

    synchronized void responder(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        int id;
        try {
            id = Integer.parseInt(m.get("id"));
        } catch (NumberFormatException | NullPointerException e) {
            conexion.responderError(m, "Invitación no válida");
            return;
        }
        boolean aceptar = Boolean.parseBoolean(m.get("aceptar"));
        Optional<InvitacionGrupo> inv = grupos.buscarInvitacion(id);
        if (inv.isEmpty() || !inv.get().invitado().equals(yo) || !inv.get().pendiente()) {
            conexion.responderError(m, "Esa invitación ya no existe");
            return;
        }
        int grupoId = inv.get().grupoId();
        String nombre = inv.get().nombreGrupo();
        Set<String> antes = afectados(grupoId);
        if (!grupos.responderInvitacion(id, aceptar)) {
            conexion.responderError(m, "Esa invitación ya fue respondida");
            return;
        }
        Bitacora.registrar("GRUPOS", yo, (aceptar ? "Entró al" : "Rechazó la invitación al") + " grupo '" + nombre + "'");
        // Primero se aplica la regla del minimo y despues se responde, para que
        // nadie alcance a ver un grupo que ya debia borrarse.
        boolean borrado = !aceptar && verificarMinimo(grupoId, nombre, antes);
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK)
                .put("grupo", String.valueOf(grupoId)).put("nombre", nombre)
                .put("grupoEliminado", String.valueOf(borrado)));
        if (aceptar) {
            avisarATodos(antes, yo, yo + " entró al grupo '" + nombre + "'");
        } else if (!borrado) {
            avisarATodos(antes, yo, yo + " rechazó la invitación a '" + nombre + "'");
        }
    }

    // ------------------------------------------------------------ opciones del dueno

    synchronized void eliminarMiembro(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Optional<Grupo> g = grupoDelDueno(conexion, m);
        if (g.isEmpty()) {
            return;
        }
        int id = g.get().id();
        String nombre = g.get().nombre();
        String otro = m.get("usuario");
        if (otro == null || otro.equals(yo)) {
            conexion.responderError(m, "El dueño no puede sacarse a sí mismo; usa \"Salir del grupo\"");
            return;
        }
        Set<String> antes = afectados(id);
        String que;
        if (grupos.quitarMiembro(id, otro)) {
            que = "sacó a " + otro + " del grupo";
            avisar(otro, yo + " te sacó del grupo '" + nombre + "'");
        } else if (grupos.cancelarInvitacion(id, otro)) {
            que = "canceló la invitación de " + otro;
            avisar(otro, "Se canceló tu invitación al grupo '" + nombre + "'");
        } else {
            conexion.responderError(m, otro + " no está en el grupo");
            return;
        }
        Bitacora.registrar("GRUPOS", yo, "En '" + nombre + "' " + que);
        antes.remove(otro);
        boolean borrado = verificarMinimo(id, nombre, antes);
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK).put("grupoEliminado", String.valueOf(borrado)));
        if (!borrado) {
            avisarATodos(antes, yo, yo + " " + que + " '" + nombre + "'");
        }
    }

    synchronized void renombrar(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Optional<Grupo> g = grupoDelDueno(conexion, m);
        if (g.isEmpty()) {
            return;
        }
        String nombre = limpiarNombre(m.get("nombre"));
        String error = validarNombre(nombre);
        if (error != null) {
            conexion.responderError(m, error);
            return;
        }
        grupos.renombrar(g.get().id(), nombre);
        Bitacora.registrar("GRUPOS", yo, "Renombró el grupo '" + g.get().nombre() + "' a '" + nombre + "'");
        conexion.responderOk(m);
        avisarATodos(afectados(g.get().id()), yo, "El grupo '" + g.get().nombre() + "' ahora se llama '" + nombre + "'");
    }

    synchronized void eliminarGrupo(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Optional<Grupo> g = grupoDelDueno(conexion, m);
        if (g.isEmpty()) {
            return;
        }
        Set<String> antes = afectados(g.get().id());
        grupos.eliminar(g.get().id());
        Bitacora.registrar("GRUPOS", yo, "Eliminó el grupo '" + g.get().nombre() + "'");
        conexion.responderOk(m);
        avisarATodos(antes, yo, yo + " eliminó el grupo '" + g.get().nombre() + "'");
    }

    // ------------------------------------------------------------ miembros

    synchronized void salir(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Optional<Grupo> g = grupoDondeEsMiembro(conexion, m);
        if (g.isEmpty()) {
            return;
        }
        int id = g.get().id();
        String nombre = g.get().nombre();
        Set<String> antes = afectados(id);
        antes.remove(yo);

        String nuevoDueno = null;
        if (g.get().dueno().equals(yo)) {
            for (String miembro : grupos.miembros(id)) {
                if (!miembro.equals(yo)) {
                    nuevoDueno = miembro;
                    break;
                }
            }
            if (nuevoDueno == null) {
                // Solo quedaban invitaciones pendientes: nadie puede quedarse como dueno.
                grupos.eliminar(id);
                Bitacora.registrar("GRUPOS", yo, "Salió de '" + nombre + "' y el grupo se eliminó (no quedaban miembros)");
                conexion.responderOk(m);
                avisarATodos(antes, yo, "El grupo '" + nombre + "' se eliminó porque su dueño salió y no quedaban miembros");
                return;
            }
            grupos.cambiarDueno(id, nuevoDueno);
        }
        grupos.quitarMiembro(id, yo);
        Bitacora.registrar("GRUPOS", yo, "Salió del grupo '" + nombre + "'"
                + (nuevoDueno != null ? "; nuevo dueño: " + nuevoDueno : ""));
        boolean borrado = verificarMinimo(id, nombre, antes);
        conexion.enviar(ConexionCliente.respuesta(m, TipoMensaje.OK).put("grupoEliminado", String.valueOf(borrado)));
        if (!borrado) {
            avisarATodos(antes, null, yo + " salió del grupo '" + nombre + "'"
                    + (nuevoDueno != null ? ". Ahora el dueño es " + nuevoDueno : ""));
        }
    }

    void lista(ConexionCliente conexion, Mensaje m) throws SQLException {
        String yo = conexion.getUsuario();
        Mensaje r = ConexionCliente.respuesta(m, TipoMensaje.OK);
        for (Grupo g : grupos.gruposDe(yo)) {
            r.agregarMensaje(new Mensaje(TipoMensaje.LISTA_GRUPOS)
                    .put("grupo", String.valueOf(g.id()))
                    .put("nombre", g.nombre())
                    .put("dueno", g.dueno())
                    .putLista("miembros", grupos.miembros(g.id()))
                    .putLista("pendientes", grupos.pendientes(g.id())));
        }
        for (InvitacionGrupo inv : grupos.invitacionesDe(yo)) {
            r.agregarMensaje(new Mensaje(TipoMensaje.INVITACION_GRUPO)
                    .put("id", String.valueOf(inv.id()))
                    .put("grupo", String.valueOf(inv.grupoId()))
                    .put("nombre", inv.nombreGrupo())
                    .put("invitadoPor", inv.invitadoPor())
                    .setFecha(inv.fecha()));
        }
        conexion.enviar(r);
    }

    // ------------------------------------------------------------ reglas y utilidades

    /**
     * Si al grupo le quedan menos de {@value #MINIMO} integrantes (miembros +
     * invitaciones pendientes) lo borra y avisa a todos.
     *
     * @return true si el grupo se borro
     */
    private boolean verificarMinimo(int grupoId, String nombre, Collection<String> avisarA) throws SQLException {
        int quedan = grupos.conteo(grupoId);
        if (quedan >= MINIMO) {
            return false;
        }
        grupos.eliminar(grupoId);
        Bitacora.registrar("GRUPOS", null, "El grupo '" + nombre + "' (id " + grupoId + ") se eliminó: quedaron "
                + quedan + " integrantes contando invitaciones");
        avisarATodos(avisarA, null, "El grupo '" + nombre + "' se eliminó porque quedaron menos de "
                + MINIMO + " integrantes");
        return true;
    }

    /** La invitacion llega como mensaje en el chat de amigos y ademas refresca la ventana de grupos. */
    private void invitarPorChat(String de, String para, int grupoId, String nombre) throws SQLException {
        Optional<InvitacionGrupo> inv = grupos.invitacionPendiente(grupoId, para);
        if (inv.isPresent()) {
            chatAmigos.enviarInvitacionGrupo(de, para, inv.get().id(), nombre);
        }
        avisar(para, de + " te invitó al grupo '" + nombre + "'");
    }

    /**
     * Antes de borrar una cuenta: sale de todos sus grupos (pasando el dueno o
     * borrando el grupo si no se cumple el minimo), cancela sus invitaciones
     * pendientes y pasa las invitaciones que mando a nombre del dueno actual.
     */
    public synchronized void cuentaEliminada(String usuario) {
        try {
            for (Grupo g : grupos.gruposDe(usuario)) {
                Set<String> antes = afectados(g.id());
                antes.remove(usuario);
                if (g.dueno().equals(usuario)) {
                    String nuevo = null;
                    for (String miembro : grupos.miembros(g.id())) {
                        if (!miembro.equals(usuario)) {
                            nuevo = miembro;
                            break;
                        }
                    }
                    if (nuevo == null) {
                        grupos.eliminar(g.id());
                        Bitacora.registrar("GRUPOS", usuario, "Cuenta eliminada: se borró su grupo '" + g.nombre()
                                + "' (no quedaban miembros)");
                        avisarATodos(antes, null, "El grupo '" + g.nombre() + "' se eliminó porque su dueño borró su cuenta");
                        continue;
                    }
                    grupos.cambiarDueno(g.id(), nuevo);
                }
                grupos.quitarMiembro(g.id(), usuario);
                Bitacora.registrar("GRUPOS", usuario, "Cuenta eliminada: salió del grupo '" + g.nombre() + "'");
                if (!verificarMinimo(g.id(), g.nombre(), antes)) {
                    avisarATodos(antes, null, usuario + " eliminó su cuenta y salió de '" + g.nombre() + "'");
                }
            }
            for (InvitacionGrupo inv : grupos.invitacionesDe(usuario)) {
                Set<String> antes = afectados(inv.grupoId());
                antes.remove(usuario);
                grupos.cancelarInvitacion(inv.grupoId(), usuario);
                if (!verificarMinimo(inv.grupoId(), inv.nombreGrupo(), antes)) {
                    avisarATodos(antes, null, "Se canceló la invitación de " + usuario + " a '" + inv.nombreGrupo() + "'");
                }
            }
            grupos.reasignarInvitaciones(usuario);
        } catch (SQLException e) {
            Bitacora.error("GRUPOS", "No se pudieron actualizar los grupos de " + usuario, e);
        }
    }

    /** Miembros + invitados pendientes de un grupo. */
    private Set<String> afectados(int grupoId) throws SQLException {
        Set<String> s = new LinkedHashSet<>(grupos.miembros(grupoId));
        s.addAll(grupos.pendientes(grupoId));
        return s;
    }

    private void avisar(String usuario, String texto) {
        conexiones.enviarA(usuario, new Mensaje(TipoMensaje.LISTA_GRUPOS).put("aviso", texto));
    }

    private void avisarATodos(Collection<String> usuarios, String excepto, String texto) {
        for (String u : usuarios) {
            if (!u.equals(excepto)) {
                avisar(u, texto);
            }
        }
    }

    private Optional<Grupo> buscarGrupo(ConexionCliente conexion, Mensaje m) throws SQLException {
        Optional<Grupo> g = Optional.empty();
        try {
            g = grupos.buscar(Integer.parseInt(m.get("grupo")));
        } catch (NumberFormatException | NullPointerException e) {
            // se responde abajo
        }
        if (g.isEmpty()) {
            conexion.responderError(m, "Ese grupo ya no existe");
        }
        return g;
    }

    private Optional<Grupo> grupoDelDueno(ConexionCliente conexion, Mensaje m) throws SQLException {
        Optional<Grupo> g = buscarGrupo(conexion, m);
        if (g.isPresent() && !g.get().dueno().equals(conexion.getUsuario())) {
            conexion.responderError(m, "Solo el dueño del grupo puede hacer eso");
            return Optional.empty();
        }
        return g;
    }

    private Optional<Grupo> grupoDondeEsMiembro(ConexionCliente conexion, Mensaje m) throws SQLException {
        Optional<Grupo> g = buscarGrupo(conexion, m);
        if (g.isPresent() && !grupos.esMiembro(g.get().id(), conexion.getUsuario())) {
            conexion.responderError(m, "No estás en ese grupo");
            return Optional.empty();
        }
        return g;
    }

    private static String limpiarNombre(String nombre) {
        return nombre == null ? "" : nombre.trim().replaceAll("\\s+", " ");
    }

    private static String validarNombre(String nombre) {
        if (nombre.isEmpty()) {
            return "Escribe el nombre del grupo";
        }
        if (nombre.length() > MAX_NOMBRE) {
            return "El nombre del grupo puede tener máximo " + MAX_NOMBRE + " caracteres";
        }
        return null;
    }
}
