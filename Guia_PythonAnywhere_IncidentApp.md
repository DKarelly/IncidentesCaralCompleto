# Guía completa del backend (PythonAnywhere) — IncidentApp

Explicación de **todo** lo que hay en tu carpeta `mysite` (el servidor Flask + MySQL + panel web). Está hecha leyendo tu código real, archivo por archivo. Donde algo no se puede saber leyendo el código (por ejemplo, la configuración de la pestaña *Web* de PythonAnywhere) lo digo explícitamente.

---

## 0. Cómo leer esta guía

| Si quieres entender... | Ve a la sección |
| --- | --- |
| Cómo está organizado el servidor y qué es cada archivo | 1 |
| Cómo arranca Flask y cómo funciona el login (JWT, hash de contraseñas) | 2, 4 |
| Cómo se conecta a MySQL y cómo se evita la inyección SQL | 3 |
| La forma en que está escrito CADA endpoint | 5 |
| Para qué sirve `pass` (y las contraseñas) | 6 |
| **Las fotos: `secure_filename`, `uuid`, dónde se guardan, cómo se validan** | 7 |
| **Los códigos: `INC-0001` y el código QR de los activos** | 8 |
| Lista de todos los endpoints y sus reglas | 9 |
| Notificaciones push (Firebase) y GPS | 10, 11 |
| Reportes (consultas SQL del administrador) | 12 |
| Las tablas de la base de datos | 13 |
| El panel web del Administrador General | 14 |
| Recorridos completos de punta a punta | 15 |
| Cómo editar el servidor y subir cambios | 16 |
| Fallas, riesgos y mejoras (conócelas antes que el profesor) | 17 |
| Preguntas probables con respuesta | 18 |
| Glosario | 19 |

**Idea central en una frase:** la app Android nunca toca la base de datos. Solo habla con Flask por HTTP (JSON); Flask valida, consulta MySQL y devuelve JSON con el formato `{ "code": 1, "data": ..., "msge": "..." }`.

```
 App Android ──HTTP/JSON──> Flask (flask_app.py + controladores/*.py)
                                   │  PyMySQL (consultas con %s)
                                   ▼
                                 MySQL
                                   │
        (después de guardar) ──> fcm_service.py ──> Firebase ──> notificación al celular
```

---

## 1. Qué es PythonAnywhere y cómo está montado tu proyecto

**PythonAnywhere** es un hosting para aplicaciones Python. Tú subes los archivos y él los ejecuta 24/7 detrás de una URL pública. En tu caso la URL es `https://usatapp.pythonanywhere.com/`, que es el valor `dominioWS` de la app Android.

Datos que se deducen de tu código:

- El proyecto vive en `/home/UsatApp/mysite/` (esa ruta aparece escrita en `fcm_service.py`). `UsatApp` es el nombre de usuario de la cuenta de PythonAnywhere.
- La base de datos MySQL **no está en esa misma cuenta**: el host y el usuario de `bd.py` pertenecen a otra cuenta de PythonAnywhere. Por eso `bd.py` lleva host, usuario, contraseña y nombre de la base. Si esa otra cuenta se borrara o cambiara la contraseña de MySQL, el servidor dejaría de funcionar, así que conviene saber de quién es.
- Los `.pyc` en `controladores/__pycache__/` dicen `cpython-313`, o sea que se ejecutó con **Python 3.13**. Son archivos que Python genera solo para arrancar más rápido; no se editan ni se necesitan al subir.

### 1.1 Cómo arranca la aplicación en PythonAnywhere

En la pestaña **Web** de PythonAnywhere hay un archivo de configuración **WSGI** (no está en tu zip, así que no puedo verlo). Su trabajo es decirle al servidor: «la aplicación está en `flask_app.py` y se llama `app`». Normalmente contiene algo parecido a:

```python
import sys
sys.path.insert(0, '/home/UsatApp/mysite')
from flask_app import app as application
```

Revísalo en tu pestaña Web si te lo preguntan. Lo importante: **PythonAnywhere no ejecuta el bloque `if __name__ == "__main__"`** de `flask_app.py`; ese bloque solo sirve cuando pruebas en tu PC con `python flask_app.py`.

### 1.2 Árbol de archivos (`mysite/`)

```
mysite/
├── flask_app.py               ← Punto de entrada: crea la app, configura JWT, importa todo
├── bd.py                      ← Función obtener_conexion() a MySQL
├── bd.sql                     ← Script con TODAS las tablas, migraciones y datos demo
├── controladores/             ← Un archivo por tema; cada uno define endpoints (@app.route)
│   ├── incidentes_routes.py   ← Incidentes, historial, notificaciones, reportes (el más grande)
│   ├── usuarios_routes.py     ← Alta/edición/baja de usuarios, búsquedas, perfil
│   ├── sucursales_routes.py   ← CRUD de sucursales
│   ├── activos_routes.py      ← Activos TI y consulta por QR
│   ├── empresas_routes.py     ← CRUD de empresas (solo Administrador General)
│   ├── ubicaciones_routes.py  ← GPS de técnicos
│   ├── fcm_routes.py          ← Registrar/eliminar el token de notificaciones
│   └── fcm_service.py         ← Funciones que envían las notificaciones (no tiene rutas)
├── templates/
│   └── admin_general.html     ← Página del panel web (Flask la entrega con render_template)
├── static/
│   ├── admin_general.js       ← Lógica del panel web (navegador)
│   ├── admin_general.css      ← Estilos del panel web
│   ├── favicon.svg
│   └── uploads/incidentes/    ← Aquí se guardan las FOTOS de los incidentes
└── secrets/
    └── (credencial de Firebase Admin, .json) ← NUNCA debe compartirse ni estar en carpeta pública
```

**Por qué esas carpetas se llaman así** (convenciones de Flask):

- `templates/` es la carpeta donde Flask busca HTML cuando haces `render_template("archivo.html")`.
- `static/` es la carpeta que Flask publica **automáticamente** en la URL `/static/...`. Todo lo que pongas ahí es descargable por cualquiera que conozca el enlace. Por eso las fotos se ven en `https://usatapp.pythonanywhere.com/static/uploads/incidentes/<archivo>`.
- `controladores/` **no** es una convención de Flask; es el nombre que eligió el proyecto para separar los endpoints por tema (se conoce como «organizar por módulos»).

---

## 2. `flask_app.py` explicado por bloques

Este archivo es el «corazón»: crea la aplicación, configura el login y al final importa todos los controladores.

### 2.1 Imports

```python
import os, uuid, hmac, werkzeug.security
from werkzeug.utils import secure_filename
from flask import Flask, jsonify, request, render_template
from bd import obtener_conexion
from werkzeug.security import check_password_hash, generate_password_hash
from datetime import timedelta
```

- `Flask` crea la aplicación; `jsonify` convierte diccionarios Python en respuesta JSON; `request` es la petición que llega; `render_template` entrega HTML.
- `check_password_hash` / `generate_password_hash` manejan las contraseñas (sección 4.4).
- `timedelta` se usa para decir cuánto dura el token.
- Varios imports (`os`, `uuid`, `secure_filename`, `request`) en realidad se usan en los controladores; en `flask_app.py` quedaron de sobra. No hacen daño.

### 2.2 El parche de `safe_str_cmp`

```python
if not hasattr(werkzeug.security, "safe_str_cmp"):
    werkzeug.security.safe_str_cmp = hmac.compare_digest
from flask_jwt import JWT, jwt_required, current_identity
```

La librería **Flask-JWT** es antigua y usa una función llamada `safe_str_cmp` que **las versiones nuevas de Werkzeug eliminaron**. Sin este parche, `import flask_jwt` fallaría. La solución es «inyectar» esa función usando `hmac.compare_digest`, que hace lo mismo (comparar textos en tiempo constante, para que no se pueda adivinar un token midiendo el tiempo de respuesta). Es un truco de compatibilidad: por eso va **antes** del import de `flask_jwt`.

### 2.3 Crear la aplicación

```python
app = Flask(__name__)
```

`__name__` le dice a Flask dónde está la carpeta raíz, y de ahí deduce dónde están `templates/` y `static/`.

### 2.4 La clase `User` y las dos funciones de búsqueda

`class User` es un contenedor simple de datos (id, nombre, correo, hash de contraseña, rol, activo, id_empresa, nombre_empresa, id_sucursal). **No es un modelo de base de datos**; solo guarda lo que el servidor necesita del usuario durante una petición.

- `obtener_usuario_bd(p_username)` hace un `SELECT ... FROM usuarios u LEFT JOIN empresas e ... WHERE u.correo = %s`. Devuelve un `User` o `None`. El `LEFT JOIN` hace que el *Administrador General* (que no tiene empresa) igual aparezca.
- `obtener_usuario_id_bd(p_id)` hace lo mismo pero buscando por `u.id`.
- Las dos están envueltas en `try/except` y, si falla algo, escriben en el log y devuelven `None` (equivale a «usuario no encontrado»).

### 2.5 Las dos funciones que exige Flask-JWT

```python
def authenticate(username, password):
    user = obtener_usuario_bd(username)
    if user and user.activo:
        if check_password_hash(user.password, password):
            return user
    return None

def identity(payload):
    user_id = payload['identity']
    user = obtener_usuario_id_bd(user_id)
    if user and user.activo:
        return user
    return None
```

- **`authenticate`** se ejecuta **solo en el login** (`POST /auth`). Si el usuario existe, está activo y la contraseña coincide con el hash, devuelve el usuario y Flask-JWT le fabrica un token. Si devuelve `None`, Flask-JWT responde **401**.
- **`identity`** se ejecuta **en cada petición protegida** con `@jwt_required()`. Recibe el contenido del token (`payload`), saca el `identity` (el id del usuario) y **vuelve a consultar la base**. Esto significa que si das de baja a un usuario (`activo = FALSE`), su token deja de servir **inmediatamente**, aunque no haya vencido. El resultado de `identity` es lo que aparece como `current_identity` en los controladores.

### 2.6 Configuración del JWT

```python
app.debug = True
app.config['SECRET_KEY'] = '...'
app.config['JWT_EXPIRATION_DELTA'] = timedelta(days=30)
jwt = JWT(app, authenticate, identity)
```

