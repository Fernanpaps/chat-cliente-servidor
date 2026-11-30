package chat.cliente.amistades;

import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Estado de las amistades de quien inicio sesion: amigos (conectados y
 * desconectados) e invitaciones recibidas y enviadas. Se crea al entrar, pide
 * LISTA_AMIGOS (asi llegan las invitaciones que mandaron mientras estaba
 * desconectado) y se mantiene al dia con los avisos del servidor.
 *
 * Las ventanas se suscriben con {@link #alCambiar(Runnable)}.
 */
public class GestorAmistades {

    private final ConexionServidor conexion;
    private final Set<String> conectados = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<String> desconectados = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final Set<String> enviadas = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final List<Mensaje> recibidas = new ArrayList<>();
    private final List<Runnable> oyentesCambio = new ArrayList<>();
    private final List<Runnable> limpieza = new ArrayList<>();
    private final List<Consumer<String>> oyentesFinAmistad = new ArrayList<>();
    private Consumer<String> avisos = t -> { };

    public GestorAmistades(ConexionServidor conexion) {
        this.conexion = conexion;
        escuchar(TipoMensaje.INVITACION_AMISTAD, m -> {
            recibidas.removeIf(r -> r.get("id").equals(m.get("id")));
            recibidas.add(m);
            avisos.accept(m.getRemitente() + " te mandó una invitación de amistad");
            cambio();
        });
        escuchar(TipoMensaje.RESPUESTA_AMISTAD, m -> {
            boolean aceptada = Boolean.parseBoolean(m.get("aceptada"));
            avisos.accept(m.get("usuario") + (aceptada ? " aceptó" : " rechazó") + " tu invitación de amistad");
            actualizar();
        });
        escuchar(TipoMensaje.ELIMINAR_AMIGO, m -> {
            conectados.remove(m.get("usuario"));
            desconectados.remove(m.get("usuario"));
            avisos.accept(m.get("usuario") + " te eliminó de sus amigos (se borró su conversación)");
            finAmistad(m.get("usuario"));
            cambio();
        });
        escuchar(TipoMensaje.USUARIO_ELIMINADO, m -> {
            String u = m.get("usuario");
            boolean eraAmigo = esAmigo(u);
            conectados.remove(u);
            desconectados.remove(u);
            enviadas.remove(u);
            recibidas.removeIf(r -> u.equals(r.getRemitente()));
            if (eraAmigo) {
                avisos.accept("Tu amigo " + u + " eliminó su cuenta");
                finAmistad(u);
            }
            cambio();
        });
        escuchar(TipoMensaje.USUARIO_CONECTADO, m -> {
            if (desconectados.remove(m.get("usuario"))) {
                conectados.add(m.get("usuario"));
                avisos.accept("Tu amigo " + m.get("usuario") + " se conectó");
                cambio();
            }
        });
        escuchar(TipoMensaje.USUARIO_DESCONECTADO, m -> {
            if (conectados.remove(m.get("usuario"))) {
                desconectados.add(m.get("usuario"));
                cambio();
            }
        });
        actualizar();
    }

    /** Donde mostrar avisos cortos ("beto te mando una invitacion"). */
    public void setAvisos(Consumer<String> avisos) {
        this.avisos = avisos;
    }

    /** Avisa (con el usuario) cuando una amistad termina: lo eliminaste, te elimino o borro su cuenta. */
    public void alTerminarAmistad(Consumer<String> oyente) {
        oyentesFinAmistad.add(oyente);
    }

    private void finAmistad(String usuario) {
        for (Consumer<String> o : new ArrayList<>(oyentesFinAmistad)) {
            o.accept(usuario);
        }
    }

    /** Avisa cada vez que cambian los amigos o las invitaciones. */
    public void alCambiar(Runnable oyente) {
        oyentesCambio.add(oyente);
    }

    public void quitarOyente(Runnable oyente) {
        oyentesCambio.remove(oyente);
    }

    /** Vuelve a pedir todo al servidor. */
    public void actualizar() {
        conexion.peticion(new Mensaje(TipoMensaje.LISTA_AMIGOS), r -> {
            if (r.getTipo() != TipoMensaje.OK) {
                avisos.accept("No se pudieron cargar los amigos: " + r.get("texto"));
                return;
            }
            conectados.clear();
            conectados.addAll(r.getLista("conectados"));
            desconectados.clear();
            desconectados.addAll(r.getLista("desconectados"));
            enviadas.clear();
            enviadas.addAll(r.getLista("enviadas"));
            recibidas.clear();
            recibidas.addAll(r.getMensajes());
            if (!recibidas.isEmpty()) {
                avisos.accept("Tienes " + recibidas.size() + " invitación(es) de amistad");
            }
            cambio();
        });
    }

    /** Manda una invitacion; {@code resultado} recibe el OK o el ERROR. */
    public void invitar(String usuario, Consumer<Mensaje> resultado) {
        conexion.peticion(new Mensaje(TipoMensaje.INVITACION_AMISTAD).put("usuario", usuario), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                enviadas.add(r.get("usuario"));
                cambio();
            }
            resultado.accept(r);
        });
    }

    /** Acepta o rechaza una invitacion recibida. */
    public void responder(Mensaje invitacion, boolean aceptar, Consumer<Mensaje> resultado) {
        conexion.peticion(new Mensaje(TipoMensaje.RESPUESTA_AMISTAD)
                .put("id", invitacion.get("id")).put("aceptar", String.valueOf(aceptar)), r -> {
            recibidas.removeIf(m -> m.get("id").equals(invitacion.get("id")));
            if (r.getTipo() == TipoMensaje.OK && aceptar) {
                actualizar();   // para saber si el nuevo amigo esta conectado
            } else {
                cambio();
            }
            resultado.accept(r);
        });
    }

    public void eliminar(String amigo, Consumer<Mensaje> resultado) {
        conexion.peticion(new Mensaje(TipoMensaje.ELIMINAR_AMIGO).put("usuario", amigo), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                conectados.remove(amigo);
                desconectados.remove(amigo);
                finAmistad(amigo);
                cambio();
            }
            resultado.accept(r);
        });
    }

    public List<String> getConectados() {
        return new ArrayList<>(conectados);
    }

    public List<String> getDesconectados() {
        return new ArrayList<>(desconectados);
    }

    public List<String> getEnviadas() {
        return new ArrayList<>(enviadas);
    }

    /** Invitaciones recibidas pendientes (cada una con remitente, id y fecha). */
    public List<Mensaje> getRecibidas() {
        return new ArrayList<>(recibidas);
    }

    public boolean esAmigo(String usuario) {
        return conectados.contains(usuario) || desconectados.contains(usuario);
    }

    /** Deja de escuchar al servidor (al cerrar sesion). */
    public void cerrar() {
        limpieza.forEach(Runnable::run);
        limpieza.clear();
        oyentesCambio.clear();
        oyentesFinAmistad.clear();
    }

    /** Todos los amigos (conectados y desconectados), en orden. */
    public List<String> getAmigos() {
        List<String> todos = new ArrayList<>(conectados);
        todos.addAll(desconectados);
        todos.sort(String.CASE_INSENSITIVE_ORDER);
        return todos;
    }

    private void cambio() {
        for (Runnable r : new ArrayList<>(oyentesCambio)) {
            r.run();
        }
    }

    private void escuchar(TipoMensaje tipo, Consumer<Mensaje> oyente) {
        conexion.alRecibir(tipo, oyente);
        limpieza.add(() -> conexion.quitarOyente(tipo, oyente));
    }
}
