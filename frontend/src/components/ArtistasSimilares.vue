<script setup>
// "Artistas similares" en el detalle de un concierto (#158, ADR-009).
// Si Last.fm no tiene datos o falla, el bloque no se muestra.
import { ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { obtenerArtistasSimilares } from '@/api/artistas'

const props = defineProps({
  artista: {
    type: String,
    required: true,
  },
})

const similares = ref([])

watch(
  () => props.artista,
  async (artista, _anterior, onCleanup) => {
    let vigente = true
    onCleanup(() => {
      vigente = false
    })
    similares.value = []
    try {
      const datos = await obtenerArtistasSimilares(artista)
      if (vigente) similares.value = Array.isArray(datos) ? datos : []
    } catch {
      // Es un extra: si falla, simplemente no se muestra.
    }
  },
  { immediate: true },
)
</script>

<template>
  <section v-if="similares.length" class="tarjeta similares" aria-labelledby="titulo-similares">
    <h2 id="titulo-similares">Si te gusta {{ artista }}</h2>
    <ul class="chips">
      <li v-for="similar in similares" :key="similar.nombre">
        <RouterLink :to="{ name: 'conciertos', query: { artista: similar.nombre } }" class="chip">
          {{ similar.nombre }}
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.similares {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.similares h2 {
  font-size: 18px;
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  list-style: none;
  margin: 0;
  padding: 0;
}

.chip {
  display: inline-block;
  padding: 6px 14px;
  border: 1px solid var(--color-borde);
  border-radius: 999px;
  color: inherit;
  text-decoration: none;
  font-size: 15px;
}

.chip:hover,
.chip:focus-visible {
  border-color: var(--color-acento);
  color: var(--color-acento);
}
</style>
