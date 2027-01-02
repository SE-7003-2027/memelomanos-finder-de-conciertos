<script setup>
import { computed, ref, watch } from 'vue'
import { obtenerSoundCloudArtista } from '@/api/artistas'
import logoSoundCloud from '@/assets/logos/soundcloud.svg'

const props = defineProps({
  artista: { type: String, required: true },
  integrado: { type: Boolean, default: false },
})

const emit = defineEmits(['cambio-apertura'])

const WIDGET = 'https://w.soundcloud.com/player/'
const BUSQUEDA_PERSONAS = 'https://soundcloud.com/search/people'

const abierto = ref(false)
const cargando = ref(false)
const sinPerfil = ref(false)
const error = ref('')
const datos = ref(null)
const pistaActual = ref(null)

// Invalida las respuestas pendientes al cerrar o cambiar de artista.
let peticionActual = 0

const urlWidget = computed(() => {
  if (pistaActual.value) {
    return `${WIDGET}?url=${encodeURIComponent(pistaActual.value.url)}&auto_play=true&show_comments=false&visual=false`
  }
  const url = datos.value?.widgetUrl
  return url && url.startsWith(WIDGET) ? url : null
})

const altoWidget = computed(() => (pistaActual.value ? 166 : 300))

const urlBusqueda = computed(
  () => `${BUSQUEDA_PERSONAS}?q=${encodeURIComponent(props.artista)}`,
)
const esAutomatico = computed(() => datos.value?.origen === 'automatico')

async function cargar() {
  const numero = ++peticionActual
  if (!abierto.value) {
    abierto.value = true
    emit('cambio-apertura', true)
  }
  cargando.value = true
  sinPerfil.value = false
  error.value = ''
  datos.value = null
  pistaActual.value = null

  try {
    const respuesta = await obtenerSoundCloudArtista(props.artista)
    if (numero !== peticionActual) return
    datos.value = respuesta
  } catch (e) {
    if (numero !== peticionActual) return
    if (e.status === 404) sinPerfil.value = true
    else error.value = e.message
  } finally {
    if (numero === peticionActual) cargando.value = false
  }
}

function elegir(pista) {
  pistaActual.value = pistaActual.value?.url === pista.url ? null : pista
}

function formatearDuracion(milisegundos) {
  const totalSegundos = Math.round((milisegundos || 0) / 1000)
  const minutos = Math.floor(totalSegundos / 60)
  const segundos = String(totalSegundos % 60).padStart(2, '0')
  return `${minutos}:${segundos}`
}

function cerrar() {
  peticionActual++
  abierto.value = false
  cargando.value = false
  sinPerfil.value = false
  error.value = ''
  datos.value = null
  pistaActual.value = null
  emit('cambio-apertura', false)
}

watch(() => props.artista, cerrar)
</script>

<template>
  <section
    class="reproductor"
    :class="integrado ? 'reproductor-integrado' : 'tarjeta'"
    aria-labelledby="titulo-reproductor"
  >
    <div class="encabezado-reproductor">
      <div class="encabezado-izq">
        <img :src="logoSoundCloud" alt="" class="sc-logo" />

        <div class="encabezado-texto">
          <h2 id="titulo-reproductor">Escucha a {{ artista }}</h2>
          <p v-if="!abierto" class="subtitulo-reproductor">Adelanto en SoundCloud</p>
        </div>
      </div>

      <button
        type="button"
        class="boton-escuchar"
        :aria-expanded="abierto"
        aria-controls="contenido-reproductor"
        @click="abierto ? cerrar() : cargar()"
      >
        <span class="icono-play" aria-hidden="true">{{ abierto ? '▴' : '▶' }}</span>
        {{ abierto ? 'Ocultar reproductor' : 'Escuchar al artista' }}
      </button>
    </div>

    <div
      id="contenido-reproductor"
      v-show="abierto"
      class="contenido"
      aria-live="polite"
      :aria-busy="cargando"
    >
      <p v-if="cargando" class="texto-suave">Buscando a {{ artista }} en SoundCloud…</p>

      <div v-else-if="sinPerfil" class="estado-sin-perfil">
        <p class="texto-suave">
          No encontramos a {{ artista }} en SoundCloud.
        </p>
        <a
          :href="urlBusqueda"
          target="_blank"
          rel="noopener noreferrer"
          class="boton"
        >
          Buscar en SoundCloud <span aria-hidden="true">↗</span>
        </a>
      </div>

      <div v-else-if="error" class="estado-error">
        <p class="aviso aviso-error" role="alert">
          No pudimos cargar SoundCloud. {{ error }}
        </p>
        <button type="button" class="boton" @click="cargar">Intentar de nuevo</button>
      </div>

      <template v-else-if="datos">
        <div class="perfil">
          <img
            v-if="datos.avatarUrl"
            :src="datos.avatarUrl"
            alt=""
            width="48"
            height="48"
            class="avatar"
          >
          <div class="perfil-texto">
            <strong>{{ datos.artista }}</strong>
            <a :href="datos.perfilUrl" target="_blank" rel="noopener noreferrer">
              Ver perfil en SoundCloud <span aria-hidden="true">↗</span>
            </a>
            <a
              v-if="esAutomatico"
              :href="urlBusqueda"
              target="_blank"
              rel="noopener noreferrer"
              class="otro-artista"
            >
              ¿No es este artista? Buscar en SoundCloud <span aria-hidden="true">↗</span>
            </a>
          </div>
        </div>

        <iframe
          v-if="urlWidget"
          :key="urlWidget"
          :src="urlWidget"
          :height="altoWidget"
          :title="`Reproductor de SoundCloud: ${pistaActual ? pistaActual.titulo : datos.artista}`"
          class="widget"
          allow="autoplay; encrypted-media"
          loading="lazy"
          frameborder="0"
          scrolling="no"
        />

        <div v-if="datos.pistas?.length" class="pistas">
          <h3>Más escuchadas</h3>
          <ol>
            <li v-for="pista in datos.pistas" :key="pista.url">
              <button
                type="button"
                class="pista"
                :class="{ activa: pistaActual?.url === pista.url }"
                :aria-pressed="pistaActual?.url === pista.url"
                @click="elegir(pista)"
              >
                <span class="titulo">{{ pista.titulo }}</span>
                <span class="duracion">{{ formatearDuracion(pista.duracionMs) }}</span>
              </button>
            </li>
          </ol>
        </div>
      </template>
    </div>
  </section>
