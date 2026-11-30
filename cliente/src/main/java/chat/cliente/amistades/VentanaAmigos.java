package chat.cliente.amistades;

import chat.cliente.usuarios.ModeloUsuarios;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import javax.swing.border.TitledBorder;

/**
 * Ventana 2: amigos conectados y desconectados, invitaciones recibidas
 * (aceptar / rechazar) y enviadas, e invitar a alguien nuevo.
 */
public class VentanaAmigos extends JFrame {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final Color VERDE = new Color(0x2E7D32);
    private static final Color GRIS = new Color(0x9E9E9E);
    private static final Color ROJO = new Color(0xB3261E);

    private final GestorAmistades gestor;
    private final ModeloUsuarios conectados = new ModeloUsuarios();
    private final ModeloUsuarios desconectados = new ModeloUsuarios();
    private final ModeloUsuarios enviadas = new ModeloUsuarios();
    private final DefaultListModel<Mensaje> recibidas = new DefaultListModel<>();
    private final JList<String> listaConectados = new JList<>(conectados);
    private final JList<String> listaDesconectados = new JList<>(desconectados);
    private final JList<Mensaje> listaRecibidas = new JList<>(recibidas);
    private final JList<String> listaEnviadas = new JList<>(enviadas);
    private final TitledBorder bConectados = BorderFactory.createTitledBorder("");
    private final TitledBorder bDesconectados = BorderFactory.createTitledBorder("");
    private final TitledBorder bRecibidas = BorderFactory.createTitledBorder("");
    private final TitledBorder bEnviadas = BorderFactory.createTitledBorder("");
    private final JTextField campoInvitar = new JTextField(14);
    private final JButton botonInvitar = new JButton("Enviar invitación");
    private final JButton botonChatear = new JButton("Chatear");
    private final JButton botonEliminar = new JButton("Eliminar amigo");
    private final JButton botonAceptar = new JButton("Aceptar");
    private final JButton botonRechazar = new JButton("Rechazar");
    private final JLabel estado = new JLabel(" ");
    private final Runnable refrescar = this::refrescar;
    private Consumer<String> alChatear = u -> { };

    public VentanaAmigos(String yo, GestorAmistades gestor) {
        super("Amigos - " + yo);
        this.gestor = gestor;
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

    /** Que hacer al dar "Chatear" o doble clic en un amigo (lo pone el Chat de Amigos). */
    public void setAlChatear(Consumer<String> accion) {
        this.alChatear = accion;
        botonChatear.setEnabled(true);
    }

    private void armar() {
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 8));
        arriba.add(new JLabel("Invitar a:"));
        arriba.add(campoInvitar);
        arriba.add(botonInvitar);

