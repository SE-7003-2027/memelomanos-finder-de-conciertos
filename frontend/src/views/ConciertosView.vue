
<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { usuarioActual } from '@/stores/usuario'
import { buscarConciertos } from '@/api/conciertos'
import BarraBusqueda from '@/components/BarraBusqueda.vue'
import TarjetaConcierto from '@/components/TarjetaConcierto.vue'
import TarjetaConciertoSkeleton from '@/components/TarjetaConciertoSkeleton.vue'

const SKELETONS = 6
const route = useRoute()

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

  try {
    const respuesta = await buscarConciertos({
      ...filtros,
      pagina: nuevaPagina,
      tamano,
    })

    filtrosActuales.value = { ...filtros }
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
  <div class="vista-conciertos" :data-tipo="filtrosActuales.tipo">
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
        :aria-label="`Resultados de ${textos.plural}`"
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

        <template v-else>
          <div class="cabecera-resultados">
            <p class="texto-suave cantidad">{{ textoCantidad }}</p>
            <RouterLink
              v-if="conciertos.length && !usuarioActual.usuario"
              :to="{ name: 'entrar', query: { volver: route.fullPath } }"
              class="aviso-favoritos"
            >
              Inicia sesión para guardar en favoritos
            </RouterLink>
          </div>

          <div v-if="!conciertos.length" class="tarjeta estado-vacio">
            <h2>Sin resultados</h2>
            <p class="texto-suave">
              No se encontraron {{ textos.plural }} con esos criterios.
            </p>
          </div>

          <ul v-else class="lista">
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
            :aria-label="`Paginación de ${textos.plural}`"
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
  </div>
</template>

<style scoped>
.vista-conciertos {
  --fondo-vista: var(--telon);
  background: var(--fondo-vista);
  transition: background-color 160ms ease;
}

.vista-conciertos .contenedor {
  padding-top: clamp(24px, 4vw, 50px);
}

.cabecera h1 {
  color: var(--acento-tipo, var(--papel));
  font-size: clamp(2rem, 7.6vw, 5.2rem);
  transition: color 160ms ease;
}

.vista-conciertos[data-tipo='CONCIERTO'] {
  --acento-tipo: var(--rosa);
  --fondo-vista: color-mix(in srgb, var(--telon), var(--rosa) 7%);
}

.vista-conciertos[data-tipo='FESTIVAL'] {
  --acento-tipo: var(--naranja);
  --fondo-vista: color-mix(in srgb, var(--telon), var(--naranja) 7%);
}

@media (prefers-reduced-motion: reduce) {
  .vista-conciertos,
  .cabecera h1 {
    transition: none;
  }
}

.resultados {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.cabecera-resultados {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: baseline;
  gap: 6px 16px;
}

.cantidad {
  margin: 0;
}

.aviso-favoritos {
  color: var(--color-suave);
  font-size: 0.875rem;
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
