# Guía de estudio: IncidentApp

*Hecha a partir de tu código real (app Android + Flask en PythonAnywhere + MySQL). Examen: martes 24 de noviembre.*

## 1. El proyecto en un minuto

```
Celular (app Android, Java)
   |  Retrofit (HTTP + JSON)
   v
Flask en PythonAnywhere  (https://usatapp.pythonanywhere.com/)
   |  PyMySQL
   v
MySQL (empresas, usuarios, sucursales, activos_ti, incidentes, historial_estados, fotos_incidente, notificaciones_log...)

Servicios extra:  Firebase (push)  ·  Google Maps + GPS  ·  ML Kit (escáner QR)  ·  Room (base local en el celular)
```

**Idea clave:** el sistema es **multiempresa**. Cada usuario pertenece a una empresa (`id_empresa`) y el servidor filtra TODO por esa empresa, tomándola del token. Un usuario nunca ve datos de otra empresa.

**Roles (en la app):** Administrador, Técnico, Solicitante. Existe un cuarto, *Administrador General*, que solo usa el panel web (`templates/admin_general.html`) para gestionar empresas; no usa la app.

## 2. Mapa de archivos de Android

Carpeta base: `app/src/main/java/com/example/py_damb2026ii/`

### Arranque y sesión

| Archivo | Qué hace |
| --- | --- |
| `application/UsatApplication` | Se ejecuta primero al abrir la app. Crea el canal de notificaciones `incidentes`. |
| `SplashActivity` | Pantalla animada (3,5 s). Si hay token guardado va a `MainActivity`, si no a `LoginActivity`. |
| `LoginActivity` | Valida campos, llama a la API, guarda la sesión, registra el token FCM. |
| `MainActivity` | Contenedor de todo: barra inferior, banner offline, botón +, control de roles, abre el detalle desde una notificación. |
| `util/SesionHelper` | Cierra sesión cuando el token vence (error 401): borra caché, token FCM y vuelve al login. |

### Pantallas (Fragments)

| Archivo | Pantalla | Quién la ve |
| --- | --- | --- |
| `IncidentListFragment` | Lista con filtros, buscador y refresco | Todos (cada uno ve lo suyo) |
| `AddIncidentFragment` | Formulario de nuevo incidente (fotos, QR) | Solicitante (botón +) |
| `IncidentDetailFragment` (2490 líneas, el más grande) | Detalle, historial, SLA, fotos, cambio de estado, asignar técnico, QR, «Cómo llegar» | Todos, con botones distintos por rol |
| `MapFragment` | Mapa de sucursales y técnicos | Solo Administrador |
| `AlertsFragment` | Lista de notificaciones guardadas | Todos |
| `ProfileFragment` | Mi perfil + cerrar sesión | Todos |
| `BranchListFragment`, `AddBranchFragment`, `AddCollaboratorFragment` | Gestión de sucursales y colaboradores | Solo Administrador |
| `AdminReportsFragment` | Reportes y métricas con gráficos y fechas | Solo Administrador |

### Capas de datos

| Carpeta | Contenido |
| --- | --- |
| `Interface/JCPyAnyApi` | **Todos los endpoints** de Retrofit en un solo archivo. |
| `model/` | Clases `Requ...` (lo que se envía) y `Rpta...` (lo que responde el servidor). |
| `network/` | `IncidentEntry`, `SucursalEntry`, `NotificacionEntry`...: objetos que usa la interfaz. |
| `repository/IncidentRepository` | Decide si leer de Room o de la API, registra incidentes y sincroniza los pendientes. |
| `viewmodel/IncidentListViewModel` | Estados de la lista (LOADING, SUCCESS...). |
| `local/` | **Room**: `AppDatabase`, entidades y DAOs. |
| `util/` | `SlaHelper` (semáforo), `NetworkMonitor` (conexión), `QrHelper` (escáner), `RefrescoPeriodico` (timer), `WaveView` (animación del splash). |
| `MyFirebaseMessagingService` | Recibe las notificaciones push. |
| `UbicacionTecnicoService` | Servicio GPS del técnico (primer plano). |

### Archivos de recursos importantes (`res/`)

| Archivo | Para qué |
| --- | --- |
| `navigation/nav_graph.xml` | Lista de pantallas (Fragments) y el argumento `id_incidente` del detalle. |
| `layout/fragment_*.xml` | El diseño de cada pantalla. `fragment_incident_list.xml` ↔ `FragmentIncidentListBinding`. |
| `layout/usat_incident_card.xml` | La tarjeta de cada incidente en la lista. |
| `values/strings.xml` | Aquí está `dominioWS` = la URL del servidor. Si cambias de servidor, cambias esta línea. |
| `values/colors.xml`, `themes.xml` | Colores y tema. |
| `AndroidManifest.xml` | Permisos (internet, ubicación, notificaciones), Activities, servicios, la clave de Maps. |
| `app/build.gradle.kts` | Dependencias (Retrofit, Room, Firebase, Maps, Glide, ML Kit). |
| `app/google-services.json` | Conecta la app con tu proyecto Firebase. |

**View Binding:** en vez de `findViewById`, el código usa `binding.nombreDelId`. El nombre sale del `android:id` del XML. Para cambiar un botón: busca su id en el XML y luego `binding.ese_id` en el Java.

