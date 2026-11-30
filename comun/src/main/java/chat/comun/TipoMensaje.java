package chat.comun;

/**
 * Todos los tipos de peticiones y eventos del sistema.
 * Cada integrante agrega aqui los tipos que necesite su modulo
 * (avisando en su Pull Request).
 */
public enum TipoMensaje {

    // Respuestas genericas del servidor
    OK,
    ERROR,

    // Integrante 4 - Acceso y cuentas
    LOGIN,
    REGISTRO,
    CUENTA_BLOQUEADA,
    RECUPERAR_ACCESO,
    LOGOUT,
    ELIMINAR_CUENTA,

    // Integrante 5 - Lista global y presencia
    LISTA_USUARIOS,
    USUARIO_CONECTADO,
    USUARIO_DESCONECTADO,
    USUARIO_CREADO,
    USUARIO_ELIMINADO,

    // Integrante 6 - Chat de Usuarios (temporal)
    MENSAJE_USUARIO,
    HISTORIAL_USUARIO,

    // Integrante 7 - Amistades e invitaciones
    INVITACION_AMISTAD,
    RESPUESTA_AMISTAD,
    ELIMINAR_AMIGO,
    LISTA_AMIGOS,

    // Integrante 8 - Chat de Amigos (persistente)
    MENSAJE_AMIGO,
    HISTORIAL_AMIGO,

    // Integrante 9 - Administracion de grupos
    CREAR_GRUPO,
    INVITACION_GRUPO,
    RESPUESTA_GRUPO,
    AGREGAR_MIEMBRO,
    ELIMINAR_MIEMBRO,
    RENOMBRAR_GRUPO,
    ELIMINAR_GRUPO,
    SALIR_GRUPO,
    LISTA_GRUPOS,

    // Integrante 10 - Chat de Grupos
    MENSAJE_GRUPO,
    HISTORIAL_GRUPO
}
