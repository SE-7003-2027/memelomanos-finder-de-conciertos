<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import BotonFavorito from '@/components/BotonFavorito.vue'
import { partesDeFecha } from '@/utils/fechas'
// Foto de Nainoa Shizuru en Unsplash (licencia de Unsplash):
// https://unsplash.com/photos/NcdG9mK3PBY
import imagenPredeterminada from '@/assets/concierto-default.jpg'

const props = defineProps({
  concierto: {
    type: Object,
    required: true,
  },
})

function usarImagenPredeterminada(event) {
  const imagen = event.target
  imagen.onerror = null
  imagen.src = imagenPredeterminada
}

const fecha = computed(() => partesDeFecha(props.concierto.fecha))
</script>

<template>
  <!-- Cada concierto se muestra como un boleto: foto, fecha y artista, y un
       talon separado por una linea perforada con las acciones. -->
  <article class="tarjeta concierto" :class="{ festival: concierto.tipo === 'FESTIVAL' }">
    <img
      class="imagen-concierto"
      :src="concierto.imagenUrl || imagenPredeterminada"
      alt=""
      @error="usarImagenPredeterminada"
    />

    <RouterLink
      :to="{ name: 'concierto-detalle', params: { id: concierto.id } }"
      class="cuerpo"
    >
      <time v-if="fecha" class="fecha" :datetime="concierto.fecha">
        <span class="dia">{{ fecha.dia.padStart(2, '0') }}</span>
        <span class="mes">{{ fecha.mes }}</span>
        <span class="anio">{{ fecha.anio }}</span>
      </time>

      <div class="info">
        <span v-if="concierto.tipo === 'FESTIVAL'" class="etiqueta-festival">Festival</span>
        <h2>{{ concierto.artista }}</h2>
        <p class="lugar">{{ concierto.lugar }}, {{ concierto.ciudad }}</p>
      </div>
    </RouterLink>

    <footer class="talon">
      <RouterLink
        :to="{ name: 'concierto-detalle', params: { id: concierto.id } }"
        class="boton boton-detalle"
      >
        Ver detalle
      </RouterLink>
      <BotonFavorito :concierto="concierto" compacto />
    </footer>
  </article>
</template>

<style scoped>
.concierto {
  --acento-evento: var(--rosa);
  --tinta-acento: var(--rosa-oscuro);
  --texto-sobre-acento: #fff;
  position: relative;
  display: grid;
  grid-template-columns: min(240px, 29%) minmax(0, 1fr) minmax(220px, 22%);
  padding: 0;
  overflow: hidden;
  background-image: radial-gradient(#25101a0d 0.45px, transparent 0.75px);
  background-size: 3px 4px;
  transition: transform 160ms ease;
}

.concierto::before {
  content: '';
  position: absolute;
  inset: 0 auto 0 0;
  width: 6px;
  z-index: 1;
  pointer-events: none;
  background: var(--acento-evento);
}

.concierto.festival {
  --acento-evento: #f2a51e;
  --tinta-acento: color-mix(in srgb, var(--naranja) 55%, var(--tinta));
  --texto-sobre-acento: var(--tinta);
}

@media (hover: hover) and (prefers-reduced-motion: no-preference) {
  .concierto:hover {
    transform: translateY(-2px);
  }
}

.imagen-concierto {
  display: block;
  width: 100%;
  height: 100%;
  min-height: 150px;
  object-fit: cover;
}

.cuerpo {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 20px 24px;
  min-width: 0;
  color: inherit;
  text-decoration: none;
}

.cuerpo:hover h2,
.cuerpo:focus-visible h2 {
  color: var(--tinta-acento);
}

.cuerpo:focus-visible {
  outline: 2px solid var(--acento-evento);
  outline-offset: -4px;
}

.fecha {
  display: flex;
  flex-direction: column;
  align-items: center;
  flex-shrink: 0;
  min-width: 64px;
  padding-inline-end: 12px;
  border-inline-end: 1px solid var(--color-borde);
  font-family: var(--fuente-cartel);
  line-height: 0.9;
}

.dia {
  font-size: 56px;
  font-weight: 900;
}

.mes {
  font-size: 22px;
  font-weight: 700;
  color: var(--tinta-acento);
}

.anio {
  margin-top: 4px;
  font-family: var(--fuente-texto);
  font-size: 13px;
  color: var(--color-suave);
}

.info {
  min-width: 0;
  overflow-wrap: anywhere;
}

.info h2 {
  font-size: clamp(1.75rem, 4vw, 2.25rem);
}

.etiqueta-festival {
  display: inline-block;
  margin-bottom: 4px;
  padding: 2px 8px;
  border-radius: 4px;
  background: var(--acento-evento);
  color: var(--tinta);
  font-size: 0.75rem;
  font-weight: 650;
}

.lugar {
  margin: 6px 0 0;
  color: var(--color-suave);
}

/* Talon: la linea punteada y los dos medios circulos simulan la
   perforacion de un boleto de papel. */
.talon {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  padding: 16px;
  border-left: 2px dashed #cdb9a0;
}

.boton-detalle {
  font-family: var(--fuente-cartel);
  font-weight: 900;
  font-size: 1.125rem;
  background: var(--telon);
  border-color: var(--telon);
  color: var(--papel);
}

.boton-detalle:hover,
.boton-detalle:focus-visible,
.concierto:has(.cuerpo:hover, .cuerpo:focus-visible) .boton-detalle {
  background: var(--acento-evento);
  border-color: var(--acento-evento);
  color: var(--texto-sobre-acento);
}

.talon::before,
.talon::after {
  content: '';
  position: absolute;
  left: -12px;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--telon);
}

.talon::before {
  top: -11px;
}

.talon::after {
  bottom: -11px;
}

@media (max-width: 680px) {
  .concierto {
    grid-template-columns: minmax(0, 1fr);
  }

  .imagen-concierto {
    aspect-ratio: 16 / 9;
    min-height: 0;
  }

  .talon {
    grid-template-columns: auto auto;
    justify-content: center;
    border-left: 0;
    border-top: 2px dashed #cdb9a0;
  }

  .talon::before,
  .talon::after {
    top: -12px;
    left: auto;
  }

  .talon::before {
    left: -11px;
  }

  .talon::after {
    right: -11px;
    bottom: auto;
  }
}
</style>