- `SECRET_KEY` es la clave con que se **firma** el token. Quien conozca esta clave puede fabricar tokens válidos; si la cambias, todos los tokens existentes dejan de funcionar.
- `JWT_EXPIRATION_DELTA`: el token dura **30 días** (el valor por defecto de la librería es 5 minutos).
- `JWT(app, authenticate, identity)` **crea automáticamente la ruta `POST /auth`**. Por eso en ningún archivo verás `@app.route("/auth")`.
- `app.debug = True` es cómodo para desarrollar pero peligroso en producción (ver sección 17).

### 2.7 Respuesta personalizada del login

```python
def respuesta_auth(access_token, user):
    return {'access_token': ..., 'user': {'id':..., 'nombre':..., 'username':..., 'rol':...,
            'activo':..., 'id_empresa':..., 'nombre_empresa':..., 'id_sucursal':...}}
jwt.auth_response_callback = respuesta_auth
```

Por defecto Flask-JWT solo devuelve `{"access_token": "..."}`. Aquí se reemplaza para que además devuelva el objeto `user` con el **rol** y la **sucursal**; es lo que la app Android guarda en `SharedPreferences` (`USER_ROLE`, `USER_ID_SUCURSAL`...). El `.decode('utf-8')` existe porque versiones antiguas de PyJWT devuelven el token como `bytes`.

### 2.8 Rutas web y la «importación al final»

```python
@app.route("/")        → render_template("admin_general.html")
@app.route("/panel")   → render_template("admin_general.html")
@app.route("/api/estado") → {"mensaje": "API IncidentApp funcionando correctamente"}

import controladores.usuarios_routes
import controladores.sucursales_routes
...
```

- `/api/estado` sirve para comprobar rápido si el servidor está vivo (ábrelo en el navegador).
- **Los `import controladores...` están al final a propósito.** Cada controlador empieza con `from flask_app import app`. Si los importaras arriba, se produciría una *importación circular* (`flask_app` importa al controlador, que importa a `flask_app` cuando `app` todavía no existe). Al ponerlos **después** de crear `app` y `jwt`, `app` ya existe y todo funciona. Importar el módulo ya ejecuta sus `@app.route`, y eso es lo que **registra los endpoints**.
- **Si creas un controlador nuevo, tienes que agregar su `import` aquí**, o sus rutas no existirán.

---

## 3. `bd.py` y cómo se habla con MySQL

```python
def obtener_conexion():
    connection = pymysql.connect(host=..., user=..., password=..., database=...,
                                 cursorclass=pymysql.cursors.DictCursor)
    return connection
```

- **PyMySQL** es la librería que conecta Python con MySQL.
- `DictCursor` hace que cada fila llegue como **diccionario** (`fila["nombre"]`) en vez de tupla. Gracias a eso `jsonify(result)` convierte el resultado directo a JSON.
- Cada endpoint llama `obtener_conexion()` y abre **una conexión nueva** por petición (simple, no es lo más eficiente).

### 3.1 El patrón `with` + cursor + commit

```python
objcon = obtener_conexion()
with objcon:                       # al salir del with se cierra la conexión
    with objcon.cursor() as cursor:
        cursor.execute(sql, (valor1, valor2))
        fila = cursor.fetchone()   # una fila (dict) o None
        filas = cursor.fetchall()  # lista de dicts
    objcon.commit()                # confirma los cambios (INSERT/UPDATE/DELETE)
```

- `fetchone()` trae una fila; `fetchall()` trae todas.
- `cursor.lastrowid` devuelve el `id` autogenerado del último `INSERT`.
- `commit()` hace permanentes los cambios; `rollback()` los descarta. **Mientras no haya `commit`, nada queda guardado.** En PyMySQL 1.x salir del `with` cierra la conexión pero **no** hace commit automático; por eso el código siempre llama `commit()` explícitamente.
- Una **transacción** es todo lo que ocurre entre el primer `execute` y el `commit`. Si ocurre una excepción, el `except` llama `rollback()` y es como si nada hubiera pasado.

### 3.2 Parámetros `%s`: evitar la inyección SQL

```python
cursor.execute("SELECT id FROM usuarios WHERE correo = %s", (p_correo,))
```

Los valores **no se pegan** dentro del texto SQL; se pasan aparte. PyMySQL los escapa. Si un usuario escribe `' OR 1=1 --` como correo, MySQL lo trata como texto, no como SQL. **Nunca** se debe armar el SQL con `+` o f-strings usando datos del usuario.

Detalles que se ven en tu código:

- Para búsquedas con `LIKE`, el comodín va **dentro del parámetro**: `parametros = ['%' + p_nombre + '%']` (así `usuarios_routes.py` y `sucursales_routes.py`).
- Cuando hay parámetros, un `%` literal dentro del SQL hay que escribirlo como `%%`. Por eso en `api_obtenerNotificaciones` aparece `DATE_FORMAT(n.fecha, '%%Y-%%m-%%d %%H:%%i:%%s')`.
- Para armar SQL dinámico de forma segura, el código añade trozos fijos (`sql += " AND i.estado = %s"`) y **solo los valores** van a la lista `parametros`.

### 3.3 `FOR UPDATE` (bloqueo de fila)

```sql
SELECT id, id_empresa, id_tecnico, estado FROM incidentes WHERE id = %s AND id_empresa = %s FOR UPDATE
```

`FOR UPDATE` **bloquea esa fila** hasta que termina la transacción (commit o rollback). Si dos personas intentan cambiar el mismo incidente a la vez, la segunda espera a que la primera termine. Se usa al cambiar estado, asignar técnico, cambiar prioridad y al generar el código `INC-xxxx`.

### 3.4 Cómo viajan las fechas (importante para el SLA)

Cuando Flask convierte un `datetime` de MySQL con `jsonify`, lo escribe en formato **RFC 822**: `"Tue, 27 Oct 2026 10:24:00 GMT"`. Por eso `SlaHelper.parsearFecha()` en la app Android intenta primero el formato `"EEE, dd MMM yyyy HH:mm:ss zzz"`. Solo en las notificaciones el servidor ya entrega la fecha como texto `YYYY-MM-DD HH:MM:SS` (con `DATE_FORMAT`). Ojo: Flask marca esas fechas como GMT; si el reloj de MySQL del servidor no estuviera en UTC, el semáforo SLA se desfasaría. Es un punto a revisar, no un error confirmado.

---

## 4. Seguridad: JWT, contraseñas y roles

### 4.1 Qué es un JWT

Un JWT (JSON Web Token) es un texto con tres partes separadas por puntos: **cabecera.contenido.firma**. El contenido (`payload`) lleva datos como el `identity` (id del usuario) y las fechas de emisión y vencimiento; la firma se calcula con la `SECRET_KEY`. El servidor no guarda tokens: cuando llega uno, **recalcula la firma**; si coincide y no venció, lo acepta. No está cifrado (cualquiera puede leer el contenido), solo está **firmado** (nadie puede modificarlo sin romper la firma).

### 4.2 El ciclo completo

1. App: `POST /auth` con `{"username": correo, "password": contraseña}`.
2. Flask-JWT llama a `authenticate()`. Si devuelve usuario → crea el token y lo envía junto con `user` (sección 2.7).
3. App: guarda el token y lo manda en cada petición con el header `Authorization: JWT <token>`. El prefijo es **`JWT`** (el de Flask-JWT), no `Bearer`.
4. `@jwt_required()` revisa el header; si falta o es inválido responde **401** con **su propio formato** de error (no el `{code, data, msge}` del proyecto).
5. Si el token es válido, llama a `identity()` y deja al usuario disponible como `current_identity`.

### 4.3 Qué dispara un 401 y cómo lo maneja la app

401 = token ausente, mal formado, con firma inválida, vencido, o `identity()` devolvió `None` (usuario dado de baja). La app Android detecta `response.code() == 401` y llama `SesionHelper.cerrarSesionPorVencimiento()`.

### 4.4 Contraseñas: hash, nunca texto plano

- Al crear un usuario: `password_hash = generate_password_hash(p_password)`. Genera algo como `pbkdf2:sha256:600000$<sal>$<hash>` (lo ves en los usuarios demo de `bd.sql`). Contiene el algoritmo, las iteraciones (600 000), una **sal aleatoria** y el hash.
- Al iniciar sesión: `check_password_hash(hash_guardado, contraseña_escrita)` vuelve a calcular con la misma sal y compara. **No se puede «des-hashear»**: si alguien olvida su contraseña, solo se puede reemplazar por una nueva (`api_modificarUsuario` acepta una contraseña nueva).
- La columna se llama `contraseña_hash` (con ñ). Es válido en MySQL, pero hay que escribirla igual en las consultas.
- Reglas de contraseña **en el servidor**: mínimo 8 y máximo 128 caracteres (`api_insertarUsuario`, `api_modificarUsuario`, `api_insertarEmpresa` para la contraseña del primer administrador).

### 4.5 Roles y multiempresa (las dos reglas que están en TODOS los endpoints)

Cada endpoint hace, casi siempre, estas verificaciones al principio:

```python
if current_identity.rol not in ['Administrador', 'Técnico', 'Solicitante']:   # 1) ¿su rol puede?
    return jsonify({...}), 403
id_empresa = current_identity.id_empresa                                      # 2) empresa SIEMPRE del token
if id_empresa is None:
    return jsonify({...}), 403
```

y luego todas las consultas llevan `AND id_empresa = %s` con ese valor. **La empresa jamás se toma de lo que manda la app**; sale del usuario autenticado. Así es imposible que una empresa vea datos de otra.

| Rol | Qué puede (resumen del servidor) |
| --- | --- |
| Administrador General | Solo el panel web: empresas, usuarios de cualquier empresa, sucursales, activos. **No** puede ver ni tocar incidentes (recibe 403 con «no tiene acceso a incidentes operativos»). |
| Administrador | Todo lo de su empresa: ver todos los incidentes, asignar técnico, cambiar prioridad, cerrar/reabrir, gestionar técnicos y solicitantes, sucursales, activos, reportes, ver GPS. **No** puede crear ni modificar a otros administradores, ni darse de baja a sí mismo. |
| Técnico | Ver y cambiar el estado **solo de sus incidentes** (y de su sucursal); compartir GPS; consultar activos de su sucursal. |
| Solicitante | Registrar incidentes y ver **solo los suyos**. |