## 3. Arranque y sesión (SharedPreferences)

La sesión vive en un archivo llamado `USAT_SP` (SharedPreferences, guarda pares clave-valor en el celular).

| Clave | Qué guarda |
| --- | --- |
| `TOKEN_JWT` | El token. Si no está vacío, hay sesión. |
| `USER_ROLE` | Administrador, Técnico o Solicitante. Controla qué ve cada uno. |
| `USER_NAME` | Nombre visible. También se usa como identificador del caché Room. |
| `USER_ID`, `USER_ID_SUCURSAL`, `USER_SUCURSAL_NOMBRE` | Datos del usuario. |
| `FCM_TOKEN` | Token de notificaciones de este celular. |
| `PENDING_INCIDENT_ID` | Incidente al que ir si tocaron una notificación sin tener sesión. |

**Cerrar sesión** (`MainActivity.salir()` y `SesionHelper`): avisa al servidor que borre el token FCM, borra el token en Firebase, limpia el caché de historial, hace `prefs.edit().clear()`, detiene el servicio GPS y abre `LoginActivity` borrando la pila de pantallas (`FLAG_ACTIVITY_CLEAR_TASK`).

## 4. Login paso a paso

Archivo: `LoginActivity.java`, dentro de `binding.nextButton.setOnClickListener`.

1. Si ya hay `TOKEN_JWT` guardado, salta directo a `MainActivity` (por eso no pide login cada vez).
2. **Validación local:** si usuario o contraseña están vacíos muestra «Ingresa usuario y contraseña» y **no llama a la API**.
3. Deshabilita el botón y cambia el texto a «Ingresando...» (estado *Loading*).
4. Crea un `RequAuth` con `username` y `password` y llama a `api.auth(req)` (POST `/auth`).
5. Respuesta:
   - **401** → «Correo o contraseña incorrectos».
   - **403** → «Tu cuenta no tiene permiso».
   - **500 o más** → «El servidor no está disponible».
   - Sin internet (`onFailure`) → «No se pudo conectar».
   - **Éxito** → guarda token, rol, nombre, id y sucursal en SharedPreferences.
6. Lanza `sincronizarPendientes` (envía incidentes guardados offline), pide el token FCM a Firebase y lo registra en el servidor, y abre `MainActivity`.

**En el servidor** (`flask_app.py`): `authenticate()` busca el usuario por correo, comprueba que esté `activo` y compara la contraseña con `check_password_hash` (en la BD se guarda el hash, nunca la contraseña). Flask-JWT genera el token; `respuesta_auth` agrega al JSON el objeto `user` con el rol. El token dura 30 días (`JWT_EXPIRATION_DELTA`).

**Detalle que te pueden preguntar:** la app **no decodifica** el JWT; lee el rol del campo `user.rol` de la respuesta y lo guarda en `USER_ROLE`. Y el header que se envía es `Authorization: JWT <token>` (no `Bearer`), porque la librería usada es Flask-JWT.

## 5. Navegación y control por rol

`MainActivity` aloja un `NavHostFragment` y usa `nav_graph.xml`. La pantalla de inicio es `IncidentListFragment` (`startDestination`).

- **Barra inferior personalizada** (no es BottomNavigationView): botones `navIncidents`, `navMap`, `navManagement`, `navReports`, `navProfile`. Mapa, Gestión y Reportes se ponen `GONE` si el rol no es Administrador (`esAdministradorEmpresa`).
- `addOnDestinationChangedListener` decide en cada cambio de pantalla: qué botón se resalta, si se ve la toolbar o la barra inferior, el título, y si aparece el **botón + (FAB)**. El FAB solo se muestra en la lista y solo si el rol es Solicitante.
- Navegar a otra pantalla: `navController.navigate(R.id.AddIncidentFragment)`. Con argumento (detalle): `Bundle args` con `id_incidente`.

| Rol | Qué ve en la app |
| --- | --- |
| Solicitante | Sus incidentes, botón +, detalle de solo lectura, alertas, perfil. |
| Técnico | Solo los incidentes asignados a él; en el detalle: Cambiar estado, Verificar equipo (QR), Cómo llegar. |
| Administrador | Todos los de su empresa; en el detalle: asignar técnico, cambiar prioridad, cerrar o reabrir; además Mapa, Gestión (sucursales y colaboradores) y Reportes. |

**Importante:** el control por rol se hace en **dos sitios**. En la app (mostrar u ocultar botones) y en el servidor (cada endpoint revisa `current_identity.rol`). El servidor es el que realmente protege.

## 6. La capa de red (Retrofit)

- **`JCPyAnyApi`** es una interfaz: cada método es un endpoint. `@POST("auth")`, `@GET("api_obtenerIncidentes")`, `@PUT("api_cambiarEstadoIncidente/{p_id}")`, etc. Parámetros: `@Header` (token), `@Path` (en la URL), `@Body` (JSON), `@Multipart` + `@PartMap` + `@Part` (formulario con fotos).
- Cada llamada hace: `new Retrofit.Builder().baseUrl(getString(R.string.dominioWS)).addConverterFactory(GsonConverterFactory.create()).build().create(JCPyAnyApi.class)`. Gson convierte JSON a clases Java y viceversa.
- `call.enqueue(new Callback<>() {...})` ejecuta en segundo plano; `onResponse` y `onFailure` regresan en el hilo principal. `execute()` es la versión síncrona (solo se usa dentro del Repository, en un hilo aparte).

