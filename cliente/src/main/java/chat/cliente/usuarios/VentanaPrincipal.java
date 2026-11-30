package chat.cliente.usuarios;

import chat.cliente.red.ConexionServidor;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import javax.swing.border.TitledBorder;

/**
 * Ventana 1 (principal): lista global de usuarios, separada en conectados y
 * desconectados. Se actualiza sola cuando alguien entra, sale o crea su cuenta.
 *
 * Doble clic en un usuario conectado abre el Chat de Usuarios con él.
 */
public class VentanaPrincipal extends JFrame {

    private static final Color VERDE = new Color(0x2E7D32);
    private static final Color GRIS = new Color(0x9E9E9E);

    private final ConexionServidor conexion;
    private final Runnable alCerrarSesion;
    private final ModeloUsuarios conectados = new ModeloUsuarios();
    private final ModeloUsuarios desconectados = new ModeloUsuarios();
    private final JList<String> listaConectados = new JList<>(conectados);
    private final JList<String> listaDesconectados = new JList<>(desconectados);
    private final TitledBorder bordeConectados = BorderFactory.createTitledBorder("");
    private final TitledBorder bordeDesconectados = BorderFactory.createTitledBorder("");
    private final JButton botonSalir = new JButton("Cerrar sesión");
    private final JButton botonEliminarCuenta = new JButton("Eliminar cuenta");
    private final JButton botonMensaje = new JButton("Enviar mensaje");
    private final JButton botonAgregarAmigo = new JButton("Agregar amigo");
    private final JButton botonAmigos = new JButton("Amigos");
    private final JButton botonGrupos = new JButton("Grupos");
    private final JButton botonNotificaciones = new JButton("Notificaciones");
    private final JLabel estado = new JLabel(" ");
    private final List<Runnable> limpieza = new ArrayList<>();
    private Consumer<String> alAbrirChat = u -> { };
    private Consumer<String> alAgregarAmigo = u -> { };

    /** @param alCerrarSesion se llama despues del LOGOUT (vuelve a abrir el login) */
    public VentanaPrincipal(ConexionServidor conexion, Runnable alCerrarSesion) {
        super("Chat - " + conexion.getUsuario());
        this.conexion = conexion;
        this.alCerrarSesion = alCerrarSesion;
        armar();
        escucharServidor();
        pedirLista();
    }

    /** Lo que pasa al dar doble clic en un usuario conectado (lo pone el Chat de Usuarios). */
    public void setAlAbrirChat(Consumer<String> accion) {
        this.alAbrirChat = accion;
    }

    /** Que hacer con "Agregar amigo" (manda la invitacion de amistad al usuario seleccionado). */
    public void setAlAgregarAmigo(Consumer<String> accion) {
        this.alAgregarAmigo = accion;
    }

    public JButton getBotonNotificaciones() {
        return botonNotificaciones;
    }

    public JButton getBotonAmigos() {
        return botonAmigos;
    }

    public JButton getBotonGrupos() {
        return botonGrupos;
    }

    /** Muestra un aviso corto abajo de la ventana. */
    public void setEstado(String texto) {
        estado.setText(texto == null || texto.isEmpty() ? " " : texto);
    }

