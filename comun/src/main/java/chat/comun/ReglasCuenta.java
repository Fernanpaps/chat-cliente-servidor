package chat.comun;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reglas de las cuentas que revisan igual el cliente (para avisar rapido)
 * y el servidor (que es el que manda).
 * Cada metodo {@code validar...} regresa null si esta bien, o el texto del error.
 */
public final class ReglasCuenta {

    public static final int MAX_INTENTOS = 3;
    public static final int MIN_USUARIO = 3;
    public static final int MAX_USUARIO = 30;
    public static final int MIN_CONTRASENA = 4;
    public static final int MAX_CONTRASENA = 64;
    public static final int MAX_PREGUNTA = 200;

    private static final Pattern USUARIO = Pattern.compile("[A-Za-z0-9_]+");

    private ReglasCuenta() {
    }

    public static String validarUsuario(String usuario) {
        if (usuario == null || usuario.isBlank()) {
            return "Escribe un nombre de usuario";
        }
        if (usuario.length() < MIN_USUARIO || usuario.length() > MAX_USUARIO) {
            return "El usuario debe tener entre " + MIN_USUARIO + " y " + MAX_USUARIO + " caracteres";
        }
        if (!USUARIO.matcher(usuario).matches()) {
            return "El usuario solo puede tener letras sin acento, números y guion bajo (_)";
        }
        return null;
    }

    public static String validarContrasena(String contrasena) {
        if (contrasena == null || contrasena.isEmpty()) {
            return "Escribe una contraseña";
        }
        if (contrasena.length() < MIN_CONTRASENA || contrasena.length() > MAX_CONTRASENA) {
            return "La contraseña debe tener entre " + MIN_CONTRASENA + " y " + MAX_CONTRASENA + " caracteres";
        }
        return null;
    }

    public static String validarPregunta(String pregunta, String respuesta) {
        if (pregunta == null || pregunta.isBlank()) {
            return "Escribe una pregunta de seguridad";
        }
        if (pregunta.length() > MAX_PREGUNTA) {
            return "La pregunta es demasiado larga";
        }
        if (respuesta == null || normalizarRespuesta(respuesta).isEmpty()) {
            return "Escribe la respuesta a tu pregunta de seguridad";
        }
        return null;
    }

    /**
     * La respuesta de seguridad se compara sin importar mayusculas, acentos
     * ni espacios de mas: "  Ciudad de MÉXICO " = "ciudad de mexico".
     */
    public static String normalizarRespuesta(String respuesta) {
        String sinAcentos = Normalizer.normalize(respuesta, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinAcentos.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
