# IncidentApp - IncidentCaral

Aplicación móvil Android para reportar, gestionar y dar seguimiento a incidentes operativos de Molino CARAL S.A.C. La solución complementa la operación interna de la empresa con una experiencia móvil basada en roles, permitiendo que empleados informen problemas, técnicos atiendan asignaciones, administradores controlen sedes y personal autorizado consulte métricas y ubicaciones.

El proyecto usa Supabase como backend compartido y mantiene los datos móviles con el prefijo `inc_*`. La autenticación, las tablas, las políticas RLS, las funciones RPC, el almacenamiento de evidencias y las funciones push están diseñadas para separar los permisos móviles de los permisos del ERP.

## Funcionalidades principales

- Inicio de sesión con correo y contraseña mediante Supabase Auth.
- Restauración de sesión y control de acceso según los roles `ADMIN_GLOBAL`, `ADMIN_EMPRESA`, `TECNICO` y `EMPLEADO`.
- Reporte de incidentes con empresa, sucursal, área, categoría, prioridad, descripción y activo TI opcional.
- Gestión del ciclo de vida: pendiente, asignación de técnico, cambio de estado, prioridad y comentarios.
- Administración de sedes, colaboradores, activos TI y permisos por empresa y sucursal.
- Detalle de incidentes, evidencia fotográfica, historial y notificaciones.
- Seguimiento de la ubicación de técnicos en tiempo real.
- Mapa de sedes y ubicaciones mediante Google Maps.
- Escaneo de códigos QR para consultar activos TI.
- Alertas push con Firebase Cloud Messaging.
- Reportes administrativos, estadísticas y rendimiento de técnicos.
- Caché local con Room y detección de conectividad para operaciones de lectura y pendientes.
- Interfaz adaptable al tema claro y oscuro con la identidad visual verde y dorada de Molino CARAL.

## Roles y alcance

| Rol | Alcance principal |
| --- | --- |
| `ADMIN_GLOBAL` | Administra empresas y sedes, crea usuarios y consulta todos los registros dentro de los alcances autorizados. |
| `ADMIN_EMPRESA` | Gestiona sedes, colaboradores e incidentes de sus sucursales asignadas. |
| `TECNICO` | Atiende incidentes asignados, actualiza estados y comparte ubicación mientras trabaja. |
| `EMPLEADO` | Reporta incidentes de su área y consulta sus registros; puede gestionar incidentes si cuenta con el permiso móvil correspondiente. |

Las áreas organizacionales también pueden limitar el alcance: empleados reportan en su área asignada y los gerentes o jefes autorizados pueden gestionar incidentes de sus áreas y sucursales.

## Tecnologías utilizadas

### Aplicación móvil

| Tecnología | Uso en el proyecto |
| --- | --- |
| Kotlin | Repositorios de autenticación, Supabase e integración con servicios remotos. |
| Java | Activities, fragments, adaptadores, utilidades y lógica de interfaz Android. |
| Android SDK | Aplicación nativa para Android. |
| AndroidX AppCompat | Compatibilidad de componentes y temas Android. |
| Material Components | Componentes visuales, botones, tarjetas y navegación. |
| View Binding | Acceso seguro y tipado a vistas XML. |
| Navigation Component | Navegación entre pantallas mediante `NavHostFragment` y `nav_graph.xml`. |
| Room | Caché local de incidentes, activos, historial y solicitudes pendientes. |
| SharedPreferences | Sesión local, token, rol y permisos de interfaz. |
| Android Foreground Services | Seguimiento de ubicación del técnico. |
| Kotlin Coroutines | Operaciones asincrónicas y concurrencia estructurada. |

### Backend y datos

| Tecnología | Uso en el proyecto |
| --- | --- |
| Supabase | Plataforma del backend. |
| Supabase Auth | Inicio de sesión, sesiones y restauración de credenciales. |
| Supabase PostgREST | Consultas, vistas, filtros y operaciones sobre tablas `inc_*`. |
| Supabase RPC | Procedimientos de creación, asignación, estados, prioridad, ubicación y estadísticas. |
| Supabase Storage | Evidencias privadas de incidentes en el bucket `incidente-fotos`. |
| Supabase Edge Functions | Automatización de creación de usuarios y procesamiento de notificaciones push. |
| PostgreSQL | Base de datos y migraciones SQL. |
| Row Level Security | Autorización por usuario, empresa, sucursal y área. |
| Supabase Realtime | Actualización de incidentes y notificaciones. |

### Servicios e integraciones

| Tecnología | Uso en el proyecto |
| --- | --- |
| Firebase Cloud Messaging | Recepción de notificaciones push. |
| Firebase Authentication de Google Services | Configuración del cliente Firebase mediante `google-services.json`. |
| Google Maps SDK | Visualización geográfica de sedes y técnicos. |
| Google Play Services Location | Obtención de la ubicación del dispositivo. |
| Google ML Kit Barcode UI | Escaneo de códigos QR de activos. |
| Glide | Carga y visualización de imágenes. |
| Gson y Kotlin Serialization | Serialización y deserialización de datos. |
| Ktor Android | Motor HTTP utilizado por el cliente Supabase Kotlin. |

### Construcción y pruebas

| Tecnología | Uso en el proyecto |
| --- | --- |
| Android Gradle Plugin 9.3.3 | Compilación del módulo Android. |
| Gradle 9.5.0 | Automatización de construcción y distribución de dependencias. |
| Kotlin 2.3.0 | Plugin de serialización y código Kotlin. |
| Java 17 | Nivel de compilación de código Java y Kotlin compatible. |
| JUnit | Pruebas unitarias locales. |
| Espresso y AndroidX Test | Pruebas de interfaz instrumentadas. |

