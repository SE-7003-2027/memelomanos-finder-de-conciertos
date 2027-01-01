# ADR-010: Despliegue de la aplicación

## Status

Propuesta

## Contexto

Para la entrega, la aplicación debe poder usarse desde una URL pública. Hay
que decidir cómo se publican el frontend y el backend y en qué plataforma,
que debe ofrecer PostgreSQL. La sincronización del
[ADR-007](./007-sincronizacion-de-conciertos.md) corre cada seis horas, por lo
que importa si la plataforma suspende el servicio por inactividad.

## Decisión

Spring Boot servirá el `dist/` del frontend en un solo servicio. Así habrá una
sola URL y un solo despliegue, sin necesidad de CORS en producción.

La evaluación termina a finales de enero de 2027, así que la aplicación debe
seguir en línea al menos hasta mediados de febrero.

Al ser un proyecto escolar, el despliegue debe ser gratuito y sin registrar
tarjeta.

La aplicación se desplegará en el plan gratuito de Render y la base de datos
en Neon, porque la base gratuita de Render expira a los 30 días. Como Render
suspende el servicio tras 15 minutos sin tráfico, un monitor externo lo
visitará cada 10 minutos sin consultar la base de datos.

## Consecuencias

**Pros:**

- Un solo servicio que configurar y mantener.
- Frontend y backend se publican siempre en la misma versión.
- No tiene costo ni requiere tarjeta.

**Contras:**

- Cualquier cambio del frontend obliga a redesplegar toda la aplicación.
- Spring Boot debe devolver `index.html` en las rutas del frontend.
- Depende de un monitor externo para que corra la sincronización.
- La memoria disponible (512 MB) es limitada.

## Alternativas consideradas

- **Desplegar por separado.** Permite publicar cada parte por su cuenta, pero
  requiere configurar CORS y mantener dos despliegues.
