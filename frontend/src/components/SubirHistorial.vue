<script setup>
// Subir el historial de Spotify, YouTube Music o un CSV (#158, ADR-009).
// El archivo se manda al backend, que solo guarda los artistas y sus
// reproducciones; el archivo no se guarda.
import { computed, ref } from 'vue'
import { importarHistorial } from '@/api/historial'

const emit = defineEmits(['importado'])

const TAMANO_MAXIMO = 20 * 1024 * 1024

const FUENTES = {
  spotify: {
    nombre: 'Spotify',
    acepta: '.json,application/json',
    extensiones: ['.json'],
    varios: true,
    pasos: [
      'En spotify.com, entra a tu cuenta → Configuración de privacidad → Descargar tus datos.',
      'Marca "Datos de la cuenta" y confirma en el correo que te manda Spotify. Tarda unos días.',
      'Cuando llegue el ZIP, sube solo los archivos StreamingHistory_music_*.json.',
    ],
  },
  youtube: {
    nombre: 'YouTube Music',
    acepta: '.json,application/json',
    extensiones: ['.json'],
    varios: false,
    pasos: [
      'En takeout.google.com, deja marcado solo "YouTube y YouTube Music".',
      'En las opciones de historial, elige formato JSON y crea la exportación.',
      'Cuando llegue, sube el archivo watch-history.json.',
    ],
  },
  csv: {
    nombre: 'Tidal u otra (CSV)',
    acepta: '.csv,text/csv',
    extensiones: ['.csv'],
    varios: false,
    pasos: [
      'Exporta tu biblioteca con TuneMyMusic, Soundiiz o a mano.',
      'El archivo necesita las columnas artista,reproducciones con esa primera fila de encabezado.',
    ],
  },
}

const fuente = ref('spotify')
const archivos = ref([])
const error = ref('')
const resultado = ref(null)
const subiendo = ref(false)
const entrada = ref(null)

const actual = computed(() => FUENTES[fuente.value])

function cambiarFuente() {
  archivos.value = []
  error.value = ''
  resultado.value = null
  if (entrada.value) entrada.value.value = ''
}

function elegirArchivos(event) {
  archivos.value = Array.from(event.target.files || [])
  error.value = ''
  resultado.value = null
}

function validar() {
  if (!archivos.value.length) {
    return 'Elige un archivo para subir.'
  }
  for (const archivo of archivos.value) {
    const nombre = archivo.name.toLowerCase()
    if (!actual.value.extensiones.some((extension) => nombre.endsWith(extension))) {
      return `"${archivo.name}" no es un archivo ${actual.value.extensiones.join(' o ')}.`
    }
    if (archivo.size > TAMANO_MAXIMO) {
      return `"${archivo.name}" pesa más de 20 MB.`
    }
  }
  return ''
}

async function subir() {
  error.value = validar()
  resultado.value = null
  if (error.value) return

  subiendo.value = true
  try {
    const respuesta = await importarHistorial(fuente.value, archivos.value)
    resultado.value = respuesta
    archivos.value = []
    if (entrada.value) entrada.value.value = ''
    emit('importado', respuesta)
  } catch (e) {
    error.value = e.message
  } finally {
    subiendo.value = false
  }
}

const mensajeExito = computed(() => {
  if (!resultado.value) return ''
  // El backend (#154) regresa artistasGuardados; se acepta tambien una lista.
  const artistas = resultado.value.artistasGuardados ?? resultado.value.artistas?.length ?? 0
  const reproducciones = resultado.value.reproduccionesLeidas ?? 0
  const textoArtistas = artistas === 1 ? '1 artista' : `${artistas} artistas`
  return `Listo: leímos ${reproducciones.toLocaleString('es-MX')} reproducciones y encontramos ${textoArtistas}.`
})
</script>

<template>
  <form class="subir-historial" @submit.prevent="subir">
    <fieldset class="fuentes">
      <legend>¿De dónde viene tu música?</legend>
      <label v-for="(datos, clave) in FUENTES" :key="clave" class="fuente">
        <input
          v-model="fuente"
          type="radio"
          name="fuente-historial"
          :value="clave"
          :disabled="subiendo"
          @change="cambiarFuente"
        />
        <span>{{ datos.nombre }}</span>
      </label>
    </fieldset>

    <ol class="pasos texto-suave">
      <li v-for="paso in actual.pasos" :key="paso">{{ paso }}</li>
    </ol>

    <div class="campo">
      <label for="archivo-historial">
        {{ actual.varios ? 'Archivos' : 'Archivo' }} de {{ actual.nombre }}
      </label>
      <input
        id="archivo-historial"
        ref="entrada"
        type="file"
        :accept="actual.acepta"
        :multiple="actual.varios"
        :disabled="subiendo"
        :aria-invalid="error ? 'true' : 'false'"
        @change="elegirArchivos"
      />
    </div>

    <p class="privacidad texto-suave">
      No guardamos el archivo: solo los nombres de tus artistas y cuántas veces los escuchaste.
    </p>

    <p v-if="error" class="aviso aviso-error" role="alert">{{ error }}</p>
    <p v-if="mensajeExito" class="aviso aviso-exito" role="status">{{ mensajeExito }}</p>

    <div>
      <button type="submit" class="boton boton-primario" :disabled="subiendo">
        {{ subiendo ? 'Subiendo…' : 'Subir historial' }}
      </button>
    </div>
  </form>
</template>

<style scoped>
.subir-historial {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.fuentes {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 20px;
  margin: 0;
  padding: 0;
  border: 0;
}

.fuentes legend {
  margin-bottom: 8px;
  font-weight: 650;
  font-size: 14px;
}

.fuente {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.fuente input {
  accent-color: var(--color-acento);
}

.pasos {
  margin: 0;
  padding-left: 20px;
  font-size: 15px;
}

.pasos li + li {
  margin-top: 4px;
}

.campo input[type='file'] {
  height: auto;
  padding: 10px 12px;
}

.privacidad {
  margin: 0;
  font-size: 14px;
}
</style>
