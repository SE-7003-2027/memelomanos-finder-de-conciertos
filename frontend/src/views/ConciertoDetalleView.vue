<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { usuarioActual } from '@/stores/usuario'
import BotonFavorito from '@/components/BotonFavorito.vue'
import ReproductorSoundCloud from '@/components/ReproductorSoundCloud.vue'
import { formatearFecha, partesDeFecha } from '@/utils/fechas'
import { obtenerConcierto, obtenerUrlSuperboletos, obtenerUrlViagogo } from '@/api/conciertos'
// Foto de Nainoa Shizuru en Unsplash (licencia de Unsplash):
// https://unsplash.com/photos/NcdG9mK3PBY
import imagenPredeterminada from '@/assets/concierto-default.jpg'
import logoSuperboletos from '@/assets/logos/superboletos.png'
import logoViagogo from '@/assets/logos/viagogo.svg'

const route = useRoute()

const concierto = ref(null)
const cargando = ref(true)
const noEncontrado = ref(false)
const error = ref('')
const urlSuperboletos = ref('')
const errorSuperboletos = ref('')
const urlViagogo = ref('')
const errorViagogo = ref('')
const reproductorAbierto = ref(false)

const esFestival = computed(() => concierto.value?.tipo === 'FESTIVAL')
const fechaPartes = computed(() => partesDeFecha(concierto.value?.fecha))
const imagenSrc = computed(() => concierto.value?.imagenUrl || imagenPredeterminada)

function usarImagenPredeterminada(event) {
  const imagen = event.currentTarget
  if (imagen.getAttribute('src') !== imagenPredeterminada) {
    imagen.src = imagenPredeterminada
  }
}

watch(
  () => route.params.id,
  async (id, _anterior, onCleanup) => {
    let vigente = true

    // Evita que una respuesta anterior reemplace el concierto actual.
    onCleanup(() => {
      vigente = false
    })

    cargando.value = true
    noEncontrado.value = false
    error.value = ''
    concierto.value = null
    urlSuperboletos.value = ''
    errorSuperboletos.value = ''
    urlViagogo.value = ''
    errorViagogo.value = ''
    reproductorAbierto.value = false

    try {
      const datos = await obtenerConcierto(id)

      if (!vigente) return

      concierto.value = datos
      cargando.value = false

      try {
        const resultado = await obtenerUrlSuperboletos(id)
        if (vigente) {
          urlSuperboletos.value = resultado.urlBusqueda
        }
      } catch (e) {
        if (vigente) {
          errorSuperboletos.value = e.message
        }
      }

      try {
        const resultado = await obtenerUrlViagogo(id)
        if (vigente) {
          urlViagogo.value = resultado.urlBusqueda
        }
      } catch (e) {
        if (vigente) {
          errorViagogo.value = e.message
        }
      }
    } catch (e) {
      if (!vigente) return

      if (e.status === 404) {
        noEncontrado.value = true
      } else {
        error.value = e.message
      }
    } finally {
      if (vigente) {
        cargando.value = false
      }
    }
  },
  { immediate: true },
)
</script>

