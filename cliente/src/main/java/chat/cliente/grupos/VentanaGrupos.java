package chat.cliente.grupos;

import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import javax.swing.border.TitledBorder;

/**
 * Ventana 3: mis grupos, invitaciones a grupos y las opciones del dueno
 * (invitar, sacar, renombrar, eliminar). Cualquier miembro puede salir.
 */
public class VentanaGrupos extends JFrame {

    private static final Color VERDE = new Color(0x2E7D32);
    private static final Color ROJO = new Color(0xB3261E);

    private final GestorGrupos gestor;
    private final String yo;
    private final DefaultListModel<Mensaje> modeloGrupos = new DefaultListModel<>();
    private final DefaultListModel<Mensaje> modeloInvitaciones = new DefaultListModel<>();
    private final DefaultListModel<String> modeloMiembros = new DefaultListModel<>();
    private final DefaultListModel<String> modeloPendientes = new DefaultListModel<>();
    private final JList<Mensaje> listaGrupos = new JList<>(modeloGrupos);
    private final JList<Mensaje> listaInvitaciones = new JList<>(modeloInvitaciones);
    private final JList<String> listaMiembros = new JList<>(modeloMiembros);
    private final JList<String> listaPendientes = new JList<>(modeloPendientes);
    private final TitledBorder bGrupos = BorderFactory.createTitledBorder("");
    private final TitledBorder bInvitaciones = BorderFactory.createTitledBorder("");
    private final TitledBorder bMiembros = BorderFactory.createTitledBorder("");
    private final TitledBorder bPendientes = BorderFactory.createTitledBorder("");
    private final JLabel tituloGrupo = new JLabel("Selecciona un grupo");
    private final JButton botonCrear = new JButton("Crear grupo");
    private final JButton botonAceptar = new JButton("Aceptar");
    private final JButton botonRechazar = new JButton("Rechazar");
    private final JButton botonChat = new JButton("Abrir chat");
    private final JButton botonSalir = new JButton("Salir del grupo");
    private final JComboBox<String> campoInvitar = new JComboBox<>();
    private final JButton botonInvitar = new JButton("Invitar");
    private final JButton botonQuitar = new JButton("Quitar seleccionado");
    private final JButton botonRenombrar = new JButton("Renombrar");
    private final JButton botonEliminar = new JButton("Eliminar grupo");
    private final JPanel panelDueno = new JPanel(new GridLayout(2, 1, 0, 2));
    private final JLabel estado = new JLabel(" ");
    private final Runnable refrescar = this::refrescar;
    private Consumer<Mensaje> alAbrirChat;
    private final Supplier<List<String>> amigos;

