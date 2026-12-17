<script setup>
// Vista "Para ti" (#158, ADR-009): conciertos recomendados según la música
// que escucha el usuario, con el motivo de cada recomendación.
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { obtenerRecomendaciones } from '@/api/recomendaciones'
import { usuarioActual } from '@/stores/usuario'
import BarraBusqueda from '@/components/BarraBusqueda.vue'
import TarjetaConcierto from '@/components/TarjetaConcierto.vue'
import TarjetaConciertoSkeleton from '@/components/TarjetaConciertoSkeleton.vue'

const SKELETONS = 4
const tamano = 20

const recomendaciones = ref([])
const cargando = ref(false)
const error = ref('')
const sinHistorial = ref(false)

const pagina = ref(0)
const totalElementos = ref(0)
const totalPaginas = ref(0)
const filtrosActuales = ref({})

async function cargar(filtros = filtrosActuales.value, nuevaPagina = 0) {
  cargando.value = true
  error.value = ''
  recomendaciones.value = []
  filtrosActuales.value = {
    ciudad: filtros.ciudad,
    fechaDesde: filtros.fechaDesde,
    fechaHasta: filtros.fechaHasta,
  }
  pagina.value = nuevaPagina

  try {
    const respuesta = await obtenerRecomendaciones({
      ...filtrosActuales.value,
      pagina: nuevaPagina,
      tamano,
    })
    recomendaciones.value = respuesta.contenido
    pagina.value = respuesta.pagina
    totalElementos.value = respuesta.totalElementos
    totalPaginas.value = respuesta.totalPaginas
    sinHistorial.value = respuesta.sinHistorial
  } catch (e) {
    error.value = e.message
  } finally {
    cargando.value = false
  }
}

function paginaAnterior() {
  if (pagina.value > 0 && !cargando.value) cargar(filtrosActuales.value, pagina.value - 1)
}

function paginaSiguiente() {
  if (pagina.value + 1 < totalPaginas.value && !cargando.value) {
    cargar(filtrosActuales.value, pagina.value + 1)
  }
}

onMounted(() => {
  if (usuarioActual.usuario) cargar()
})
</script>

<template>
  <div class="contenedor">
    <header class="cabecera">
      <h1>Para ti</h1>
      <p class="texto-suave">
        Conciertos de los artistas que escuchas y de otros que se les parecen.
      </p>
    </header>

    <div v-if="!usuarioActual.usuario" class="tarjeta">
      <p>Para ver recomendaciones según la música que escuchas, entra con tu cuenta o crea una nueva.</p>
      <div class="acciones">
        <RouterLink :to="{ path: '/entrar', query: { volver: '/para-ti' } }" class="boton boton-primario">
          Entrar
        </RouterLink>
        <RouterLink to="/registro" class="boton">Crear cuenta</RouterLink>
      </div>
    </div>

    <template v-else>
      <BarraBusqueda :cargando="cargando" :con-artista="false" @buscar="cargar" />

      <section
        class="resultados"
        aria-label="Conciertos recomendados"
        aria-live="polite"
        :aria-busy="cargando"
      >
        <template v-if="cargando">
          <p class="solo-lectores">Buscando recomendaciones…</p>
          <ul class="lista" aria-hidden="true">
            <li v-for="n in SKELETONS" :key="n">
              <TarjetaConciertoSkeleton />
            </li>
          </ul>
        </template>

        <p v-else-if="error" class="aviso aviso-error" role="alert">{{ error }}</p>

        <div v-else-if="sinHistorial" class="tarjeta estado-vacio">
          <h2>Todavía no sabemos qué escuchas</h2>
          <p class="texto-suave">
            Sube tu historial de Spotify, YouTube Music u otra plataforma, o agrega a tus
            artistas favoritos, y aquí te recomendaremos conciertos y festivales.
          </p>
          <div class="acciones">
            <RouterLink :to="{ path: '/perfil', hash: '#mi-musica' }" class="boton boton-primario">
              Agregar mi música
            </RouterLink>
          </div>
        </div>

        <div v-else-if="!recomendaciones.length" class="tarjeta estado-vacio">
          <h2>Sin recomendaciones</h2>
          <p class="texto-suave">
            No encontramos conciertos de tus artistas con esos filtros. Prueba con otra ciudad u
            otras fechas.
          </p>
        </div>

        <template v-else>
          <p class="texto-suave cantidad">
            {{ totalElementos }}
            {{ totalElementos === 1 ? 'concierto recomendado' : 'conciertos recomendados' }}
          </p>

          <ul class="lista">
            <li v-for="recomendacion in recomendaciones" :key="recomendacion.concierto.id">
              <p class="motivo" :class="{ similar: recomendacion.coincidencia === 'SIMILAR' }">
                <span aria-hidden="true">♪</span> {{ recomendacion.motivo }}
              </p>
              <TarjetaConcierto :concierto="recomendacion.concierto" />
            </li>
          </ul>

          <nav v-if="totalPaginas > 1" class="paginacion" aria-label="Paginación de recomendaciones">
            <button
              type="button"
              class="boton boton-primario"
              :disabled="pagina === 0 || cargando"
              @click="paginaAnterior"
            >
              Anterior
            </button>
            <span class="texto-suave">Página {{ pagina + 1 }} de {{ totalPaginas }}</span>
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
    </template>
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
  gap: 24px;
}

.lista > li {
  min-width: 0;
}

.motivo {
  display: inline-block;
  margin: 0 0 8px;
  padding: 4px 12px;
  border-radius: 999px;
  background: var(--color-acento);
  color: var(--color-fondo);
  font-size: 14px;
  font-weight: 650;
}

.motivo.similar {
  background: transparent;
  color: var(--color-texto);
  border: 1px solid var(--color-acento);
}

.estado-vacio {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.estado-vacio h2 {
  font-size: 20px;
}

.estado-vacio p {
  margin: 0;
}

.acciones {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 8px;
}

.paginacion {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}
</style>