Los técnicos y solicitantes tienen además una **sucursal** (`id_sucursal`) y solo ven lo de su sucursal.

---

## 5. Anatomía de un endpoint

Todos los endpoints siguen este molde. Ejemplo comentado con `api_obtenerIncidentes`:

```python
@app.route("/api_obtenerIncidentes", methods=['GET'])   # 1) URL + método HTTP
@jwt_required()                                         # 2) exige token válido
def api_obtenerIncidentes():                            # 3) la función
    rpta = {}
    try:
        # 4) validar rol y empresa  (return jsonify(...), 403 si no cumple)
        # 5) armar SQL base + condiciones según rol (+ filtros opcionales ?estado= &prioridad=)
        objcon = obtener_conexion()
        with objcon:
            with objcon.cursor() as cursor:
                cursor.execute(sql, parametros)
                result = cursor.fetchall()
        rpta["code"] = 1; rpta["data"] = result; rpta["msge"] = "Listado ... correctamente"
    except Exception:
        app.logger.exception("Error en api_obtenerIncidentes")   # escribe el error en el log
        rpta["code"] = -1; rpta["data"] = []; rpta["msge"] = "Error al consultar los incidentes"
    return jsonify(rpta)                                # 6) responde JSON
```

**Qué significa cada pieza:**

- `@app.route(ruta, methods=[...])` registra la URL. `GET` lee, `POST` crea, `PUT` modifica, `DELETE` elimina. Una ruta como `/api_obtenerIncidente/<int:p_id>` recibe el id **dentro de la URL** (`<int:...>` obliga a que sea número) y lo pasa como argumento `p_id`.
- `request.get_json(silent=True) or {}` lee el cuerpo JSON (`silent=True` evita que explote si viene vacío o mal formado).
- `request.form` y `request.files` leen un formulario `multipart/form-data` (el de registrar incidente con fotos).
- `request.args.get('estado')` lee los parámetros de la URL (`?estado=Abierto`).
- Códigos de la respuesta (`code`): **1** éxito, **0** el servidor entendió pero rechazó (validación o permiso), **-1** error inesperado.

**Dos estilos conviven en el código** (porque se fue ampliando por etapas). Conviene saberlo:

| Estilo | Dónde | Características |
| --- | --- | --- |
| Antiguo | `api_registrarIncidente`, `api_insertarSucursal`, `api_darBajaUsuario`... | Llena `rpta` y devuelve **siempre HTTP 200**, aunque haya error (se distingue por `code`). En el `except` pone `repr(e)` en `msge`. |
| Nuevo | `api_asignarTecnico`, `api_cambiarPrioridadIncidente`, `api_insertarUsuario`, `api_insertarActivo`... | Devuelve el JSON **con el código HTTP real** (400, 403, 404, 409, 500) y usa `app.logger.exception(...)`; el mensaje al cliente es genérico. |

Códigos HTTP que aparecen: **400** datos inválidos, **403** sin permiso, **404** no existe, **409** conflicto (ya existe, ya asignado, estado incompatible), **500** error interno.

**Consecuencia práctica con Retrofit:** cuando el servidor responde 4xx/5xx, `response.body()` queda `null` (el JSON de error viene en `response.errorBody()`). En el estilo nuevo, la app muestra «Error HTTP: 409» en vez del `msge` del servidor, salvo donde se lee el `errorBody` a mano (lo hace `AddIncidentFragment` al consultar un QR). Es una diferencia real entre ambos estilos.

---

## 6. El `pass` de Python (y las contraseñas)

En tu código **`pass`** (la palabra reservada de Python) aparece 21 veces. Significa literalmente **«no hacer nada»**. Python no permite un bloque vacío; si escribes `except Exception:` y nada debajo, da error de sintaxis. `pass` rellena ese hueco.

### 6.1 Uso 1: `except ...: pass` después de un `rollback()` (el más común)

```python
except Exception:
    if objcon:
        try:
            objcon.rollback()      # intento deshacer los cambios de la base
        except Exception:
            pass                   # si hasta el rollback falla, lo ignoro y sigo
    app.logger.exception("Error en api_...")
    rpta["code"] = -1
```

**Por qué:** cuando algo falla en un endpoint, lo primero es hacer `rollback()`. Pero ese `rollback()` también puede fallar (por ejemplo, la conexión ya se cerró). Si ese fallo no se atrapara, escondería el error original y el servidor no devolvería la respuesta JSON de error. Con `except: pass` se dice: «si el rollback falla, no me importa; lo importante es seguir y responder».

Dónde está: `incidentes_routes.py` (10 veces), `activos_routes.py` (3), `usuarios_routes.py` (4), `empresas_routes.py` (1) y `ubicaciones_routes.py` (1). Los otros 2 `pass` están en `sucursales_routes.py` y son del uso 2.

También se usa al borrar fotos huérfanas (`os.remove(ruta)` dentro de `try/except: pass`): si no se puede borrar el archivo, se ignora.

### 6.2 Uso 2: «no agregar ningún filtro» (en `sucursales_routes.py`)

```python
if rol == 'Administrador General':
    pass                       # ve TODAS las sucursales: no se añade condición al SQL
elif rol == 'Administrador':
    sql += " WHERE id_empresa = %s"
```

Aquí `pass` es un `if` que **intencionalmente no hace nada**: el Administrador General ve todo, así que no se agrega `WHERE`. Se escribe el `if` igual para que quede explícito (documenta la regla).

### 6.3 Si te referías a la contraseña (`password`)

- En la app se manda como `password` dentro del JSON de `/auth`.
- En el servidor **nunca se guarda tal cual**: se guarda su hash (sección 4.4).
- Reglas: 8 a 128 caracteres; el servidor valida aunque la app ya haya validado (la app solo es la primera barrera).
- Las cuentas demo de `bd.sql` comparten una contraseña de prueba que está escrita en el comentario de la sección 10 de ese archivo.

---

## 7. Las fotos de los incidentes (todo el detalle)

Este es el tema más «técnico» del backend. Está en `incidentes_routes.py`.

### 7.1 Constantes al inicio del archivo

```python
MAX_FOTO_INCIDENTE_BYTES = 5 * 1024 * 1024        # 5 MB = 5.242.880 bytes
EXTENSIONES_FOTO_INCIDENTE = {'.jpg', '.jpeg', '.png', '.webp'}
```

### 7.2 Cómo llegan las fotos desde la app

La app envía un formulario `multipart/form-data`: varios campos de texto (`titulo`, `descripcion`, `categoria`, `prioridad`, `id_activo`) y **0, 1 o 2 partes llamadas `fotos`**. En Flask:

```python
archivos = [archivo for archivo in request.files.getlist('fotos')
            if archivo and archivo.filename and archivo.filename.strip()]
```

- `request.files.getlist('fotos')` devuelve **todos** los archivos enviados con el nombre de campo `fotos` (el nombre debe coincidir con el de la app: `MultipartBody.Part.createFormData("fotos", ...)`).
- El filtro descarta partes vacías (sin nombre de archivo) para no contar «fotos» que no existen.

### 7.3 `validar_foto_incidente(archivo)`: paso a paso

Devuelve `None` si la foto es válida, o un **mensaje de error** (texto) si debe rechazarse.

```python
nombre_seguro = secure_filename(archivo.filename or '')
extension = os.path.splitext(nombre_seguro)[1].lower()
if not nombre_seguro or extension not in EXTENSIONES_FOTO_INCIDENTE:
    return "Formato de fotografía no permitido. Use JPG, JPEG, PNG o WEBP"
```

1. **Limpia el nombre** con `secure_filename` (ver 7.4).
2. **Saca la extensión** con `os.path.splitext` (`"foto_1.JPG"` → `".JPG"`) y la pasa a minúsculas.
3. Si el nombre quedó vacío o la extensión no está en la lista blanca → rechaza.

```python
archivo.stream.seek(0, os.SEEK_END)   # ir al final del archivo
tamanio = archivo.stream.tell()        # posición = tamaño total en bytes
archivo.stream.seek(0)                 # volver al inicio
firma = archivo.stream.read(12)        # leer los primeros 12 bytes
archivo.stream.seek(0)                 # volver al inicio otra vez
```

4. **Mide el tamaño sin guardarlo**: se va al final del flujo, se lee la posición y se regresa al inicio. Los `seek(0)` son importantes: si no se regresara al inicio, luego `archivo.save()` guardaría un archivo vacío.
5. **Lee la «firma»** (los primeros 12 bytes) para el paso siguiente. Si algo falla leyendo → «No se pudo leer una de las fotografías».
6. `tamanio <= 0` → «Una de las fotografías está vacía». `tamanio > 5 MB` → «Cada fotografía debe pesar como máximo 5 MB».

```python
if extension in ['.jpg', '.jpeg']:
    es_imagen = firma.startswith(b'\xff\xd8\xff')
elif extension == '.png':
    es_imagen = firma.startswith(b'\x89PNG\r\n\x1a\n')
else:  # .webp
    es_imagen = firma.startswith(b'RIFF') and firma[8:12] == b'WEBP'
if not es_imagen:
    return "El contenido de una fotografía no coincide con su formato"
```

7. **Comprueba el contenido real**, no solo la extensión. Todo formato de imagen empieza con unos bytes fijos llamados **«números mágicos»**:

| Formato | Primeros bytes |
| --- | --- |
| JPEG | `FF D8 FF` |
| PNG | `89 50 4E 47 0D 0A 1A 0A` (`\x89PNG\r\n\x1a\n`) |
| WEBP | `RIFF` + 4 bytes de tamaño + `WEBP` (por eso mira `firma[8:12]`) |

Sirve para evitar que alguien suba `virus.php` o `script.html` renombrado como `foto.jpg`: el nombre dice «jpg» pero el contenido no empieza con los bytes de un JPEG, así que se rechaza.

### 7.4 `secure_filename`: qué hace exactamente

Viene de `werkzeug.utils`. Convierte el nombre que envía el cliente en un nombre **seguro para el sistema de archivos**. Aplica, en este orden:

