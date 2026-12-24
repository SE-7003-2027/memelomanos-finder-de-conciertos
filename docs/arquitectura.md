# Arquitectura del sistema

Este documento es la referencia de arquitectura del proyecto. La wiki
enlaza aquí en lugar de tener su propia copia: si cambia algo de la
arquitectura, se actualiza este archivo en el mismo PR.

## Visión general

El sistema tiene tres piezas que se comunican por HTTP (ver ADR-001,
ADR-002 y ADR-003):

```mermaid
flowchart LR
    UI["Interfaz web<br/>(SPA con Vue, frontend/)"] -- "HTTP/JSON<br/>/api/v1" --> API["Backend<br/>(Spring Boot, src/)"]
    API --> DB[("PostgreSQL")]
    API -- "HTTPS<br/>Sincronización programada" --> TM["Ticketmaster"]
    API -- "HTTPS<br/>API o oEmbed" --> SC["SoundCloud"]
    API -- "HTTPS<br/>Discovery API" --> TM["Ticketmaster"]
    UI -. "iframe del reproductor" .-> SC
```

- La **interfaz** solo habla con la API por HTTP. No tiene acceso a la
  base de datos ni a las clases del backend.
- El **backend** concentra toda la lógica de negocio, las validaciones y
  el acceso a datos. Es la fuente de verdad.
- **Ticketmaster** alimenta el catálogo mediante sincronización programada.
  La interfaz consulta los conciertos guardados a través del backend. Ver
  [ADR-006](adr/006-integraciones-externas.md) y
  [ADR-007](adr/007-sincronizacion-de-conciertos.md).
- **SoundCloud** se usa para el reproductor (ADR-005). Solo el backend
  le pide datos, porque las credenciales no pueden llegar al navegador; la
  interfaz únicamente carga el reproductor embebido de SoundCloud en un
  `iframe` con la URL que le da el backend.
- El **contrato** `src/main/resources/static/openapi.yml` es el acuerdo
  entre las dos partes: si un endpoint cambia, primero se cambia el
  contrato.

## Backend

### Capas

El backend sigue una arquitectura en capas para separar
responsabilidades:

| Capa | Paquete | Responsabilidad |
| ---- | ------- | --------------- |
| Controller | `controller` | Recibe la petición HTTP, valida el cuerpo y llama al Service. No tiene lógica de negocio |
| Service | `service` | Reglas de negocio (por ejemplo, correo único o favoritos sin duplicados) |
| Repository | `repository` | Acceso a datos con Spring Data JPA |
| Model | `model` | Entidades (`Concierto`, `Usuario`) y cuerpos de petición (`RegistroRequest`, `FavoritoRequest`, `ConciertoRequest`) |
| Exception | `exception` | Excepciones del dominio y manejador global de errores |
| Config | `config` | Prefijo `/api/v1` (`WebConfig`) |
| Security | `security` | Autenticación con JWT y reglas de acceso por rol (`ConfiguracionSeguridad`, `JwtService`, `JwtAuthenticationFilter`) |
| Datos de prueba | `datosdeprueba` | Datos de ejemplo para desarrollo |
| Integración | `integracion` | Servicios externos ([ADR-007](adr/007-sincronizacion-de-conciertos.md)). `integracion/soundcloud` (ADR-005) e `integracion/ticketmaster` (ADR-006) hacen peticiones HTTP; `integracion/superboletos` y `integracion/viagogo` solo arman enlaces de búsqueda |

```
com.memelomanos.finderconciertos
├── FinderDeConciertosApplication.java   (clase principal de Spring Boot)
├── config/
├── security/
├── datosdeprueba/
├── controller/
├── service/
├── repository/
├── model/
├── exception/
└── integracion/
    ├── ProveedorConciertos.java   interfaz común de los proveedores (hoy solo la implementa Ticketmaster)
    ├── soundcloud/                clientes de la API y de oEmbed, configuración y respuesta
    ├── ticketmaster/              cliente de la Discovery API y proveedor
    ├── superboletos/              enlaces de búsqueda, sin API
    └── viagogo/                   enlaces de búsqueda, sin API
```

