<script setup>
// Silueta de TarjetaConcierto mientras carga la lista (#152).
// Usa el mismo grid que la tarjeta para que la pagina no brinque al cargar.
</script>

<template>
  <div class="tarjeta concierto-skeleton" aria-hidden="true">
    <span class="skeleton imagen" />

    <div class="cuerpo">
      <div class="fecha">
        <span class="skeleton dia" />
        <span class="skeleton mes" />
      </div>

      <div class="info">
        <span class="skeleton artista" />
        <span class="skeleton lugar" />
      </div>
    </div>

    <div class="talon">
      <span class="skeleton sk-boton" />
      <span class="skeleton sk-boton" />
    </div>
  </div>
</template>

<style scoped>
.concierto-skeleton {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr) auto;
  padding: 0;
  overflow: hidden;
}

.imagen {
  min-height: 150px;
  border-radius: 0;
}

.cuerpo {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 20px 24px;
  min-width: 0;
}

.fecha {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  min-width: 64px;
}

.dia {
  width: 52px;
  height: 44px;
}

.mes {
  width: 40px;
  height: 16px;
}

.info {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.artista {
  width: min(260px, 80%);
  height: 30px;
}

.lugar {
  width: min(200px, 60%);
  height: 16px;
}

.talon {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 10px;
  padding: 20px 24px;
  border-left: 2px dashed #cdb9a0;
}

.sk-boton {
  width: 112px;
  height: 40px;
}

@media (max-width: 680px) {
  .concierto-skeleton {
    grid-template-columns: minmax(0, 1fr);
  }

  .imagen {
    aspect-ratio: 16 / 9;
    min-height: 0;
  }

  .talon {
    flex-direction: row;
    border-left: 0;
    border-top: 2px dashed #cdb9a0;
  }
}
</style>
