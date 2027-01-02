<script setup>
import { ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import BotonFavorito from '@/components/BotonFavorito.vue'
import ReproductorSoundCloud from '@/components/ReproductorSoundCloud.vue'
import ArtistasSimilares from '@/components/ArtistasSimilares.vue'
import { formatearFecha } from '@/utils/fechas'
import { obtenerConcierto, obtenerUrlSuperboletos, obtenerUrlViagogo } from '@/api/conciertos'

const route = useRoute()

const concierto = ref(null)
const cargando = ref(true)
const noEncontrado = ref(false)
const error = ref('')
const urlSuperboletos = ref('')
const errorSuperboletos = ref('')
const urlViagogo = ref('')
const errorViagogo = ref('')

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
  <div class="contenedor">
    <RouterLink :to="{ name: 'conciertos' }" class="volver">
      ← Volver a conciertos
    </RouterLink>

    <section
      aria-label="Detalle del concierto"
      aria-live="polite"
      :aria-busy="cargando"
    >
      <template v-if="cargando">
        <p class="solo-lectores">Cargando concierto…</p>
        <div class="tarjeta detalle detalle-skeleton" aria-hidden="true">
          <div class="cabecera">
            <span class="skeleton sk-ciudad" />
            <span class="skeleton sk-titulo" />
          </div>
          <div class="datos">
            <div>
              <span class="skeleton sk-etiqueta" />
              <span class="skeleton sk-dato" />
            </div>
            <div>
              <span class="skeleton sk-etiqueta" />
              <span class="skeleton sk-dato" />
            </div>
          </div>
          <span class="skeleton sk-compra" />
        </div>
        <div class="tarjeta reproductor-skeleton" aria-hidden="true">
          <span class="skeleton sk-reproductor" />
        </div>
      </template>

      <div v-else-if="noEncontrado" class="tarjeta estado">
        <h1>Este concierto no existe</h1>
        <p class="texto-suave">
          Es posible que se haya eliminado o que la dirección sea incorrecta.
        </p>
        <RouterLink :to="{ name: 'conciertos' }">
          Buscar otros conciertos
        </RouterLink>
      </div>

      <div v-else-if="error" class="tarjeta estado">
        <h1>No pudimos cargar el concierto</h1>
        <p class="aviso aviso-error" role="alert">
          {{ error }}
        </p>
      </div>

      <template v-else-if="concierto">
        <article class="tarjeta detalle">
          <header class="cabecera">
            <span class="ciudad">{{ concierto.ciudad }}</span>
            <h1>{{ concierto.artista }}</h1>
          </header>

          <dl class="datos">
            <div>
              <dt>Fecha</dt>
              <dd>
                <time :datetime="concierto.fecha">
                  {{ formatearFecha(concierto.fecha) }}
                </time>
              </dd>
            </div>

            <div>
              <dt>Lugar</dt>
              <dd>{{ concierto.lugar }}</dd>
            </div>
          </dl>

          <section
          v-if="concierto.opcionesCompra?.length"
          class="compra"
          aria-label="Opciones de compra"
          >
          <h2>Entradas</h2>

          <div class="lista-opciones">
          <article
          v-for="opcion in concierto.opcionesCompra"
          :key="opcion.id"
          class="opcion-compra"
          >
        <p>
          <strong>{{ opcion.fuente }}</strong>

        <span
        v-if="opcion.esReventa"
        class="etiqueta-reventa"
        >
        Reventa
        </span>

        <span
        v-else
        class="etiqueta-oficial"
        >
         Venta oficial
        </span>
        </p>

        <p v-if="opcion.precioMinimo != null">
        <strong>Precio desde:</strong> {{ opcion.precioMinimo }}
        </p>

        <a
          v-if="opcion.url"
          :href="opcion.url"
          target="_blank"
          rel="noopener noreferrer"
          class="boton-compra"
        >
        Comprar entradas
        </a>
        </article>
        </div>
        </section>

          <footer class="acciones">
            <BotonFavorito :concierto="concierto" />
            <a
              v-if="urlSuperboletos"
              :href="urlSuperboletos"
              target="_blank"
              rel="noopener noreferrer"
              class="boton-superboletos"
            >
              Buscar en Superboletos
            </a>

            <p v-else-if="errorSuperboletos" class="texto-suave">
              No fue posible consultar Superboletos en este momento.
            </p>

            <a
              v-if="urlViagogo"
              :href="urlViagogo"
              target="_blank"
              rel="noopener noreferrer"
              class="boton-viagogo"
            >
              Buscar en Viagogo
            </a>

            <p v-else-if="errorViagogo" class="texto-suave">
              No fue posible consultar Viagogo en este momento.
            </p>
          </footer>
        </article>

        <!-- Va aparte del artículo: si SoundCloud falla, el detalle no cambia (#82). -->
        <ReproductorSoundCloud :artista="concierto.artista" />

        <!-- Last.fm (#158): si no hay datos o falla, no se muestra nada. -->
        <ArtistasSimilares :artista="concierto.artista" />
      </template>
    </section>
  </div>
</template>

<style scoped>
.compra {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 16px;
}

.compra h2 {
  font-size: 22px;
}

.lista-opciones {
  display: flex;
  flex-direction: column;
  gap: 16px;
  width: 100%;
}

.opcion-compra {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  padding: 16px;
  border: 1px solid var(--color-borde);
  border-radius: 8px;
}

.opcion-compra p {
  margin: 0;
}

.etiqueta-reventa {
  display: inline-block;
  margin-left: 8px;
  padding: 4px 8px;
  border-radius: 6px;
  background: var(--color-acento-suave);
  color: var(--color-acento);
  font-size: 12px;
  font-weight: 600;
}

.etiqueta-oficial {
  display: inline-block;
  margin-left: 8px;
  padding: 4px 8px;
  border-radius: 6px;
  background: #e0f2e9;
  color: #176b3a;
  font-size: 12px;
  font-weight: 600;
}

.boton-compra {
  display: inline-block;
  padding: 10px 16px;
  border-radius: 8px;
  background: var(--color-acento);
  color: white;
  text-decoration: none;
  font-weight: 600;
  text-align: center;
}

.boton-compra:hover {
  opacity: 0.9;
}

.boton-superboletos,
.boton-viagogo {
  display: inline-block;
  padding: 10px 16px;
  border-radius: 8px;
  background: var(--color-acento);
  color: white;
  text-decoration: none;
  font-weight: 600;
  text-align: center;
}

.boton-superboletos:hover,
.boton-viagogo:hover {
  opacity: 0.9;
}

section {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
.volver {
  align-self: flex-start;
}

.detalle {
  display: flex;
  flex-direction: column;
  gap: 28px;
  overflow-wrap: anywhere;
}

.cabecera {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 16px;
}

.cabecera h1 {
  font-size: clamp(1.75rem, 4vw, 2.5rem);
}

.ciudad {
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--color-acento-suave);
  color: var(--color-acento);
  font-size: 14px;
  font-weight: 600;
}

.datos {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24px;
  margin: 0;
}

.datos dt {
  color: var(--color-suave);
  font-size: 14px;
}

.datos dd {
  margin: 4px 0 0;
  font-size: 18px;
}

.acciones {
  padding-top: 20px;
  border-top: 1px solid var(--color-borde);
}

/* Skeleton del detalle (#152): mismas medidas que la cabecera y los datos. */
.detalle-skeleton .datos > div {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.sk-ciudad {
  width: 96px;
  height: 26px;
  border-radius: 999px;
}

.sk-titulo {
  width: min(360px, 85%);
  height: 40px;
}

.sk-etiqueta {
  width: 56px;
  height: 14px;
}

.sk-dato {
  width: min(180px, 90%);
  height: 22px;
}

.sk-compra {
  width: 100%;
  height: 96px;
}

.sk-reproductor {
  width: 100%;
  height: 166px;
}

.estado {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.estado h1 {
  font-size: 24px;
}

.estado p {
  margin: 0;
}

@media (max-width: 600px) {
  .datos {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>