1. Reemplaza los separadores de carpeta (`/` y `\`) por espacios (impide «escapar» de la carpeta).
2. Normaliza Unicode y **elimina todo carácter no ASCII** (tildes, ñ, símbolos de otros alfabetos).
3. Reemplaza los espacios por `_`.
4. Elimina todo lo que no sea letra, número, `_`, `.` o `-`.
5. Quita puntos y guiones bajos al principio y al final (evita nombres ocultos como `.htaccess` o `..`).

Ejemplos:

| Nombre que manda el cliente | Resultado de `secure_filename` |
| --- | --- |
| `foto_1.jpg` | `foto_1.jpg` |
| `Mi foto (1).JPG` | `Mi_foto_1.JPG` |
| `../../etc/passwd` | `etc_passwd` (el ataque de «path traversal» queda neutralizado) |
| `café.png` | `cafe.png` |
| `.htaccess` | `htaccess` |
| `фото.jpg` | `jpg` (todo lo no ASCII se borró; sin extensión válida → la validación lo rechaza) |
| `???` | `` (vacío; el código lanza `ValueError("Nombre de archivo no válido")`) |

**Por qué hace falta:** el cliente controla el nombre del archivo. Sin limpiarlo, podría mandar `../../flask_app.py` y sobrescribir tu propio código al guardar.

### 7.5 `uuid` y el nombre final

```python
nombre_final = str(uuid.uuid4()) + "_" + nombre_seguro
```

`uuid.uuid4()` genera un identificador **aleatorio** de 128 bits como `9141785e-e9f7-4c66-b356-3c7559b76ab1`. Es tan improbable que se repita que se considera único. Se antepone al nombre para:

- **Evitar colisiones**: dos usuarios que suben `foto_1.jpg` no se sobrescriben.
- **Que no se pueda adivinar** la URL de una foto de otro incidente.

Nombres reales de tu carpeta `uploads/incidentes/`:

| Nombre guardado | De dónde sale |
| --- | --- |
| `ddb9ca0d-...-d66_foto_1.jpg` | La app, al enviar en línea, nombra la parte `foto_<n>.jpg`. Tras `secure_filename` queda igual y se antepone el UUID. |
| `ef1e8333-...-8208d_pending_1794545942426_1.jpg` | Fue un incidente **guardado sin conexión**: la app copió la foto a su carpeta `pendientes` con nombre `pending_<milisegundos>_<n>.jpg` y al sincronizar la envió con ese nombre. El número largo es la hora en milisegundos. |
| `0874beb3-...-incidente_1.jpg` | Una versión anterior de la app nombraba las partes `incidente_<n>.jpg`. |

### 7.6 Dónde y cómo se guarda

```python
carpeta = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                       'static', 'uploads', 'incidentes')
os.makedirs(carpeta, exist_ok=True)
...
ruta_completa = os.path.join(carpeta, nombre_final)
archivo.save(ruta_completa)
archivos_guardados.append(ruta_completa)
ruta_bd = 'static/uploads/incidentes/' + nombre_final
cursor.execute("INSERT INTO fotos_incidente (id_empresa, id_incidente, ruta_archivo) VALUES (%s, %s, %s)",
               (p_id_empresa, p_id_incidente, ruta_bd))
```

- `__file__` es la ruta de `incidentes_routes.py`: `/home/UsatApp/mysite/controladores/incidentes_routes.py`. `os.path.abspath` la hace absoluta. **El primer** `dirname` sube a `controladores/`; **el segundo** sube a `mysite/`. Resultado: `/home/UsatApp/mysite/static/uploads/incidentes`. (Así el guardado funciona sin importar desde dónde se ejecute el servidor.)
- `os.makedirs(..., exist_ok=True)` crea la carpeta si no existe y no se queja si ya existe.
- `archivo.save(ruta)` escribe el archivo en disco.
- **En MySQL no se guarda la imagen, solo su ruta relativa** (`static/uploads/incidentes/<uuid>_foto_1.jpg`) en `fotos_incidente.ruta_archivo`. Se guarda **relativa** (no `/home/UsatApp/...`) para que sirva como parte de una URL.
- **Cómo se ven después:** Flask publica `static/` en `/static/`, así que la URL es `https://usatapp.pythonanywhere.com/` + `static/uploads/incidentes/<archivo>`. La app Android hace exactamente esa suma en `construirUrlFoto()` y la carga con Glide.

### 7.7 Qué pasa si algo falla (limpieza)

La lista `archivos_guardados` va anotando cada archivo escrito. Si ocurre una excepción **antes del `commit`**:

```python
except Exception as e:
    try: objcon.rollback()
    except: pass
    for ruta in archivos_guardados:
        try: os.remove(ruta)
        except: pass
```

se deshacen los `INSERT` (rollback) **y se borran del disco** las fotos ya guardadas. Así no quedan archivos huérfanos sin registro en la base.

### 7.8 Resumen de reglas de fotos

| Regla | Dónde se aplica |
| --- | --- |
| Máx. 2 fotos | App (`MAX_FOTOS`) y servidor (`len(archivos) > 2`) |
| Máx. 5 MB c/u | App (comprime a ≤ 5 MB) y servidor (`MAX_FOTO_INCIDENTE_BYTES`) |
| Solo JPG/JPEG/PNG/WEBP | Servidor (extensión **y** números mágicos) |
| Nombre limpio y único | Servidor (`secure_filename` + `uuid4`) |
| Se guardan antes del commit; si falla, se borran | Servidor |

---

## 8. Los códigos: `INC-0001` y el código QR

La palabra «código» aparece en dos sitios distintos del sistema.

### 8.1 Código del incidente: `INC-0001`

Es el número de ticket **visible** (distinto del `id` interno). Es **independiente por empresa**: la empresa 1 tiene INC-0001, INC-0002...; la empresa 2 empieza también en INC-0001.

Función `generar_codigo_incidente(cursor, id_empresa)`:

```python
cursor.execute("INSERT IGNORE INTO secuencia_incidentes (id_empresa, ultimo_numero) VALUES (%s, 0)", (id_empresa,))
cursor.execute("SELECT ultimo_numero FROM secuencia_incidentes WHERE id_empresa = %s FOR UPDATE", (id_empresa,))
siguiente_numero = int(resultado["ultimo_numero"]) + 1
cursor.execute("UPDATE secuencia_incidentes SET ultimo_numero = %s WHERE id_empresa = %s", (siguiente_numero, id_empresa))
return "INC-{0:04d}".format(siguiente_numero)
```

1. `INSERT IGNORE`: crea el contador de esa empresa en 0 si no existe (si ya existe, no hace nada y no da error).
2. `SELECT ... FOR UPDATE`: lee el último número **y bloquea la fila**: si dos solicitantes registran a la vez, el segundo espera al primero, y no pueden obtener el mismo número.
3. Suma 1 y actualiza el contador.
4. `"{0:04d}".format(7)` → `0007` (el `04d` rellena con ceros hasta 4 dígitos) → `INC-0007`. Pasado el 9999 simplemente sigue (`INC-10000`).

**Detalle clave:** como esta función se ejecuta **dentro de la misma transacción** del `INSERT` del incidente, si luego algo falla y se hace `rollback()`, el contador también se revierte: **no quedan huecos** en la numeración. Además la tabla `incidentes` tiene `UNIQUE (id_empresa, codigo)` como red de seguridad.

El código se guarda en `incidentes.codigo`, y lo usan las respuestas de lista, el buscador de la app y las notificaciones.

### 8.2 Código QR del activo (`activos_ti.codigo_qr`)

- **Es solo un texto**, por ejemplo `NORTE-LAP-001` o `E1-LAP-001`. La imagen del QR **no se guarda** en ninguna parte: el panel web la dibuja al vuelo con la librería `qrcodejs` a partir de ese texto.
- Es `UNIQUE` en **toda** la base (dos activos de cualquier empresa no pueden repetir código).
- Al escanear en la app, `GET /api_obtenerActivoQR/<codigo>` busca por `codigo_qr` **y por `id_empresa`**; para técnicos y solicitantes además por **su sucursal**. Si escaneas un equipo de otra sucursal responde «No se encontró el activo o no pertenece a su sucursal» (404).

**Cómo se crea un activo (`api_insertarActivo`):**

1. Si el usuario **escribió un código**: se pasa a mayúsculas (`.upper()`), se valida con el patrón `^[A-Z0-9][A-Z0-9_-]{2,99}$` (empieza con letra o número; luego letras, números, `_` o `-`; en total 3 a 100 caracteres) y se verifica que no exista ya (409 «El código QR ya está registrado»).
2. Si **no escribió** código, se genera **automático**: `E<id_empresa>-<TIPO>-<NNN>`.
   - `_prefijo_tipo(tipo)`: normaliza con `unicodedata` (quita tildes: «Cámara» → `CAMARA`), deja solo letras/números en mayúscula y toma **las 3 primeras** (`Laptop` → `LAP`); si queda vacío usa `ACT`.
   - Se cuenta cuántos activos de esa empresa ya tienen ese prefijo y se prueba `número = total + 1`; un `while True` va subiendo el número hasta encontrar un código libre. Ejemplo: `E1-LAP-001`, `E1-LAP-002`...
3. Se valida también: nombre ≤ 150 caracteres, tipo ≤ 80, estado ∈ {Operativo, Mantenimiento, Baja}, que la sucursal exista y pertenezca a la empresa del administrador, y que la empresa esté activa.
4. Si dos personas crean el mismo código a la vez, la restricción `UNIQUE` de MySQL lanza un `IntegrityError` (por eso se importa `pymysql`) y el endpoint responde «El código QR ya está registrado».

---

## 9. Catálogo de endpoints (por archivo)

Formato: **MÉTODO ruta** — quién puede — qué hace y validaciones principales. Todos requieren `@jwt_required()` salvo los marcados «público».

### `flask_app.py`
| Ruta | Quién | Qué hace |
| --- | --- | --- |
| POST `/auth` (la crea Flask-JWT) | Público | Login: devuelve `access_token` y `user`. |
| GET `/` y `/panel` | Público | Entregan `admin_general.html` (panel web). |
| GET `/api/estado` | Público | Mensaje de «servidor funcionando». |

