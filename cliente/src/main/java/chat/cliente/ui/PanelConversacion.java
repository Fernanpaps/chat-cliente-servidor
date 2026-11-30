package chat.cliente.ui;

import chat.comun.Mensaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * Panel de conversacion que comparten los tres chats (usuarios, amigos y
 * grupos): area de mensajes con nombre, hora y texto, y abajo el campo para
 * escribir con su boton Enviar.
 */
public class PanelConversacion extends JPanel {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final Color COLOR_YO = new Color(0x1A5FB4);
    private static final Color COLOR_OTRO = new Color(0x2E7D32);
    private static final Color COLOR_AVISO = new Color(0x757575);
    private static final Color COLOR_ERROR = new Color(0xB3261E);

    private final String yo;
    private final JTextPane area = new JTextPane();
    private final JTextField campo = new JTextField();
    private final JButton botonEnviar = new JButton("Enviar");
    private Consumer<String> alEnviar = t -> { };

    public PanelConversacion(String yo) {
        super(new BorderLayout(0, 6));
        this.yo = yo;
        setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));
        area.setEditable(false);
        add(new JScrollPane(area), BorderLayout.CENTER);

        JPanel abajo = new JPanel(new BorderLayout(6, 0));
        abajo.add(campo, BorderLayout.CENTER);
        abajo.add(botonEnviar, BorderLayout.EAST);
        add(abajo, BorderLayout.SOUTH);

        botonEnviar.addActionListener(e -> enviar());
        campo.addActionListener(e -> enviar());
    }

    /** Que hacer con el texto cuando el usuario da Enviar (el campo se limpia solo). */
    public void setAlEnviar(Consumer<String> accion) {
        this.alEnviar = accion;
    }

    private void enviar() {
        String texto = campo.getText().trim();
        if (texto.isEmpty() || !campo.isEnabled()) {
            return;
        }
        campo.setText("");
        alEnviar.accept(texto);
        campo.requestFocusInWindow();
    }

    /** Agrega un mensaje al final. */
    public void agregar(String remitente, String texto, LocalDateTime fecha) {
        boolean mio = remitente != null && remitente.equals(yo);
        SimpleAttributeSet nombre = new SimpleAttributeSet();
        StyleConstants.setBold(nombre, true);
        StyleConstants.setForeground(nombre, mio ? COLOR_YO : COLOR_OTRO);
        SimpleAttributeSet hora = new SimpleAttributeSet();
        StyleConstants.setForeground(hora, COLOR_AVISO);
        StyleConstants.setFontSize(hora, Math.max(9, area.getFont().getSize() - 2));

        escribir((mio ? "Tú" : remitente), nombre);
        escribir("  " + formatoFecha(fecha) + "\n", hora);
        escribir(texto + "\n\n", new SimpleAttributeSet());
    }

    /** Agrega todos los mensajes de un historial, reemplazando lo que habia. */
    public void ponerMensajes(List<Mensaje> mensajes) {
        limpiar();
        for (Mensaje m : mensajes) {
            agregar(m.getRemitente(), m.get("texto"), m.getFecha());
        }
    }

    /** Una linea gris, por ejemplo "beto se desconecto". */
    public void agregarAviso(String texto) {
        aviso(texto, COLOR_AVISO);
    }

    public void agregarError(String texto) {
        aviso(texto, COLOR_ERROR);
    }

    private void aviso(String texto, Color color) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setItalic(a, true);
        StyleConstants.setForeground(a, color);
        escribir("— " + texto + " —\n\n", a);
    }

    /** Inserta un componente (por ejemplo botones Aceptar/Rechazar) al final de la conversacion. */
    public void agregarComponente(javax.swing.JComponent componente) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setComponent(a, componente);
        escribir(" ", a);
        escribir("\n\n", new SimpleAttributeSet());
    }

    public void limpiar() {
        area.setText("");
    }

    /** Activa o desactiva el campo para escribir. */
    public void setActivo(boolean activo) {
        campo.setEnabled(activo);
        botonEnviar.setEnabled(activo);
    }

    /** Todo el texto de la conversacion (para pruebas). */
    public String getTexto() {
        return area.getText();
    }

    /** Escribe y manda un texto como si el usuario lo hubiera tecleado (para pruebas). */
    public void escribirYEnviar(String texto) {
        campo.setText(texto);
        enviar();
    }

    public void enfocarCampo() {
        campo.requestFocusInWindow();
    }

    private void escribir(String texto, SimpleAttributeSet estilo) {
        StyledDocument doc = area.getStyledDocument();
        try {
            doc.insertString(doc.getLength(), texto, estilo);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }
        area.setCaretPosition(doc.getLength());
    }

    private static String formatoFecha(LocalDateTime fecha) {
        if (fecha == null) {
            return "";
        }
        return fecha.toLocalDate().equals(LocalDate.now()) ? fecha.format(HORA) : fecha.format(DIA_HORA);
    }
}
