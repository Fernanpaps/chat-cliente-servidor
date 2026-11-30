package chat.cliente;

import chat.cliente.amistades.GestorAmistades;
import chat.cliente.amistades.VentanaAmigos;
import chat.cliente.chatusuarios.GestorChatsUsuarios;
import chat.cliente.red.ConexionServidor;
import chat.cliente.usuarios.VentanaPrincipal;
import chat.comun.TipoMensaje;
import java.awt.Frame;

/**
 * Todo lo que existe mientras hay una sesion iniciada: la ventana principal
 * y los modulos (chats, amistades...). Se crea al entrar y se cierra todo
 * junto al cerrar sesion.
 */
public class SesionCliente {

    private final ConexionServidor conexion;
    private final Runnable alCerrarSesion;
    private final VentanaPrincipal principal;
    private final GestorChatsUsuarios chatsUsuarios;
    private final GestorAmistades amistades;
    private VentanaAmigos ventanaAmigos;

    /** @param alCerrarSesion que hacer despues del LOGOUT (volver al login) */
    public SesionCliente(ConexionServidor conexion, Runnable alCerrarSesion) {
        this.conexion = conexion;
        this.alCerrarSesion = alCerrarSesion;

        // Parte 6 - Chat de Usuarios
        chatsUsuarios = new GestorChatsUsuarios(conexion);

        // Parte 7 - Amistades
        amistades = new GestorAmistades(conexion);

        // Parte 5 - Ventana principal (lista global)
        principal = new VentanaPrincipal(conexion, this::terminar);
        principal.setAlAbrirChat(chatsUsuarios::abrir);

        amistades.setAvisos(principal::setEstado);
        amistades.alCambiar(this::actualizarBotonAmigos);
        principal.getBotonAmigos().addActionListener(e -> abrirAmigos());
        principal.agregarOpcionMenu("Invitar como amigo", u -> amistades.invitar(u, r ->
                principal.setEstado(r.getTipo() == TipoMensaje.OK ? "Invitación enviada a " + u : r.get("texto"))));
    }

    public void mostrar() {
        principal.setVisible(true);
    }

    /** Abre (o trae al frente) la Ventana 2 de amigos. */
    public VentanaAmigos abrirAmigos() {
        if (ventanaAmigos == null || !ventanaAmigos.isDisplayable()) {
            ventanaAmigos = new VentanaAmigos(conexion.getUsuario(), amistades);
            ventanaAmigos.setVisible(true);
        } else {
            ventanaAmigos.setState(Frame.NORMAL);
            ventanaAmigos.toFront();
        }
        return ventanaAmigos;
    }

    private void actualizarBotonAmigos() {
        int n = amistades.getRecibidas().size();
        principal.getBotonAmigos().setText(n == 0 ? "Amigos" : "Amigos (" + n + ")");
    }

    /** Despues del LOGOUT: cierra todas las ventanas de la sesion y regresa al login. */
    private void terminar() {
        chatsUsuarios.cerrarTodo();
        amistades.cerrar();
        if (ventanaAmigos != null) {
            ventanaAmigos.dispose();
        }
        alCerrarSesion.run();
    }

    public VentanaPrincipal getPrincipal() {
        return principal;
    }

    public GestorAmistades getAmistades() {
        return amistades;
    }

    public GestorChatsUsuarios getChatsUsuarios() {
        return chatsUsuarios;
    }
}