<template>
  <div class="vista-detalle" :data-tipo="concierto?.tipo || ''">
    <div v-if="concierto" class="fondo-ambiental" aria-hidden="true">
      <img
        :src="imagenSrc"
        alt=""
        class="ambiental-img"
        @error="usarImagenPredeterminada"
      />
    </div>

    <div class="contenedor">
      <RouterLink :to="{ name: 'conciertos' }" class="volver">
        ← Volver a conciertos
      </RouterLink>

      <section
        class="seccion-detalle"
        aria-label="Detalle del concierto"
        aria-live="polite"
        :aria-busy="cargando"
      >
        <template v-if="cargando">
          <p class="solo-lectores">Cargando concierto…</p>
          <div class="tarjeta panel-unificado detalle-skeleton" aria-hidden="true">
            <div class="bloque-hero">
              <span class="skeleton sk-foto" />
              <div class="sk-info">
                <span class="skeleton sk-ciudad" />
                <span class="skeleton sk-titulo" />
                <div class="sk-datos">
                  <span class="skeleton sk-dato" />
                  <span class="skeleton sk-dato" />
                </div>
              </div>
            </div>
            <div class="bloque-entradas-wrap">
              <span class="skeleton sk-entradas" />
            </div>
            <div class="reproductor-skeleton">
              <span class="skeleton sk-reproductor" />
            </div>
          </div>
        </template>

        <div v-else-if="noEncontrado" class="tarjeta estado">
          <h1>Este concierto no existe</h1>
          <p class="texto-suave">
            Es posible que se haya eliminado o que la dirección sea incorrecta.
          </p>
          <RouterLink :to="{ name: 'conciertos' }" class="boton boton-primario">
            Buscar otros conciertos
          </RouterLink>
        </div>

        <div v-else-if="error" class="tarjeta estado">
          <h1>No pudimos cargar el concierto</h1>
          <p class="aviso aviso-error" role="alert">
            {{ error }}
          </p>
        </div>

        <div v-else-if="concierto" class="tarjeta panel-unificado">
          <!-- 1. Hero del concierto -->
          <article class="bloque-hero" :class="{ 'es-festival': esFestival }">
            <div class="hero-foto-wrap">
              <img
                class="hero-foto"
                :src="imagenSrc"
                alt=""
                decoding="async"
                @error="usarImagenPredeterminada"
              />
            </div>

            <div class="hero-info">
              <div class="hero-top">
                <div class="hero-badges-col">
                  <RouterLink
                    v-if="!usuarioActual.usuario"
                    :to="{ name: 'entrar', query: { volver: route.fullPath || `/conciertos/${concierto.id}` } }"
                    class="fav-pista"
                  >
                    Inicia sesión para guardar en favoritos
                  </RouterLink>
                  <div class="hero-badges">
                    <span v-if="esFestival" class="etiqueta-festival">Festival</span>
                    <span v-if="concierto.ciudad" class="ciudad">{{ concierto.ciudad }}</span>
                  </div>
                </div>

                <div class="fav-hero">
                  <BotonFavorito :concierto="concierto" compacto />
                </div>
              </div>

              <h1 :class="{ 'titulo-largo': concierto.artista.length > 14 }">
                {{ concierto.artista }}
              </h1>

              <dl class="datos">
                <div class="dato">
                  <dt>Fecha</dt>
                  <dd>
                    <time :datetime="concierto.fecha" class="fecha-destacada">
                      <template v-if="fechaPartes">
                        <span class="fecha-dia-mes">{{ fechaPartes.dia }} {{ fechaPartes.mes }}</span>
                        <span class="fecha-anio">{{ fechaPartes.anio }}</span>
                      </template>
                      <template v-else>{{ formatearFecha(concierto.fecha) }}</template>
                    </time>
                  </dd>
                </div>

                <div class="dato">
                  <dt>Lugar</dt>
                  <dd>{{ concierto.lugar }}</dd>
                </div>
                <div v-if="esFestival && concierto.artistas?.length" class="cartel">
                  <dt>Cartel de artistas</dt>
                  <dd>
                    <ul>
                      <li v-for="artista in concierto.artistas" :key="artista">{{ artista }}</li>
                    </ul>
                  </dd>
                </div>
              </dl>
            </div>
          </article>

          <div
            class="bloque-inferior"
            :class="{ 'con-opciones': concierto.opcionesCompra?.length || reproductorAbierto }"
          >
            <section
              v-if="concierto.opcionesCompra?.length || urlSuperboletos || errorSuperboletos || urlViagogo || errorViagogo"
              class="bloque-entradas-wrap"
              aria-label="Entradas"
            >
              <section
                v-if="concierto.opcionesCompra?.length"
                class="compra"
                aria-label="Opciones de compra"
              >
                <h2>Entradas disponibles</h2>

                <div class="lista-opciones">
                  <article
                    v-for="opcion in concierto.opcionesCompra"
                    :key="opcion.id"
                    class="opcion-compra"
                  >
                    <div class="opcion-meta">
                      <p class="opcion-fuente">
                        <strong>{{ opcion.fuente }}</strong>
                        <span v-if="opcion.esReventa" class="etiqueta-reventa">Reventa</span>
                        <span v-else class="etiqueta-oficial">Venta oficial</span>
                      </p>
                      <p v-if="opcion.precioMinimo != null" class="opcion-precio">
                        Desde ${{ opcion.precioMinimo }}
                      </p>
                    </div>

                    <a
                      v-if="opcion.url"
                      :href="opcion.url"
                      target="_blank"
                      rel="noopener noreferrer"
                      class="pill-compra"
                    >
                      Comprar entradas <span aria-hidden="true">↗</span>
                    </a>
                  </article>
                </div>
              </section>

              <div
                v-if="urlSuperboletos || errorSuperboletos || urlViagogo || errorViagogo"
                class="bloque-boleteras"
              >
                <h2>{{ concierto.opcionesCompra?.length ? 'Otras boleteras' : 'Buscar entradas' }}</h2>

                <div class="grid-boleteras">
                  <a
                    v-if="urlSuperboletos"
                    :href="urlSuperboletos"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="pill-boletera boton-superboletos"
                  >
                    <img
                      :src="logoSuperboletos"
                      alt=""
                      class="logo-boletera"
                      aria-hidden="true"
                    />
                    <span class="boletera-nombre">Buscar en Superboletos</span>
                  </a>

                  <a
                    v-if="urlViagogo"
                    :href="urlViagogo"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="pill-boletera boton-viagogo"
                  >
                    <img
                      :src="logoViagogo"
                      alt=""
                      class="logo-boletera"
                      aria-hidden="true"
                    />
                    <span class="boletera-nombre">Buscar en Viagogo</span>
                  </a>
                </div>

                <p v-if="errorSuperboletos" class="texto-suave aviso-boletera">
                  No fue posible consultar Superboletos en este momento.
                </p>
                <p v-if="errorViagogo" class="texto-suave aviso-boletera">
                  No fue posible consultar Viagogo en este momento.
                </p>
              </div>
            </section>

            <div class="bloque-reproductor-wrap">
              <ReproductorSoundCloud
                :artista="concierto.artista"
                integrado
                @cambio-apertura="reproductorAbierto = $event"
              />
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.vista-detalle {
  --fondo-vista: var(--telon);
  --acento-detalle: var(--rosa);
  --acento-detalle-texto: var(--rosa-oscuro);
  --acento-tinta: #ffffff;

  position: relative;
  min-height: calc(100vh - 68px);
  overflow-x: clip;
  background: var(--fondo-vista);
  transition: background-color 160ms ease;
}

