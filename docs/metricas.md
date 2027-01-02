# Métricas de éxito

Cómo se comprueba cada métrica de éxito del [PRD](./PRD.md) (#164). Las
pruebas de aceptación recorren la API completa (seguridad, controllers,
servicios y PostgreSQL), como lo haría la interfaz. Las pruebas de la
interfaz (Vitest) cubren lo que ve el usuario.

| Métrica del PRD | Cómo se comprueba | Pruebas |
| --------------- | ----------------- | ------- |
| Las búsquedas responden en menos de 500 ms | Se llena la base con 1 000 conciertos y se mide `GET /conciertos` sin filtros, por artista, por ciudad, por fechas, con todos los filtros y en una página lejana. Primero hay 3 llamadas de calentamiento; después, 10 mediciones por búsqueda, y ninguna puede pasar de 500 ms. | `RendimientoBusquedaTest` |
| Los filtros por artista, ciudad y fecha devuelven resultados que cumplen los criterios | Cada filtro por separado y combinados, con coincidencia parcial y sin distinguir mayúsculas, el orden por fecha, un filtro sin resultados (página vacía, no error) y un rango de fechas al revés (400). | `MetricasPrdTest` (filtros); `ConciertoControllerTest` y `ConciertoServiceTest`; `BarraBusqueda.test.js` (interfaz, #149) |
| Los conciertos guardados se consultan sin errores | El detalle de un concierto guardado se lee por su id; un id que no existe responde 404, no 500. Las migraciones y las restricciones de la base se prueban aparte. | `MetricasPrdTest` (detalle); `EsquemaBaseDeDatosTest` |
| Un usuario puede agregar, consultar y quitar favoritos | Flujo completo con un usuario real: registro, login, agregar un favorito, verlo en la lista, quitarlo y ver la lista vacía. | `MetricasPrdTest` (favoritos); `BotonFavorito.test.js` (#149) y `PerfilView.test.js` (#150) (interfaz) |
| El inicio de sesión funciona y las rutas protegidas rechazan peticiones sin token válido | Registro y login regresan un token; una contraseña incorrecta responde 401; una ruta protegida responde 401 sin token y con un token inválido. Los permisos por rol se prueban aparte. | `MetricasPrdTest` (sesión); `SeguridadApiTest`; `usuario.test.js` y `EntrarView.test.js` (#150) (interfaz) |
| Si SoundCloud no tiene datos o no responde, el detalle del concierto se sigue mostrando | Con SoundCloud simulado sin responder, el detalle del concierto responde 200 y la ruta de SoundCloud responde 404 (no 500), así que la interfaz muestra el detalle sin el reproductor. | `MetricasPrdTest` (SoundCloud); `ArtistaServiceTest`; `ReproductorSoundCloud.test.js` (interfaz) |

Las pruebas de aceptación están en
`src/test/java/com/memelomanos/finderconciertos/aceptacion/`. Las de la
interfaz están en `frontend/src/**/__tests__/`; las que tienen número de PR
entran cuando ese PR se mergee.

## Cómo correrlas

Las pruebas de aceptación necesitan PostgreSQL, así que solo corren si
`DB_URL` está definida, igual que `EsquemaBaseDeDatosTest`. El job `Tests`
del CI la define con su servicio de PostgreSQL, así que corren en cada PR.

En tu computadora, con la base levantada:

```bash
DB_URL=jdbc:postgresql://localhost:5432/finder_conciertos ./mvnw test -Dtest='MetricasPrdTest,RendimientoBusquedaTest'
```

`RendimientoBusquedaTest` escribe en el log el promedio y el máximo de cada
búsqueda (busca `Rendimiento busqueda` en la salida), para poder anotar los
tiempos en la entrega.

Las de la interfaz se corren con `npm test` dentro de `frontend/`.

## Pendiente

Cuando estén las recomendaciones (#157), se agregan las métricas del
ADR-009 que propone #167:

- Después de importar un historial válido, el usuario ve sus artistas más
  escuchados y recomendaciones de esos artistas.
- Las recomendaciones responden en menos de 500 ms y nunca incluyen
  conciertos pasados, no disponibles o que ya están en favoritos.
- Si Last.fm no tiene datos o no responde, se siguen recomendando
  conciertos de los artistas del usuario.
