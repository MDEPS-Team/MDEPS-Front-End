# Especificación técnica de red y datos para Flutter

## 1. Backend y autenticación

### URL base

```text
https://mdeps-back-end-production-1d49.up.railway.app/
```

Configuración Android actual:

- Cliente HTTP: OkHttp 4.12.0.
- Cliente REST: Retrofit 2.11.0.
- Serialización: Gson.
- Logging: cuerpo completo de requests y responses (`BODY`).
- No hay timeouts personalizados.
- `Content-Type` de los requests con body: `application/json`.

### Header `Authorization`

La aplicación Android **no configura actualmente** un interceptor de autenticación ni envía el header:

```http
Authorization: Bearer <token>
```

El access token sí se guarda localmente, pero no se conecta a ningún request posterior porque no existen endpoints protegidos implementados.

Para Flutter, si se incorporan endpoints protegidos, el formato previsto sería:

```http
Authorization: Bearer <valor_de_access_token>
```

Esto debe considerarse una implementación pendiente, no un comportamiento existente en Android.

### Particularidades del token

- La respuesta de login puede entregar el token como `token` o `accessToken`.
- Tiene prioridad `token`.
- Si `token` está vacío o ausente, se usa `accessToken`.
- Si ninguno existe, el login se considera inválido.
- El backend no proporciona un refresh token en el DTO conectado.
- Android guarda el mismo access token tanto como `access_token` como `refresh_token`.

## 2. Endpoints REST realmente conectados

Solo existen **dos endpoints Retrofit funcionales**.

| Función | Método | Ruta | Autorización |
|---|---:|---|---|
| Sign-In | `POST` | `/api/v1/authentication/sign-in` | No |
| Sign-Up | `POST` | `/api/v1/authentication/sign-up` | No |

No hay parámetros de ruta, query string ni headers específicos en ninguno; ambos usan exclusivamente un body JSON.

### 2.1 Sign-In

```http
POST https://mdeps-back-end-production-1d49.up.railway.app/api/v1/authentication/sign-in
Content-Type: application/json
```

#### Request DTO exacto

```json
{
  "username": "string",
  "password": "string"
}
```

| Campo | Tipo | Obligatorio | Tratamiento Android |
|---|---|---:|---|
| `username` | string | Sí | Se elimina espacio al inicio y final. |
| `password` | string | Sí | Se envía sin transformación. |

#### Response DTO exacto soportado

```json
{
  "token": "string | null",
  "accessToken": "string | null",
  "username": "string | null",
  "email": "string | null",
  "fullName": "string | null",
  "name": "string | null",
  "role": "string | null",
  "userId": "string | null",
  "id": "string | null"
}
```

Todos los campos son opcionales/nullable para Gson. Sin embargo, debe existir un token no vacío en `token` o `accessToken`.

#### Resolución de campos

| Campo de sesión | Regla |
|---|---|
| Access token | `token`, con fallback a `accessToken`. |
| Username | `username`, con fallback al username enviado. |
| Nombre | `fullName`, luego `name`, luego username transformado, finalmente `"PMO User"`. |
| Email | `email`, luego email conocido durante el registro, luego username si contiene `@`, finalmente vacío. |
| ID | `userId`, luego `id`, luego un ID local determinista `usr-<hash>`. |
| Rol | `role`, con fallback a `"Project Leader"`. |
| Avatar | Siempre queda `null`; el DTO de login no incluye avatar. |

No se define un DTO para errores. Los errores HTTP se convierten en un mensaje local con el código HTTP.

### 2.2 Sign-Up

```http
POST https://mdeps-back-end-production-1d49.up.railway.app/api/v1/authentication/sign-up
Content-Type: application/json
```

#### Request DTO exacto

```json
{
  "fullName": "string",
  "username": "string",
  "role": "string",
  "dateOfBirth": "YYYY-MM-DD",
  "email": "string",
  "password": "string",
  "confirmPassword": "string"
}
```

| Campo | Tipo/formato | Construcción |
|---|---|---|
| `fullName` | string | Nombre y apellido concatenados y recortados. |
| `username` | string | Username ingresado; si está vacío, parte anterior a `@` del email. |
| `role` | string | `"Project Leader"` o `"Enterprise Owner"`. |
| `dateOfBirth` | string ISO-8601 | `YYYY-MM-DD`. |
| `email` | string | Recortado. |
| `password` | string | Sin transformación. |
| `confirmPassword` | string | Sin transformación. |

Campos capturados localmente pero **no enviados** al backend:

- Salutation.
- Teléfono.
- Puesto.
- Especialidad.
- Rango de experiencia.
- Aceptación de términos.

#### Response

Android declara:

```text
Response<Unit>
```

Por tanto:

- Cualquier código `2xx` se considera éxito.
- No se espera ni procesa ningún JSON de respuesta.
- Si el backend devuelve un body, Android lo ignora.
- `400`: datos de registro inválidos.
- `409`: username o email ya utilizado.
- Otros códigos: error genérico con el código HTTP.

Después de un Sign-Up exitoso, Android ejecuta automáticamente el endpoint de Sign-In con el username y password recién registrados.

Si ese login automático falla:

- El registro continúa como completado.
- Se genera y guarda un perfil local.
- No se guarda ningún token.

## 3. Funcionalidades sin endpoint remoto

| Módulo | Estado real |
|---|---|
| Profiles | DataStore local; no existe endpoint de perfil. |
| Projects | Room local; no existe endpoint REST. |
| Tasks/Kanban | Room local; no existe endpoint REST. |
| Risks | Room local; no existe endpoint REST. |
| Milestones | Room local; no existe endpoint REST. |
| Analytics | Calculado desde Room; no existe endpoint REST. |
| Password recovery | Simulación local; no llama al backend. |
| Token refresh | Solo existe una interfaz placeholder, sin anotación HTTP, sin implementación y sin uso. |
| Logout | Borra tokens localmente; no llama al backend. |
| Avatar | URI local de galería; no se sube al backend. |
| Evidencia fotográfica | Archivo local asociado a una tarea; no se sube al backend. |

