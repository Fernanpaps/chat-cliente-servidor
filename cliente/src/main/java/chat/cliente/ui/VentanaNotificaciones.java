package chat.cliente.ui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.WindowConstants;

/**
 * Ventana de notificaciones: todo lo que le pasa al usuario mientras usa el
 * chat (invitaciones, mensajes nuevos, cambios en grupos, amigos que se
 * conectan...), la mas nueva arriba.
 */
public class VentanaNotificaciones extends JFrame {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final DefaultListModel<String> modelo = new DefaultListModel<>();
    private final List<Runnable> alCambiarSinLeer = new ArrayList<>();
    private int sinLeer;

    public VentanaNotificaciones(String usuario) {
        super("Notificaciones - " + usuario);
        setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
        JList<String> lista = new JList<>(modelo);
        JLabel titulo = new JLabel("Lo más nuevo aparece arriba");
        titulo.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        JButton limpiar = new JButton("Limpiar");
        limpiar.addActionListener(e -> modelo.clear());
        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        abajo.add(limpiar);
        getContentPane().add(titulo, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10),
                scroll.getBorder()));
        getContentPane().add(scroll, BorderLayout.CENTER);
        getContentPane().add(abajo, BorderLayout.SOUTH);
        setSize(420, 360);
        setLocationByPlatform(true);
    }

    /** Agrega una notificacion. Si la ventana no esta a la vista, cuenta como sin leer. */
    public void notificar(String texto) {
        modelo.add(0, "[" + LocalTime.now().format(HORA) + "]  " + texto);
        if (modelo.size() > 300) {
            modelo.remove(modelo.size() - 1);
        }
        if (!isShowing()) {
            sinLeer++;
            alCambiarSinLeer.forEach(Runnable::run);
        }
    }

    /** Muestra la ventana y marca todo como leido. */
    public void mostrar() {
        setVisible(true);
        toFront();
        sinLeer = 0;
        alCambiarSinLeer.forEach(Runnable::run);
    }

    public int getSinLeer() {
        return sinLeer;
    }

    /** Avisa cuando cambia el numero de notificaciones sin leer. */
    public void alCambiarSinLeer(Runnable oyente) {
        alCambiarSinLeer.add(oyente);
    }

    /** Las notificaciones actuales (para pruebas). */
    public List<String> getNotificaciones() {
        List<String> l = new ArrayList<>();
        for (int i = 0; i < modelo.size(); i++) {
            l.add(modelo.get(i));
        }
        return l;
    }
}