**Formato de respuesta del servidor (siempre igual):**

```
{ "code": 1, "data": {...}, "msge": "mensaje" }
```

`code = 1` éxito, `code = 0` error de validación (con `msge` explicando), `code = -1` excepción del servidor. Por eso en la app se ve siempre `response.isSuccessful() && body.getCode() == 1`.

**Manejo del 401:** si cualquier llamada devuelve 401 (token vencido), se llama `SesionHelper.cerrarSesionPorVencimiento()`.

## 7. Lista de incidentes (el flujo MVVM completo)

Es la **única pantalla que usa la arquitectura completa** Fragment → ViewModel → Repository → Room/Retrofit.

1. `IncidentListFragment.onResume()` llama `cargar()`: sincroniza pendientes y luego `viewModel.cargarIncidentes(token, userCacheId)`.
2. `IncidentListViewModel` pone el estado en `LOADING` y llama a `IncidentRepository.cargarIncidentes`.
3. **Repository (primero Room, luego API):**
   - Lee Room (`incidenteDao().getIncidentesPorUsuario`) y los pendientes offline. Si hay datos, los devuelve ya con `isFromCache = true`.
   - Llama a la API. Si responde bien: `deleteByUsuario` + `insertAll` en Room y devuelve datos con `isFromCache = false`.
   - Si la API falla: devuelve lo que había en caché con un mensaje de error.
4. El ViewModel traduce eso a un **estado** (`LOADING, SUCCESS, ERROR, EMPTY, MODO_CACHE, AUTH_EXPIRED`) y publica la lista en `LiveData`.
5. El Fragment **observa** el `LiveData` (`observe(getViewLifecycleOwner(), ...)`): al llegar datos los guarda en `datos` y llama a `filtrar()`.

**Filtros (se hacen en el celular, no en el servidor):** `filtroEstado`, `filtroPrioridad` y el buscador. `filtrar()` recorre `datos` y deja los que cumplan los tres a la vez; luego `adapter.updateData(salida)`. Si no queda ninguno muestra «No hay incidentes para mostrar» o «No hay coincidencias con los filtros». El buscador revisa título, descripción, código e id.

**Qué ve cada rol lo decide el servidor** (`api_obtenerIncidentes`): Técnico `id_tecnico = yo`, Solicitante `id_solicitante = yo`, Administrador todos los de su empresa.

**Refresco:** swipe para actualizar (`SwipeRefreshLayout`) y cada 30 s automático (`RefrescoPeriodico(30000, ...)`, que usa un Handler; se detiene en `onPause`).

**Adapter:** `IncidentCardRecyclerViewAdapter` infla `usat_incident_card.xml`, pinta prioridad, estado y semáforo SLA por cada fila, y al tocar abre el detalle con `id_incidente`.

## 8. Registro de un incidente

Archivo: `AddIncidentFragment.insertarIncidente()`.

**Validaciones en la app:**

| Qué | Cómo |
| --- | --- |
| Título y descripción | Si alguno está vacío: Snackbar «Complete el título y la descripción» y no envía. |
| Categoría y prioridad | Son Spinners (siempre tienen un valor). Prioridad «Media» por defecto; si el texto contiene Alta o Baja, la cambia. |
| Categoría «Otro» | El texto adicional se añade a la descripción. |
| Fotos | Máximo **2** (`MAX_FOTOS`), cada una comprimida a máximo **5 MB** (`comprimirFoto`). Cámara o galería. |
| Doble envío | El botón se deshabilita y cambia a «Enviando...». |

**QR:** botón «Escanear» → `QrHelper.escanearQr` (ML Kit, ver sección 12) → `consultarActivoQR(codigo)` → GET `api_obtenerActivoQR/{codigo}`. Si existe, guarda `idActivoSeleccionado` y muestra el nombre. Sin internet, guarda el texto del QR en `codigoQrPendiente` («se validará al sincronizar»).

**Envío:** `IncidentRepository.registrarIncidente` arma un multipart (`titulo, descripcion, categoria, prioridad, id_sucursal, id_activo` + partes `fotos`) y llama POST `api_registrarIncidente`. Éxito → Snackbar «Incidente registrado correctamente».

**Validaciones en el servidor** (`api_registrarIncidente`): solo rol Solicitante; título y descripción obligatorios; categoría y prioridad dentro de los valores permitidos; máximo 2 fotos; cada foto: extensión JPG/JPEG/PNG/WEBP, no vacía, máximo 5 MB y **se comprueba el contenido real del archivo** (firma de bytes), no solo la extensión. El código del ticket (`INC-0001`...) se genera por empresa con una tabla contador bloqueada (`FOR UPDATE`) para que no se repita.

**Detalle que te pueden preguntar:** el servidor **ignora la sucursal que manda la app** y usa la sucursal de la cuenta del solicitante (`current_identity.id_sucursal`). Si la cuenta no tiene sucursal, rechaza el registro.

## 9. Detalle del incidente y cambio de estado

Archivo: `IncidentDetailFragment`. Recibe `id_incidente` y llama GET `api_obtenerIncidente/{id}`, que devuelve incidente + historial + fotos + activo.

