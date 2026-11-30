package chat.comun;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Lee un archivo .properties. Primero busca el archivo junto al programa
 * (carpeta donde se ejecuta) y si no existe usa el que viene dentro del .jar.
 *
 * Asi cada quien puede cambiar la IP del servidor o la contrasena de MySQL
 * sin tocar el codigo ni subir sus datos a GitHub.
 */
public final class Configuracion {

    private Configuracion() {
    }

    public static Properties cargar(String nombreArchivo) {
        Properties props = new Properties();
        try (InputStream interno = Configuracion.class.getClassLoader().getResourceAsStream(nombreArchivo)) {
            if (interno != null) {
                props.load(interno);
            }
            Path externo = Path.of(nombreArchivo);
            if (Files.exists(externo)) {
                try (InputStream in = Files.newInputStream(externo)) {
                    props.load(in);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + nombreArchivo, e);
        }
        return props;
    }
}