.vista-detalle[data-tipo='CONCIERTO'] {
  --fondo-vista: color-mix(in srgb, var(--telon), var(--rosa) 7%);
}

.vista-detalle[data-tipo='FESTIVAL'] {
  --fondo-vista: color-mix(in srgb, var(--telon), var(--naranja) 7%);
  --acento-detalle: var(--naranja);
  --acento-detalle-texto: #9e4406;
  --acento-tinta: var(--tinta);
}

/* ==========================================
   Luz ambiental visible estilo YouTube
   ========================================== */
.fondo-ambiental {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
  z-index: 0;
  -webkit-mask-image: radial-gradient(
    ellipse 98% 84% at 50% 34%,
    #000 0%,
    rgba(0, 0, 0, 0.72) 52%,
    transparent 98%
  );
  mask-image: radial-gradient(
    ellipse 98% 84% at 50% 34%,
    #000 0%,
    rgba(0, 0, 0, 0.72) 52%,
    transparent 98%
  );
}

.ambiental-img {
  position: absolute;
  top: -8%;
  left: 50%;
  width: min(1680px, 138vw);
  height: 92%;
  transform: translateX(-50%) scale(1.05);
  object-fit: cover;
  filter: blur(64px) saturate(1.75) brightness(1.08);
  opacity: 0.62;
  will-change: transform;
  animation: luz-ambiental 18s ease-in-out infinite alternate;
}