- **`mostrarIncidente()`** pinta todo y decide qué botones se ven según el rol (`USER_ROLE`) y el estado (`estadoActual`).
- **Historial:** línea de tiempo con estado anterior → nuevo, usuario, fecha y comentario (`mostrarHistorial`, `crearItemHistorial`). También se guarda en Room (`historialDao`) para verlo offline.
- **Fotos:** `mostrarFotos`; la URL se arma con `construirUrlFoto` (dominio + ruta guardada en el servidor).

### Cambio de estado del técnico (flujo que más te van a preguntar)

1. Botón «Cambiar estado» → `mostrarDialogoCambioEstado()`.
2. Calcula el siguiente estado: **Abierto → En proceso → Resuelto** (el técnico no puede saltar).
3. Muestra un diálogo con un campo de comentario. Al pulsar Guardar: **si el comentario está vacío** → `setError("El comentario es obligatorio")` y no avanza (validación local).
4. `enviarCambioEstado()` → PUT `api_cambiarEstadoIncidente/{id}` con `{estado, comentario}`.
5. Éxito: Snackbar y `cargarDetalle()` otra vez para refrescar.

**En el servidor** (`api_cambiarEstadoIncidente`), en este orden: comentario obligatorio, rol (Técnico o Administrador), empresa, estados permitidos (Técnico solo `En proceso` y `Resuelto`), el incidente existe en su empresa (`SELECT ... FOR UPDATE`), si es técnico debe ser **su** incidente, no puede repetir el mismo estado, un resuelto o cerrado ya no admite cambios del técnico, y el administrador puede reabrir **una sola vez**.

**Transacción (pregunta típica):** dentro del mismo bloque se hace `UPDATE incidentes` (estado y `fecha_resolucion`), `UPDATE ubicaciones_tecnicos` (deja de compartir GPS) e `INSERT historial_estados`, y recién entonces `objcon.commit()`. Si algo falla, el `except` hace `rollback()` y no se guarda nada. Después del commit se envían los push.

### Administrador

`guardarCambiosAdmin()` → asignar técnico (PUT `api_asignarTecnico/{id}`, lista de técnicos por `cargarTecnicosInline`), cambiar prioridad (PUT `api_cambiarPrioridadIncidente/{id}`), `cerrarIncidenteAdmin()` y `reabrirIncidenteAdmin()`. Un incidente Resuelto o Cerrado ya no se puede editar (`incidenteFinalizado()`).

## 10. Semáforo SLA

Archivo: `util/SlaHelper.java`. **Se calcula en el celular**, no en el servidor.

- `horasLimite(prioridad)`: **Alta 4 h, Media 24 h, Baja 72 h**.
- `calcularSla(prioridad, estado, fechaRegistro, ahora)`:
  - Si el estado es Resuelto o Cerrado → `SLA_FINALIZADO` (gris).
  - `restante = límite - (ahora - fechaRegistro)`.
  - `restante < 0` → **ROJO**. `restante < 25 % del límite` → **AMARILLO**. Si no → **VERDE**.
- `parsearFecha()` convierte la fecha del servidor (formato «Tue, 27 Oct 2026 10:24:00 GMT») a milisegundos.
- `textoSla()` arma el texto «SLA: quedan 2 h 15 min» o «SLA vencido hace...».

**Ejemplo:** prioridad Alta (4 h = 240 min), registrado hace 3 h 10 min → quedan 50 min. 25 % de 240 = 60 min, y 50 < 60 → **AMARILLO**.

Se usa en dos sitios: la tarjeta de la lista (`IncidentCardRecyclerViewAdapter`) y el detalle (`actualizarSlaDetalle`).

## 11. Room y modo offline

**Carpeta `local/`.** Room = base de datos SQLite dentro del celular, con tres piezas: **Entity** (la tabla), **DAO** (las consultas) y **Database** (junta todo).

| Entity (tabla) | Para qué |
| --- | --- |
| `IncidenteEntity` (`incidentes_cache`) | Copia de la lista para verla sin internet. |
| `HistorialEntity` | Copia del historial de cada incidente. |
| `SolicitudPendienteEntity` (`solicitudes_pendientes`) | Incidentes creados **sin conexión**, esperando enviarse. |
| `ActivoIncidenteEntity` (`activos_incidente_cache`) | Copia del equipo asociado a cada incidente. |

`AppDatabase` está en **versión 3** con dos migraciones: 1→2 creó la tabla de activos, 2→3 agregó la columna `codigo`. **Regla de examen:** si te piden agregar un campo a una Entity, tienes que subir `version`, escribir una `Migration` con `ALTER TABLE ... ADD COLUMN` y registrarla en `addMigrations(...)`. (Si no, la app se cierra al abrir porque Room detecta que el esquema cambió. Para pruebas rápidas también puedes desinstalar la app del celular.)

**Los DAO usan `@Query`** (ej. `SELECT * FROM incidentes_cache WHERE id_usuario_cache = :id`), `@Insert(onConflict = REPLACE)` y borrados. **Room no se puede usar en el hilo principal**, por eso el Repository tiene un `ExecutorService` de un solo hilo.

### Flujo offline de registro

