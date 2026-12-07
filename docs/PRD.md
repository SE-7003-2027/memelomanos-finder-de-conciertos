# PRD — Finder de Conciertos

## El problema

Encontrar conciertos y eventos musicales relevantes hoy en día está
disperso entre varias plataformas (redes sociales, sitios de venta de
boletos, páginas de venues específicos), lo que hace difícil para una
persona descubrir de forma centralizada qué conciertos hay disponibles
según sus gustos, ciudad o fechas.

La oportunidad es ofrecer una plataforma centralizada donde los usuarios
puedan descubrir conciertos según sus artistas favoritos, ciudad y fechas.
Esto reduce la necesidad de consultar varias páginas para encontrar eventos
y facilita guardar conciertos de interés en un perfil personal.

## Objetivos y lo que se queda fuera

**Objetivos (qué se vería como éxito):**

- Un usuario puede buscar conciertos por artista, ciudad o fecha
- Un usuario puede crear un perfil y guardar conciertos de su interés.
- Un usuario puede escuchar al artista desde el detalle de un concierto, sin salir de la página (SoundCloud, ver ADR-005).

**Fuera de alcance (por ahora):**

- Venta o compra de boletos dentro de la plataforma
- Integración con redes sociales
- Conectar la cuenta de SoundCloud del usuario (likes, playlists o seguir artistas): solo se usan datos públicos

## User stories / requerimientos

- Como usuario, quiero buscar conciertos por artista para encontrar fechas próximas de mis artistas favoritos.
- Como usuario, quiero buscar conciertos por ciudad para ver qué hay disponible cerca de mí.
- Como usuario, quiero buscar conciertos por rango de fechas para encontrar eventos durante un periodo específico.
- Como usuario, quiero crear una cuenta e iniciar sesión para acceder a mi perfil.
- Como usuario autenticado, quiero guardar conciertos como favoritos para consultarlos después.
- Como usuario autenticado, quiero consultar y administrar mi lista de conciertos favoritos.
- Como usuario, quiero consultar los detalles de un concierto para conocer la información del evento.
- Como usuario, quiero escuchar al artista desde el detalle del concierto para decidir si me interesa ir.

## Métricas de éxito

- El tiempo de respuesta de las búsquedas debe ser menor a 500 ms en las pruebas realizadas en el entorno de desarrollo.
- Los filtros por artista, ciudad y fecha deben devolver resultados que cumplan con los criterios indicados.
- Los conciertos almacenados en la base de datos deben poder consultarse sin errores.
- Un usuario debe poder agregar, consultar y quitar conciertos de su lista de favoritos.
- El inicio de sesión debe funcionar y las rutas protegidas deben rechazar solicitudes sin un token válido.
- Si SoundCloud no tiene datos del artista o no responde, el detalle del concierto se sigue mostrando sin errores.

## Restricciones y supuestos

- Stack definido: Java 21 + Spring Boot, Maven (ver ADR-001).
- Proyecto académico con fecha de entrega ligada al calendario del curso.
- Equipo de 5 personas, con disponibilidad limitada por otras materias.
- Los conciertos se obtienen de la Discovery API de Ticketmaster (ADR-006), que requiere una clave de API y limita las solicitudes. Por eso los datos se sincronizan de forma programada y no en cada consulta. Si la clave falta o la integración está deshabilitada, el proveedor se desactiva sin lanzar errores.
- SoundCloud reemplaza a Spotify como fuente de música (ADR-005). Registrar una app en su API requiere una cuenta con Artist Pro y limita los tokens a 50 cada 12 horas; sin credenciales se usa su endpoint público oEmbed, con la URL del artista capturada a mano o con URLs de perfil armadas a partir de su nombre.
