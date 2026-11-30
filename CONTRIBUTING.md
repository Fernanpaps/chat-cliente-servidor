# Cómo trabajar en el repositorio

**Nadie sube directo a `main`.** `main` siempre debe funcionar. Cada quien trabaja
en su propia rama y pide que su cambio entre con un **Pull Request (PR)**. Los
dueños del repositorio lo revisan, lo prueban y, si funciona, lo aprueban.

## Reglas
1. Una rama por tarea. Nombre: `integrante-N/descripcion`,
   por ejemplo `integrante-4/login` o `integrante-8/historial-amigos`.
2. Toca solo los paquetes de tu módulo. Si necesitas cambiar algo compartido
   (`comun/`, `bd/esquema.sql`, `TipoMensaje`), avísalo en el grupo y en el PR.
3. Antes de abrir el PR: **Clean and Build** sin errores y prueba tu parte con el
   servidor y al menos dos clientes.
4. PRs pequeños y seguido. Es mejor que uno gigante al final.
5. Nunca subas contraseñas, `target/` ni archivos `nbproject/private`.

## Paso a paso en NetBeans

### 1. Actualizar tu copia antes de empezar
Clic derecho en el proyecto → **Git → Branch/Tag → Switch to Branch…** → `main`.
Luego **Git → Remote → Pull…** para traer lo último.

### 2. Crear tu rama
**Git → Branch/Tag → Create Branch…** → nombre `integrante-N/lo-que-haces`
→ marca **Checkout Created Branch**.

### 3. Trabajar y guardar avances (commit)
Cuando algo funcione: **Git → Commit…**, escribe un mensaje claro
(por ejemplo "Bloqueo de cuenta tras 3 intentos") y dale Commit.

### 4. Subir tu rama (push)
**Git → Remote → Push…** → elige tu rama → Finish.
La primera vez te pide usuario y contraseña de GitHub: usa tu usuario y un
**token** (GitHub ya no acepta la contraseña normal). Se crea en
GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)
con el permiso `repo`.

### 5. Abrir el Pull Request
Entra a https://github.com/Fernanpaps/chat-cliente-servidor. Aparece un botón
amarillo **Compare & pull request**. Llena la plantilla (qué hiciste y cómo lo
probaste) y dale **Create pull request**.

### 6. Revisión
Si te piden cambios, corrígelos en la misma rama, haz commit y push otra vez:
el PR se actualiza solo. Cuando lo aprueben se une a `main`.

### 7. Si `main` cambió mientras trabajabas
Trae `main` a tu rama: **Git → Remote → Pull…**, elige `origin/main` y haz
merge. Si hay conflictos, NetBeans los marca en rojo: **Git → Resolve Conflicts**.
Si no sabes qué conservar, pregunta antes de borrar código de otro.

## Con la terminal (opcional)
```
git checkout main
git pull
git checkout -b integrante-4/login
# ... trabajar ...
git add .
git commit -m "Bloqueo de cuenta tras 3 intentos"
git push -u origin integrante-4/login
```