1. El usuario envía el formulario sin internet → Retrofit falla (`onFailure`).
2. `guardarOffline()`: copia las fotos a `filesDir/pendientes/` y guarda una fila `SolicitudPendienteEntity` con estado `Pendiente`.
3. El usuario ve el mensaje «Sin conexión: se enviará automáticamente...». En la lista aparece como «Pendiente de sincronización».
4. **Cuándo se sincroniza** (`sincronizarPendientes`): al iniciar sesión, cuando `NetworkMonitor` detecta que volvió internet (en `MainActivity`), y al abrir la lista.
5. Por cada pendiente: marca `Enviando`, si guardó un QR sin `id_activo` lo consulta primero, arma el multipart y lo envía de forma síncrona. Éxito → borra fotos y fila. Falla de red → vuelve a `Pendiente` y detiene el ciclo. Rechazo del servidor → estado `Error: <mensaje>`. Un `AtomicBoolean isSyncing` evita dos sincronizaciones a la vez.

**Banner offline:** `util/NetworkMonitor` es un `LiveData<Boolean>` que usa `ConnectivityManager.NetworkCallback`. `MainActivity` lo observa y muestra u oculta `bannerOffline`.

## 12. Servicios externos

### Firebase (notificaciones push)

1. **Login:** `FirebaseMessaging.getInstance().getToken()` → se guarda en `FCM_TOKEN` y se envía a POST `api_registrarFcmToken`. El servidor lo guarda en `usuarios.fcm_token` (y se lo quita a otro usuario que lo tuviera, porque un celular pertenece al último que inició sesión). Si Firebase renueva el token, `MyFirebaseMessagingService.onNewToken` lo vuelve a registrar.
2. **Evento en el servidor:** al cambiar estado o asignar técnico se llaman `notificar_cambio_estado`, `notificar_asignacion` o `notificar_administradores` (`fcm_service.py`). `enviar_push` busca el token del usuario y envía un mensaje **solo de datos** (`id_incidente, titulo, cuerpo, tipo`) con prioridad alta. Guarda un registro en `notificaciones_log` y la notificación para la pantalla Alertas.
3. **En la app:** `onMessageReceived` lee los datos y construye la notificación en el canal `incidentes` (creado en `UsatApplication`). Como el mensaje es *solo de datos*, este método se ejecuta tanto en primer como en segundo plano.
4. **Al tocar la notificación:** un `PendingIntent` abre `MainActivity` con el extra `id_incidente`; `procesarIntentNotificacion()` navega a `IncidentDetailFragment`. Si no había sesión, guarda `PENDING_INCIDENT_ID` para ir al detalle después de iniciar sesión.
5. **Logout:** POST `api_eliminarFcmToken` y `deleteToken()`.

Piezas de configuración: `google-services.json`, plugin `google.gms.google-services`, el `<service>` en el Manifest, y el permiso `POST_NOTIFICATIONS` (Android 13+, se pide en `MainActivity.solicitarPermisoNotificaciones`). En el servidor, las credenciales de Firebase Admin están en `secrets/`.

### Google Maps y GPS

- **`MapFragment`** (solo Administrador): en `onMapReady` configura el mapa, aplica el estilo de `res/raw/map_style.json`, carga sucursales (`api_listarSucursales`) con marcadores, incidentes (para contar los abiertos por sucursal) y las ubicaciones de técnicos (`api_ubicacionesTecnicos`, se actualiza periódicamente). Al tocar un marcador, `setOnMarkerClickListener` muestra la tarjeta de esa sucursal o técnico.
- **Ubicación del técnico:** cuando el técnico pone un incidente **En proceso**, el detalle pide permiso y arranca `UbicacionTecnicoService`, un **servicio en primer plano** (con notificación fija, `foregroundServiceType=location`). Usa `FusedLocationProviderClient`: pide ubicación cada 30 s (mínimo 15 s, o 15 m de movimiento) y la envía con POST `api_actualizarUbicacionTecnico`. Se detiene al Resolver o Cerrar. *(Diferencia con el enunciado: es automático al pasar a En proceso, no un botón «compartir».)*
- **«Cómo llegar»** (`abrirRutaSucursal`): valida que existan las coordenadas de la sucursal y que estén en rango (lat -90..90, lon -180..180); luego lanza un `Intent ACTION_VIEW` con la URL `https://www.google.com/maps/dir/?api=1&destination=lat,lon`, que abre la app de Google Maps.

### Lector QR (ML Kit)

`util/QrHelper.escanearQr(context, listener)` usa `GmsBarcodeScanning` (librería `play-services-code-scanner`): abre el escáner de Google, sin permiso de cámara propio. Devuelve el texto del QR (`getRawValue`), que es el **código del activo** (por ejemplo ACT-001). Se usa en dos sitios:

- **Registro:** el código se consulta a la API y el activo queda asociado al incidente.
- **Detalle (técnico):** «Verificar equipo» → `verificarActivoEscaneado`: consulta el activo y compara `activo.id == idActivoEsperado`. Muestra «Equipo correcto: ...» o «El equipo escaneado no coincide con el del incidente».

## 13. Administración (sucursales, colaboradores, reportes)