## Arquitectura del código

```text
app/
  src/main/
    java/com/example/py_damb2026ii/
      application/   inicialización de la aplicación
      local/         entidades, DAOs y base Room
      network/       cliente Supabase
      repository/    autenticación e operaciones remotas
      util/          sesión, roles, SLA, red y ubicación
      viewmodel/     estado de listas de incidentes
      *.java         activities y fragments de pantalla
    res/
      layout/        interfaces XML
      navigation/    grafo de navegación
      drawable/      recursos gráficos
      values/        colores, estilos y textos
  build.gradle.kts dependencias y configuración Android

referencia_caral/
  migraciones SQL del backend
  funciones Supabase de referencia
  APP_MOVIL_CARAL/ copia de referencia histórica de la app
```

La carpeta `app/` es el módulo Android que se compila actualmente. `referencia_caral/` contiene documentación histórica, migraciones y una copia de referencia; no se debe usar como módulo independiente.

## Operaciones implementadas

La aplicación consume las siguientes familias de recursos:

- Perfil: `inc_perfil_usuario_actual`.
- Incidentes: creación, detalle, asignación, cambio de estado, cambio de prioridad y ubicación.
- Usuarios: consulta, actualización y membresías administrativas.
- Sedes: consulta, creación y desactivación.
- Activos TI: consulta y asociación con incidentes.
- Categorías y áreas: catálogo jerárquico y categorías autorizadas por área.
- Notificaciones: historial, lectura individual o masiva y registro de dispositivos.
- Push: registro y eliminación de tokens FCM.
- Reportes: estadísticas administrativas, rendimiento de técnicos y reportes de incidentes.
- Evidencias: metadata en `inc_fotos_incidente` y archivos privados en Supabase Storage.

La configuración, como la URL y la clave pública de Supabase, se carga desde `local.properties` y se expone a través de `BuildConfig`. Las claves de servicio, la contraseña de Firebase y los secretos de Edge Functions no deben incluirse en el cliente Android.

## Requisitos

- Windows, macOS o Linux.
- Android Studio con SDK Android 37.
- JDK 17.
- Emulador o dispositivo físico con Android 7.0 (API 24) o superior.
- Proyecto Supabase configurado.
- Proyecto Firebase con `google-services.json`.
- Permisos de ubicación, mapas, notificaciones y cámara/QR según las funciones utilizadas.

## Configuración

1. Abrir la carpeta `/NuevoCaral` como proyecto de Android Studio.
2. Crear o editar `local.properties` en la raíz del proyecto:

   ```properties
   SUPABASE_URL=https://TU-PROYECTO.supabase.co
   SUPABASE_ANON_KEY=TU_CLAVE_PUBLICA_ANON
   sdk.dir=RUTA_AL_ANDROID_SDK
   ```

3. Colocar el archivo real de Firebase en `app/google-services.json`.
4. Configurar una clave de Google Maps accesible para el entorno Android si se utilizan mapas.
5. Sincronizar Gradle.

No subas `local.properties`, `google-services.json`, cuentas de servicio Firebase ni secretos al repositorio.

## Instalación y ejecución

### Windows

```powershell
.\gradlew.bat clean assembleDebug
.\gradlew.bat installDebug
```

También puede ejecutarse directamente desde Android Studio con el módulo `app`.

### Pruebas

```powershell
.\gradlew.bat test
.\gradlew.bat connectedAndroidTest
```

La prueba instrumentada requiere un emulador o dispositivo conectado.

## Configuración del backend

Las migraciones SQL disponibles en `referencia_caral/` deben aplicarse manualmente en el proyecto Supabase compartido, en orden creciente y después de confirmar las dependencias previas del entorno.

Las migraciones relevantes incluyen:

- `13` al `18`: backend móvil, membresías, notificaciones y permisos de colaboradores.
- `24`: vistas, detalle, estadísticas, prioridades y Realtime.
- `25`: datos de prueba opcionales.
- `29`: complementos de reportes.
- `31`: áreas jerárquicas y categorías.
- `32`: permisos ERP para roles específicos.

No ejecutes los archivos de datos de prueba en producción sin revisar y reemplazar los UUID y cuentas de ejemplo.

La aplicación y las funciones push requieren:

- Variables Supabase propias del runtime del servidor:
  - `SUPABASE_URL`
  - `SUPABASE_ANON_KEY`
  - `SUPABASE_SERVICE_ROLE_KEY`
- Secretos administrados fuera del cliente:
  - `FIREBASE_SERVICE_ACCOUNT_JSON`
  - `INCIDENT_PUSH_CRON_SECRET`

Las Edge Functions de ejemplo se encuentran en `referencia_caral/supabase/functions/` y representan configuraciones de despliegue o respaldo. No deben copiarse al cliente móvil ni desplegarse con secretos incluidos en el código.

## Identidad visual

La interfaz conserva una apariencia clara, operativa y legible:

| Uso | Color |
| --- | --- |
| Verde principal | `#197348` |
| Verde oscuro | `#145A38` |
| Dorado | `#F4B82E` |
| Fondo cálido | `#FFFDF7` |
| Fondo verde suave | `#EAF3EC` |
| Texto principal | `#26342C` |
| Texto secundario | `#496052` |
| Naranja de énfasis | `#E85D04` |
| Fondo oscuro | `#18251D` |

Los recursos de marca, íconos y fondos se encuentran en `app/src/main/res/drawable/` y `app/src/main/res/mipmap-*`.
