<script setup>
// Formulario de alta y edicion de conciertos para el panel de administracion (#162).
// Envia los 5 campos que hoy acepta ConciertoRequest en el backend; posible mejora
// futura: habilitar imagenUrl, disponible, tipo y artistas cuando el contrato los admita.
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { validarDatosConcierto } from '@/utils/validacion'

const props = defineProps({
  concierto: { type: Object, default: null },
  guardando: { type: Boolean, default: false },
  errorServidor: { type: String, default: '' },
})

const emit = defineEmits(['guardar', 'cancelar'])

const datos = reactive({ artista: '', fecha: '', ciudad: '', lugar: '', soundcloudUrl: '' })
const errores = ref({})
const formularioRef = ref(null)
const esEdicion = computed(() => Boolean(props.concierto?.id))

watch(
  () => props.concierto,
  (actual) => {
    datos.artista = actual?.artista ?? ''
    datos.fecha = actual?.fecha ?? ''
    datos.ciudad = actual?.ciudad ?? ''
    datos.lugar = actual?.lugar ?? ''
    datos.soundcloudUrl = actual?.soundcloudUrl ?? ''
    errores.value = {}
  },
  { immediate: true },
)

function limpiarError(campo) {
  if (errores.value[campo]) {
    const copia = { ...errores.value }
    delete copia[campo]
    errores.value = copia
  }
}

async function enviar() {
  const resultado = validarDatosConcierto(datos)
  errores.value = resultado
  const primerCampo = Object.keys(resultado)[0]
  if (primerCampo) {
    await nextTick()
    formularioRef.value?.querySelector(`[name="${primerCampo}"]`)?.focus()
    return
  }

  const url = datos.soundcloudUrl.trim()
  emit('guardar', {
    artista: datos.artista.trim(),
    fecha: datos.fecha.trim(),
    ciudad: datos.ciudad.trim(),
    lugar: datos.lugar.trim(),
    soundcloudUrl: url || null,
  })
}
</script>

<template>
  <form
    ref="formularioRef"
    class="formulario tarjeta"
    aria-labelledby="titulo-form-concierto"
    novalidate
    @submit.prevent="enviar"
  >
    <h2 id="titulo-form-concierto">
      {{ esEdicion ? 'Editar concierto' : 'Nuevo concierto' }}
    </h2>

    <div class="fila">
      <div class="campo">
        <label for="concierto-artista">Artista o banda <span aria-hidden="true">*</span></label>
        <input
          id="concierto-artista"
          v-model="datos.artista"
          name="artista"
          type="text"
          required
          :aria-invalid="Boolean(errores.artista)"
          :aria-describedby="errores.artista ? 'error-concierto-artista' : undefined"
          @input="limpiarError('artista')"
        />
        <span v-if="errores.artista" id="error-concierto-artista" class="error-campo">
          {{ errores.artista }}
        </span>
      </div>

      <div class="campo">
        <label for="concierto-fecha">Fecha <span aria-hidden="true">*</span></label>
        <input
          id="concierto-fecha"
          v-model="datos.fecha"
          name="fecha"
          type="date"
          required
          :aria-invalid="Boolean(errores.fecha)"
          :aria-describedby="errores.fecha ? 'error-concierto-fecha' : undefined"
          @input="limpiarError('fecha')"
        />
        <span v-if="errores.fecha" id="error-concierto-fecha" class="error-campo">
          {{ errores.fecha }}
        </span>
      </div>
    </div>

    <div class="fila">
      <div class="campo">
        <label for="concierto-ciudad">Ciudad <span aria-hidden="true">*</span></label>
        <input
          id="concierto-ciudad"
          v-model="datos.ciudad"
          name="ciudad"
          type="text"
          required
          :aria-invalid="Boolean(errores.ciudad)"
          :aria-describedby="errores.ciudad ? 'error-concierto-ciudad' : undefined"
          @input="limpiarError('ciudad')"
        />
        <span v-if="errores.ciudad" id="error-concierto-ciudad" class="error-campo">
          {{ errores.ciudad }}
        </span>
      </div>

      <div class="campo">
        <label for="concierto-lugar">Lugar <span aria-hidden="true">*</span></label>
        <input
          id="concierto-lugar"
          v-model="datos.lugar"
          name="lugar"
          type="text"
          required
          :aria-invalid="Boolean(errores.lugar)"
          :aria-describedby="errores.lugar ? 'error-concierto-lugar' : undefined"
          @input="limpiarError('lugar')"
        />
        <span v-if="errores.lugar" id="error-concierto-lugar" class="error-campo">
          {{ errores.lugar }}
        </span>
      </div>
    </div>

    <div class="campo">
      <label for="concierto-soundcloud">URL de SoundCloud (opcional)</label>
      <input
        id="concierto-soundcloud"
        v-model="datos.soundcloudUrl"
        name="soundcloudUrl"
        type="url"
        autocorrect="off"
        autocapitalize="none"
        spellcheck="false"
        placeholder="https://soundcloud.com/nombre-del-artista"
        :aria-invalid="Boolean(errores.soundcloudUrl)"
        aria-describedby="ayuda-concierto-soundcloud"
        @input="limpiarError('soundcloudUrl')"
      />
      <span v-if="errores.soundcloudUrl" id="ayuda-concierto-soundcloud" class="error-campo">
        {{ errores.soundcloudUrl }}
      </span>
      <span v-else id="ayuda-concierto-soundcloud" class="texto-suave ayuda">
        Debe empezar con https://soundcloud.com/.
      </span>
    </div>

    <p v-if="errorServidor" class="aviso aviso-error" role="alert">{{ errorServidor }}</p>

    <div class="acciones">
      <button type="submit" class="boton boton-primario" :disabled="guardando">
        {{ guardando ? 'Guardando…' : esEdicion ? 'Guardar cambios' : 'Crear concierto' }}
      </button>
      <button type="button" class="boton" :disabled="guardando" @click="emit('cancelar')">
        Cancelar
      </button>
    </div>
  </form>
</template>

<style scoped>
.fila {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.ayuda {
  font-size: 13px;
}

@media (max-width: 640px) {
  .fila {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