### `incidentes_routes.py`
| Ruta | Quién | Qué hace |
| --- | --- | --- |
| GET `/api_obtenerIncidentes` | Admin, Técnico, Solicitante | Lista según rol: Administrador todos los de su empresa; Técnico `id_tecnico = yo` **y** su sucursal; Solicitante `id_solicitante = yo` **y** su sucursal. Acepta `?estado=` y `?prioridad=` (la app no los usa; filtra en el celular). Orden: más reciente primero. |
| GET `/api_obtenerIncidente/<id>` | Admin, Técnico, Solicitante | Detalle completo (incidente + sucursal con coordenadas + activo + `historial` + `fotos`). Técnico y Solicitante solo si es **suyo**. |
| POST `/api_registrarIncidente` | Solicitante | Crea incidente + historial inicial + fotos (sección 7 y 8). Valida categoría y prioridad contra listas, sucursal de su cuenta, activo de esa sucursal. Avisa a los administradores. |
| PUT `/api_asignarTecnico/<id>` | Administrador | Asigna técnico. El técnico debe estar **activo, ser técnico y de la misma sucursal del incidente**; no se asigna a incidentes Resueltos/Cerrados; rechaza si ya es ese técnico (409). Notifica al técnico. |
| PUT `/api_cambiarPrioridadIncidente/<id>` | Administrador | Cambia a Alta/Media/Baja; no en incidentes finalizados. |
| PUT `/api_cambiarEstadoIncidente/<id>` | Técnico, Administrador | Cambia estado con **comentario obligatorio** y transacción (sección 15.3). |
| GET `/api_obtenerHistorialIncidente/<id>` | Admin, Técnico, Solicitante | Solo el historial (la app usa el detalle, que ya lo incluye). |
| GET `/api_obtenerNotificaciones` | Admin, Técnico, Solicitante | Bandeja personal + contador de pendientes. |
| GET `/api_contarNotificacionesPendientes` | Autenticado | Solo el contador (la app lo consulta cada 30 s para el globito). |
| PUT `/api_marcarNotificacionLeida/<id>` | Autenticado | Marca una como leída, solo si es **del usuario**. |
| PUT `/api_marcarNotificacionesLeidas` | Autenticado | Marca todas como leídas. |
| GET `/api_estadisticasAdministrador` | Administrador | Reportes (sección 12). |

### `usuarios_routes.py`
| Ruta | Quién | Qué hace |
| --- | --- | --- |
| POST `/api_insertarUsuario` | Administrador General, Administrador | Crea usuario. Valida rol permitido, nombre ≤ 150, correo con `@` y ≤ 150 (se guarda en minúsculas), contraseña 8–128, empresa activa, sucursal (obligatoria para Técnico/Solicitante y debe ser de esa empresa), correo único (409). El Administrador solo puede crear Técnicos y Solicitantes. |
| GET `/api_listarUsuarios` | Admin General, Administrador | Lista; el Administrador solo ve su empresa. |
| PUT `/api_modificarUsuario/<id>` | Admin General, Administrador | Edita nombre, correo, rol, sucursal y, opcionalmente, contraseña. No se puede modificar al Administrador General ni usuarios de otra empresa. |
| PUT `/api_darBajaUsuario/<id>` | Admin General, Administrador | `activo = FALSE` (baja lógica, **no se borra la fila**). No puedes darte de baja a ti mismo ni al Administrador General. |
| PUT `/api_reactivarUsuario/<id>` | Admin General, Administrador | `activo = TRUE`, solo si la empresa está activa. |
| GET `/api_buscarUsuarioNombre/<texto>` | Admin General, Administrador | Búsqueda `LIKE`. |
| GET `/api_buscarUsuarioRol/<rol>` | Admin General, Administrador | Lista usuarios activos de un rol. |
| GET `/api_obtenerTecnicosIncidente/<id>` | Administrador | Técnicos **activos de la sucursal del incidente** (alimenta la lista para asignar). |
| GET `/api_miPerfil` | Autenticado | Datos del usuario con nombre de empresa y sucursal. |

### `sucursales_routes.py`
| Ruta | Quién | Qué hace |
| --- | --- | --- |
| POST `/api_insertarSucursal` | Admin General, Administrador | Valida nombre y dirección no vacíos, latitud −90..90 y longitud −180..180, empresa activa, nombre único dentro de la empresa. |
| GET `/api_listarSucursales` | Todos | Admin General todas; Administrador las de su empresa; Técnico/Solicitante **solo la suya**. |
| GET `/api_obtenerSucursal/<id>` | Todos | Una sucursal (con las mismas restricciones). |
| GET `/api_buscarSucursalNombre/<texto>` | Autenticado (alcance según rol) | Búsqueda `LIKE` por nombre; el Administrador General busca en todas las empresas. |
| PUT `/api_modificarSucursal/<id>` | Admin General, Administrador | Mismas validaciones que al crear. |
| DELETE `/api_eliminarSucursal/<id>` | Admin General, Administrador | **Solo si no tiene** activos, incidentes ni usuarios asociados. |

### `activos_routes.py`
| Ruta | Quién | Qué hace |
| --- | --- | --- |
| GET `/api_obtenerActivoQR/<codigo>` | Admin, Técnico, Solicitante | Busca por código dentro de la empresa (y de la sucursal si es Técnico/Solicitante). |
| GET `/api_listarActivos` | Admin General, Administrador | Lista con filtros opcionales por empresa y sucursal. |
| POST `/api_insertarActivo` | Admin General, Administrador | Sección 8.2. |
| PUT `/api_cambiarEstadoActivo/<id>` | Admin General, Administrador | Operativo / Mantenimiento / Baja. |

### `empresas_routes.py` (solo Administrador General)
| Ruta | Qué hace |
| --- | --- |
| GET `/api_listarEmpresas` | Lista con totales (usuarios, usuarios activos, administradores activos, sucursales) calculados con subconsultas. |
| POST `/api_insertarEmpresa` | Crea la empresa **y su primer Administrador en la misma transacción**. Valida nombre ≤ 150, RUC de **11 dígitos** (`isdigit` y `len == 11`), correo y teléfono, nombre único sin importar mayúsculas (`LOWER`), RUC único, correo del administrador único. |
| PUT `/api_modificarEmpresa/<id>` | Edita datos con las mismas validaciones. |
| PUT `/api_cambiarEstadoEmpresa/<id>` | `Activa` / `Inactiva`. |

> Según el código leído, una empresa **Inactiva** impide crear usuarios, sucursales y activos en ella, listar sus activos y reactivar usuarios, pero **no bloquea el login** de sus usuarios ni el registro de incidentes.

### `ubicaciones_routes.py` y `fcm_routes.py`
| Ruta | Quién | Qué hace |
| --- | --- | --- |
| POST `/api_actualizarUbicacionTecnico` | Técnico | Guarda su posición (sección 11). |
| GET `/api_ubicacionesTecnicos` | Administrador | Posiciones recientes de técnicos en campo. |
| POST `/api_registrarFcmToken` | Autenticado | Guarda el token FCM del celular en `usuarios.fcm_token`. Antes **se lo quita a cualquier otro usuario** que lo tuviera (`UPDATE ... WHERE fcm_token = %s AND id <> %s`): un celular pertenece al último que inició sesión. |
| POST `/api_eliminarFcmToken` | Autenticado | Pone `fcm_token = NULL` (al cerrar sesión). |

---

## 10. Notificaciones: `fcm_service.py`

Este archivo **no tiene rutas**; son funciones que los controladores llaman **después de hacer commit**.

### 10.1 Piezas

| Función | Qué hace |
| --- | --- |
| `_iniciar_firebase()` | Inicializa Firebase Admin **una sola vez** (bandera global `_inicializado` + `firebase_admin._apps`) leyendo el JSON de credenciales de la **cuenta de servicio** desde `RUTA_CREDENCIALES` (ruta absoluta en `/home/UsatApp/mysite/secrets/`). |
| `_guardar_notificacion(...)` | `INSERT` en la tabla **`notificaciones`** (la «bandeja» que muestra la pantalla Alertas; incluye `leida`). |
| `_registrar_log(...)` | `INSERT` en **`notificaciones_log`**: auditoría del envío (`fcm_result` = id del mensaje de Firebase, `SIN_TOKEN`, `TOKEN_INVALIDO`, `FIREBASE_NO_INICIALIZADO` o `ERROR: ...`, recortado a 1000 caracteres). |
| `_limpiar_token(id_usuario)` | Pone `fcm_token = NULL` cuando Firebase dice que el token ya no es válido. |
| `enviar_push(...)` | Busca el token del usuario; si no hay, registra `SIN_TOKEN`; si hay, arma y envía el mensaje. |
| `notificar_asignacion(...)` | Guarda y envía al **técnico**: «Nuevo incidente asignado #id». |
| `notificar_cambio_estado(...)` | Busca al solicitante del incidente y le envía «Estado — comentario». |
| `notificar_administradores(...)` | Recorre todos los administradores **activos** de la empresa y a cada uno le guarda y envía. |

### 10.2 El mensaje

```python
messaging.Message(
    data={"id_incidente": str(id_incidente), "titulo": titulo, "cuerpo": cuerpo, "tipo": tipo},
    android=messaging.AndroidConfig(priority="high"),
    token=token)
```

- Es un mensaje **solo de datos** (`data`), sin bloque `notification`. Por eso `onMessageReceived` de la app **siempre** se ejecuta (en primer y segundo plano) y la app dibuja la notificación.
- Los valores de `data` deben ser **texto**: por eso `str(id_incidente)`.
- `priority="high"` pide entrega inmediata.
- Si Firebase lanza `UnregisteredError` (el token ya no existe: app desinstalada, token renovado), se limpia el token.

### 10.3 Cuándo se dispara cada una

| Evento | Función | Destinatario | `tipo` |
| --- | --- | --- | --- |
| Solicitante registra incidente | `notificar_administradores` | Administradores | `nuevo_incidente` |
| Administrador asigna técnico | `notificar_asignacion` | Técnico asignado | `asignacion` |
| Técnico/Administrador cambia estado | `notificar_cambio_estado` | Solicitante | `estado` |
| Técnico cambia estado | `notificar_administradores` | Administradores | `estado_admin` |

**Robustez:** cada función tiene su propio `try/except` y registra el error; un fallo de Firebase **nunca rompe** el registro o el cambio de estado, porque se llama después del `commit` y atrapa sus excepciones. Limitación: el envío es **síncrono** (la petición espera a Firebase).

---

## 11. GPS del técnico: `ubicaciones_routes.py`

