package chat.cliente.acceso;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Panel de formulario: etiqueta a la izquierda, campo a la derecha, una fila por dato. */
class Formulario extends JPanel {

    static final Color COLOR_ERROR = new Color(0xB3261E);
    static final Color COLOR_OK = new Color(0x1E7B34);

    private int fila;

    Formulario() {
        super(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(16, 20, 12, 20));
    }

    void agregar(String etiqueta, JComponent campo) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = fila;
        c.anchor = GridBagConstraints.LINE_END;
        c.insets = new Insets(4, 0, 4, 8);
        add(new JLabel(etiqueta), c);

        c = new GridBagConstraints();
        c.gridx = 1;
        c.gridy = fila++;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(4, 0, 4, 0);
        add(campo, c);
    }

    /** Un componente que ocupa las dos columnas. */
    void agregarAncho(JComponent componente) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = fila++;
        c.gridwidth = 2;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(6, 0, 4, 0);
        add(componente, c);
    }

    static JLabel titulo(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(l.getFont().deriveFont(Font.BOLD, l.getFont().getSize2D() + 6f));
        return l;
    }

    /** Etiqueta para mensajes de error o de exito, ajusta el texto largo. */
    static JLabel estado() {
        JLabel l = new JLabel(" ");
        l.setForeground(COLOR_ERROR);
        return l;
    }

    static void mostrar(JLabel estado, String texto, boolean error) {
        estado.setForeground(error ? COLOR_ERROR : COLOR_OK);
        estado.setText("<html><body style='width:260px'>" + escapar(texto) + "</body></html>");
    }

    /** Boton con aspecto de enlace. */
    static JButton enlace(String texto) {
        JButton b = new JButton("<html><u>" + escapar(texto) + "</u></html>");
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setForeground(new Color(0x1A5FB4));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private static String escapar(String texto) {
        return texto == null ? "" : texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