</template>

<style scoped>
.reproductor {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 16px;
  padding: 20px 24px;
  border-radius: 16px;
  background-color: #e9dcc9;
}

.reproductor-integrado {
  padding: 22px 28px;
  border-radius: 0;
  background: transparent;
}

.encabezado-reproductor,
.encabezado-izq,
.perfil,
.pista {
  display: flex;
  align-items: center;
}

.encabezado-reproductor {
  justify-content: space-between;
  gap: 12px 16px;
}

.encabezado-izq,
.perfil,
.pista {
  gap: 12px;
}

.encabezado-izq {
  flex: 1;
}

.sc-logo {
  width: 40px;
  height: 40px;
  padding: 7px;
  border: 1px solid var(--color-borde);
  border-radius: 50%;
  background: var(--papel-alto);
  flex-shrink: 0;
}

.encabezado-texto,
.encabezado-izq,
.perfil,
.perfil-texto,
.titulo {
  min-width: 0;
}

.reproductor h2 {
  font-size: 1.45rem;
  font-weight: 800;
  color: var(--tinta);
  overflow-wrap: anywhere;
}

.subtitulo-reproductor {
  margin: 2px 0 0;
  font-size: 0.85rem;
  color: var(--color-suave);
}

.boton-escuchar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  gap: 8px;
  min-height: 48px;
  padding: 0 22px;
  border-radius: 999px;
  border: 0;
  background: #2f2327;
  color: var(--papel);
  font-family: var(--fuente-texto);
  font-size: 0.95rem;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: background-color 160ms ease, color 160ms ease, transform 160ms cubic-bezier(0.22, 1, 0.36, 1), box-shadow 160ms ease;
}

.boton-escuchar:hover {
  background: var(--tinta);
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgba(31, 20, 24, 0.22);
}

.icono-play {
  display: inline-block;
  transition: transform 180ms cubic-bezier(0.22, 1, 0.36, 1);
}

.boton-escuchar:hover .icono-play {
  transform: translateX(2px);
}

@media (prefers-reduced-motion: reduce) {
  .boton-escuchar,
  .icono-play {
    transition: none;
  }

  .boton-escuchar:hover,
  .boton-escuchar:hover .icono-play {
    transform: none;
  }
}

.boton-escuchar:focus-visible {
  outline: 2px solid var(--tinta);
  outline-offset: 2px;
}

@media (max-width: 720px) {
  .reproductor-integrado {
    padding: 18px 20px;
  }
}

@media (max-width: 560px) {
  .reproductor {
    padding: 18px;
  }

  .encabezado-reproductor {
    flex-wrap: wrap;
  }

  .boton-escuchar {
    width: 100%;
  }
}

.contenido {
  gap: 16px;
  width: 100%;
}

.contenido p {
  margin: 0;
}

.contenido,
.estado-error,
.estado-sin-perfil,
.perfil-texto,
.pistas ol {
  display: flex;
  flex-direction: column;
}

.estado-error,
.estado-sin-perfil {
  align-items: flex-start;
  gap: 12px;
}

a.boton {
  text-decoration: none;
  display: inline-block;
}

.avatar {
  flex-shrink: 0;
  border-radius: 50%;
  object-fit: cover;
  background: var(--color-acento-suave);
}

.perfil-texto,
.titulo {
  overflow-wrap: anywhere;
}

.perfil-texto a {
  font-size: 14px;
}

.perfil-texto .otro-artista {
  color: var(--color-suave);
}

.widget {
  display: block;
  width: 100%;
  border: 0;
  border-radius: 8px;
  background: var(--color-fondo);
}

.pistas h3 {
  font-size: 15px;
  margin-bottom: 8px;
  color: var(--color-suave);
}

.pistas ol {
  list-style: none;
  margin: 0;
  padding: 0;
  gap: 6px;
}

.pista {
  font: inherit;
  width: 100%;
  min-height: 44px;
  justify-content: space-between;
  padding: 8px 12px;
  border: 1px solid var(--color-borde);
  border-radius: 8px;
  background: var(--color-superficie);
  color: var(--color-texto);
  text-align: left;
  cursor: pointer;
}

.pista:hover,
.pista.activa {
  border-color: var(--color-acento);
  color: var(--color-acento);
}

.pista.activa {
  background: var(--color-acento-suave);
}

.pista:focus-visible {
  outline: 2px solid var(--color-acento);
  outline-offset: 2px;
}

.duracion {
  flex-shrink: 0;
  color: var(--color-suave);
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}
</style>