**Guardar** (`POST /api_actualizarUbicacionTecnico`, solo Técnico). Valida: `id_incidente`, `latitud`, `longitud` numéricos; latitud −90..90; longitud −180..180; precisión 0..100 000 m. Luego comprueba que el incidente **exista en su empresa, esté asignado a él, sea de su sucursal y esté `En proceso`** (si no: 404, 403 o 409).

```sql
INSERT INTO ubicaciones_tecnicos (...) VALUES (..., 1, NOW())
ON DUPLICATE KEY UPDATE latitud = VALUES(latitud), longitud = VALUES(longitud), ..., compartiendo = 1, fecha_actualizacion = NOW()
```

- La tabla tiene `UNIQUE (id_tecnico)`: **una sola fila por técnico** (su «última ubicación»). `ON DUPLICATE KEY UPDATE` = «inserta; si ya existe esa fila, actualízala». No guarda historial de recorridos.
- Cuando el incidente deja de estar En proceso, `api_cambiarEstadoIncidente` pone `compartiendo = 0`.

**Consultar** (`GET /api_ubicacionesTecnicos`, solo Administrador): devuelve solo técnicos de su empresa con `compartiendo = 1`, incidente `En proceso` y `fecha_actualizacion >= NOW() - 2 minutos`. Es decir, si un técnico deja de enviar (se quedó sin batería o sin señal) **desaparece del mapa a los 2 minutos**.

---

## 12. Reportes: `api_estadisticasAdministrador`

Solo Administrador. Parámetros opcionales: `fecha_inicio`, `fecha_fin` (`YYYY-MM-DD`) e `id_sucursal`.

- **Sin fechas:** usa la **semana actual** (de lunes a domingo): `hoy - timedelta(days=hoy.weekday())` es el lunes; `+6 días` el domingo. `hoy` se obtiene con `SELECT CURDATE()` de MySQL.
- Valida el formato con `datetime.strptime(..., "%Y-%m-%d")`; rechaza si inicio > fin.
- **`fecha_fin_exclusiva = fecha_fin + 1 día`**: las consultas usan `fecha >= inicio AND fecha < fin_exclusiva`, que incluye **todo** el último día (hasta las 23:59:59) sin problemas de horas.
- Si se pide una sucursal, verifica que sea de su empresa y agrega `AND i.id_sucursal = %s` a todas las consultas.

| Resultado | Cómo se calcula |
| --- | --- |
| `abiertos` | `COUNT(*)` con estado `Abierto` o `En proceso` (foto actual, sin rango de fechas). |
| `resueltos_hoy` | Estado `Resuelto`/`Cerrado` con `fecha_resolucion` entre hoy y mañana. |
| `sla_incumplidos` | Abiertos/En proceso donde `TIMESTAMPDIFF(SECOND, fecha_registro, NOW()) >` límite según prioridad (`CASE`: Alta 4 h, Media 24 h, Baja 72 h, otro 24 h). **Es la misma regla del semáforo de la app, pero escrita en SQL.** |
| `total_incidentes_periodo` | Registrados dentro del rango. |
| `por_prioridad` / `por_estado` | `GROUP BY` y luego se completan con 0 las categorías que no aparecen (para que el gráfico siempre tenga las 3 prioridades y los 4 estados). |
| `resueltos_por_dia` | `GROUP BY DATE(fecha_resolucion)`; luego un `while` recorre **todos los días del rango** y pone 0 donde no hubo resueltos, con etiqueta del día de la semana. |

Todo se devuelve junto: `filtros`, `metricas`, totales y las tres listas para los gráficos.

---

## 13. La base de datos (MySQL)

### 13.1 Tablas y para qué sirve cada una

| Tabla | Campos clave | Para qué |
| --- | --- | --- |
| `empresas` | `id`, `nombre`, `ruc` (único), `correo_contacto`, `telefono`, `estado` (`Activa`/`Inactiva`) | Cada cliente del sistema. |
| `usuarios` | `id`, `id_empresa` (NULL solo para el Administrador General), `id_sucursal`, `nombre`, `correo` (único), `contraseña_hash`, `rol` (ENUM), `fcm_token`, `activo` | Todas las cuentas. `activo` permite la **baja lógica**. |
| `sucursales` | `id`, `id_empresa`, `nombre`, `direccion`, `latitud`, `longitud`, `activo` | Sedes; las coordenadas alimentan el mapa y «Cómo llegar». |
| `activos_ti` | `id`, `id_empresa`, `id_sucursal`, `codigo_qr` (único), `nombre`, `tipo`, `estado` (`Operativo`/`Mantenimiento`/`Baja`) | Equipos identificados por QR. |
| `incidentes` | `id`, `codigo` (`INC-0001`), `id_empresa`, `titulo`, `descripcion`, `categoria`, `prioridad`, `estado`, `id_solicitante`, `id_tecnico` (NULL hasta asignar), `id_sucursal`, `id_activo` (opcional), `fecha_registro`, `fecha_resolucion` | El ticket. |
| `historial_estados` | `id_incidente`, `estado_anterior` (NULL en el primero), `estado_nuevo`, `comentario`, `id_usuario`, `fecha_cambio` | Trazabilidad: **una fila por cada cambio**. |
| `fotos_incidente` | `id_incidente`, `ruta_archivo`, `fecha_subida` | Ruta de cada foto (hasta 2 por incidente). |
| `notificaciones` | `id_usuario`, `id_incidente`, `tipo`, `titulo`, `mensaje`, `leida`, `fecha` | Bandeja personal (pantalla Alertas). |
| `notificaciones_log` | `id_usuario`, `id_incidente`, `tipo`, `mensaje`, `fcm_result`, `fecha` | Auditoría de los envíos a Firebase. |
| `ubicaciones_tecnicos` | `id_tecnico` (único), `id_incidente`, `latitud`, `longitud`, `precision_m`, `compartiendo`, `fecha_actualizacion` | Última posición de cada técnico. |
| `secuencia_incidentes` | `id_empresa` (PK), `ultimo_numero` | Contador de `INC-xxxx` por empresa. |

Los **ENUM** (`rol`, `categoria`, `prioridad`, `estado`) hacen que MySQL **rechace** cualquier valor fuera de la lista. Por eso agregar un estado o una categoría nueva obliga a modificar la columna (`ALTER TABLE ... MODIFY`).

### 13.2 Relaciones

```
empresas ─┬─< sucursales ─┬─< activos_ti
          │               └─< usuarios (técnicos/solicitantes tienen sucursal)
          ├─< usuarios
          └─< incidentes ─┬─< historial_estados
                          ├─< fotos_incidente
                          ├─< notificaciones / notificaciones_log
                          └─ referencia: solicitante, técnico (usuarios), sucursal, activo
```

### 13.3 Llaves foráneas compuestas (lo más especial del diseño)

En casi todas las tablas la FK no es solo `id_sucursal`, sino **`(id_empresa, id_sucursal)`**:

```sql
CONSTRAINT fk_incidentes_tecnico_empresa
  FOREIGN KEY (id_empresa, id_tecnico) REFERENCES usuarios (id_empresa, id)
```

Para que eso funcione, las tablas padre tienen `UNIQUE (id_empresa, id)`. **Efecto:** la **propia base de datos** impide que un incidente de la empresa 1 apunte a un técnico, sucursal o activo de la empresa 2. Es una segunda barrera además de los `AND id_empresa = %s` del código.

Reglas de borrado que aparecen:

- `ON DELETE RESTRICT`: no puedes borrar algo que otra tabla usa (por eso `api_eliminarSucursal` primero comprueba que no tenga activos, incidentes ni usuarios).
- `ON DELETE CASCADE` en `historial_estados` y `fotos_incidente`: si se borrara un incidente, se borran también su historial y fotos (las filas; **los archivos de las fotos en disco no se borran**).
- `ON UPDATE CASCADE`: si cambiara un id padre, se actualiza en los hijos.

### 13.4 Cómo está ordenado `bd.sql`

1. `DROP TABLE IF EXISTS` de las tablas iniciales (**con `SET FOREIGN_KEY_CHECKS = 0`** para poder borrarlas en cualquier orden) y `CREATE TABLE` de las 8 tablas base.
2. Datos demo: 2 empresas, 11 usuarios (1 Administrador General, 2 Administradores, 4 Técnicos, 4 Solicitantes), 4 sucursales en la zona de Chiclayo/Lambayeque, 4 activos, 4 incidentes e historial.
3. Consultas de verificación (`SELECT`).
4. **Parches posteriores** (después de «luego:»): `ALTER TABLE usuarios ADD COLUMN id_sucursal`, creación de `ubicaciones_tecnicos`, `notificaciones`, y la migración que agrega `incidentes.codigo`, crea `secuencia_incidentes` y numera los incidentes existentes con una tabla temporal.

> **Cuidado:** `bd.sql` no es un script único re-ejecutable de principio a fin. Las partes finales son parches que se corrieron una vez. Si lo ejecutaras completo sobre la base actual, el `DROP` del inicio borraría las tablas base y perderías **todos los datos reales**. Para una base nueva hay que ejecutarlo en orden y entender qué parche ya está incluido.

Cuentas demo (si no las cambiaste): `superadmin@incidentapp.test` (Administrador General, entra al panel web), `admin.norte@incidentapp.test` y `admin.sur@incidentapp.test` (Administradores), técnicos y solicitantes `@norte.test` / `@sur.test`. La contraseña de prueba está en el comentario de la sección 10 de `bd.sql`.

---

## 14. El panel web del Administrador General

Es una **página web** (no la app) servida por el mismo Flask. Archivos: `templates/admin_general.html`, `static/admin_general.js`, `static/admin_general.css`.

### 14.1 Cómo se entrega

- Entras a `https://usatapp.pythonanywhere.com/` o `/panel` → Flask ejecuta `render_template("admin_general.html")` y manda el HTML.
- El HTML carga `admin_general.css` y `admin_general.js` desde `/static/` con `url_for('static', filename=...)`, y la librería externa **qrcodejs** desde un CDN (para dibujar QR).
- A partir de ahí **todo es JavaScript**: el navegador llama a los mismos endpoints `/api_...` que usa la app Android.

### 14.2 Estructura del HTML

Una sola página con vistas que se muestran y ocultan con la clase `hidden`:

