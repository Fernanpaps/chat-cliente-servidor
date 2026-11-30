package chat.cliente.usuarios;

import javax.swing.DefaultListModel;

/**
 * Lista de nombres para un JList que siempre se mantiene en orden
 * alfabetico y sin repetidos.
 */
public class ModeloUsuarios extends DefaultListModel<String> {

    /** Agrega el usuario en su lugar (si no estaba ya). */
    public void agregar(String usuario) {
        int i = 0;
        while (i < size()) {
            int cmp = get(i).compareToIgnoreCase(usuario);
            if (cmp == 0 && get(i).equals(usuario)) {
                return;
            }
            if (cmp > 0) {
                break;
            }
            i++;
        }
        add(i, usuario);
    }

    public void quitar(String usuario) {
        removeElement(usuario);
    }

    /** Reemplaza todo el contenido. */
    public void poner(Iterable<String> usuarios) {
        clear();
        for (String u : usuarios) {
            agregar(u);
        }
    }
}
