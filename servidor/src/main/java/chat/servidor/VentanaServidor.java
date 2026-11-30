package chat.servidor;

import chat.servidor.log.Bitacora;
import chat.servidor.red.Servidor;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Ventana del servidor: historial en vivo de TODO lo que pasa (el servidor
 * puede ver todo), usuarios conectados, direcciones IP para que los clientes
 * se conecten, y el historial completo guardado en la BD.
 */
public class VentanaServidor extends JFrame {

    private static final int MAX_LINEAS = 5000;

    private final Servidor servidor;
    private final List<String> lineas = new ArrayList<>();
    private final JTextArea area = new JTextArea();
    private final JTextField filtro = new JTextField(18);
    private final DefaultListModel<String> conectados = new DefaultListModel<>();
    private final JLabel tituloConectados = new JLabel();
    private final JLabel contador = new JLabel();

    public VentanaServidor(Servidor servidor) {
        super("Servidor de chat - puerto " + servidor.getPuerto());
        this.servidor = servidor;
        armar();
        Bitacora.agregarOyente(linea -> SwingUtilities.invokeLater(() -> agregarLinea(linea)));
        servidor.alConectarse(u -> SwingUtilities.invokeLater(this::actualizarConectados));
        servidor.alDesconectarse(u -> SwingUtilities.invokeLater(this::actualizarConectados));
        actualizarConectados();
    }

    private void armar() {
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                detener();
            }
        });

        JLabel titulo = new JLabel("Servidor de chat");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, titulo.getFont().getSize2D() + 6f));
        JLabel ips = new JLabel("Los clientes se conectan a: " + String.join("  ·  ", direccionesIp())
                + "   (puerto " + servidor.getPuerto() + ")");
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        arriba.add(titulo, BorderLayout.NORTH);
        arriba.add(ips, BorderLayout.SOUTH);

        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JPanel panelLog = new JPanel(new BorderLayout(0, 4));
        JPanel barraLog = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        barraLog.add(new JLabel("Historial de eventos   Filtrar:"));
        barraLog.add(filtro);
        JButton botonHistorial = new JButton("Cargar historial completo (BD)");
        JButton botonLimpiar = new JButton("Limpiar vista");
        barraLog.add(botonHistorial);
        barraLog.add(botonLimpiar);
        barraLog.add(contador);
        panelLog.add(barraLog, BorderLayout.NORTH);
        panelLog.add(new JScrollPane(area), BorderLayout.CENTER);

        JList<String> lista = new JList<>(conectados);
        JPanel panelConectados = new JPanel(new BorderLayout(0, 4));
        panelConectados.add(tituloConectados, BorderLayout.NORTH);
        panelConectados.add(new JScrollPane(lista), BorderLayout.CENTER);
        panelConectados.setMinimumSize(new Dimension(150, 100));

        JSplitPane division = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, panelConectados, panelLog);
        division.setDividerLocation(180);
        division.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));

        JButton botonDetener = new JButton("Detener servidor");
        botonDetener.setForeground(new Color(0xB3261E));
        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        abajo.add(botonDetener);

        getContentPane().add(arriba, BorderLayout.NORTH);
        getContentPane().add(division, BorderLayout.CENTER);
        getContentPane().add(abajo, BorderLayout.SOUTH);
        setSize(1000, 620);
        setLocationRelativeTo(null);

        botonDetener.addActionListener(e -> detener());
        botonLimpiar.addActionListener(e -> {
            lineas.clear();
            mostrar();
        });
        botonHistorial.addActionListener(e -> cargarHistorial());
        filtro.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                mostrar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                mostrar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                mostrar();
            }
        });
    }

    private void agregarLinea(String linea) {
        lineas.add(linea);
        if (lineas.size() > MAX_LINEAS) {
            lineas.remove(0);
        }
        if (coincide(linea)) {
            area.append(linea + "\n");
            area.setCaretPosition(area.getDocument().getLength());
        }
        contador.setText(lineas.size() + " eventos");
    }

    private void mostrar() {
        StringBuilder sb = new StringBuilder();
        for (String l : lineas) {
            if (coincide(l)) {
                sb.append(l).append('\n');
            }
        }
        area.setText(sb.toString());
        area.setCaretPosition(area.getDocument().getLength());
        contador.setText(lineas.size() + " eventos");
    }

    private boolean coincide(String linea) {
        String f = filtro.getText().trim().toLowerCase();
        return f.isEmpty() || linea.toLowerCase().contains(f);
    }

    private void cargarHistorial() {
        new SwingWorker<List<String>, Void>() {
            @Override
            protected List<String> doInBackground() throws Exception {
                return Bitacora.historial(MAX_LINEAS);
            }

            @Override
            protected void done() {
                try {
                    lineas.clear();
                    lineas.addAll(get());
                    lineas.add("──── (arriba: historial guardado en la BD) ────");
                    mostrar();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(VentanaServidor.this, "No se pudo leer el historial: " + ex.getMessage());
                }
            }
        }.execute();
    }

    private void actualizarConectados() {
        conectados.clear();
        servidor.getConexiones().usuariosConectados().forEach(conectados::addElement);
        tituloConectados.setText("Conectados (" + conectados.size() + ")");
    }

    private void detener() {
        int r = JOptionPane.showConfirmDialog(this, "¿Detener el servidor? Todos los clientes se desconectarán.",
                "Detener servidor", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r == JOptionPane.YES_OPTION) {
            System.exit(0);   // el shutdown hook de ServidorMain cierra todo y guarda el log
        }
    }

    /** Direcciones IPv4 de esta computadora en la red (las que ponen los clientes). */
    static List<String> direccionesIp() {
        List<String> ips = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String nombre = (ni.getDisplayName() + " " + ni.getName()).toLowerCase();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()
                        || nombre.matches(".*(virtualbox|vmware|hyper-v|vethernet|wsl|docker|tap-|loopback).*")) {
                    continue;   // adaptadores de maquinas virtuales: no sirven para la red del salon
                }
                for (InetAddress dir : Collections.list(ni.getInetAddresses())) {
                    if (dir instanceof Inet4Address && !dir.isLinkLocalAddress()) {
                        ips.add(dir.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            // se muestra localhost abajo
        }
        if (ips.isEmpty()) {
            ips.add("localhost");
        }
        return ips;
    }
}