| Elemento | Qué es |
| --- | --- |
| `#loginView` | Formulario de inicio de sesión. |
| `#appView` | La aplicación (barra lateral + cabecera + vistas). |
| `#dashboardView` | Resumen (tarjetas con totales). |
| `#companiesView` | Empresas. |
| `#branchesView` | Sucursales. |
| `#usersView` | Usuarios. |
| `#assetsView` | Activos y generación de QR. |
| `#companyModal`, `#userModal`, `#branchModal` | Ventanas emergentes de alta/edición. |

### 14.3 Cómo funciona el JavaScript

- **Login:** hace `fetch("/auth")` con `{username, password}`. Solo deja entrar si `result.user.rol === "Administrador General"`; si es otro rol muestra «Esta plataforma es exclusiva del Administrador General».
- **Sesión:** guarda el token en `sessionStorage` (`INCIDENTAPP_TOKEN`). `sessionStorage` se borra al cerrar la pestaña (distinto de `localStorage`, que persiste).
- **`apiRequest(url, options)`**: función central que agrega `Authorization: JWT <token>`, hace `fetch`, convierte a JSON y **lanza un error si `!response.ok` o `result.code !== 1`**; devuelve `result.data`. Todas las pantallas usan esta función, y los errores se muestran con `showToast`.
- **Carga inicial** (`startApplication`): `loadCompanies()`, `loadBranches()`, `loadUsers()` y luego las vistas se pintan con `render...()` creando HTML con los datos.
- **`escapeHTML(...)`**: antes de insertar texto de la base en el HTML cambia `<`, `>`, `&`, comillas por sus códigos. Protege contra **XSS** (que alguien guarde `<script>` como nombre y se ejecute en el panel).
- **QR:** `printQR(lista)` crea una etiqueta por activo, dibuja el QR con `new QRCode(div, {text: a.codigo_qr, ...})` y llama a `window.print()`.
- Los botones de baja/reactivar/editar llaman a `api_darBajaUsuario`, `api_reactivarUsuario`, `api_modificarUsuario`, etc.

---

## 15. Recorridos completos (de punta a punta)

### 15.1 Login

1. App/panel: `POST /auth` con correo y contraseña.
2. `authenticate()` → `obtener_usuario_bd()` → `SELECT ... WHERE correo = %s`.
3. Verifica `activo` y `check_password_hash`.
4. Flask-JWT firma el token con `SECRET_KEY` (vence en 30 días).
5. `respuesta_auth` devuelve `{access_token, user:{id, rol, id_empresa, id_sucursal, ...}}`.
6. La app guarda token, rol y sucursal. Luego registra el token FCM (`/api_registrarFcmToken`).

### 15.2 Solicitante registra un incidente con 2 fotos

1. App: formulario multipart a `POST /api_registrarIncidente` con header `JWT`.
2. `@jwt_required()` → `identity()` → `current_identity` (rol Solicitante, empresa, sucursal).
3. Valida rol, título/descripción, categoría, prioridad, nº de fotos y **cada foto** (`validar_foto_incidente`).
4. Abre conexión; verifica que la **sucursal** (la de su cuenta) pertenece a su empresa y, si hay `id_activo`, que el activo es de esa empresa **y sucursal**.
5. `generar_codigo_incidente` (bloquea el contador) → `INC-000N`.
6. `INSERT incidentes` (estado `Abierto`, técnico NULL) → `lastrowid` = id nuevo.
7. `INSERT historial_estados` (anterior NULL → `Abierto`, «Incidente registrado»).
8. Por cada foto: `secure_filename` + `uuid4` → `archivo.save()` → `INSERT fotos_incidente`.
9. `commit()`.
10. `notificar_administradores(...)` → guarda en `notificaciones`, envía push, escribe `notificaciones_log`.
11. Responde `{code:1, data:{id, codigo, id_empresa}, msge:"Incidente registrado correctamente"}`.

Si falla algo entre 4 y 8: `rollback()` + se borran las fotos ya guardadas + responde `code: -1`.

### 15.3 Técnico cambia el estado (la transacción)

`PUT /api_cambiarEstadoIncidente/<id>` con `{"estado": "En proceso", "comentario": "..."}`. Validaciones **en este orden**:

1. Comentario no vacío (`code 0`: «El comentario es obligatorio»).
2. Rol ∈ {Técnico, Administrador}.
3. Empresa asignada.
4. Estado permitido: Técnico → solo `En proceso` o `Resuelto`; Administrador → los cuatro.
5. `SELECT ... FOR UPDATE` del incidente dentro de su empresa (bloquea la fila).
6. Reglas por caso: el incidente debe existir; el técnico solo el **suyo**; no repetir el mismo estado; el técnico no toca incidentes Resuelto/Cerrado; el Administrador: un Cerrado solo se puede reabrir; un Resuelto solo se cierra o reabre; **máximo 1 reapertura** (cuenta en `historial_estados` filas `Resuelto/Cerrado → Abierto`).

Si todo pasa, en **una transacción**:

```sql
UPDATE incidentes SET estado = %s,
   fecha_resolucion = CASE WHEN %s IN ('Resuelto','Cerrado') THEN COALESCE(fecha_resolucion, NOW())
                           WHEN %s = 'Abierto' THEN NULL ELSE fecha_resolucion END
 WHERE id = %s AND id_empresa = %s;
UPDATE ubicaciones_tecnicos SET compartiendo = 0 ...  -- solo si el nuevo estado no es 'En proceso'
INSERT INTO historial_estados (id_empresa, id_incidente, estado_anterior, estado_nuevo, comentario, id_usuario) ...
COMMIT;
```

- `COALESCE(fecha_resolucion, NOW())`: si ya tenía fecha de resolución la **conserva**; si no, pone la hora actual. Al reabrir, vuelve a `NULL`.
- Después del commit: `notificar_cambio_estado` (al solicitante) y, si quien cambió fue el técnico, `notificar_administradores`.
- Si falla cualquiera de los 3 pasos SQL: `rollback()` y no cambia nada (eso es lo que pide el enunciado: «transacción de cierre»).

### 15.4 Administrador asigna un técnico

`PUT /api_asignarTecnico/<id>` con `{"id_tecnico": 3}` → rol Administrador → `id_tecnico` entero > 0 → `SELECT incidente ... FOR UPDATE` → no finalizado → el técnico existe, `rol='Técnico'`, `activo`, **misma empresa y misma sucursal que el incidente** → no es el mismo técnico ya asignado → `UPDATE` → `commit` → `notificar_asignacion` (guarda + push) → `code:1`.

### 15.5 Cómo se muestra una foto en la app

`GET /api_obtenerIncidente/<id>` devuelve `fotos: [{id, ruta_archivo, fecha_subida}]` → la app suma `dominioWS + ruta_archivo` → Glide descarga `https://usatapp.pythonanywhere.com/static/uploads/incidentes/<uuid>_foto_1.jpg` → Flask (carpeta `static`) entrega el archivo.

---

## 16. Cómo editar el servidor y subir cambios

### 16.1 Subir cambios en PythonAnywhere (lo estándar de la plataforma)

1. Pestaña **Files**: abre `mysite/` y edita o sube el archivo, o usa una consola **Bash**.
2. **Los cambios en archivos `.py` no se aplican hasta que pulses el botón verde «Reload» en la pestaña Web.** (Los cambios en `static/` y `templates/` se ven sin recargar, aunque el navegador puede guardar en caché el `.js`/`.css`: recarga con Ctrl+F5.)
3. Si algo falla (error 500, la app no responde), mira en la pestaña Web los enlaces **Error log** y **Server log**: ahí aparecen los errores de Python, incluidos los de `app.logger.exception(...)`.
4. Una librería nueva se instala desde la consola Bash con `pip install ...` (en el mismo entorno Python que usa la app).

### 16.2 Probar un endpoint sin la app (Postman o curl)

```bash
# 1) Login
curl -X POST https://usatapp.pythonanywhere.com/auth \
     -H "Content-Type: application/json" \
     -d '{"username":"correo@dominio","password":"tu_clave"}'
# → devuelve {"access_token": "...", "user": {...}}

# 2) Usar el token (OJO: el prefijo es JWT, no Bearer)
curl https://usatapp.pythonanywhere.com/api_obtenerIncidentes \
     -H "Authorization: JWT <access_token>"
```

En Postman: método POST a `/auth` con Body → raw → JSON; luego en las otras peticiones, pestaña Headers: `Authorization` = `JWT <token>`.

### 16.3 Recetas

**Agregar un endpoint nuevo (ejemplo: contar activos):**

```python
# controladores/activos_routes.py
@app.route("/api_contarActivos", methods=['GET'])
@jwt_required()
def api_contarActivos():
    try:
        if current_identity.rol != 'Administrador':
            return jsonify({"code": 0, "data": None, "msge": "Sin permiso"}), 403
        objcon = obtener_conexion()
        with objcon:
            with objcon.cursor() as cursor:
                cursor.execute("SELECT COUNT(*) AS total FROM activos_ti WHERE id_empresa = %s",
                               (current_identity.id_empresa,))
                fila = cursor.fetchone()
        return jsonify({"code": 1, "data": fila, "msge": "OK"})
    except Exception:
        app.logger.exception("Error en api_contarActivos")
        return jsonify({"code": -1, "data": None, "msge": "Error al contar"}), 500
```

Si lo pones en un archivo **existente**, ya queda registrado (el módulo ya se importa). Si creas un archivo **nuevo**, agrega `import controladores.mi_archivo` al final de `flask_app.py`. Luego Reload.

**Cambiar el máximo de fotos a 3:** `incidentes_routes.py` → `len(archivos) > 2` y el mensaje «Solo se permiten 2 fotos»; y en la app `MAX_FOTOS`. (La tabla no limita; el límite es solo de código.)

**Cambiar el tamaño máximo:** constante `MAX_FOTO_INCIDENTE_BYTES` y, en la app, `MAX_TAMANO_FOTO`.

**Aceptar otro formato (ej. GIF):** agregar `'.gif'` a `EXTENSIONES_FOTO_INCIDENTE` **y** una rama en `validar_foto_incidente` con su firma (`GIF8`); si no, caería en el `else` pensado para WEBP y lo rechazaría.

**Cambiar las horas del SLA:** hay **dos** sitios: el `CASE` de `sla_incumplidos` en `api_estadisticasAdministrador` y `SlaHelper.horasLimite()` en la app.

