package chat.cliente.grupos;

import chat.cliente.usuarios.ModeloUsuarios;
import chat.comun.Mensaje;
import chat.comun.TipoMensaje;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;

/**
 * Crear un grupo: nombre y a quien invitar (al menos 2, porque el grupo
 * necesita minimo 3 integrantes contando al dueno).
 */
public class DialogoCrearGrupo extends JDialog {

    private final GestorGrupos gestor;
    private final JTextField campoNombre = new JTextField(20);
    private final ModeloUsuarios usuarios = new ModeloUsuarios();
    private final JList<String> lista = new JList<>(usuarios);
    private final JButton botonCrear = new JButton("Crear grupo");
    private final JButton botonCancelar = new JButton("Cancelar");
    private final JLabel estado = new JLabel(" ");

    public DialogoCrearGrupo(Window duena, GestorGrupos gestor) {
        super(duena, "Crear grupo", ModalityType.APPLICATION_MODAL);
        this.gestor = gestor;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        lista.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        lista.setVisibleRowCount(10);

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT));
        arriba.add(new JLabel("Nombre del grupo:"));
        arriba.add(campoNombre);

        JPanel centro = new JPanel(new BorderLayout(0, 4));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        centro.add(new JLabel("<html>Invitar a tus amigos (mínimo 2; usa Ctrl+clic para elegir varios).<br>"
                + "<small>Las invitaciones pendientes cuentan para el mínimo de 3 integrantes.</small></html>"),
                BorderLayout.NORTH);
        centro.add(new JScrollPane(lista), BorderLayout.CENTER);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(botonCancelar);
        botones.add(botonCrear);
        JPanel abajo = new JPanel(new BorderLayout());
        estado.setBorder(BorderFactory.createEmptyBorder(4, 12, 0, 12));
        estado.setForeground(new Color(0xB3261E));
        abajo.add(estado, BorderLayout.NORTH);
        abajo.add(botones, BorderLayout.SOUTH);

        getContentPane().add(arriba, BorderLayout.NORTH);
        getContentPane().add(centro, BorderLayout.CENTER);
        getContentPane().add(abajo, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(botonCrear);
        setSize(380, 420);
        setLocationRelativeTo(duena);

        botonCrear.addActionListener(e -> crear());
        botonCancelar.addActionListener(e -> dispose());
        cargarUsuarios();
    }

    /** Un grupo es un conjunto de amigos: solo se ofrecen los amigos (conectados y desconectados). */
    private void cargarUsuarios() {
        gestor.getConexion().peticion(new Mensaje(TipoMensaje.LISTA_AMIGOS), r -> {
            if (r.getTipo() == TipoMensaje.OK) {
                List<String> todos = new ArrayList<>(r.getLista("conectados"));
                todos.addAll(r.getLista("desconectados"));
                usuarios.poner(todos);
            }
        });
    }

    private void crear() {
        String nombre = campoNombre.getText().trim();
        List<String> invitados = lista.getSelectedValuesList();
        if (nombre.isEmpty()) {
            estado.setText("Escribe el nombre del grupo");
            return;
        }
        if (invitados.size() < 2) {
            estado.setText("Elige al menos 2 personas para invitar");
            return;
        }
        botonCrear.setEnabled(false);
        gestor.crear(nombre, invitados, r -> {
            botonCrear.setEnabled(true);
            if (r.getTipo() == TipoMensaje.OK) {
                dispose();
            } else {
                estado.setText(r.get("texto"));
            }
        });
    }
}