| Pantalla | Validaciones |
| --- | --- |
| `AddBranchFragment` | Nombre y dirección obligatorios; latitud y longitud obligatorias, numéricas y en rango (-90..90 y -180..180). Error con `setError` en cada campo. |
| `AddCollaboratorFragment` | Nombre obligatorio; correo válido (`Patterns.EMAIL_ADDRESS`); contraseña de **mínimo 8 caracteres**. |
| `AdminReportsFragment` | Selector de fechas (`DatePickerDialog`) y filtro por sucursal; llama a `api_estadisticasAdministrador` con `fecha_inicio`, `fecha_fin`, `id_sucursal` y dibuja gráficos con esos datos. |

## 14. Backend Flask (PythonAnywhere)

Carpeta `mysite/home/UsatApp/mysite/`:

| Archivo | Qué contiene |
| --- | --- |
| `flask_app.py` | Crea la app, configura Flask-JWT (`authenticate`, `identity`), define `/` y `/panel` (panel web) e importa todos los controladores. |
| `bd.py` | `obtener_conexion()`: conexión a MySQL con PyMySQL. |
| `bd.sql` | Script que crea todas las tablas. |
| `controladores/incidentes_routes.py` | Incidentes, historial, notificaciones, estadísticas (el archivo más grande). |
| `controladores/usuarios_routes.py` | Alta, modificación, baja y reactivación de usuarios, búsqueda por rol, `api_miPerfil`. |
| `controladores/sucursales_routes.py`, `activos_routes.py`, `empresas_routes.py` | CRUD de sucursales, activos QR y empresas. |
| `controladores/ubicaciones_routes.py` | GPS de técnicos. |
| `controladores/fcm_routes.py`, `fcm_service.py` | Registro de token y envío de push con Firebase Admin. |
| `templates/admin_general.html`, `static/` | Panel web del Administrador General; `static/uploads/incidentes/` guarda las fotos. |

**Patrón de TODOS los endpoints:**

```
@app.route("/api_xxx", methods=['GET'])
@jwt_required()                      # exige token
def api_xxx():
    # 1) validar rol con current_identity.rol
    # 2) tomar id_empresa de current_identity
    # 3) cursor.execute(sql, (parametros))   <- parámetros %s, evita inyección SQL
    # 4) commit si escribe, rollback si falla
    # 5) return jsonify({"code":1, "data":..., "msge":...})
```

`current_identity` es el usuario dueño del token (lo reconstruye la función `identity()` leyendo la BD en cada petición).

**Endpoints que usa la app:** `auth`, `api_obtenerIncidentes`, `api_obtenerIncidente/<id>`, `api_registrarIncidente`, `api_cambiarEstadoIncidente/<id>`, `api_asignarTecnico/<id>`, `api_cambiarPrioridadIncidente/<id>`, `api_obtenerActivoQR/<codigo>`, `api_buscarUsuarioRol/<rol>`, `api_obtenerTecnicosIncidente/<id>`, `api_listarSucursales`, `api_insertarSucursal`, `api_eliminarSucursal/<id>`, `api_listarUsuarios`, `api_insertarUsuario`, `api_miPerfil`, `api_obtenerNotificaciones`, `api_contarNotificacionesPendientes`, `api_marcarNotificacionLeida/<id>`, `api_marcarNotificacionesLeidas`, `api_registrarFcmToken`, `api_eliminarFcmToken`, `api_actualizarUbicacionTecnico`, `api_ubicacionesTecnicos`, `api_estadisticasAdministrador`.

**Tablas:** `empresas`, `usuarios` (rol, `fcm_token`, `activo`), `sucursales` (latitud y longitud), `activos_ti` (`codigo_qr` único), `incidentes` (estado, prioridad, `id_tecnico`, `fecha_registro`, `fecha_resolucion`), `historial_estados`, `fotos_incidente`, `notificaciones_log`, `ubicaciones_tecnicos`, `secuencia_incidentes`. Las llaves foráneas compuestas `(id_empresa, id)` obligan a que solicitante, técnico, sucursal y activo sean de la **misma empresa** que el incidente.

## 15. Resumen: ¿dónde se valida cada cosa?

| Dato | En la app | En el servidor |
| --- | --- | --- |
| Login | Campos vacíos | Correo existe, usuario activo, hash de contraseña |
| Nuevo incidente | Título y descripción no vacíos, máx. 2 fotos, 5 MB | Rol Solicitante, título y descripción, categoría, prioridad, nº y contenido de fotos |
| Cambio de estado | Comentario no vacío, secuencia Abierto → En proceso → Resuelto | Comentario, rol, empresa, estado permitido, incidente del técnico, reaperturas |
| Colaborador | Nombre, correo con formato, contraseña mínimo 8 | (revisa `api_insertarUsuario`) |
| Sucursal | Nombre, dirección, coordenadas en rango | (revisa `api_insertarSucursal`) |
| Sesión | 401 → cierra sesión | `@jwt_required()` en cada ruta |

## 16. Recetas de cambios en vivo

Practica estas. Cada una dice **qué archivo y qué método** tocar.