**Agregar un estado nuevo (ej. «En espera»):** (1) `ALTER TABLE incidentes MODIFY estado ENUM('Abierto','En proceso','En espera','Resuelto','Cerrado') NOT NULL DEFAULT 'Abierto'`; (2) las listas `estados_validos` de `api_cambiarEstadoIncidente` y las reglas de transición; (3) los filtros y reportes (`por_estado`); (4) la app.

**Agregar un campo a incidentes (ej. `piso`):** `ALTER TABLE incidentes ADD COLUMN piso VARCHAR(20) NULL`; en `api_registrarIncidente` leer `request.form.get('piso')` y añadirlo al `INSERT`; en `api_obtenerIncidente` ya sale con `i.*`, pero en `api_obtenerIncidentes` hay que agregar `i.piso` al `SELECT`.

**Cambiar la duración del token:** `JWT_EXPIRATION_DELTA = timedelta(days=30)` → por ejemplo `timedelta(hours=8)`.

**Cambiar la longitud mínima de contraseña:** `len(p_password) < 8` en `api_insertarUsuario` (y en `api_modificarUsuario`, `api_insertarEmpresa`) y el mismo valor en la app (`AddCollaboratorFragment`).

---

## 17. Fallas, riesgos y mejoras (conócelas antes que el profesor)

Es mejor que las menciones tú, con seguridad, a que él las descubra. Para cada una dice cómo lo explicarías.

| Tema | Qué pasa | Mejora |
| --- | --- | --- |
| `app.debug = True` | En producción, un error 500 puede mostrar el **depurador** de Werkzeug con código y variables. | Quitarlo o `False`. |
| `SECRET_KEY` débil y escrita en el código | Quien la sepa fabrica tokens de cualquier usuario. | Clave larga aleatoria, guardada en variable de entorno. |
| Credenciales en el código | La contraseña de MySQL está en `bd.py` (y como comentario en `bd.sql`); la clave de Firebase Admin está en `secrets/`. | Variables de entorno; rotar las claves; no compartir el zip. |
| `repr(e)` en la respuesta | En endpoints del estilo antiguo, el `msge` puede mostrar detalles internos del error. | Mensaje genérico + `app.logger.exception`. |
| Dos estilos de respuesta | Unos siempre devuelven HTTP 200; otros usan 4xx (y la app solo ve `body == null`). | Unificar el estilo y leer `errorBody()` en la app. |
| Fotos públicas | Todo lo de `/static/` se descarga sin token si se conoce la URL (el UUID la hace difícil de adivinar, pero no es autenticación). | Servir las fotos mediante un endpoint con `@jwt_required()`. |
| Sin límite global de subida | No hay `MAX_CONTENT_LENGTH`; el límite de 5 MB se comprueba **después** de recibir el archivo. | `app.config['MAX_CONTENT_LENGTH'] = ...`. |
| Fotos no se borran de disco | Si se borrara un incidente, sus filas caen en cascada pero los archivos quedan. (Hoy no existe endpoint para borrar incidentes.) | Borrar también los archivos. |
| Token de 30 días sin revocar | Al cerrar sesión solo se borra el token del celular; el token sigue siendo válido hasta vencer (aunque dar de baja al usuario sí lo invalida, por `identity()`). | Vida corta + refresco, o lista de revocados. |
| Una conexión por petición | Cada endpoint abre y cierra su propia conexión. | Pool de conexiones. |
| Push síncrono | La petición espera a Firebase antes de responder. | Cola o hilo aparte. |
| Sin límite de intentos de login | Se podrían probar contraseñas sin freno. | Limitar intentos por IP/correo. |
| Empresa Inactiva no bloquea el login | Sus usuarios siguen entrando. | Validar el estado de la empresa en `authenticate`/`identity`. |
| Correo: validación mínima | El servidor solo exige `@` (y en empresas, un punto en el dominio); la app usa `Patterns.EMAIL_ADDRESS`. | Una expresión regular más estricta en el servidor. |
| `bd.sql` mezcla esquema y parches | Ver aviso de la sección 13.4. | Separar en `schema.sql` y `migraciones/`. |

---

## 18. Preguntas probables del backend (con respuesta)

1. **¿Qué framework usas y por qué?** Flask: un microframework de Python, ligero, ideal para una API REST pequeña. Cada función con `@app.route` es un endpoint.
2. **¿Cómo se registra un endpoint?** Con `@app.route(ruta, methods=[...])`; el módulo debe importarse en `flask_app.py` (al final) para que se ejecute el decorador.
3. **¿Por qué los `import controladores...` están al final?** Para evitar la importación circular: los controladores hacen `from flask_app import app` y `app` debe existir antes.
4. **¿Qué hace `@jwt_required()`?** Exige un token válido en `Authorization: JWT <token>`; si no, responde 401. Si es válido, deja al usuario en `current_identity`.
5. **¿Qué es `current_identity`?** El usuario dueño del token, reconstruido por `identity()` consultando la base en cada petición.
6. **¿Cómo se guardan las contraseñas?** Con `generate_password_hash` (PBKDF2-SHA256 con sal); al entrar se compara con `check_password_hash`. Nunca se guardan en texto plano.
7. **¿Cómo evitas la inyección SQL?** Con parámetros `%s` y tupla de valores en `cursor.execute`, nunca concatenando texto.
8. **¿Qué es una transacción y dónde la usas?** Un conjunto de operaciones que se confirman juntas (`commit`) o se revierten (`rollback`). Ejemplo: al cambiar de estado se actualiza el incidente, se apaga el GPS y se inserta el historial.
9. **¿Para qué sirve `FOR UPDATE`?** Bloquea la fila hasta terminar la transacción, evitando que dos personas modifiquen o numeren a la vez.
10. **¿Cómo garantizas que una empresa no vea datos de otra?** La empresa sale del token (`current_identity.id_empresa`), todas las consultas filtran por `id_empresa` y además la base tiene llaves foráneas compuestas `(id_empresa, id)`.
11. **¿Cómo se generan los códigos `INC-0001`?** Con una tabla contador por empresa (`secuencia_incidentes`) leída con `FOR UPDATE` dentro de la misma transacción; el formato sale de `"INC-{0:04d}".format(n)`.
12. **¿Qué hace `secure_filename`?** Limpia el nombre del archivo: quita rutas, caracteres especiales y no ASCII, para que el cliente no pueda escribir fuera de la carpeta ni usar nombres peligrosos.
13. **¿Por qué antepones un `uuid`?** Para que dos archivos con el mismo nombre no se sobrescriban y la URL no sea adivinable.
14. **¿Cómo compruebas que un archivo es realmente una imagen?** Leo los primeros bytes («números mágicos») y los comparo con los del formato: JPEG `FF D8 FF`, PNG `89 50 4E 47...`, WEBP `RIFF....WEBP`.
15. **¿Dónde se guardan las fotos y qué va a la base?** En `static/uploads/incidentes/` del servidor; en MySQL solo la ruta relativa (`fotos_incidente.ruta_archivo`).
16. **¿Qué pasa si falla el guardado a mitad del registro?** `rollback()` de la base y se eliminan del disco las fotos ya guardadas (`archivos_guardados`).
17. **¿Para qué sirve `pass`?** Es la instrucción «no hacer nada»: se usa en `except` para ignorar un fallo secundario (por ejemplo, un `rollback` que también falla) y en un `if` que intencionalmente no agrega ningún filtro.
18. **¿Cómo llega una notificación push?** Después del `commit`, `fcm_service` busca el token FCM del usuario y envía con Firebase Admin un mensaje de datos con prioridad alta; también guarda la notificación en `notificaciones` y el resultado en `notificaciones_log`.
19. **¿Cómo sabes la ubicación de un técnico?** La app la envía cada ~30 s a `api_actualizarUbicacionTecnico` mientras el incidente está En proceso; el servidor guarda la última posición (una fila por técnico) y el administrador solo ve las de los últimos 2 minutos.
20. **¿Por qué hay baja lógica de usuarios?** Porque hay historiales e incidentes que los referencian; se marca `activo = FALSE` en vez de borrar, y `identity()` rechaza su token.
21. **¿Por qué el panel web usa `sessionStorage`?** Guarda el token solo mientras dure la pestaña; al cerrarla, se pierde y hay que iniciar sesión otra vez.
22. **¿Qué hace `jsonify`?** Convierte diccionarios/listas Python en una respuesta HTTP JSON con el `Content-Type` correcto.

---

## 19. Glosario rápido

| Término | Significado |
| --- | --- |
| **Endpoint** | URL concreta del servidor que ejecuta una función (ej. `/api_obtenerIncidentes`). |
| **API REST** | Servidor que expone endpoints y responde datos (JSON) en vez de páginas. |
| **JSON** | Formato de texto para datos: `{"clave": valor}`. |
| **JWT** | Token firmado que prueba quién eres sin guardar sesión en el servidor. |
| **Decorador (`@...`)** | Línea sobre una función que le añade comportamiento (`@app.route`, `@jwt_required()`). |
| **Cursor** | Objeto de PyMySQL con el que se ejecutan consultas. |
| **Commit / Rollback** | Confirmar / deshacer los cambios de una transacción. |
| **Hash** | Resultado irreversible de aplicar un algoritmo a una contraseña. |
| **Sal (salt)** | Texto aleatorio que se mezcla antes del hash para que contraseñas iguales den hashes distintos. |
| **UUID** | Identificador aleatorio prácticamente único. |
| **Multipart** | Formato de petición HTTP que mezcla campos de texto y archivos. |
| **Número mágico** | Primeros bytes de un archivo que identifican su formato. |
| **ENUM** | Columna que solo admite valores de una lista fija. |
| **FK compuesta** | Llave foránea formada por dos columnas, aquí `(id_empresa, id)`. |
| **Baja lógica** | Marcar un registro como inactivo en vez de borrarlo. |
| **FCM** | Firebase Cloud Messaging: servicio de Google que entrega las notificaciones push. |
| **WSGI** | Estándar que permite a un servidor web (PythonAnywhere) ejecutar una aplicación Python (Flask). |
| **CDN** | Servidor externo desde donde el navegador descarga una librería (aquí `qrcodejs`). |
| **XSS** | Ataque que inyecta código en una página; se evita con `escapeHTML`. |
| **Path traversal** | Ataque que usa `../` en un nombre de archivo para salir de la carpeta; lo frena `secure_filename`. |