    /** @param amigos los amigos del usuario (solo a ellos se puede invitar) */
    public VentanaGrupos(GestorGrupos gestor, Supplier<List<String>> amigos) {
        super("Grupos - " + gestor.getUsuario());
        this.gestor = gestor;
        this.amigos = amigos;
        this.yo = gestor.getUsuario();
        armar();
        gestor.alCambiar(refrescar);
        refrescar();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                gestor.quitarOyente(refrescar);
            }
        });
    }

    /** Que hacer con "Abrir chat" (lo pone el Chat de Grupos). Recibe el grupo. */
    public void setAlAbrirChat(Consumer<Mensaje> accion) {
        this.alAbrirChat = accion;
        actualizarBotones();
    }

    // ------------------------------------------------------------ interfaz

    private void armar() {
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        listaGrupos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaGrupos.setCellRenderer(renderer(g -> {
            boolean dueno = yo.equals(g.get("dueno"));
            int n = g.getLista("miembros").size();
            int p = g.getLista("pendientes").size();
            return (dueno ? "<font color='#B8860B'>&#9733;</font> " : "") + "<b>" + esc(g.get("nombre")) + "</b>"
                    + " <font color='#757575'>(" + n + " miembro" + (n == 1 ? "" : "s")
                    + (p > 0 ? ", " + p + " pendiente" + (p == 1 ? "" : "s") : "") + ")</font>";
        }));
        listaInvitaciones.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaInvitaciones.setCellRenderer(renderer(i -> "<b>" + esc(i.get("nombre")) + "</b>"
                + " <font color='#757575'>de " + esc(i.get("invitadoPor")) + "</font>"));
        listaMiembros.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaPendientes.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // izquierda: mis grupos e invitaciones
        JPanel panelGrupos = new JPanel(new BorderLayout());
        panelGrupos.add(envolver(listaGrupos, bGrupos), BorderLayout.CENTER);
        JPanel filaCrear = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        filaCrear.add(botonCrear);
        panelGrupos.add(filaCrear, BorderLayout.SOUTH);
        JPanel panelInv = new JPanel(new BorderLayout());
        panelInv.add(envolver(listaInvitaciones, bInvitaciones), BorderLayout.CENTER);
        JPanel filaInv = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        filaInv.add(botonAceptar);
        filaInv.add(botonRechazar);
        panelInv.add(filaInv, BorderLayout.SOUTH);
        JPanel izquierda = new JPanel(new GridLayout(2, 1, 0, 6));
        izquierda.add(panelGrupos);
        izquierda.add(panelInv);

        // derecha: detalle del grupo seleccionado
        tituloGrupo.setFont(tituloGrupo.getFont().deriveFont(Font.BOLD, tituloGrupo.getFont().getSize2D() + 2f));
        tituloGrupo.setBorder(BorderFactory.createEmptyBorder(4, 2, 6, 2));
        JPanel listasDetalle = new JPanel(new GridLayout(2, 1, 0, 6));
        listasDetalle.add(envolver(listaMiembros, bMiembros));
        listasDetalle.add(envolver(listaPendientes, bPendientes));
        JPanel filaInvitar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        campoInvitar.setEditable(true);
        campoInvitar.setPrototypeDisplayValue("usuario_largo_x");
        filaInvitar.add(new JLabel("Invitar amigo:"));
        filaInvitar.add(campoInvitar);
        filaInvitar.add(botonInvitar);
        JPanel filaDueno = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        filaDueno.add(botonQuitar);
        filaDueno.add(botonRenombrar);
        filaDueno.add(botonEliminar);
        panelDueno.add(filaInvitar);
        panelDueno.add(filaDueno);
        panelDueno.setBorder(BorderFactory.createTitledBorder("Opciones del dueño"));
        JPanel filaMiembro = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        filaMiembro.add(botonChat);
        filaMiembro.add(botonSalir);
        JPanel abajoDetalle = new JPanel(new BorderLayout());
        abajoDetalle.add(filaMiembro, BorderLayout.NORTH);
        abajoDetalle.add(panelDueno, BorderLayout.SOUTH);
        JPanel derecha = new JPanel(new BorderLayout());
        derecha.add(tituloGrupo, BorderLayout.NORTH);
        derecha.add(listasDetalle, BorderLayout.CENTER);
        derecha.add(abajoDetalle, BorderLayout.SOUTH);

        JPanel centro = new JPanel(new GridLayout(1, 2, 10, 0));
        centro.setBorder(BorderFactory.createEmptyBorder(8, 10, 0, 10));
        centro.add(izquierda);
        centro.add(derecha);
        estado.setBorder(BorderFactory.createEmptyBorder(4, 12, 8, 12));
        getContentPane().add(centro, BorderLayout.CENTER);
        getContentPane().add(estado, BorderLayout.SOUTH);
        setSize(720, 560);
        setLocationByPlatform(true);

        listaGrupos.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mostrarDetalle();
            }
        });
        listaGrupos.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && botonChat.isEnabled()) {
                    abrirChat();
                }
            }
        });
        listaMiembros.addListSelectionListener(e -> {
            if (listaMiembros.getSelectedIndex() >= 0) {
                listaPendientes.clearSelection();
            }
        });
        listaPendientes.addListSelectionListener(e -> {
            if (listaPendientes.getSelectedIndex() >= 0) {
                listaMiembros.clearSelection();
            }
        });

        botonCrear.addActionListener(e -> new DialogoCrearGrupo(this, gestor, amigos).setVisible(true));
        botonAceptar.addActionListener(e -> responder(true));
        botonRechazar.addActionListener(e -> responder(false));
        botonChat.addActionListener(e -> abrirChat());
        botonSalir.addActionListener(e -> salir());
        botonInvitar.addActionListener(e -> invitar());
        botonQuitar.addActionListener(e -> quitar());
        botonRenombrar.addActionListener(e -> renombrar());
        botonEliminar.addActionListener(e -> eliminar());
    }

    private static DefaultListCellRenderer renderer(java.util.function.Function<Mensaje, String> html) {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foco) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, foco);
                c.setText("<html>" + html.apply((Mensaje) v) + "</html>");
                c.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
                return c;
            }
        };
    }

    private static JComponent envolver(JList<?> lista, TitledBorder borde) {
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createCompoundBorder(borde, scroll.getBorder()));
        return scroll;
    }

    // ------------------------------------------------------------ datos

    private void refrescar() {
        String seleccionado = grupoSeleccionado() == null ? null : grupoSeleccionado().get("grupo");
        modeloGrupos.clear();
        gestor.getGrupos().forEach(modeloGrupos::addElement);
        modeloInvitaciones.clear();
        gestor.getInvitaciones().forEach(modeloInvitaciones::addElement);
        for (int i = 0; i < modeloGrupos.size(); i++) {
            if (modeloGrupos.get(i).get("grupo").equals(seleccionado)) {
                listaGrupos.setSelectedIndex(i);
            }
        }
        if (listaGrupos.getSelectedIndex() < 0 && !modeloGrupos.isEmpty()) {
            listaGrupos.setSelectedIndex(0);
        }
        bGrupos.setTitle("Mis grupos (" + modeloGrupos.size() + ")");
        bInvitaciones.setTitle("Invitaciones a grupos (" + modeloInvitaciones.size() + ")");
        mostrarDetalle();
        repaint();
    }

    private void mostrarDetalle() {
        Mensaje g = grupoSeleccionado();
        modeloMiembros.clear();
        modeloPendientes.clear();
        if (g == null) {
            tituloGrupo.setText(modeloGrupos.isEmpty() ? "Aún no estás en ningún grupo" : "Selecciona un grupo");
        } else {
            tituloGrupo.setText(g.get("nombre") + "  —  dueño: " + g.get("dueno"));
            for (String m : g.getLista("miembros")) {
                modeloMiembros.addElement(m.equals(g.get("dueno")) ? m + " ★" : m);
            }
            g.getLista("pendientes").forEach(modeloPendientes::addElement);
        }
        // amigos que todavia no estan en el grupo ni invitados
        Object escrito = campoInvitar.getEditor().getItem();
        campoInvitar.removeAllItems();
        if (g != null) {
            for (String a : amigos.get()) {
                if (!g.getLista("miembros").contains(a) && !g.getLista("pendientes").contains(a)) {
                    campoInvitar.addItem(a);
                }
            }
        }
        campoInvitar.getEditor().setItem(escrito == null ? "" : escrito);
        bMiembros.setTitle("Miembros (" + modeloMiembros.size() + ")");
        bPendientes.setTitle("Invitaciones pendientes (" + modeloPendientes.size() + ")");
        actualizarBotones();
        repaint();
    }

    private void actualizarBotones() {
        Mensaje g = grupoSeleccionado();
        boolean hay = g != null;
        boolean dueno = hay && yo.equals(g.get("dueno"));
        botonChat.setEnabled(hay && alAbrirChat != null);
        botonChat.setToolTipText(alAbrirChat == null ? "Chat de Grupos (parte 10)" : "Abrir el chat del grupo");
        botonSalir.setEnabled(hay);
        for (JComponent c : List.of(campoInvitar, botonInvitar, botonQuitar, botonRenombrar, botonEliminar)) {
            c.setEnabled(dueno);
        }
        panelDueno.setVisible(!hay || dueno);
        botonAceptar.setEnabled(!modeloInvitaciones.isEmpty());
        botonRechazar.setEnabled(!modeloInvitaciones.isEmpty());
    }

    private Mensaje grupoSeleccionado() {
        return listaGrupos.getSelectedValue();
    }

    // ------------------------------------------------------------ acciones

    private void responder(boolean aceptar) {
        Mensaje inv = listaInvitaciones.getSelectedValue();
        if (inv == null && modeloInvitaciones.size() == 1) {
            inv = modeloInvitaciones.get(0);
        }
        if (inv == null) {
            mostrar("Selecciona una invitación", true);
            return;
        }
        String nombre = inv.get("nombre");
        gestor.responder(inv, aceptar, resultado(aceptar ? "Ahora estás en '" + nombre + "'"
                : "Rechazaste la invitación a '" + nombre + "'"));
    }

    private void invitar() {
        Mensaje g = grupoSeleccionado();
        Object item = campoInvitar.getEditor().getItem();
        String usuario = item == null ? "" : item.toString().trim();
        if (g == null || usuario.isEmpty()) {
            mostrar("Elige a un amigo para invitarlo", true);
            return;
        }
        gestor.invitar(g.get("grupo"), usuario, r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                campoInvitar.getEditor().setItem("");
            }
            resultado("Invitación enviada a " + usuario).accept(r);
        });
    }

    private void quitar() {
        Mensaje g = grupoSeleccionado();
        String usuario = listaMiembros.getSelectedValue();
        if (usuario == null) {
            usuario = listaPendientes.getSelectedValue();
        }
        if (g == null || usuario == null) {
            mostrar("Selecciona un miembro o una invitación pendiente", true);
            return;
        }
        String limpio = usuario.replace(" ★", "");
        if (!confirmar("¿Quitar a " + limpio + " del grupo '" + g.get("nombre") + "'?\n"
                + "Si quedan menos de 3 integrantes, el grupo se eliminará.")) {
            return;
        }
        gestor.quitar(g.get("grupo"), limpio, resultado(limpio + " ya no está en el grupo"));
    }

    private void renombrar() {
        Mensaje g = grupoSeleccionado();
        if (g == null) {
            return;
        }
        String nombre = (String) JOptionPane.showInputDialog(this, "Nuevo nombre del grupo:", "Renombrar grupo",
                JOptionPane.PLAIN_MESSAGE, null, null, g.get("nombre"));
        if (nombre != null && !nombre.isBlank()) {
            gestor.renombrar(g.get("grupo"), nombre.trim(), resultado("El grupo ahora se llama '" + nombre.trim() + "'"));
        }
    }

    private void eliminar() {
        Mensaje g = grupoSeleccionado();
        if (g != null && confirmar("¿Eliminar el grupo '" + g.get("nombre") + "' con todos sus mensajes?")) {
            gestor.eliminar(g.get("grupo"), resultado("Eliminaste el grupo '" + g.get("nombre") + "'"));
        }
    }

    private void salir() {
        Mensaje g = grupoSeleccionado();
        if (g == null) {
            return;
        }
        String extra = yo.equals(g.get("dueno")) ? "\nEres el dueño: el grupo pasará al miembro más antiguo." : "";
        if (confirmar("¿Salir del grupo '" + g.get("nombre") + "'?" + extra
                + "\nSi quedan menos de 3 integrantes, el grupo se eliminará.")) {
            gestor.salir(g.get("grupo"), resultado("Saliste del grupo '" + g.get("nombre") + "'"));
        }
    }

    private void abrirChat() {
        Mensaje g = grupoSeleccionado();
        if (g != null && alAbrirChat != null) {
            alAbrirChat.accept(g);
        }
    }

    private Consumer<Mensaje> resultado(String textoOk) {
        return r -> mostrar(r.getTipo() == TipoMensaje.OK ? textoOk : r.get("texto"), r.getTipo() != TipoMensaje.OK);
    }

    private boolean confirmar(String pregunta) {
        return JOptionPane.showConfirmDialog(this, pregunta, "Grupos", JOptionPane.YES_NO_OPTION)
                == JOptionPane.YES_OPTION;
    }

    private void mostrar(String texto, boolean error) {
        estado.setForeground(error ? ROJO : VERDE);
        estado.setText(texto);
    }

    private static String esc(String t) {
        return t == null ? "" : t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Selecciona un grupo por nombre (para pruebas). */
    public void seleccionar(String nombre) {
        for (int i = 0; i < modeloGrupos.size(); i++) {
            if (modeloGrupos.get(i).get("nombre").equals(nombre)) {
                listaGrupos.setSelectedIndex(i);
            }
        }
    }
}