1. **Cambiar las horas del SLA (ej. Alta = 2 h).** `util/SlaHelper.horasLimite()`. Para cambiar el 25 % del amarillo: `calcularSla()`, la línea `limiteMs * 0.25`.
2. **Agregar un filtro nuevo (ej. por categoría).** (a) `fragment_incident_list.xml`: copia un botón de prioridad y cambia el id; (b) `IncidentListFragment`: variable `filtroCategoria`, método `seleccionarCategoria()` copiando `seleccionarPrioridad()`, listener del botón en `onCreateView`; (c) en `filtrar()` agrega `boolean coincideCategoria` comparando `x.categoria` y súmalo al `if` final.
3. **Hacer el comentario más exigente (ej. mínimo 10 caracteres).** `IncidentDetailFragment.mostrarDialogoCambioEstado()`: junto a `comentario.isEmpty()` agrega `|| comentario.length() < 10`. Para que también lo exija el servidor: `api_cambiarEstadoIncidente`, paso 1 (validar comentario).
4. **Cambiar el mínimo de contraseña.** `AddCollaboratorFragment`: `password.length() < 8` y el texto del error de esa línea.
5. **Cambiar máximo de fotos o tamaño.** App: `AddIncidentFragment`, constantes `MAX_FOTOS` y `MAX_TAMANO_FOTO`. Servidor: `len(archivos) > 2` y `MAX_FOTO_INCIDENTE_BYTES` en `incidentes_routes.py`.
6. **Agregar una validación al registro (ej. título mínimo 5 letras).** `AddIncidentFragment.insertarIncidente()`, donde está `titulo.isEmpty() || descripcion.isEmpty()`.
7. **Cambiar cada cuánto se refresca la lista.** `IncidentListFragment`: `new RefrescoPeriodico(30000, ...)` (milisegundos). El contador de alertas está igual en `MainActivity`.
8. **Cambiar quién ve un botón o una pestaña.** `MainActivity` (`esAdministradorEmpresa` y `setVisibility`) para la barra inferior; `IncidentDetailFragment.mostrarIncidente()` para los botones del detalle.
9. **Cambiar el texto o el color de un mensaje.** Busca el texto con Ctrl+Shift+F. Colores del semáforo y prioridad: constantes `COLOR_*` en `SlaHelper`. Colores generales: `res/values/colors.xml`.
10. **Cambiar el intervalo del GPS.** `UbicacionTecnicoService.iniciarActualizacionesGPS()`: `30000L`, `setMinUpdateIntervalMillis(15000L)`, `setMinUpdateDistanceMeters(15f)`.
11. **Agregar un campo nuevo a incidentes (ej. «piso»), de punta a punta.** (1) MySQL: `ALTER TABLE incidentes ADD COLUMN piso ...`; (2) Flask: leerlo en `api_registrarIncidente` y devolverlo en los `SELECT`; (3) app: campo en el layout `fragment_add_incident.xml`, agregarlo al `campos.put(...)` del Repository, y propiedad en `IncidentEntry` y `RptaDetalleIncidente`; (4) si va a Room: campo en `IncidenteEntity`, subir la versión y escribir la `Migration`.
12. **Agregar un endpoint nuevo.** (1) Flask: función con `@app.route` y `@jwt_required()` en el controlador que corresponda; (2) app: crear las clases `Requ`/`Rpta` en `model/`; (3) agregar el método en `JCPyAnyApi` con `@GET`/`@POST`; (4) llamarlo con `api.xxx("JWT " + token).enqueue(...)`.
13. **Cambiar la URL del servidor.** `res/values/strings.xml`, `dominioWS`.
14. **Cambiar cuánto dura la sesión.** `flask_app.py`, `JWT_EXPIRATION_DELTA`.
15. **Agregar un estado o categoría nueva.** Hay que tocarlo en **tres sitios**: el `ENUM` de la BD (`bd.sql`), las listas de validación del servidor y los Spinners o filtros de la app.

**Método para cualquier cambio que no esté aquí:** (1) decide **qué pantalla** es; (2) abre su Fragment; (3) busca con Ctrl+Shift+F el **texto visible** o el id del botón; (4) si necesita datos, mira qué método de `JCPyAnyApi` llama; (5) si el cambio debe ser seguro, hazlo también en el endpoint de Flask.

## 17. Preguntas probables y cómo responderlas