        prepararLista(listaConectados, VERDE);
        prepararLista(listaDesconectados, GRIS);
        prepararLista(listaEnviadas, GRIS);
        listaRecibidas.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaRecibidas.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foco) {
                Mensaje m = (Mensaje) v;
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, foco);
                c.setText("<html><b>" + m.getRemitente() + "</b> &nbsp;<font color='#757575'>"
                        + (m.getFecha() == null ? "" : m.getFecha().format(FECHA)) + "</font></html>");
                c.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
                return c;
            }
        });

        JPanel botonesAmigos = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        botonChatear.setEnabled(false);
        botonChatear.setToolTipText("Chat de Amigos (parte 8)");
        botonesAmigos.add(botonChatear);
        botonesAmigos.add(botonEliminar);
        JPanel izquierda = new JPanel(new BorderLayout());
        JPanel listasAmigos = new JPanel(new GridLayout(2, 1, 0, 6));
        listasAmigos.add(envolver(listaConectados, bConectados));
        listasAmigos.add(envolver(listaDesconectados, bDesconectados));
        izquierda.add(listasAmigos, BorderLayout.CENTER);
        izquierda.add(botonesAmigos, BorderLayout.SOUTH);

        JPanel botonesInv = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        botonesInv.add(botonAceptar);
        botonesInv.add(botonRechazar);
        JPanel panelRecibidas = new JPanel(new BorderLayout());
        panelRecibidas.add(envolver(listaRecibidas, bRecibidas), BorderLayout.CENTER);
        panelRecibidas.add(botonesInv, BorderLayout.SOUTH);
        JPanel derecha = new JPanel(new GridLayout(2, 1, 0, 6));
        derecha.add(panelRecibidas);
        derecha.add(envolver(listaEnviadas, bEnviadas));

        JPanel centro = new JPanel(new GridLayout(1, 2, 10, 0));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        centro.add(izquierda);
        centro.add(derecha);

        estado.setBorder(BorderFactory.createEmptyBorder(4, 12, 8, 12));
        getContentPane().add(arriba, BorderLayout.NORTH);
        getContentPane().add(centro, BorderLayout.CENTER);
        getContentPane().add(estado, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(botonInvitar);
        setSize(560, 500);
        setLocationByPlatform(true);

        botonInvitar.addActionListener(e -> invitar());
        botonAceptar.addActionListener(e -> responder(true));
        botonRechazar.addActionListener(e -> responder(false));
        botonEliminar.addActionListener(e -> eliminar());
        botonChatear.addActionListener(e -> chatear());
        MouseAdapter dobleClic = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && botonChatear.isEnabled()) {
                    chatear();
                }
            }
        };
        listaConectados.addMouseListener(dobleClic);
        listaDesconectados.addMouseListener(dobleClic);
        // seleccionar en una lista de amigos quita la seleccion de la otra
        listaConectados.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && listaConectados.getSelectedIndex() >= 0) {
                listaDesconectados.clearSelection();
            }
        });
        listaDesconectados.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && listaDesconectados.getSelectedIndex() >= 0) {
                listaConectados.clearSelection();
            }
        });
    }

    private static void prepararLista(JList<String> lista, Color punto) {
        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        String color = String.format("#%06x", punto.getRGB() & 0xFFFFFF);
        lista.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean foco) {
                JLabel c = (JLabel) super.getListCellRendererComponent(l, v, i, sel, foco);
                c.setText("<html><font color='" + color + "'>&#9679;</font>&nbsp; " + v + "</html>");
                c.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
                return c;
            }
        });
    }

    private static JComponent envolver(JList<?> lista, TitledBorder borde) {
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createCompoundBorder(borde, scroll.getBorder()));
        return scroll;
    }

    private void refrescar() {
        String selConectado = listaConectados.getSelectedValue();
        String selDesconectado = listaDesconectados.getSelectedValue();
        conectados.poner(gestor.getConectados());
        desconectados.poner(gestor.getDesconectados());
        enviadas.poner(gestor.getEnviadas());
        recibidas.clear();
        gestor.getRecibidas().forEach(recibidas::addElement);
        listaConectados.setSelectedValue(selConectado, false);
        listaDesconectados.setSelectedValue(selDesconectado, false);

        bConectados.setTitle("Amigos conectados (" + conectados.size() + ")");
        bDesconectados.setTitle("Amigos desconectados (" + desconectados.size() + ")");
        bRecibidas.setTitle("Invitaciones recibidas (" + recibidas.size() + ")");
        bEnviadas.setTitle("Invitaciones enviadas (" + enviadas.size() + ")");
        botonAceptar.setEnabled(!recibidas.isEmpty());
        botonRechazar.setEnabled(!recibidas.isEmpty());
        repaint();
    }

    private void invitar() {
        String usuario = campoInvitar.getText().trim();
        if (usuario.isEmpty()) {
            mostrar("Escribe el usuario que quieres invitar", true);
            return;
        }
        botonInvitar.setEnabled(false);
        gestor.invitar(usuario, r -> {
            botonInvitar.setEnabled(true);
            if (r.getTipo() == TipoMensaje.OK) {
                campoInvitar.setText("");
                mostrar("Invitación enviada a " + r.get("usuario"), false);
            } else {
                mostrar(r.get("texto"), true);
            }
        });
    }

    private void responder(boolean aceptar) {
        Mensaje inv = listaRecibidas.getSelectedValue();
        if (inv == null && recibidas.size() == 1) {
            inv = recibidas.get(0);
        }
        if (inv == null) {
            mostrar("Selecciona una invitación", true);
            return;
        }
        String quien = inv.getRemitente();
        gestor.responder(inv, aceptar, r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                mostrar(aceptar ? quien + " ahora es tu amigo" : "Rechazaste la invitación de " + quien, false);
            } else {
                mostrar(r.get("texto"), true);
            }
        });
    }

    private void eliminar() {
        String amigo = amigoSeleccionado();
        if (amigo == null) {
            mostrar("Selecciona un amigo", true);
            return;
        }
        int ok = JOptionPane.showConfirmDialog(this, "¿Eliminar a " + amigo + " de tus amigos?",
                "Eliminar amigo", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) {
            return;
        }
        gestor.eliminar(amigo, r -> mostrar(r.getTipo() == TipoMensaje.OK
                ? amigo + " ya no es tu amigo" : r.get("texto"), r.getTipo() != TipoMensaje.OK));
    }

    private void chatear() {
        String amigo = amigoSeleccionado();
        if (amigo == null) {
            mostrar("Selecciona un amigo", true);
            return;
        }
        alChatear.accept(amigo);
    }

    private String amigoSeleccionado() {
        String a = listaConectados.getSelectedValue();
        return a != null ? a : listaDesconectados.getSelectedValue();
    }

    private void mostrar(String texto, boolean error) {
        estado.setForeground(error ? ROJO : VERDE);
        estado.setText(texto);
    }
}
