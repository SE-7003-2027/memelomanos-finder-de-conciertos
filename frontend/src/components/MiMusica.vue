<script setup>
// Seccion "Mi música" del perfil (#158, ADR-009): los artistas que la app
// usa para recomendar, agregar o quitar artistas a mano y subir el historial.
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { obtenerArtistasTop } from '@/api/recomendaciones'
import { agregarArtista, quitarArtista } from '@/api/historial'
import SubirHistorial from '@/components/SubirHistorial.vue'

const NOMBRES_FUENTE = {
  MANUAL: 'Agregado por ti',
  SPOTIFY: 'Spotify',
  YOUTUBE: 'YouTube Music',
  CSV: 'CSV',
}

const artistas = ref([])
const cargando = ref(true)
const error = ref('')

const nuevoArtista = ref('')
const errorNuevo = ref('')
const agregando = ref(false)
const quitando = ref(null)

async function cargar() {
  cargando.value = true
  error.value = ''
  try {
    artistas.value = await obtenerArtistasTop()
  } catch (e) {
    error.value = e.message
  } finally {
    cargando.value = false
  }
}

async function agregar() {
  const nombre = nuevoArtista.value.trim()
  errorNuevo.value = ''
  if (!nombre) {
    errorNuevo.value = 'Escribe el nombre del artista.'
    return
  }
  if (nombre.length > 100) {
    errorNuevo.value = 'El nombre no puede tener más de 100 caracteres.'
    return
  }
  agregando.value = true
  try {
    await agregarArtista(nombre)
    nuevoArtista.value = ''
    await cargar()
  } catch (e) {
    errorNuevo.value = e.message
  } finally {
    agregando.value = false
  }
}

async function quitar(artista) {
  quitando.value = artista.nombre
  error.value = ''
  try {
    await quitarArtista(artista.nombre)
    artistas.value = artistas.value.filter((a) => a.nombre !== artista.nombre)
  } catch (e) {
    error.value = e.message
  } finally {
    quitando.value = null
  }
}

function describirFuentes(artista) {
  return artista.fuentes.map((fuente) => NOMBRES_FUENTE[fuente] ?? fuente).join(' · ')
}

onMounted(cargar)
</script>

<template>
  <section id="mi-musica" class="tarjeta mi-musica" aria-labelledby="titulo-mi-musica">
    <div>
      <h2 id="titulo-mi-musica">Mi música</h2>
      <p class="texto-suave">
        Con estos artistas armamos tus recomendaciones en
        <RouterLink to="/para-ti">Para ti</RouterLink>.
      </p>
    </div>

    <p v-if="error" class="aviso aviso-error" role="alert">{{ error }}</p>

    <template v-if="cargando">
      <p class="solo-lectores">Cargando tus artistas…</p>
      <ul class="artistas" aria-hidden="true">
        <li v-for="n in 3" :key="n" class="artista">
          <span class="skeleton sk-nombre" />
          <span class="skeleton sk-boton" />
        </li>
      </ul>
    </template>

    <p v-else-if="!artistas.length && !error" class="texto-suave">
      Todavía no tienes artistas. Sube tu historial o agrega a tus artistas favoritos.
    </p>

    <ul v-else-if="artistas.length" class="artistas">
      <li v-for="artista in artistas" :key="artista.nombre" class="artista">
        <div class="artista-info">
          <strong>{{ artista.nombre }}</strong>
          <span class="texto-suave">
            {{ describirFuentes(artista) }}
            <template v-if="artista.reproducciones">
              · {{ artista.reproducciones.toLocaleString('es-MX') }} reproducciones
            </template>
          </span>
        </div>
        <button
          type="button"
          class="boton"
          :disabled="quitando === artista.nombre"
          :aria-label="`Quitar a ${artista.nombre}`"
          @click="quitar(artista)"
        >
          {{ quitando === artista.nombre ? 'Quitando…' : 'Quitar' }}
        </button>
      </li>
    </ul>

    <form class="agregar" @submit.prevent="agregar">
      <div class="campo">
        <label for="nuevo-artista">Agregar un artista</label>
        <input
          id="nuevo-artista"
          v-model="nuevoArtista"
          type="text"
          placeholder="Por ejemplo, Zoé"
          maxlength="100"
          :disabled="agregando"
          :aria-invalid="errorNuevo ? 'true' : 'false'"
          aria-describedby="error-nuevo-artista"
        />
        <span v-if="errorNuevo" id="error-nuevo-artista" class="error-campo">{{ errorNuevo }}</span>
      </div>
      <button type="submit" class="boton boton-primario" :disabled="agregando">
        {{ agregando ? 'Agregando…' : 'Agregar' }}
      </button>
    </form>

    <details class="importar">
      <summary>Subir mi historial de Spotify, YouTube Music u otra plataforma</summary>
      <SubirHistorial @importado="cargar" />
    </details>
  </section>
</template>

<style scoped>
.mi-musica {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.mi-musica h2 {
  font-size: 18px;
}

.mi-musica p {
  margin: 0;
}

.artistas {
  list-style: none;
  margin: 0;
  padding: 0;
}

.artista {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding: 10px 0;
  border-top: 1px solid var(--color-borde);
}

.artista:first-child {
  border-top: none;
  padding-top: 0;
}

.artista-info {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.artista-info span {
  font-size: 14px;
}

.sk-nombre {
  width: 180px;
  height: 18px;
}

.sk-boton {
  width: 76px;
  height: 36px;
}

.agregar {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 12px;
  align-items: end;
}

.agregar .campo input {
  width: 100%;
  min-width: 0;
}

.importar {
  border-top: 1px solid var(--color-borde);
  padding-top: 14px;
}

.importar summary {
  cursor: pointer;
  font-weight: 650;
  margin-bottom: 14px;
}

@media (max-width: 600px) {
  .agregar {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
