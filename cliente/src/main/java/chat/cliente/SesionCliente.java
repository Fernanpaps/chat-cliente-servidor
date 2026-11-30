package chat.cliente;

import chat.cliente.amistades.GestorAmistades;
import chat.cliente.amistades.VentanaAmigos;
import chat.cliente.chatamigos.GestorChatsAmigos;
import chat.cliente.chatgrupos.GestorChatsGrupos;
import chat.cliente.chatusuarios.GestorChatsUsuarios;
import chat.cliente.grupos.GestorGrupos;
import chat.cliente.grupos.VentanaGrupos;
import chat.cliente.red.ConexionServidor;
import chat.cliente.ui.VentanaNotificaciones;
import chat.cliente.usuarios.VentanaPrincipal;
import chat.comun.TipoMensaje;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;

/**
 * Todo lo que existe mientras hay una sesion iniciada. Al entrar se abren las
 * tres ventanas que piden las instrucciones (1 Usuarios, 2 Amigos, 3 Grupos)
 * mas la de notificaciones (oculta hasta que se pide). Al cerrar sesion se
 * cierra todo junto.
 */
public class SesionCliente {

    private final ConexionServidor conexion;
    private final Runnable alCerrarSesion;
    private final VentanaPrincipal principal;
    private final VentanaNotificaciones notificaciones;
    private final GestorChatsUsuarios chatsUsuarios;
    private final GestorAmistades amistades;
    private final GestorChatsAmigos chatsAmigos;
    private final GestorGrupos grupos;
    private final GestorChatsGrupos chatsGrupos;
    private VentanaAmigos ventanaAmigos;
    private VentanaGrupos ventanaGrupos;

    /** @param alCerrarSesion que hacer despues del LOGOUT (volver al login) */
    public SesionCliente(ConexionServidor conexion, Runnable alCerrarSesion) {
        this.conexion = conexion;
        this.alCerrarSesion = alCerrarSesion;
        notificaciones = new VentanaNotificaciones(conexion.getUsuario());

        // Parte 6 - Chat de Usuarios
        chatsUsuarios = new GestorChatsUsuarios(conexion);

        // Parte 7 - Amistades
        amistades = new GestorAmistades(conexion);

        // Parte 9 - Grupos
        grupos = new GestorGrupos(conexion);

        // Parte 8 - Chat de Amigos (tambien muestra las invitaciones a grupos)
        chatsAmigos = new GestorChatsAmigos(conexion, amistades);
        chatsAmigos.setGrupos(grupos);

        // Parte 10 - Chat de Grupos
        chatsGrupos = new GestorChatsGrupos(conexion, grupos);

        // Parte 5 - Ventana 1 (lista global)
        principal = new VentanaPrincipal(conexion, this::terminar);
        principal.setAlAbrirChat(chatsUsuarios::abrir);
        principal.setAlAgregarAmigo(this::agregarAmigo);
        principal.agregarOpcionMenu("Enviar mensaje", chatsUsuarios::abrir);
        principal.agregarOpcionMenu("Agregar amigo", this::agregarAmigo);

        // Todos los avisos van a la ventana de notificaciones
        chatsUsuarios.setAvisos(this::notificar);
        amistades.setAvisos(this::notificar);
        chatsAmigos.setAvisos(this::notificar);
        grupos.setAvisos(this::notificar);
        chatsGrupos.setAvisos(this::notificar);
        notificaciones.alCambiarSinLeer(this::actualizarBotonNotificaciones);

        amistades.alCambiar(this::actualizarBotonAmigos);
        grupos.alCambiar(this::actualizarBotonGrupos);
        principal.getBotonAmigos().addActionListener(e -> abrirAmigos());
        principal.getBotonGrupos().addActionListener(e -> abrirGrupos());
        principal.getBotonNotificaciones().addActionListener(e -> notificaciones.mostrar());
    }

    /** Abre las tres ventanas acomodadas y revisa los mensajes que llegaron mientras no estaba. */
    public void mostrar() {
        principal.setVisible(true);
        abrirAmigos();
        abrirGrupos();
        acomodar();
        principal.toFront();
        chatsAmigos.revisarPendientes();
    }

