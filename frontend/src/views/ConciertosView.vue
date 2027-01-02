
<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { buscarConciertos } from '@/api/conciertos'
import BarraBusqueda from '@/components/BarraBusqueda.vue'
import TarjetaConcierto from '@/components/TarjetaConcierto.vue'
import TarjetaConciertoSkeleton from '@/components/TarjetaConciertoSkeleton.vue'

const SKELETONS = 6

// /?artista=Zoé llega con la busqueda hecha (enlaces de "Artistas similares").
const route = useRoute()
const artistaInicial = typeof route.query.artista === 'string' ? route.query.artista : ''

const conciertos = ref([])
const cargando = ref(true)
const error = ref('')

const pagina = ref(0)
const tamano = 20
const totalElementos = ref(0)
const totalPaginas = ref(0)

const filtrosActuales = ref({})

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
  cargarConciertos(artistaInicial ? { artista: artistaInicial } : {})
})
</script>

<template>
  <div class="contenedor">
    <header class="cabecera">
      <h1>Conciertos</h1>
      <p class="texto-suave">
        Encuentra tus próximos conciertos.
      </p>
    </header>

    <BarraBusqueda
      :cargando="cargando"
      :artista-inicial="artistaInicial"
      @buscar="cargarConciertos"
    />

    <section
      class="resultados"
      aria-label="Resultados de conciertos"
      aria-live="polite"
      :aria-busy="cargando"
    >
      <template v-if="cargando">
        <p class="solo-lectores">Buscando conciertos…</p>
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
          No se encontraron conciertos con esos criterios.
        </p>
      </div>

      <template v-else>
        <p class="texto-suave cantidad">
          {{ totalElementos }}
          {{ totalElementos === 1 ? 'concierto encontrado' : 'conciertos encontrados' }}
        </p>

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
.cabecera p {
  margin: 8px 0 0;
}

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
