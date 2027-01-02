# ADR-009: Historial musical del usuario y recomendaciones de conciertos

## Status

Propuesta

## Contexto

La idea original del proyecto es recomendar conciertos, festivales y
artistas similares a partir de lo que cada usuario escucha en Spotify,
YouTube, Tidal o SoundCloud. Hoy la app solo busca conciertos por artista,
ciudad y fecha. `/usuarios/me/artistas-top` y
`/usuarios/me/conciertos-recomendados` existen en `openapi.yml` desde que
se pensaba usar la API de Spotify, pero no tienen implementación.

Para recomendar hacen falta dos datos que la app no tiene:

1. **Qué escucha el usuario.** El PRD deja fuera conectar cuentas de otros
   servicios, y el [ADR-005](./005-integracion-con-soundcloud.md) ya
   descartó la API de Spotify. Conectar cuentas con OAuth también pediría
   registrar una app en cada plataforma, guardar tokens de terceros y pasar
   sus revisiones, algo que no cabe en el tiempo que queda.
2. **Qué artistas se parecen a los suyos.** Sin eso, solo podríamos
   recomendar conciertos de artistas que el usuario ya conoce.

Además, el historial de una persona es un dato personal: no queremos
guardar más de lo necesario.

## Decisión

### 1. El historial se importa desde archivos que el usuario descarga

El usuario descarga sus datos de cada plataforma y sube a la app solo el
archivo de historial. La app nunca pide ni recibe contraseñas ni tokens de
otros servicios.

| Plataforma | Archivo | Campos que se leen |
| ---------- | ------- | ------------------ |
| Spotify ("Descargar tus datos" → Datos de la cuenta) | `StreamingHistory_music_*.json` | `artistName`, `msPlayed` |
| Spotify (Historial de reproducción extendido) | `Streaming_History_Audio_*.json` | `master_metadata_album_artist_name`, `ms_played` |
| YouTube Music (Google Takeout) | `watch-history.json` | Entradas con `header` = `"YouTube Music"`; el artista es `subtitles[0].name` sin el sufijo ` - Topic` |
| Tidal y otras (TuneMyMusic, Soundiiz, a mano) | CSV `artista,reproducciones` con encabezado, UTF-8 | `artista`, `reproducciones` |
| Cualquiera | Captura manual en la app | Nombre del artista |

Reglas comunes:

- En Spotify solo cuentan las reproducciones de **30 segundos o más**; las
  más cortas suelen ser canciones saltadas.
- Cada importación cuenta reproducciones por artista normalizado (igual que
  el agregador: sin espacios extra, sin acentos y sin distinguir mayúsculas)
  y guarda los **50 artistas con más reproducciones** de esa fuente.
  Importar otra vez la misma fuente reemplaza los datos anteriores de esa
  fuente.
- Se aceptan archivos de hasta **20 MB** (configurable). Un archivo con
  otro formato responde `400` con un mensaje que explica qué archivo subir.
- Cada plataforma es una clase que implementa `LectorHistorial`, en
  `integracion/historial/`. Agregar otra plataforma es agregar otra clase.
- SoundCloud no ofrece una exportación de historial y conectar la cuenta
  sigue fuera de alcance (ADR-005). Quien solo use SoundCloud puede agregar
  sus artistas a mano.

### 2. Qué se guarda

Solo se guarda, por usuario, fuente y artista: el nombre normalizado, el
nombre como se muestra, el número de reproducciones y la fecha de la última
importación (tabla `usuario_artista`). El archivo se procesa en memoria y se
descarta. No se guardan canciones, fechas de reproducción, IP, país ni
plataforma, y ninguno de esos datos se escribe en los logs. Al borrar al
usuario se borran sus artistas.

### 3. Artistas similares con Last.fm

Se usa el método `artist.getSimilar` de la API de Last.fm. Recibe el
nombre de un artista y devuelve artistas parecidos con un valor `match`
entre 0 y 1. Pide una clave de API (`LASTFM_API_KEY`) y no requiere que
el usuario de la app tenga cuenta.

Desde el 1 de diciembre de 2026, Last.fm pide que el dueño de la clave
tenga una suscripción Pro activa para usar este método; sin ella, la API
responde con el error 33 ("Pro Required"). Por eso los artistas similares
son un extra: si la clave no tiene Pro, la app sigue recomendando
conciertos de los artistas del usuario, solo sin descubrimiento.

Sigue las reglas del [ADR-006](./006-integraciones-externas.md) para
integraciones: la clave vive en una variable de entorno y nunca llega al
frontend, el cliente tiene un timeout corto, y si falta la clave o Last.fm
falla, se regresa una lista vacía sin romper la recomendación. Los
resultados se guardan en caché en memoria 24 horas por artista para no
repetir llamadas.

### 4. Peso de cada artista para el usuario

Cada artista del usuario recibe un peso entre 0 y 1:

- Artista agregado a mano: **1.0**, porque el usuario lo eligió.
- Artista importado: reproducciones del artista ÷ reproducciones del
  artista más escuchado **de esa misma fuente**. Así, miles de
  reproducciones en Spotify no aplastan a unas cuantas en YouTube.
- Si aparece en varias fuentes, se toma el peso más alto.

`/usuarios/me/artistas-top` regresa los artistas ordenados por ese peso.

### 5. Puntaje de un concierto recomendado

1. **Artistas directos:** los 20 artistas con más peso.
2. **Artistas similares:** para cada artista directo, hasta 10 similares de
   Last.fm con `match` ≥ 0.3. Su peso es `0.6 × peso del artista directo ×
   match`. Si un similar ya es artista directo, cuenta como directo. Si sale
   como similar de varios artistas, se toma el peso más alto.
3. **Candidatos:** conciertos disponibles, de hoy en adelante, de un artista
   directo o similar, que **no** estén en los favoritos del usuario.
   `ciudad`, `fechaDesde` y `fechaHasta` funcionan como filtros, igual que
   en `GET /conciertos`.
4. **Puntaje:** `peso del artista × factor de fecha`. El factor de fecha vale
   1.0 para conciertos dentro de los próximos 30 días y baja en línea recta
   hasta 0.5 para conciertos a un año o más.
5. **Orden:** por puntaje de mayor a menor y, en empate, por fecha más
   cercana.
6. **Motivo:** cada resultado explica por qué se recomienda, por ejemplo
   *"Escuchas a Zoé"* o *"Parecido a Zoé, que escuchas"*.

Cuando existan los festivales, un festival se compara con todo su cartel y
toma el peso del artista del cartel que más le interese al usuario.

### 6. Contrato

- `GET /usuarios/me/artistas-top?limite=` regresa los artistas del usuario
  ordenados por peso, con sus fuentes y reproducciones.
- `GET /usuarios/me/conciertos-recomendados` acepta `ciudad`, `fechaDesde`,
  `fechaHasta`, `pagina` y `tamano`, y regresa una página con los mismos
  campos de paginación que `GET /conciertos` (#140). Cada elemento trae el
  concierto, su puntuación, el motivo y si la recomendación viene de un
  artista similar. `sinHistorial` es `true` cuando el usuario todavía no
  tiene artistas, para que la interfaz lo invite a importar su historial.

Los nombres exactos de los campos y los demás endpoints (importar
historial, administrar artistas y artistas similares) se definen en
`openapi.yml` junto con su implementación (#153, #154, #156, #157).

## Consecuencias

**Pros:**

- Cumple la idea original del proyecto sin conectar cuentas ni manejar
  tokens de terceros.
- El mismo flujo sirve para Spotify, YouTube Music, Tidal y cualquier
  plataforma que exporte un CSV.
- Se guarda lo mínimo: nombres de artistas y conteos.
- Last.fm agrega descubrimiento y, si falla, las recomendaciones de
  artistas directos siguen funcionando.
- La fórmula es simple y fácil de probar con datos controlados.

**Contras:**

- El usuario tiene que descargar sus datos y subirlos. En Spotify, los
  "Datos de la cuenta" tardan unos 5 días en llegar y el historial
  extendido hasta 30.
- El historial no se actualiza solo: hay que volver a subir el archivo.
- Los formatos de exportación no son APIs oficiales y pueden cambiar.
- Agregamos una dependencia externa más (Last.fm), con su propia clave y
  sus términos de uso. Para tener artistas similares, el dueño de la clave
  necesita Last.fm Pro, que es de pago.
- Los pesos (0.6, 0.3, 30 días, un año) son una primera aproximación; habrá
  que ajustarlos al probar con historiales reales.

## Alternativas consideradas

- **Conectar la cuenta de Spotify con OAuth y su Web API:** daría los
  artistas top sin pasos manuales, pero ya se descartó en el ADR-005 y
  pediría registrar la app, guardar tokens y depender de un modo de
  desarrollo con usuarios limitados. Se descarta por alcance y tiempo.
- **Solo captura manual de artistas:** es lo más simple, pero se aleja de
  la idea de usar el historial real. Se conserva como complemento.
- **Recomendar por género musical:** los conciertos del catálogo no traen
  un género confiable y habría que mantener una lista de géneros. Se
  descarta.
- **Calcular la similitud nosotros (artistas que se repiten en historiales
  de varios usuarios):** necesita muchos usuarios con historial para dar
  buenos resultados, y la app empieza sin ninguno. Se descarta.
- **Otra API de artistas similares:** se eligió Last.fm porque no requiere
  cuenta del usuario y regresa un puntaje de similitud directo. Cuando se
  escribió este ADR la clave era gratuita; desde diciembre de 2026 el método
  pide Pro, así que si el equipo no lo paga, la recomendación funciona solo
  con los artistas del usuario.