### Interfaz placeholder no conectada

Existe una definición conceptual de refresh:

```json
{
  "refreshToken": "string"
}
```

con una posible respuesta:

```json
{
  "accessToken": "string",
  "refreshToken": "string"
}
```

Pero no tiene ruta Retrofit, no se instancia y nunca se ejecuta. No debe considerarse un endpoint implementado.

## 4. Almacenamiento local después del login

### DataStore utilizado

```text
Nombre: iam_auth_preferences
Tipo: Preferences DataStore
Cifrado: ninguno
```

No se usa SharedPreferences para la sesión.

### Claves persistidas

| Clave | Tipo | Valor guardado |
|---|---|---|
| `access_token` | string | Token resuelto desde `token` o `accessToken`. |
| `refresh_token` | string | Copia exacta del access token. |
| `profile_user_id` | string | `userId`, `id` o ID local generado. |
| `profile_user_username` | string | Username de respuesta o username solicitado. |
| `profile_user_email` | string | Email resuelto. |
| `profile_user_name` | string | Nombre resuelto. |
| `profile_user_role` | string | Rol recibido o `"Project Leader"`. |
| `profile_avatar_uri` | string | Solo se guarda cuando existe un avatar local no vacío. |

En un login REST normal el avatar resultante es `null`, por lo que `profile_avatar_uri` no se crea ni se reemplaza.

### Restauración y cierre de sesión

- La sesión solo se considera poseedora de token si `access_token` y `refresh_token` existen y no están vacíos.
- El logout elimina únicamente:

```text
access_token
refresh_token
```

- El perfil permanece almacenado después del logout.
- No hay expiración, fecha de emisión ni validación JWT local.
- Los tokens se guardan en DataStore sin cifrado seguro.

## 5. Persistencia local de Projects, Tasks, Risks y Milestones

Estos módulos son offline-first y usan Room.

### Base `pto_database`, versión 2

#### `projects`

| Campo | Tipo |
|---|---|
| `id` | Long autoincremental |
| `name` | string |
| `description` | string |
| `status` | string |

#### `tasks`

| Campo | Tipo/default |
|---|---|
| `id` | Long autoincremental |
| `project_id` | Long, FK a `projects.id`, cascade delete |
| `title` | string |
| `is_completed` | boolean |
| `evidence_photo_uri` | string nullable |
| `status` | string, default `"TODO"` |
| `priority` | string, default `"P2"` |
| `due_date` | Long nullable |
| `assignee` | string nullable |
| `story_points` | integer, default `3` |
| `description` | string nullable |

### Base `gro_database`, versión 1

#### `risks`

| Campo | Tipo |
|---|---|
| `id` | Long autoincremental |
| `project_id` | Long |
| `title` | string |
| `description` | string |
| `severity` | enum convertido a string |
| `status` | enum convertido a string |

#### `milestones`

| Campo | Tipo |
|---|---|
| `id` | Long autoincremental |
| `project_id` | Long |
| `title` | string |
| `target_date` | Long, epoch milliseconds |
| `is_reached` | boolean |

## 6. Funcionalidades adicionales que deben evaluarse para Flutter

### Cámara y galería

- CameraX 1.5.0.
- Solicitud dinámica de permiso `CAMERA`.
- Cámara trasera.
- Preview en pantalla.
- Captura JPEG orientada a minimizar latencia.
- Archivo temporal:

```text
<cache>/pto_evidence_<UUID>.jpg
```

- Se guarda un `file://...` como `evidence_photo_uri` de la tarea.
- No existe upload de fotografías.
- Avatar mediante Photo Picker del sistema, restringido a imágenes.
- Se solicita permiso persistente de lectura sobre la URI seleccionada.
- El avatar se renderiza mediante Coil 2.7.0.

### Biometría

- AndroidX Biometric 1.1.0.
- Autenticadores permitidos:

```text
BIOMETRIC_WEAK | DEVICE_CREDENTIAL
```

- La biometría no valida el token con el backend.
- Tras autenticarse localmente ejecuta un login simulado con credenciales internas.
- Existe un comentario para refresh futuro, pero no está implementado.

### Gráficos

No hay una librería externa de charts.

Los gráficos se dibujan directamente con Compose Canvas:

- Línea y área de tendencias.
- Donut de portafolio.
- Barras e indicadores de progreso.
- Matriz de riesgos y visualizaciones derivadas de datos Room.

En Flutter deben reproducirse con `CustomPainter`, widgets nativos o una librería elegida para ese propósito.

### Archivos y exportación

- Generación local de PDF de proyecto mediante la API nativa `PdfDocument`.
- Compartición y apertura mediante intents y `FileProvider`.
- Exportación de analytics a CSV.
- La opción denominada `PDF_SUMMARY` actualmente genera realmente un archivo `.txt`, no un PDF.
- No existe servicio externo de reportes.

### Trabajo en segundo plano

- WorkManager 2.10.1.
- Trabajo periódico diario para buscar milestones pendientes durante los próximos siete días.
- Las notificaciones todavía son placeholder: se consultan los datos, pero no se publica ninguna notificación.

### Servicios externos

No están conectados:

- Firebase.
- Google Sign-In.
- OAuth externo.
- Cloud Storage.
- Push notifications.
- Maps.
- Servicios de analítica/telemetría.
- Backend adicional distinto de Railway.