    /** "Agregar amigo" en la ventana 1: manda la invitacion de amistad. */
    private void agregarAmigo(String usuario) {
        amistades.invitar(usuario, r -> notificar(r.getTipo() == TipoMensaje.OK
                ? "Invitación de amistad enviada a " + usuario : r.get("texto")));
    }

    /** Pone las 3 ventanas una al lado de otra (o en cascada si la pantalla es chica). */
    private void acomodar() {
        Rectangle pantalla = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Window[] ventanas = {principal, ventanaAmigos, ventanaGrupos};
        int anchoTotal = 0;
        for (Window v : ventanas) {
            anchoTotal += v.getWidth();
        }
        int x = pantalla.x + 10;
        int y = pantalla.y + 10;
        for (Window v : ventanas) {
            Dimension d = v.getSize();
            v.setSize(d.width, Math.min(d.height, pantalla.height - 20));
            v.setLocation(x, y);
            if (anchoTotal + 40 <= pantalla.width) {
                x += d.width + 10;
            } else {
                x += 60;
                y += 40;
            }
        }
    }

    /** Agrega una notificacion y la muestra tambien abajo de la ventana 1. */
    public void notificar(String texto) {
        if (texto == null || texto.isBlank()) {
            return;
        }
        notificaciones.notificar(texto);
        principal.setEstado(texto);
    }

    /** Abre (o trae al frente) la Ventana 2 de amigos. */
    public VentanaAmigos abrirAmigos() {
        if (ventanaAmigos == null || !ventanaAmigos.isDisplayable()) {
            ventanaAmigos = new VentanaAmigos(conexion.getUsuario(), amistades);
            ventanaAmigos.setAlChatear(chatsAmigos::abrir);
            ventanaAmigos.setVisible(true);
        } else {
            ventanaAmigos.setState(Frame.NORMAL);
            ventanaAmigos.toFront();
        }
        return ventanaAmigos;
    }

    /** Abre (o trae al frente) la Ventana 3 de grupos. */
    public VentanaGrupos abrirGrupos() {
        if (ventanaGrupos == null || !ventanaGrupos.isDisplayable()) {
            ventanaGrupos = new VentanaGrupos(grupos, amistades::getAmigos);
            ventanaGrupos.setAlAbrirChat(g -> chatsGrupos.abrir(g.get("grupo"), g.get("nombre")));
            ventanaGrupos.setVisible(true);
        } else {
            ventanaGrupos.setState(Frame.NORMAL);
            ventanaGrupos.toFront();
        }
        return ventanaGrupos;
    }

    private void actualizarBotonGrupos() {
        int n = grupos.getInvitaciones().size();
        principal.getBotonGrupos().setText(n == 0 ? "Grupos" : "Grupos (" + n + ")");
    }

    private void actualizarBotonAmigos() {
        int n = amistades.getRecibidas().size();
        principal.getBotonAmigos().setText(n == 0 ? "Amigos" : "Amigos (" + n + ")");
    }

    private void actualizarBotonNotificaciones() {
        int n = notificaciones.getSinLeer();
        principal.getBotonNotificaciones().setText(n == 0 ? "Notificaciones" : "Notificaciones (" + n + ")");
    }

    /** Despues del LOGOUT (o de eliminar la cuenta): cierra todas las ventanas y regresa al login. */
    private void terminar() {
        chatsUsuarios.cerrarTodo();
        chatsAmigos.cerrarTodo();
        chatsGrupos.cerrarTodo();
        amistades.cerrar();
        grupos.cerrar();
        if (ventanaAmigos != null) {
            ventanaAmigos.dispose();
        }
        if (ventanaGrupos != null) {
            ventanaGrupos.dispose();
        }
        notificaciones.dispose();
        alCerrarSesion.run();
    }

    public VentanaPrincipal getPrincipal() {
        return principal;
    }

    public VentanaNotificaciones getNotificaciones() {
        return notificaciones;
    }

    public GestorAmistades getAmistades() {
        return amistades;
    }

    public GestorChatsGrupos getChatsGrupos() {
        return chatsGrupos;
    }

    public GestorGrupos getGrupos() {
        return grupos;
    }

    public GestorChatsAmigos getChatsAmigos() {
        return chatsAmigos;
    }

    public GestorChatsUsuarios getChatsUsuarios() {
        return chatsUsuarios;
    }
}
