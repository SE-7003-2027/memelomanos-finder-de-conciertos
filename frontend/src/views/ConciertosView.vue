
<script setup>
import { computed, onMounted, ref } from 'vue'
import { buscarConciertos } from '@/api/conciertos'
import BarraBusqueda from '@/components/BarraBusqueda.vue'
import TarjetaConcierto from '@/components/TarjetaConcierto.vue'
import TarjetaConciertoSkeleton from '@/components/TarjetaConciertoSkeleton.vue'

const SKELETONS = 6

const textosPorTipo = {
  '': { titulo: 'Eventos en vivo', singular: 'evento', plural: 'eventos' },
  CONCIERTO: { titulo: 'Conciertos', singular: 'concierto', plural: 'conciertos' },
  FESTIVAL: { titulo: 'Festivales', singular: 'festival', plural: 'festivales' },
}

const conciertos = ref([])
const cargando = ref(true)
const error = ref('')

const pagina = ref(0)
const tamano = 20
const totalElementos = ref(0)
const totalPaginas = ref(0)

const filtrosActuales = ref({})
const textos = computed(() => textosPorTipo[filtrosActuales.value.tipo || ''])
const textoCantidad = computed(() => totalElementos.value === 1
  ? `1 ${textos.value.singular} encontrado`
  : `${totalElementos.value} ${textos.value.plural} encontrados`)

async function cargarConciertos(filtros = filtrosActuales.value, nuevaPagina = 0) {
  cargando.value = true
  error.value = ''
  conciertos.value = []

  filtrosActuales.value = { ...filtros }
  pagina.value = nuevaPagina

  try {
    const respuesta = await buscarConciertos({
      ...filtrosActuales.value,
      pagina: nuevaPagina,
      tamano,
    })

    conciertos.value = respuesta.contenido
    pagina.value = respuesta.pagina
    totalElementos.value = respuesta.totalElementos
    totalPaginas.value = respuesta.totalPaginas
  } catch (e) {
    error.value = e.message
  } finally {
    cargando.value = false
  }
}

function cambiarTipo(tipo) {
  cargarConciertos({ ...filtrosActuales.value, tipo })
}

function paginaAnterior() {
  if (pagina.value > 0 && !cargando.value) {
    cargarConciertos(filtrosActuales.value, pagina.value - 1)
  }
}

function paginaSiguiente() {
  if (pagina.value + 1 < totalPaginas.value && !cargando.value) {
    cargarConciertos(filtrosActuales.value, pagina.value + 1)
  }
}

onMounted(() => {
  cargarConciertos()
})
</script>

<template>
  <div class="contenedor">
    <header class="cabecera">
      <h1>{{ textos.titulo }}</h1>
    </header>

    <BarraBusqueda
      :cargando="cargando"
      @buscar="cargarConciertos"
      @cambiar-tipo="cambiarTipo"
    />

    <section
      class="resultados"
      aria-label="Resultados de eventos"
      aria-live="polite"
      :aria-busy="cargando"
    >
      <template v-if="cargando">
        <p class="solo-lectores">Buscando eventos…</p>
        <ul class="lista" aria-hidden="true">
          <li v-for="n in SKELETONS" :key="n">
            <TarjetaConciertoSkeleton />
          </li>
        </ul>
      </template>

      <p v-else-if="error" class="aviso aviso-error" role="alert">
        {{ error }}
      </p>

      <div v-else-if="!conciertos.length" class="tarjeta estado-vacio">
        <h2>Sin resultados</h2>
        <p class="texto-suave">
          No se encontraron eventos con esos criterios.
        </p>
      </div>

      <template v-else>
        <p class="texto-suave cantidad">{{ textoCantidad }}</p>

        <ul class="lista">
          <li
            v-for="concierto in conciertos"
            :key="concierto.id"
          >
            <TarjetaConcierto :concierto="concierto" />
          </li>
        </ul>

        <nav
          v-if="totalPaginas > 1"
          class="paginacion"
          aria-label="Paginación de conciertos"
        >
          <button
            type="button"
            class="boton boton-primario"
            :disabled="pagina === 0 || cargando"
            @click="paginaAnterior"
          >
            Anterior
          </button>

          <span class="texto-suave" aria-live="polite">
            Página {{ pagina + 1 }} de {{ totalPaginas }}
          </span>

          <button
            type="button"
            class="boton boton-primario"
            :disabled="pagina + 1 >= totalPaginas || cargando"
            @click="paginaSiguiente"
          >
            Siguiente
          </button>
        </nav>
      </template>
    </section>
  </div>
</template>

<style scoped>
.resultados {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.cantidad {
  margin: 0;
}

.lista {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.lista > li {
  min-width: 0;
}

.estado-vacio h2 {
  font-size: 20px;
}

.estado-vacio p {
  margin: 8px 0 0;
}
.paginacion {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

@media (max-width: 600px) {
  .lista {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