1. **¿Qué arquitectura usa la app?** Capas: Fragment (UI) → ViewModel (estado con LiveData) → Repository (decide Room o API) → Room (local) y Retrofit (remoto). La lista de incidentes implementa el patrón completo.
2. **¿Cómo funciona el login con JWT?** La app envía correo y contraseña a `/auth`; Flask compara el hash, genera un token y devuelve token + datos del usuario; la app guarda el token en SharedPreferences y lo manda en el header `Authorization` de cada petición.
3. **¿Cómo sabe la app el rol?** Viene en `user.rol` de la respuesta del login, se guarda en `USER_ROLE` y se usa para mostrar u ocultar opciones. El servidor además valida el rol en cada endpoint.
4. **¿Qué pasa si vence el token?** El servidor responde 401, la app llama `SesionHelper.cerrarSesionPorVencimiento` y vuelve al login.
5. **¿Qué es LiveData y para qué sirve?** Un contenedor de datos observable que respeta el ciclo de vida: el Fragment se actualiza solo cuando llegan datos y no recibe cambios si ya fue destruido.
6. **¿Qué es un Adapter / RecyclerView?** Lista que reutiliza tarjetas; el Adapter convierte cada objeto `IncidentEntry` en una tarjeta (`usat_incident_card.xml`).
7. **¿Cómo funciona el modo offline?** La lista se lee primero de Room; los incidentes creados sin internet se guardan en `solicitudes_pendientes` y se envían al volver la conexión.
8. **¿Cuándo se sincroniza?** Al iniciar sesión, al recuperar conexión (`NetworkMonitor`) y al abrir la lista.
9. **¿Qué es una transacción y dónde la usas?** Varias operaciones SQL que se guardan juntas o no se guardan. En `api_cambiarEstadoIncidente`: actualizar incidente, cerrar el GPS e insertar historial, con `commit()` al final y `rollback()` si falla.
10. **¿Cómo se calcula el semáforo SLA?** En el cliente, con `SlaHelper`: límite según prioridad (4/24/72 h), tiempo transcurrido desde `fecha_registro`; rojo si venció, amarillo si queda menos del 25 %, verde si no.
11. **¿Cómo llega una notificación push?** Cambia el estado en el servidor → `fcm_service` envía mensaje de datos a Firebase usando el token del usuario → `MyFirebaseMessagingService.onMessageReceived` arma la notificación → al tocarla abre `MainActivity` y navega al detalle.
12. **¿Qué es un Service en primer plano?** Un servicio que sigue vivo con una notificación visible; lo usas para mandar el GPS del técnico mientras atiende el incidente.
13. **¿Cómo lee el QR?** Con ML Kit (`GmsBarcodeScanning`); el texto leído es el `codigo_qr` del activo y se consulta con `api_obtenerActivoQR`.
14. **¿Por qué hilos separados en Room?** Room no permite consultas en el hilo principal porque congelaría la pantalla; se usa un `ExecutorService`.
15. **¿Qué pasa si cambias una Entity de Room?** Hay que subir la versión de la base y escribir una `Migration`.
16. **¿Cómo evitas que un usuario vea datos de otra empresa?** Cada consulta SQL filtra por `id_empresa`, que sale del token (`current_identity`), no de lo que mande la app.
17. **¿Cómo evitas inyección SQL?** Con parámetros `%s` en `cursor.execute(sql, (valores))`.
18. **¿Cómo se guarda la contraseña?** Como hash (`generate_password_hash` / `check_password_hash`), nunca en texto plano.

## 18. Puntos débiles: conócelos antes que el profesor

Es mejor que los menciones tú con seguridad a que los descubra él.

- **Solo `IncidentListFragment` usa ViewModel.** Las demás pantallas (registro, detalle, alertas, mapa...) llaman a Retrofit directamente desde el Fragment. Si te preguntan: «la lista implementa el patrón completo; las demás pantallas llaman a la API directamente y migrarlas al ViewModel es la mejora pendiente».
- **No hay interceptor OkHttp.** El token se pasa a mano en cada llamada (`"JWT " + token`) y Retrofit se construye de nuevo cada vez. Un interceptor y un único `Retrofit` serían la mejora.
- **El paquete no está dividido en `ui/`.** Los Fragments están en la raíz del paquete; `model`, `network`, `repository`, `viewmodel`, `local` y `util` sí están separados.
- **El caché Room se identifica por `USER_NAME`** (nombre visible), no por el id de usuario.
- **Sobras de plantilla o pruebas** que no debes usar para explicar el proyecto: `FirstFragment`, `SecondFragment`, `HomeFragment`, `AddDiscFragment`, los `Disc*` y `Product*`, `ProductEntry`, `ImageRequester`, `products.json`. Los fragmentos `TecnicoHomeFragment` y `SolicitanteHomeFragment` casi no se usan (la pantalla real de cada rol es la lista).
- **La sucursal elegida en el formulario la ignora el servidor** (usa la de la cuenta). Si no hay sucursal cargada offline, la app usa el id 1 por defecto.

## 19. Seguridad: haz esto después del examen

En los archivos que subiste hay **datos secretos en texto plano**: la contraseña de la base MySQL (en `bd.py` y como comentario en `bd.sql`), el `SECRET_KEY` de Flask (`'super-secret'`) y el archivo de credenciales de Firebase Admin en `secrets/`. Las claves de `google-services.json` y de Maps también viajan en el proyecto. Para un trabajo de curso no es grave, pero:

- No vuelvas a pegar ni subir esos archivos a chats, GitHub público ni a nadie fuera del curso.
- Cuando termines la asignatura, cambia la contraseña de MySQL, genera una clave nueva de Firebase Admin y pon un `SECRET_KEY` aleatorio.

## 20. Cómo probar todo en 20 minutos (ensayo)

1. Entra como **Solicitante**: crea un incidente con 1 foto y escanea un QR. Observa en Logcat los mensajes con la etiqueta `USAT_APP`.
2. Activa **modo avión**, crea otro incidente: debe quedar «Pendiente de sincronización». Desactiva el modo avión y mira cómo pasa a ser un incidente normal.
3. Entra como **Administrador**: asigna un técnico a ese incidente. El técnico debería recibir un push.
4. Entra como **Técnico**: toca la notificación (debe abrir el detalle), pulsa Cambiar estado sin comentario (debe bloquear), luego con comentario. Prueba «Verificar equipo» y «Cómo llegar».
5. Como Administrador: abre Mapa (marcadores y técnico en campo) y Reportes.
6. Cierra sesión y confirma que vuelve al login y que no hay datos del usuario anterior.

Si algo de esta guía no coincide con lo que ves al correr la app, dime qué pantalla y ajusto la explicación; también puedo prepararte un simulacro de preguntas del examen por módulo.