@keyframes luz-ambiental {
  0% {
    transform: translateX(-50%) scale(1.04);
    opacity: 0.56;
  }
  100% {
    transform: translateX(-48%) scale(1.13) translateY(2%);
    opacity: 0.68;
  }
}

@keyframes entrar-panel {
  from {
    opacity: 0;
    transform: translateY(10px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

.contenedor {
  position: relative;
  z-index: 1;
  width: min(1080px, calc(100% - clamp(32px, 10vw, 120px)));
  padding-inline: 0;
  padding-top: 32px;
  padding-bottom: 56px;
}

.volver {
  align-self: flex-start;
  color: var(--color-suave);
  font-family: var(--fuente-texto);
  font-size: 0.9rem;
  font-weight: 600;
  text-decoration: none;
  transition: color 140ms ease;
}

.volver:hover {
  color: var(--papel);
  text-decoration: underline;
}

.volver:focus-visible {
  outline: 2px solid var(--papel);
  outline-offset: 4px;
  border-radius: 4px;
}

.seccion-detalle {
  display: flex;
  flex-direction: column;
}

/* ==========================================
   Un solo panel unificado (adiós 3 cajas sueltas)
   ========================================== */
.panel-unificado {
  padding: 0;
  border-radius: 18px;
  overflow: hidden;
  background-color: var(--papel);
  background-image: radial-gradient(#25101a0c 0.45px, transparent 0.7px),
    radial-gradient(#ffffff3b 0.5px, transparent 0.8px);
  background-size: 3px 5px, 7px 4px;
  background-position: 0 0, 1px 2px;
  box-shadow: 0 28px 68px rgba(0, 0, 0, 0.42);
  animation: entrar-panel 380ms cubic-bezier(0.22, 1, 0.36, 1) both;
}

.bloque-hero {
  display: grid;
  grid-template-columns: minmax(360px, 55%) minmax(0, 1fr);
  align-items: center;
  gap: 48px;
  padding: 36px 40px 36px 30px;
  overflow-wrap: anywhere;
}

.hero-foto-wrap {
  display: flex;
  overflow: hidden;
  border-radius: 14px;
  box-shadow: 0 14px 34px rgba(31, 20, 24, 0.24);
}

.hero-foto {
  display: block;
  width: 100%;
  aspect-ratio: 16 / 10;
  min-height: 310px;
  object-fit: cover;
  transition: transform 420ms cubic-bezier(0.22, 1, 0.36, 1);
}

.hero-foto-wrap:hover .hero-foto {
  transform: scale(1.03);
}

.hero-info {
  display: flex;
  flex-direction: column;
  gap: 20px;
  min-width: 0;
  padding-left: 8px;
}

.hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.hero-badges-col {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  min-width: 0;
}

.hero-badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.etiqueta-festival {
  display: inline-block;
  padding: 4px 12px;
  border-radius: 999px;
  background: var(--naranja);
  color: var(--tinta);
  font-family: var(--fuente-texto);
  font-size: 0.85rem;
  font-weight: 700;
}

.ciudad {
  font-family: var(--fuente-texto);
  font-size: 1.35rem;
  font-weight: 700;
  line-height: 1.1;
  color: var(--color-suave);
}

.fav-hero {
  display: flex;
  align-items: center;
  flex-shrink: 0;
}

.fav-hero :deep(.favorito-compacto > :is(.boton-corazon, .enlace-entrar)) {
  width: 48px;
  height: 48px;
  border-radius: 999px;
  transition: background-color 160ms ease, border-color 160ms ease, color 160ms ease, transform 180ms cubic-bezier(0.22, 1, 0.36, 1);
}

.fav-hero :deep(.favorito-compacto > :is(.boton-corazon, .enlace-entrar):hover:not(:disabled)) {
  transform: scale(1.06);
}

.fav-pista {
  font-family: var(--fuente-texto);
  font-size: 0.8rem;
  line-height: 1.25;
  color: var(--color-suave);
  text-decoration: underline;
  text-underline-offset: 2px;
  white-space: nowrap;
}

.fav-pista:hover {
  color: var(--tinta);
}

.hero-info h1 {
  font-family: var(--fuente-cartel);
  font-size: clamp(4.2rem, 8.2vw, 6.8rem);
  font-weight: 900;
  line-height: 0.88;
  letter-spacing: 0.015em;
  color: var(--tinta);
}

.hero-info h1.titulo-largo {
  font-size: clamp(2.8rem, 4.8vw, 3.85rem);
  line-height: 0.96;
  letter-spacing: 0.01em;
}

.datos {
  display: flex;
  flex-wrap: wrap;
  gap: 18px 44px;
  margin: 6px 0 0;
  padding-top: 20px;
  border-top: 1px solid var(--color-borde);
}

.dato dt {
  font-family: var(--fuente-texto);
  font-size: 0.85rem;
  font-weight: 650;
  color: var(--color-suave);
}

.dato dd {
  margin: 4px 0 0;
  font-family: var(--fuente-cartel);
  font-size: 2rem;
  font-weight: 800;
  line-height: 1;
  color: var(--tinta);
}

.fecha-destacada {
  font-family: var(--fuente-cartel);
  font-size: 2.3rem;
  font-weight: 800;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.fecha-dia-mes {
  color: var(--acento-detalle-texto);
}

.fecha-anio {
  margin-left: 4px;
  color: var(--tinta);
}

.cartel {
  grid-column: 1 / -1;
}

.cartel ul {
  margin: 0;
  padding-inline-start: 1.25em;
  font: 500 1rem / 1.5 var(--fuente-texto);
}

/* Fila inferior compacta en 2 columnas: Entradas | SoundCloud (cero espacio muerto) */
.bloque-inferior {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr);
  align-items: stretch;
  border-top: 1px solid var(--color-borde);
  background: #e9dcc9;
}

.bloque-inferior.con-opciones {
  grid-template-columns: minmax(0, 1fr);
}

.bloque-entradas-wrap {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 14px;
  padding: 22px 28px;
}

.bloque-reproductor-wrap {
  display: flex;
  align-items: center;
  border-left: 1px solid var(--color-borde);
}

.bloque-inferior.con-opciones .bloque-reproductor-wrap {
  border-left: 0;
  border-top: 1px solid var(--color-borde);
}

.bloque-reproductor-wrap > * {
  width: 100%;
}

.compra,
.bloque-boleteras {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.compra h2,
.bloque-boleteras h2 {
  margin: 0;
  font-family: var(--fuente-cartel);
  font-size: 1.45rem;
  font-weight: 800;
  color: var(--tinta);
}

.lista-opciones {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.opcion-compra {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--color-borde);
  background: var(--papel-alto);
}

.opcion-meta p {
  margin: 0;
}

.opcion-fuente {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  font-family: var(--fuente-texto);
  color: var(--tinta);
}

.opcion-precio {
  margin-top: 2px;
  font-family: var(--fuente-texto);
  font-size: 0.9rem;
  font-variant-numeric: tabular-nums;
  color: var(--color-suave);
}

.etiqueta-reventa,
.etiqueta-oficial {
  display: inline-block;
  padding: 2px 9px;
  border-radius: 999px;
  font-family: var(--fuente-texto);
  font-size: 0.75rem;
  font-weight: 700;
}

.etiqueta-reventa {
  background: var(--color-acento-suave);
  color: var(--rosa-oscuro);
}

.etiqueta-oficial {
  background: var(--color-exito-fondo);
  color: var(--color-exito);
}

.pill-compra {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 44px;
  padding: 0 20px;
  border-radius: 999px;
  background: var(--acento-detalle);
  color: var(--acento-tinta);
  font-family: var(--fuente-cartel);
  font-size: 1.25rem;
  font-weight: 800;
  text-decoration: none;
  white-space: nowrap;
}

.grid-boleteras {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.pill-boletera {
  display: inline-flex;
  align-items: center;
  gap: 11px;
  min-height: 48px;
  padding: 6px 20px 6px 7px;
  border-radius: 999px;
  border: 1px solid color-mix(in srgb, var(--tinta) 18%, transparent);
  background: var(--papel-alto);
  color: var(--tinta);
  text-decoration: none;
  transition: background-color 160ms ease, border-color 160ms ease, color 160ms ease, transform 160ms cubic-bezier(0.22, 1, 0.36, 1), box-shadow 160ms ease;
}

.pill-boletera:hover {
  background: var(--telon);
  border-color: var(--telon);
  color: var(--papel);
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgba(31, 20, 24, 0.16);
}

.pill-boletera:focus-visible {
  outline: 2px solid var(--acento-detalle-texto);
  outline-offset: 2px;
}

.logo-boletera {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  object-fit: cover;
  flex-shrink: 0;
  background: #ffffff;
  transition: transform 200ms cubic-bezier(0.22, 1, 0.36, 1);
}

.pill-boletera:hover .logo-boletera {
  transform: scale(1.08);
}

.boletera-nombre {
  font-family: var(--fuente-texto);
  font-size: 0.95rem;
  font-weight: 700;
  white-space: nowrap;
}

.aviso-boletera {
  margin: 0;
  font-size: 0.875rem;
}

/* Banda inferior integrada: SoundCloud (definida arriba en .bloque-inferior) */

/* Estados 404 y error */
.estado {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 14px;
  border-radius: 18px;
}

.estado h1 {
  font-size: 1.85rem;
}

.estado p {
  margin: 0;
}

/* Skeleton sincronizado */
.sk-foto {
  display: block;
  width: 100%;
  aspect-ratio: 16 / 10;
  border-radius: 12px;
}

.sk-info {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.sk-ciudad { width: 88px; height: 22px; border-radius: 999px; }
.sk-titulo { width: min(320px, 85%); height: 48px; }
.sk-datos { display: flex; gap: 24px; padding-top: 10px; }
.sk-dato { width: 130px; height: 28px; }
.sk-entradas { width: 100%; height: 62px; border-radius: 999px; }

.reproductor-skeleton {
  padding: 20px 28px;
  border-top: 1px solid var(--color-borde);
  background: #e9dcc9;
}

.sk-reproductor {
  width: 100%;
  height: 44px;
  border-radius: 999px;
}

@media (max-width: 900px) {
  .bloque-inferior {
    grid-template-columns: minmax(0, 1fr);
  }

  .bloque-reproductor-wrap {
    border-left: 0;
    border-top: 1px solid var(--color-borde);
  }
}

@media (max-width: 720px) {
  .bloque-hero {
    grid-template-columns: minmax(0, 1fr);
    gap: 20px;
    padding: 20px;
  }

  .hero-foto {
    min-height: 0;
  }

  .hero-info {
    padding-left: 0;
  }

  .bloque-entradas-wrap {
    padding: 18px 20px;
  }

  .grid-boleteras {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (prefers-reduced-motion: reduce) {
  .ambiental-img,
  .panel-unificado {
    animation: none;
  }

  .vista-detalle,
  .volver,
  .hero-foto,
  .pill-boletera,
  .logo-boletera,
  .fav-hero :deep(.favorito-compacto > :is(.boton-corazon, .enlace-entrar)) {
    transition: none;
  }

  .hero-foto-wrap:hover .hero-foto,
  .pill-boletera:hover,
  .pill-boletera:hover .logo-boletera,
  .fav-hero :deep(.favorito-compacto > :is(.boton-corazon, .enlace-entrar):hover:not(:disabled)) {
    transform: none;
  }
}
</style>