    /**
     * Agrega una opcion al menu de clic derecho de las dos listas de usuarios
     * (por ejemplo "Invitar como amigo"). La accion recibe el usuario.
     */
    public void agregarOpcionMenu(String texto, Consumer<String> accion) {
        for (JList<String> lista : List.of(listaConectados, listaDesconectados)) {
            JPopupMenu menu = lista.getComponentPopupMenu();
            if (menu == null) {
                menu = new JPopupMenu();
                lista.setComponentPopupMenu(menu);
                lista.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mousePressed(MouseEvent e) {
                        seleccionarBajoMouse(lista, e);
                    }

                    @Override
                    public void mouseReleased(MouseEvent e) {
                        seleccionarBajoMouse(lista, e);
                    }
                });
            }
            JMenuItem item = new JMenuItem(texto);
            item.addActionListener(e -> {
                String usuario = lista.getSelectedValue();
                if (usuario != null) {
                    accion.accept(usuario);
                }
            });
            menu.add(item);
        }
    }

    private static void seleccionarBajoMouse(JList<String> lista, MouseEvent e) {
        if (e.isPopupTrigger()) {
            int i = lista.locationToIndex(e.getPoint());
            if (i >= 0) {
                lista.setSelectedIndex(i);
            }
        }
    }

    // ------------------------------------------------------------ interfaz

    private void armar() {
        // Cerrar esta ventana = cerrar sesion y salir (se pregunta antes).
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        JLabel hola = new JLabel(conexion.getUsuario());
        hola.setFont(hola.getFont().deriveFont(Font.BOLD, hola.getFont().getSize2D() + 4f));
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        JPanel quien = new JPanel(new GridLayout(2, 1));
        quien.add(hola);
        JLabel servidor = new JLabel("Conectado a " + conexion.getServidor());
        servidor.setForeground(GRIS);
        quien.add(servidor);
        arriba.add(quien, BorderLayout.CENTER);
        JPanel cuenta = new JPanel(new GridLayout(2, 1, 0, 4));
        cuenta.add(botonSalir);
        botonEliminarCuenta.setForeground(new Color(0xB3261E));
        cuenta.add(botonEliminarCuenta);
        arriba.add(cuenta, BorderLayout.EAST);

        prepararLista(listaConectados, bordeConectados, VERDE);
        prepararLista(listaDesconectados, bordeDesconectados, GRIS);
        JPanel listas = new JPanel(new GridLayout(2, 1, 0, 8));
        listas.add(envolver(listaConectados, bordeConectados));
        listas.add(envolver(listaDesconectados, bordeDesconectados));
        actualizarTitulos();
        botonMensaje.setToolTipText("Chat temporal con el usuario conectado seleccionado (se borra al cerrar sesión)");
        botonAgregarAmigo.setToolTipText("Mandar invitación de amistad al usuario seleccionado");
        JPanel acciones = new JPanel(new GridLayout(1, 2, 6, 0));
        acciones.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        acciones.add(botonMensaje);
        acciones.add(botonAgregarAmigo);
        JPanel centro = new JPanel(new BorderLayout());
        centro.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        centro.add(listas, BorderLayout.CENTER);
        centro.add(acciones, BorderLayout.SOUTH);

        // Las ventanas 2 (amigos) y 3 (grupos) las abre quien crea esta ventana (SesionCliente).
        botonAmigos.setToolTipText("Amigos e invitaciones");
        botonGrupos.setToolTipText("Grupos e invitaciones a grupos");
        botonNotificaciones.setToolTipText("Ventana de notificaciones");
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 6));
        botones.add(botonAmigos);
        botones.add(botonGrupos);
        botones.add(botonNotificaciones);
        JPanel abajo = new JPanel(new BorderLayout());
        abajo.add(botones, BorderLayout.CENTER);
        estado.setBorder(BorderFactory.createEmptyBorder(0, 12, 6, 12));
        estado.setForeground(GRIS);
        abajo.add(estado, BorderLayout.SOUTH);

        getContentPane().add(arriba, BorderLayout.NORTH);
        getContentPane().add(centro, BorderLayout.CENTER);
        getContentPane().add(abajo, BorderLayout.SOUTH);
        setSize(360, 600);
        setMinimumSize(new Dimension(280, 400));
        setLocationByPlatform(true);

        botonSalir.addActionListener(e -> cerrarSesion());
        botonEliminarCuenta.addActionListener(e -> eliminarCuenta());
        botonMensaje.addActionListener(e -> {
            String u = listaConectados.getSelectedValue();
            if (u != null) {
                alAbrirChat.accept(u);
            } else {
                estado.setText(listaDesconectados.getSelectedValue() != null
                        ? "Solo puedes mandar mensaje a usuarios conectados" : "Selecciona un usuario conectado");
            }
        });
        botonAgregarAmigo.addActionListener(e -> {
            String u = listaConectados.getSelectedValue() != null
                    ? listaConectados.getSelectedValue() : listaDesconectados.getSelectedValue();
            if (u != null) {
                alAgregarAmigo.accept(u);
            } else {
                estado.setText("Selecciona un usuario para agregarlo como amigo");
            }
        });
        // una seleccion a la vez entre las dos listas
        listaConectados.addListSelectionListener(e -> {
            if (listaConectados.getSelectedIndex() >= 0) {
                listaDesconectados.clearSelection();
            }
        });
        listaDesconectados.addListSelectionListener(e -> {
            if (listaDesconectados.getSelectedIndex() >= 0) {
                listaConectados.clearSelection();
            }
        });
        listaConectados.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    String usuario = listaConectados.getSelectedValue();
                    if (usuario != null) {
                        alAbrirChat.accept(usuario);
                    }
                }
            }
        });
        listaDesconectados.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && listaDesconectados.getSelectedValue() != null) {
                    estado.setText(listaDesconectados.getSelectedValue() + " no está conectado");
                }
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                salirDelPrograma();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                limpieza.forEach(Runnable::run);
            }
        });
    }

    private static void prepararLista(JList<String> lista, TitledBorder borde, Color punto) {
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object valor, int i, boolean sel, boolean foco) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, valor, i, sel, foco);
                String color = String.format("#%06x", punto.getRGB() & 0xFFFFFF);
                c.setText("<html><font color='" + color + "'>&#9679;</font>&nbsp; " + valor + "</html>");
                c.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
                return c;
            }
        });
    }

    private static JScrollPane envolver(JList<String> lista, TitledBorder borde) {
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createCompoundBorder(borde, scroll.getBorder()));
        return scroll;
    }

    private void actualizarTitulos() {
        bordeConectados.setTitle("Conectados (" + conectados.size() + ")");
        bordeDesconectados.setTitle("Desconectados (" + desconectados.size() + ")");
        repaint();
    }

    // ------------------------------------------------------------ servidor

    private void escucharServidor() {
        escuchar(TipoMensaje.USUARIO_CONECTADO, m -> {
            desconectados.quitar(m.get("usuario"));
            conectados.agregar(m.get("usuario"));
            actualizarTitulos();
        });
        escuchar(TipoMensaje.USUARIO_DESCONECTADO, m -> {
            conectados.quitar(m.get("usuario"));
            desconectados.agregar(m.get("usuario"));
            actualizarTitulos();
        });
        escuchar(TipoMensaje.USUARIO_ELIMINADO, m -> {
            conectados.quitar(m.get("usuario"));
            desconectados.quitar(m.get("usuario"));
            actualizarTitulos();
            setEstado(m.get("usuario") + " eliminó su cuenta");
        });
        escuchar(TipoMensaje.USUARIO_CREADO, m -> {
            String u = m.get("usuario");
            if (!u.equals(conexion.getUsuario()) && !conectados.contains(u)) {
                desconectados.agregar(u);
                actualizarTitulos();
            }
        });
        Runnable alCaerse = () -> {
            if (isDisplayable()) {
                JOptionPane.showMessageDialog(this, "Se perdió la conexión con el servidor.",
                        "Chat", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        };
        conexion.alDesconectarse(alCaerse);
    }

    private void escuchar(TipoMensaje tipo, Consumer<Mensaje> oyente) {
        conexion.alRecibir(tipo, oyente);
        limpieza.add(() -> conexion.quitarOyente(tipo, oyente));
    }

    private void pedirLista() {
        conexion.peticion(new Mensaje(TipoMensaje.LISTA_USUARIOS), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                conectados.poner(r.getLista("conectados"));
                desconectados.poner(r.getLista("desconectados"));
                actualizarTitulos();
            } else {
                estado.setText("No se pudo cargar la lista: " + r.get("texto"));
            }
        });
    }

    private void cerrarSesion() {
        botonSalir.setEnabled(false);
        conexion.peticion(new Mensaje(TipoMensaje.LOGOUT), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                conexion.setUsuario(null);
                dispose();
                alCerrarSesion.run();
            } else {
                botonSalir.setEnabled(true);
                estado.setText(r.get("texto"));
            }
        });
    }

    /** La X de la ventana: una cosa es cerrar una ventana de chat y otra cerrar la sesion. */
    private void salirDelPrograma() {
        if (!conexion.estaConectada()) {
            System.exit(0);
        }
        int r = JOptionPane.showConfirmDialog(this, "¿Cerrar sesión y salir del chat?\n"
                + "Tus conversaciones temporales (ventana Usuarios) se borrarán.",
                "Salir", JOptionPane.YES_NO_OPTION);
        if (r == JOptionPane.YES_OPTION) {
            conexion.peticion(new Mensaje(TipoMensaje.LOGOUT), resp -> System.exit(0));
        }
    }

    private void eliminarCuenta() {
        javax.swing.JPasswordField campo = new javax.swing.JPasswordField(16);
        Object[] contenido = {
            "<html><b>Esto borra tu cuenta para siempre.</b><br>Se eliminan en cascada tus amistades,"
                    + " tus conversaciones,<br>tus invitaciones y tu lugar en los grupos"
                    + " (si un grupo queda con<br>menos de 3 integrantes, se elimina).<br><br>"
                    + "Escribe tu contraseña para confirmar:</html>", campo};
        int r = JOptionPane.showConfirmDialog(this, contenido, "Eliminar mi cuenta",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r != JOptionPane.OK_OPTION) {
            return;
        }
        conexion.peticion(new Mensaje(TipoMensaje.ELIMINAR_CUENTA).put("contrasena", new String(campo.getPassword())), resp -> {
            if (resp.getTipo() == TipoMensaje.OK) {
                JOptionPane.showMessageDialog(this, "Tu cuenta se eliminó.", "Cuenta eliminada",
                        JOptionPane.INFORMATION_MESSAGE);
                conexion.setUsuario(null);
                dispose();
                alCerrarSesion.run();
            } else {
                JOptionPane.showMessageDialog(this, resp.get("texto"), "Eliminar mi cuenta", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    /** Usuarios conectados que se ven ahora en la lista (para pruebas). */
    public List<String> verConectados() {
        return java.util.Collections.list(conectados.elements());
    }

    /** Usuarios desconectados que se ven ahora en la lista (para pruebas). */
    public List<String> verDesconectados() {
        return java.util.Collections.list(desconectados.elements());
    }
}
