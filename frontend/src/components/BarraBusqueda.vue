<script setup>
import { onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { buscarConciertos } from '@/api/conciertos'

const props = defineProps({
  cargando: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['buscar', 'cambiar-tipo'])

const tiposEvento = [
  { valor: '', etiqueta: 'Todos' },
  { valor: 'CONCIERTO', etiqueta: 'Conciertos' },
  { valor: 'FESTIVAL', etiqueta: 'Festivales' },
]

const filtros = reactive({
  tipo: '',
  artista: '',
  ciudad: '',
  fechaDesde: '',
  fechaHasta: '',
})

const ciudades = ['CDMX', 'Guadalajara', 'Monterrey', 'Puebla']
const ciudadesEnCiclo = [...ciudades, ciudades[0]]
const artistas = ref([])
const ejemplo = ref('')
const formulario = ref(null)
let desplazarAlTerminar = false

let artistaEnFoco = false
let indiceArtista = 0
let letras = 0
let borrando = true
let temporizador
let movimientoReducido
let desmontado = false

function escribirEjemplo() {
  const nombre = artistas.value[indiceArtista]
  letras += borrando ? -1 : 1
  ejemplo.value = nombre.slice(0, letras)

  if (borrando && letras === 0) {
    indiceArtista = (indiceArtista + 1) % artistas.value.length
    borrando = false
    programarEjemplo(320)
  } else if (!borrando && letras === nombre.length) {
    borrando = true
    programarEjemplo()
  } else {
    programarEjemplo(borrando ? 75 : 135)
  }
}

function programarEjemplo(espera = 1900) {
  clearTimeout(temporizador)
  if (!artistaEnFoco && artistas.value.length && !movimientoReducido?.matches) {
    temporizador = setTimeout(escribirEjemplo, espera)
  }
}

function cambiarFocoArtista(enFoco) {
  artistaEnFoco = enFoco
  programarEjemplo(135)
}

function actualizarMovimiento() {
  if (movimientoReducido?.matches && artistas.value.length) {
    ejemplo.value = artistas.value[indiceArtista]
    letras = ejemplo.value.length
    borrando = true
  }
  programarEjemplo()
}

onMounted(async () => {
  movimientoReducido = window.matchMedia?.('(prefers-reduced-motion: reduce)')
  movimientoReducido?.addEventListener?.('change', actualizarMovimiento)

  try {
    const { contenido } = await buscarConciertos()
    if (desmontado) return

    const nombres = contenido.flatMap(evento =>
      evento.tipo === 'FESTIVAL' ? (evento.artistas ?? []) : [evento.artista],
    )
    artistas.value = [...new Set(nombres.map(nombre => nombre?.trim()).filter(Boolean))].slice(0, 8)
    ejemplo.value = artistas.value[0] ?? ''
    letras = ejemplo.value.length
    programarEjemplo()
  } catch {
    // La consulta de ejemplos es opcional para poder usar el buscador.
  }
})

onBeforeUnmount(() => {
  desmontado = true
  clearTimeout(temporizador)
  movimientoReducido?.removeEventListener?.('change', actualizarMovimiento)
})

watch(() => props.cargando, (cargando) => {
  if (cargando || !desplazarAlTerminar) return

  desplazarAlTerminar = false
  const resultados = formulario.value?.nextElementSibling
  const contador = resultados?.querySelector('.cantidad')
  if (!contador) return

  const primero = resultados.querySelector('.lista > li, .estado-vacio') ?? contador
  const { top } = contador.getBoundingClientRect()
  const { bottom } = primero.getBoundingClientRect()
  if (top >= 0 && bottom <= window.innerHeight) return

  contador.scrollIntoView({
    block: 'start',
    behavior: movimientoReducido?.matches ? 'instant' : 'smooth',
  })
}, { flush: 'post' })

function enviar() {
  if (props.cargando) return

  desplazarAlTerminar = true

  emit('buscar', {
    tipo: filtros.tipo,
    artista: filtros.artista.trim(),
    ciudad: filtros.ciudad.trim(),
    fechaDesde: filtros.fechaDesde,
    fechaHasta: filtros.fechaHasta,
  })
}
</script>

<template>
  <form
    ref="formulario"
    class="tarjeta buscador"
    :data-tipo="filtros.tipo"
    role="search"
    aria-label="Buscar conciertos"
    @submit.prevent="enviar"
  >
    <div class="borde-boleto" aria-hidden="true">
      <span class="codigo-boleto"></span>
      <span class="serie-boleto">00866945380560698045</span>
    </div>

    <div class="filtros">
      <fieldset class="tipos" :disabled="cargando">
        <legend class="solo-lectores">Tipo de evento</legend>
        <div class="pestanas-tipo">
          <label v-for="tipo in tiposEvento" :key="tipo.valor" class="opcion-tipo">
            <input
              v-model="filtros.tipo"
              type="radio"
              name="tipo-evento"
              :value="tipo.valor"
              @change="emit('cambiar-tipo', tipo.valor)"
            />
            <span class="pestana-tipo">{{ tipo.etiqueta }}</span>
          </label>
        </div>
      </fieldset>

      <div class="campo campo-artista">
        <label for="buscar-artista">Artista</label>
        <input
          id="buscar-artista"
          v-model="filtros.artista"
          type="search"
          :disabled="cargando"
          @focus="cambiarFocoArtista(true)"
          @blur="cambiarFocoArtista(false)"
        />
        <span
          v-if="!filtros.artista && artistas.length"
          class="ejemplo-artista"
          aria-hidden="true"
        >{{ ejemplo }}</span>
      </div>

      <div class="campos-secundarios">
        <div class="campo campo-ciudad">
          <label for="buscar-ciudad">Ciudad</label>
          <input
            id="buscar-ciudad"
            v-model="filtros.ciudad"
            type="search"
            :disabled="cargando"
          />
          <span v-if="!filtros.ciudad" class="ejemplo-ciudad" aria-hidden="true">
            <span class="ciudades-en-ciclo">
              <span v-for="(ciudad, indice) in ciudadesEnCiclo" :key="indice">{{ ciudad }}</span>
            </span>
          </span>
        </div>

        <div class="campo">
          <label for="buscar-fecha-desde">Desde</label>
          <input
            id="buscar-fecha-desde"
            v-model="filtros.fechaDesde"
            type="date"
            :disabled="cargando"
          />
        </div>

        <div class="campo">
          <label for="buscar-fecha-hasta">Hasta</label>
          <input
            id="buscar-fecha-hasta"
            v-model="filtros.fechaHasta"
            type="date"
            :disabled="cargando"
          />
        </div>
      </div>
    </div>

    <div class="talon">
      <div class="datos-boleto" aria-hidden="true">
        <span><strong>SE</strong>Sección</span>
        <span><strong>7003</strong>Fila</span>
        <span><strong>2027</strong>Asiento</span>
      </div>

      <button
        type="submit"
        class="boton boton-primario"
        :disabled="cargando"
      >
        {{ cargando ? 'Buscando…' : 'Buscar' }}
      </button>
    </div>
  </form>
</template>

<style scoped>
@import url('https://fonts.googleapis.com/css2?family=Courier+Prime:wght@700&display=swap');

.buscador {
  --papel: #f3e7d7;
  --tinta: #25101a;
  --acento-boleto: #ddc9ae;
  --fuente-datos: 'Courier Prime', 'Courier New', monospace;
  background-image: radial-gradient(#25101a12 0.45px, transparent 0.7px),
    radial-gradient(#ffffff55 0.5px, transparent 0.8px);
  background-size: 3px 5px, 7px 4px;
  background-position: 0 0, 1px 2px;
  display: grid;
  grid-template-columns: clamp(70px, 9vw, 120px) minmax(0, 1fr) clamp(120px, 16vw, 200px);
  padding: 0;
  overflow: hidden;
  border-radius: 12px;
}

.buscador[data-tipo='CONCIERTO'] {
  --acento-boleto: var(--rosa);
}

.buscador[data-tipo='FESTIVAL'] {
  --acento-boleto: #f2a51e;
}

.borde-boleto,
.talon {
  position: relative;
}

.borde-boleto {
  display: flex;
  align-items: stretch;
  justify-content: space-between;
  gap: 5px;
  padding: 18px 10px;
  border-inline-start: 12px solid var(--acento-boleto);
  transition: border-color 160ms ease;
}

.codigo-boleto {
  flex: 1;
  background: repeating-linear-gradient(
    to bottom,
    var(--tinta) 0 1px,
    transparent 1px 3px,
    var(--tinta) 3px 6px,
    transparent 6px 8px,
    var(--tinta) 8px 9px,
    transparent 9px 13px,
    var(--tinta) 13px 18px,
    transparent 18px 21px,
    var(--tinta) 21px 23px,
    transparent 23px 25px
  );
}

.serie-boleto {
  align-self: center;
  writing-mode: vertical-rl;
  font: 700 0.68rem var(--fuente-datos);
  letter-spacing: 0.16em;
}

.filtros {
  display: grid;
  padding: clamp(14px, 2vw, 24px);
  border-inline: 2px dashed var(--tinta);
  box-shadow: inset 0 0 0 10px var(--papel), inset 0 0 0 11px var(--tinta);
}

.tipos {
  min-width: 0;
  margin: 0;
  padding: 0;
  border: 0;
}

.tipos legend {
  padding: 0;
}

.pestanas-tipo {
  display: flex;
  flex-wrap: nowrap;
  gap: 0 clamp(14px, 2.4vw, 28px);
  padding-bottom: 10px;
  border-bottom: 3px double var(--color-suave);
}

.opcion-tipo {
  position: relative;
}

.opcion-tipo input,
.solo-lectores {
  position: absolute;
  width: 1px;
  height: 1px;
  clip-path: inset(50%);
  overflow: hidden;
}

.pestana-tipo {
  display: flex;
  align-items: center;
  min-height: 44px;
  padding-block: 4px;
  border-bottom: 5px solid transparent;
  color: var(--color-suave);
  font: 900 clamp(1.25rem, 2.5vw, 2.15rem) / 1.1 var(--fuente-cartel);
  white-space: nowrap;
  cursor: pointer;
  transition: border-color 160ms ease, color 160ms ease;
}

.opcion-tipo input:checked + .pestana-tipo {
  color: var(--tinta);
  border-bottom-color: var(--acento-boleto);
}

.buscador[data-tipo=''] .opcion-tipo input:checked + .pestana-tipo {
  border-bottom-color: var(--tinta);
}

.opcion-tipo input:focus-visible + .pestana-tipo {
  outline: 2px solid var(--rosa-oscuro);
  outline-offset: 2px;
}

.opcion-tipo input:disabled + .pestana-tipo {
  cursor: not-allowed;
}

.campo {
  min-width: 0;
}

.campo label {
  font: 700 1rem var(--fuente-datos);
  letter-spacing: 0.03em;
}

.campo input {
  width: 100%;
  min-width: 0;
  border: 0;
  border-radius: 0;
  background: transparent;
}

.campo-artista {
  position: relative;
  padding-block: 14px 8px;
  border-bottom: 1px solid var(--color-borde);
  font: 900 clamp(1.75rem, 3.8vw, 3.05rem) / 1.1 var(--fuente-cartel);
}

.campo-artista input {
  height: 1.25em;
  padding: 0;
  font: inherit;
}

.ejemplo-artista {
  position: absolute;
  inset-inline: 0;
  bottom: 8px;
  height: 1.25em;
  color: var(--color-suave);
  white-space: nowrap;
  overflow: hidden;
  pointer-events: none;
}

.ejemplo-artista::after {
  content: '';
  display: inline-block;
  width: 0.1em;
  height: 0.9em;
  margin-inline-start: 0.06em;
  background: currentColor;
  vertical-align: -0.08em;
}

.campo-artista input:focus + .ejemplo-artista {
  display: none;
}

.campos-secundarios {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.campos-secundarios .campo {
  padding: 14px 12px 0;
}

.campos-secundarios .campo:first-child {
  padding-inline-start: 0;
}

.campos-secundarios .campo + .campo {
  border-inline-start: 1px solid var(--color-borde);
}

.campos-secundarios input {
  padding-inline: 0;
  font: 700 1.125rem var(--fuente-datos);
}

.campo-ciudad {
  position: relative;
}

.ejemplo-ciudad {
  position: absolute;
  inset-inline: 0 12px;
  bottom: 0;
  height: 44px;
  color: var(--color-suave);
  font: 700 1.125rem / 44px var(--fuente-datos);
  overflow: hidden;
  pointer-events: none;
}

.campo-ciudad input:focus + .ejemplo-ciudad {
  display: none;
}

.ciudades-en-ciclo {
  display: block;
  animation: rotar-ciudades 12s ease-in-out infinite;
}

.ciudades-en-ciclo > span {
  display: block;
  height: 44px;
}

@keyframes rotar-ciudades {
  0%, 20% { transform: translateY(0); }
  25%, 45% { transform: translateY(-20%); }
  50%, 70% { transform: translateY(-40%); }
  75%, 95% { transform: translateY(-60%); }
  100% { transform: translateY(-80%); }
}

.talon {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 14px;
  padding: 18px 14px;
}

.borde-boleto::before,
.borde-boleto::after,
.talon::before,
.talon::after {
  position: absolute;
  z-index: 1;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--fondo-vista, var(--telon));
  content: '';
}

.borde-boleto::before,
.borde-boleto::after {
  inset-inline-end: -13px;
}

.talon::before,
.talon::after {
  inset-inline-start: -13px;
}

.borde-boleto::before,
.talon::before {
  top: -12px;
}

.borde-boleto::after,
.talon::after {
  bottom: -12px;
}

.datos-boleto {
  display: grid;
  gap: 8px;
  color: var(--tinta);
  text-align: center;
  text-transform: uppercase;
  font-weight: 650;
  font-size: 0.75rem;
}

.datos-boleto strong {
  display: block;
  font: 900 clamp(1.85rem, 4vw, 3rem) / 1 var(--fuente-cartel);
}

.talon .boton {
  width: 100%;
  min-height: 54px;
  background: var(--telon);
  border-color: var(--telon);
  color: var(--papel);
  font: 900 clamp(1.35rem, 3vw, 2rem) / 1.2 var(--fuente-cartel);
  transition: background-color 160ms ease, border-color 160ms ease, color 160ms ease;
}

.talon .boton:hover:not(:disabled) {
  background: var(--acento-boleto);
  border-color: var(--acento-boleto);
  color: var(--tinta);
}

@media (prefers-reduced-motion: reduce) {
  .pestana-tipo,
  .borde-boleto,
  .talon .boton {
    transition: none;
  }

  .ejemplo-artista::after {
    display: none;
  }

  .ciudades-en-ciclo {
    animation: none;
  }
}

@media (max-width: 720px) {
  .buscador {
    grid-template-columns: minmax(0, 1fr);
    border-inline-start: 6px solid var(--acento-boleto);
  }

  .borde-boleto,
  .datos-boleto {
    display: none;
  }

  .filtros {
    border-inline: 0;
    box-shadow: none;
  }

  .talon {
    padding: 14px;
    border-top: 2px dashed var(--color-borde);
  }

  .talon::before,
  .talon::after {
    top: -12px;
  }

  .talon::after {
    inset-inline: auto -12px;
  }
}

@media (max-width: 460px) {
  .pestanas-tipo {
    flex-wrap: wrap;
  }

  .campos-secundarios {
    grid-template-columns: minmax(0, 1fr);
  }

  .campos-secundarios .campo,
  .campos-secundarios .campo + .campo {
    padding-inline: 0;
    border-inline-start: 0;
    border-bottom: 1px solid var(--color-borde);
  }
}
</style>