Las entidades y sus relaciones están descritas en la página
[Modelo de datos](https://github.com/SE-7003-2027/memelomanos-finder-de-conciertos/wiki/Modelo-de-datos)
de la wiki.

### Flujo de una petición

Ejemplo: marcar un concierto como favorito
(`POST /api/v1/usuarios/favoritos`).

```mermaid
sequenceDiagram
    participant C as Cliente
    participant Ctl as UsuarioController
    participant Svc as UsuarioService
    participant Repo as Repositories
    participant DB as PostgreSQL
    participant Err as ManejadorGlobalDeExcepciones

    C->>Ctl: POST /usuarios/favoritos {usuarioId, conciertoId}
    Ctl->>Ctl: @Valid FavoritoRequest
    Ctl->>Svc: agregarFavorito(usuarioId, conciertoId)
    Svc->>Repo: buscar usuario y concierto por id
    Repo->>DB: SELECT
    DB-->>Repo: filas
    alt existen los dos
        Svc->>Repo: guardar usuario con el nuevo favorito
        Repo->>DB: INSERT en la tabla de favoritos
        Svc-->>Ctl: Usuario actualizado
        Ctl-->>C: 200 OK + Usuario
    else no existe alguno
        Svc--xErr: lanza NoEncontradoException
        Err-->>C: 404 + ErrorRespuesta
    end
```

### Manejo de errores

`ManejadorGlobalDeExcepciones` traduce las excepciones a respuestas HTTP
con un formato común (`ErrorRespuesta`: `status`, `error`, `mensaje`,
`timestamp`). Sin él, cualquier excepción llegaría al cliente como un
`500` genérico.

| Excepción | Respuesta |
| --------- | --------- |
| `UsuarioNoEncontradoException`, `ConciertoNoEncontradoException` | `404 Not Found` |
| `ArtistaSinSoundCloudException` (sin perfil o SoundCloud no respondió) | `404 Not Found` |
| `CorreoDuplicadoException` | `409 Conflict` |
| `MethodArgumentNotValidException` (falla `@Valid`) | `400 Bad Request` |
| `MissingServletRequestParameterException` (falta un parámetro) | `400 Bad Request` |
| `HttpMessageNotReadableException` (JSON mal formado o de tipo incorrecto) | `400 Bad Request` |

Para agregar un caso nuevo, crea la excepción en `exception/` y añade un
`@ExceptionHandler` en el manejador.

### Integración con SoundCloud

`GET /api/v1/artistas/soundcloud?nombre={nombre}` lo atiende
`ArtistaController`, que llama a `ArtistaService`. La ruta anterior
`/artistas/{nombre}/soundcloud` se conserva temporalmente por compatibilidad, aunque esta obsoleta.
El servicio prueba en orden (ADR-005):

```mermaid
flowchart TD
    A["ArtistaService.obtenerSoundCloud(nombre)"] --> C{"¿Está en la caché<br/>y no ha vencido?"}
    C -- "sí, encontrado" --> R["200 + ArtistaSoundCloud"]
    C -- "sí, no encontrado" --> E
    C -- no --> M{"¿Algún concierto tiene<br/>soundcloudUrl?"}
    M -- sí --> PM["URL manual + SoundCloudOEmbedCliente<br/>origen: manual"]
    M -- no --> K
    PM -- "encontrado" --> G["Guardar en caché"] --> R
    PM -- "falla" --> K{"¿Hay credenciales?"}
    K -- sí --> PA["Plan A: SoundCloudCliente<br/>token + /users + /tracks<br/>origen: api"]
    K -- no --> PC
    PA -- "encontrado" --> G
    PA -- "no encontrado o falla" --> PC["Plan C: URLs deducidas del nombre<br/>+ SoundCloudOEmbedCliente<br/>origen: automatico"]
    PC -- "nombre coincide" --> G
    PC -- "ninguna coincide" --> N["Guardar 'no encontrado'<br/>en caché (6 h)"] --> E["404 + ErrorRespuesta"]
    PC -- "SoundCloud falló" --> E
```

- **Token:** `SoundCloudCliente` guarda el token en memoria y lo reutiliza
  hasta un minuto antes de que venza; después lo renueva con el refresh
  token. SoundCloud solo da 50 tokens nuevos cada 12 horas por app.
- **Caché:** `ArtistaService` guarda cada respuesta por artista, con un
  tope de 500 artistas: las exitosas por `soundcloud.duracion-cache` (24 h
  por defecto) y los "no encontrado" por
  `soundcloud.duracion-cache-no-encontrados` (6 h por defecto). Si
  SoundCloud falló no se guarda nada, para reintentar en la siguiente
  petición. La `soundcloudUrl` forma parte de la clave, así que capturarla
  se ve de inmediato.
- **Errores:** cualquier falla de SoundCloud (timeout de 5 s, `401`, `429`)
  se registra en el log y termina en `404`, nunca en `500`.
- **Seguridad:** el `client_secret` solo vive en variables de entorno y en
  `SoundCloudPropiedades`, cuyo `toString` no lo imprime. La respuesta solo
  trae datos públicos, y de oEmbed se toma únicamente la URL del widget
  oficial (`https://w.soundcloud.com/player/`), no su HTML.

### Sincronización de conciertos

`SincronizacionService` descarga los conciertos de los proveedores
habilitados y los guarda en PostgreSQL. Hoy el único con API es
Ticketmaster, que exige una clave y limita las solicitudes (ADR-006).

```mermaid
flowchart TD
    CRON["Tarea programada<br/>(cron, zona UTC)"] --> S["SincronizacionService<br/>sincronizar()"]
    ADM["POST /admin/sincronizar<br/>(solo ADMIN)"] --> CTL["SincronizacionController"] --> S
    S --> AG["AgregadorConciertosService<br/>descargarCatalogos()"]
    AG --> TP["TicketmasterProveedor<br/>+ TicketmasterCliente"] --> TM["Ticketmaster<br/>Discovery API"]
    AG --> V{"¿El catálogo<br/>está vacío?"}
    V -- sí --> Z["Regresa 0<br/>sin cambios en la base"]
    V -- no --> T["Transacción"]
    T --> GU["Guardar los conciertos"]
    T --> AU["Marcar como no disponibles<br/>los que ya no llegan"]
    GU --> DB[("PostgreSQL")]
    AU --> DB
```

- **Cuándo corre:** `sincronizar()` tiene `@Scheduled` con el cron de
  `sincronizacion.ticketmaster.cron` (variable
  `TICKETMASTER_SINCRONIZACION_CRON`, por defecto `0 0 */6 * * *`, es
  decir, cada 6 horas) en zona UTC. Con el valor `-` la tarea queda
  desactivada. También se puede lanzar a mano con
  `POST /admin/sincronizar`, que solo permite el rol `ADMIN` y responde
  `{"procesados": n}`.
- **Proveedores:** `ProveedorConciertos` es la interfaz común y hoy solo
  la implementa `TicketmasterProveedor`, que usa `TicketmasterCliente`
  para hablar con la API. `superboletos` y `viagogo` todavía no la
  implementan ni hacen peticiones: solo arman URLs de búsqueda (Plan B,
  ADR-006) y están deshabilitados por defecto. `agregador.timeout`
  (`AGREGADOR_TIMEOUT`, 10 s por defecto) limita la espera por proveedor.
- **Clave y deshabilitado:** si `TICKETMASTER_API_KEY` está vacía o
  `TICKETMASTER_HABILITADO=false`, el proveedor se desactiva sin lanzar
  errores.
- **Catálogo vacío:** si la descarga no trae ningún concierto, no se
  guarda ni se retira nada, porque un catálogo vacío no confirma que los
  eventos guardados ya no existan.
- **Guardado:** todo ocurre en una transacción que se abre después de
  consultar las APIs externas. Los métodos de `SincronizacionService` son
  `synchronized`, así que dos sincronizaciones no crean a la vez el mismo
  evento en una instancia. Los eventos sin `fuente` o sin `idExterno` se
  omiten.
- **Eventos retirados:** solo se revisan las fuentes cuya descarga llegó
  completa (`catalogo.idsPorFuenteCompleta()`). Si un proveedor falla o
  se pasa del timeout, no se retira nada de esa fuente, así que una falla
  de Ticketmaster no apaga el catálogo. En una fuente completa, los
  conciertos con fecha de hoy en adelante (horario de Ciudad de México)
  que ya no aparecen se marcan como no disponibles (`disponible = false`)
  en lugar de borrarse.

### Prefijo `/api/v1`

Los controllers no repiten `/api/v1` en sus rutas: `WebConfig` lo agrega
a todos los controllers del paquete `controller`. Se limita a ese
paquete a propósito, porque aplicarlo a todos los `@RestController`
movería también los endpoints internos de springdoc y Swagger UI dejaría
de funcionar. Esto también facilita publicar una `/api/v2` sin romper la
v1.

### Contrato OpenAPI y código generado

Swagger UI lee el contrato de `src/main/resources/static/openapi.yml`
(configurado en `application.yml`) y lo muestra en
http://localhost:8080/swagger-ui/index.html.

El `pom.xml` también configura `openapi-generator-maven-plugin`, que
genera interfaces y modelos en `target/generated-sources` (paquetes
`com.memelomanos.conciertos.api` y `com.memelomanos.conciertos.model`).
Sin embargo, los controllers del proyecto están escritos a mano y **no
implementan** esas interfaces, y las entidades reales son las del paquete
`com.memelomanos.finderconciertos.model`. En la práctica, el contrato y
el código se mantienen sincronizados a mano: al cambiar un endpoint hay
que actualizar los dos.

## Interfaz (SPA con Vue)

La interfaz vive en la carpeta `frontend/` y está construida con Vue 3,
Vue Router y Vite (ver ADR-002).

```
frontend/src/
├── api/          cliente HTTP compartido y una función por endpoint
├── stores/       estado compartido, como el usuario actual y sus favoritos
├── views/        una vista por ruta
├── components/   piezas reutilizables, como BotonFavorito
├── router/       rutas de la aplicación
└── utils/        fechas y validaciones
```

- **Llamadas a la API:** todas pasan por `src/api/cliente.js`, que
  antepone `/api/v1`, envía y recibe JSON, y convierte las respuestas de
  error en un `ErrorApi` con el `status` y el `mensaje` del backend. Las
  vistas usan las funciones de `src/api/` y no llaman a `fetch`
  directamente. Cuando exista el login, el token se agregará solo en ese
  archivo.
- **Usuario actual:** mientras no haya login, `src/stores/usuario.js`
  guarda el usuario elegido al registrarse o al entrar con su correo, y
  solo conserva su `id` en `localStorage`.
- **Comunicación con el backend en desarrollo:** el backend corre en el
  puerto `8080` y Vite en el `5173`. El proxy de Vite
  (`server.proxy` en `vite.config.js`) reenvía `/api` al backend, así que
  el navegador no necesita CORS. Para un despliegue con orígenes
  distintos hará falta configurar CORS en el backend (#55).

## Pendientes de arquitectura

Las decisiones abiertas (migraciones de base de datos, origen de los
datos de conciertos y despliegue) están listadas en la página
[Decisiones de arquitectura](https://github.com/SE-7003-2027/memelomanos-finder-de-conciertos/wiki/Decisiones-de-arquitectura)
de la wiki.
