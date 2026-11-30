package chat.cliente.grupos;

import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * Estado de los grupos de quien inicio sesion: sus grupos (con miembros e
 * invitaciones pendientes) y las invitaciones que recibio. Pide LISTA_GRUPOS
 * al entrar y cada vez que el servidor avisa que algo cambio.
 */
public class GestorGrupos {

    private final ConexionServidor conexion;
    private final List<Mensaje> grupos = new ArrayList<>();
    private final List<Mensaje> invitaciones = new ArrayList<>();
    private final List<Runnable> oyentesCambio = new ArrayList<>();
    private final List<Runnable> limpieza = new ArrayList<>();
    private Consumer<String> avisos = t -> { };
    private boolean primeraCarga = true;

    public GestorGrupos(ConexionServidor conexion) {
        this.conexion = conexion;
        Consumer<Mensaje> alCambiarEnServidor = m -> {
            if (m.get("aviso") != null) {
                avisos.accept(m.get("aviso"));
            }
            actualizar();
        };
        conexion.alRecibir(TipoMensaje.LISTA_GRUPOS, alCambiarEnServidor);
        limpieza.add(() -> conexion.quitarOyente(TipoMensaje.LISTA_GRUPOS, alCambiarEnServidor));
        actualizar();
    }

    public void setAvisos(Consumer<String> avisos) {
        this.avisos = avisos;
    }

    public void alCambiar(Runnable oyente) {
        oyentesCambio.add(oyente);
    }

    public void quitarOyente(Runnable oyente) {
        oyentesCambio.remove(oyente);
    }

    /** Vuelve a pedir los grupos al servidor. */
    public void actualizar() {
        conexion.peticion(new Mensaje(TipoMensaje.LISTA_GRUPOS), r -> {
            if (r.getTipo() != TipoMensaje.OK) {
                avisos.accept("No se pudieron cargar los grupos: " + r.get("texto"));
                return;
            }
            grupos.clear();
            invitaciones.clear();
            for (Mensaje m : r.getMensajes()) {
                (m.getTipo() == TipoMensaje.INVITACION_GRUPO ? invitaciones : grupos).add(m);
            }
            if (primeraCarga && !invitaciones.isEmpty()) {
                avisos.accept("Tienes " + invitaciones.size() + " invitación(es) a grupos");
            }
            primeraCarga = false;
            new ArrayList<>(oyentesCambio).forEach(Runnable::run);
        });
    }

    // ------------------------------------------------------------ acciones

    public void crear(String nombre, Collection<String> invitados, Consumer<Mensaje> resultado) {
        pedir(new Mensaje(TipoMensaje.CREAR_GRUPO).put("nombre", nombre).putLista("invitados", invitados), resultado);
    }

    public void invitar(String grupo, String usuario, Consumer<Mensaje> resultado) {
        pedir(new Mensaje(TipoMensaje.AGREGAR_MIEMBRO).put("grupo", grupo).put("usuario", usuario), resultado);
    }

    public void responder(Mensaje invitacion, boolean aceptar, Consumer<Mensaje> resultado) {
        pedir(new Mensaje(TipoMensaje.RESPUESTA_GRUPO).put("id", invitacion.get("id"))
                .put("aceptar", String.valueOf(aceptar)), resultado);
    }

    /** El dueno saca a un miembro o cancela su invitacion. */
    public void quitar(String grupo, String usuario, Consumer<Mensaje> resultado) {
        pedir(new Mensaje(TipoMensaje.ELIMINAR_MIEMBRO).put("grupo", grupo).put("usuario", usuario), resultado);
    }

    public void renombrar(String grupo, String nombre, Consumer<Mensaje> resultado) {
        pedir(new Mensaje(TipoMensaje.RENOMBRAR_GRUPO).put("grupo", grupo).put("nombre", nombre), resultado);
    }

    public void eliminar(String grupo, Consumer<Mensaje> resultado) {
        pedir(new Mensaje(TipoMensaje.ELIMINAR_GRUPO).put("grupo", grupo), resultado);
    }

    public void salir(String grupo, Consumer<Mensaje> resultado) {
        pedir(new Mensaje(TipoMensaje.SALIR_GRUPO).put("grupo", grupo), resultado);
    }

    private void pedir(Mensaje m, Consumer<Mensaje> resultado) {
        conexion.peticion(m, r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                actualizar();
            }
            resultado.accept(r);
        });
    }

    // ------------------------------------------------------------ datos

    /** Mis grupos: cada uno con grupo (id), nombre, dueno, miembros y pendientes. */
    public List<Mensaje> getGrupos() {
        return new ArrayList<>(grupos);
    }

    /** Invitaciones recibidas: id, grupo, nombre, invitadoPor. */
    public List<Mensaje> getInvitaciones() {
        return new ArrayList<>(invitaciones);
    }

    /** Un grupo por su id, o null si ya no estoy en el. */
    public Mensaje grupo(String id) {
        for (Mensaje g : grupos) {
            if (g.get("grupo").equals(id)) {
                return g;
            }
        }
        return null;
    }

    public String getUsuario() {
        return conexion.getUsuario();
    }

    public ConexionServidor getConexion() {
        return conexion;
    }

    public void cerrar() {
        limpieza.forEach(Runnable::run);
        limpieza.clear();
        oyentesCambio.clear();
    }
}
