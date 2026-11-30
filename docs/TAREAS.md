# Reparto de la documentación

Cada quien tiene un **issue** asignado con su tarea y un **prompt listo** para pedirle ayuda a una IA.
Todo se sube como Pull Request a `docs/` (los pasos vienen en cada issue). **No se toca el código.**

| Usuario de GitHub | Integrante | Caso de uso y diagrama de secuencia | Sección compartida | Issue |
|---|---|---|---|---|
| ElliotOnGod | 1 | Enviar un mensaje a un usuario conectado | Diagrama de clases | [#10](https://github.com/Fernanpaps/chat-cliente-servidor/issues/10) |
| Gabygaby11 | 4 | Iniciar sesión (bloqueo y recuperar acceso) | Problemática | [#11](https://github.com/Fernanpaps/chat-cliente-servidor/issues/11) |
| ELI2116 | 3 | Registrar una cuenta nueva | Diagrama de la base de datos | [#12](https://github.com/Fernanpaps/chat-cliente-servidor/issues/12) |
| a22300961-sys | 5 y 6 | Lista global y chat con un conectado | Requisitos mínimos e instalación | [#13](https://github.com/Fernanpaps/chat-cliente-servidor/issues/13) |
| a22100171-creator | 7 y 8 | Agregar amigo y chatear aunque esté desconectado | Descripción del sistema | [#14](https://github.com/Fernanpaps/chat-cliente-servidor/issues/14) |
| xiomijinxiomi | 9 | Crear un grupo e invitar amigos | ¿Cómo se usa? (parte 1) | [#15](https://github.com/Fernanpaps/chat-cliente-servidor/issues/15) |
| XDAura67 | 10 | Mensaje a un grupo y leer su historial | ¿Cómo se usa? (parte 2) | [#16](https://github.com/Fernanpaps/chat-cliente-servidor/issues/16) |
| Fernanpaps | 2 | Conectarse al servidor y recibir avisos en tiempo real | Portadas, índices, juntar todo en el PDF y revisar los PRs | — |

**Todos** escriben además su **conclusión** (`docs/<usuario>/conclusion.md`) con sus propias palabras.

Los integrantes que no están en GitHub también necesitan su caso de uso, su diagrama de secuencia y su conclusión.
Casos de uso que quedan libres: *Eliminar un amigo*, *Salir de un grupo*, *Eliminar mi cuenta*, *Ver el historial del servidor*.

## Estructura

```
docs/
├── <usuario>/            caso-de-uso.md, diagrama-secuencia.md, conclusion.md
└── secciones/            problematica.md, diagrama-clases.md, diagrama-bd.md,
                          descripcion-sistema.md, requisitos.md, instalacion.md,
                          como-se-usa-1.md, como-se-usa-2.md
```

Los diagramas van en Mermaid (GitHub los dibuja solo). Para el PDF se exportan como PNG en https://mermaid.live.

## Orden del PDF
**1ra parte (desarrollador):** portada, índice, problemática, casos de uso (uno por integrante),
diagramas de secuencia (uno por integrante), diagrama de clases, diagrama de la BD, conclusiones.

**2da parte (cliente):** portada, índice, descripción del sistema, requisitos mínimos, instalación, ¿cómo se usa?.
