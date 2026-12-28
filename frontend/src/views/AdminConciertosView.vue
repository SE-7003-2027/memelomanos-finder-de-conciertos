<script setup>
// Panel de administracion de conciertos (#162): alta, edicion, baja con
// confirmacion en pagina y sincronizacion manual con proveedores externos.
import { onMounted, reactive, ref } from 'vue'
import FormularioConcierto from '@/components/FormularioConcierto.vue'
import {
  actualizarConcierto,
  buscarConciertos,
  crearConcierto,
  eliminarConcierto,
  sincronizarConciertos,
} from '@/api/conciertos'
import { formatearFecha } from '@/utils/fechas'

const TAMANO_PAGINA = 20

const conciertos = ref([])
const pagina = ref(0)
const totalPaginas = ref(0)
const totalElementos = ref(0)
const filtros = reactive({ artista: '', ciudad: '' })

const cargando = ref(false)
const errorLista = ref('')
const aviso = ref('')

const mostrandoFormulario = ref(false)
const editando = ref(null)
const guardando = ref(false)
const errorFormulario = ref('')

const confirmandoEliminarId = ref(null)
const eliminandoId = ref(null)

const sincronizando = ref(false)
const errorSincronizacion = ref('')

async function cargar(nuevaPagina = pagina.value) {
  cargando.value = true
  errorLista.value = ''
  try {
    const respuesta = await buscarConciertos({
      artista: filtros.artista.trim(),
      ciudad: filtros.ciudad.trim(),
      pagina: nuevaPagina,
      tamano: TAMANO_PAGINA,
    })
    conciertos.value = respuesta.contenido ?? []
    pagina.value = respuesta.pagina ?? nuevaPagina
    totalPaginas.value = respuesta.totalPaginas ?? 0
    totalElementos.value = respuesta.totalElementos ?? conciertos.value.length
  } catch (e) {
    errorLista.value = e.message
  } finally {
    cargando.value = false
  }
}

onMounted(() => cargar(0))

function buscar() {
  confirmandoEliminarId.value = null
  cargar(0)
}

function limpiarFiltros() {
  filtros.artista = ''
  filtros.ciudad = ''
  buscar()
}

function abrirAlta() {
  editando.value = null
  errorFormulario.value = ''
  mostrandoFormulario.value = true
}

function abrirEdicion(concierto) {
  editando.value = concierto
  errorFormulario.value = ''
  confirmandoEliminarId.value = null
  mostrandoFormulario.value = true
}

function cerrarFormulario() {
  mostrandoFormulario.value = false
  editando.value = null
  errorFormulario.value = ''
}

async function guardarConcierto(datos) {
  guardando.value = true
  errorFormulario.value = ''
  aviso.value = ''
  try {
    if (editando.value) {
      await actualizarConcierto(editando.value.id, datos)
      aviso.value = `Se actualizó el concierto de ${datos.artista}.`
    } else {
      await crearConcierto(datos)
      aviso.value = `Se creó el concierto de ${datos.artista}.`
    }
    cerrarFormulario()
    await cargar(pagina.value)
  } catch (e) {
    errorFormulario.value = e.message
  } finally {
    guardando.value = false
  }
}

async function confirmarEliminacion(concierto) {
  eliminandoId.value = concierto.id
  errorLista.value = ''
  aviso.value = ''
  try {
    await eliminarConcierto(concierto.id)
    confirmandoEliminarId.value = null
    aviso.value = `Se eliminó el concierto de ${concierto.artista}.`
    const destino = conciertos.value.length === 1 && pagina.value > 0 ? pagina.value - 1 : pagina.value
    await cargar(destino)
  } catch (e) {
    errorLista.value = e.message
  } finally {
    eliminandoId.value = null
  }
}

async function sincronizarAhora() {
  sincronizando.value = true
  errorSincronizacion.value = ''
  aviso.value = ''
  try {
    const { procesados } = await sincronizarConciertos()
    aviso.value = `Sincronización completada: ${procesados} conciertos procesados.`
    await cargar(0)
  } catch (e) {
    errorSincronizacion.value = e.message
  } finally {
    sincronizando.value = false
  }
}
</script>

<template>
  <div class="contenedor">
    <header class="cabecera">
      <div>
        <h1>Administrar conciertos</h1>
        <p class="texto-suave">Alta, edición, baja y sincronización del catálogo.</p>
      </div>
      <div class="acciones">
        <button type="button" class="boton boton-primario" @click="abrirAlta">Nuevo concierto</button>
        <button type="button" class="boton" :disabled="sincronizando" @click="sincronizarAhora">
          {{ sincronizando ? 'Sincronizando…' : 'Sincronizar ahora' }}
        </button>
      </div>
    </header>

    <p v-if="aviso" class="aviso aviso-exito" role="status">{{ aviso }}</p>
    <p v-if="errorSincronizacion" class="aviso aviso-error" role="alert">{{ errorSincronizacion }}</p>

    <FormularioConcierto
      v-if="mostrandoFormulario"
      :concierto="editando"
      :guardando="guardando"
      :error-servidor="errorFormulario"
      @guardar="guardarConcierto"
      @cancelar="cerrarFormulario"
    />

    <form role="search" class="tarjeta busqueda" aria-label="Filtrar conciertos" @submit.prevent="buscar">
      <div class="campo">
        <label for="admin-filtro-artista">Artista</label>
        <input id="admin-filtro-artista" v-model="filtros.artista" name="artista" type="search" placeholder="Ej. Zoé" />
      </div>
      <div class="campo">
        <label for="admin-filtro-ciudad">Ciudad</label>
        <input id="admin-filtro-ciudad" v-model="filtros.ciudad" name="ciudad" type="search" placeholder="Ej. CDMX" />
      </div>
      <div class="acciones">
        <button type="submit" class="boton boton-primario" :disabled="cargando">Buscar</button>
        <button type="button" class="boton" :disabled="cargando" @click="limpiarFiltros">Limpiar</button>
      </div>
    </form>

    <section class="tarjeta" aria-label="Listado de conciertos" :aria-busy="cargando">
      <p v-if="errorLista" class="aviso aviso-error" role="alert">{{ errorLista }}</p>
      <p v-else-if="cargando" class="texto-suave">Cargando conciertos…</p>
      <p v-else-if="!conciertos.length" class="texto-suave">No se encontraron conciertos con esos criterios.</p>

      <template v-else>
        <p class="texto-suave resumen">Mostrando {{ conciertos.length }} de {{ totalElementos }} conciertos.</p>
        <div class="tabla-envoltura">
          <table class="tabla">
            <thead>
              <tr>
                <th scope="col">Artista</th>
                <th scope="col">Fecha</th>
                <th scope="col">Ciudad y lugar</th>
                <th scope="col">Estado</th>
                <th scope="col">Acciones</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="concierto in conciertos" :key="concierto.id">
                <td><strong>{{ concierto.artista }}</strong></td>
                <td>{{ formatearFecha(concierto.fecha) }}</td>
                <td>{{ concierto.lugar }}, {{ concierto.ciudad }}</td>
                <td>
                  <span :class="concierto.disponible === false ? 'estado-inactivo' : 'estado-activo'">
                    {{ concierto.disponible === false ? 'No disponible' : 'Disponible' }}
                  </span>
                </td>
                <td>
                  <div v-if="confirmandoEliminarId === concierto.id" class="acciones-fila">
                    <button type="button" class="boton boton-peligro boton-chico" :disabled="eliminandoId === concierto.id" @click="confirmarEliminacion(concierto)">
                      {{ eliminandoId === concierto.id ? 'Eliminando…' : 'Sí, eliminar' }}
                    </button>
                    <button type="button" class="boton boton-chico" :disabled="eliminandoId === concierto.id" @click="confirmandoEliminarId = null">Cancelar</button>
                  </div>
                  <div v-else class="acciones-fila">
                    <button type="button" class="boton boton-chico" @click="abrirEdicion(concierto)">Editar</button>
                    <button type="button" class="boton boton-peligro boton-chico" @click="confirmandoEliminarId = concierto.id">Eliminar</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <nav v-if="totalPaginas > 1" class="paginacion" aria-label="Paginación de conciertos">
          <button type="button" class="boton" :disabled="pagina === 0 || cargando" @click="cargar(pagina - 1)">Anterior</button>
          <span class="texto-suave" aria-live="polite">Página {{ pagina + 1 }} de {{ totalPaginas }}</span>
          <button type="button" class="boton boton-primario" :disabled="pagina + 1 >= totalPaginas || cargando" @click="cargar(pagina + 1)">Siguiente</button>
        </nav>
      </template>
    </section>
  </div>
</template>

<style scoped>
.cabecera { display: flex; flex-wrap: wrap; gap: 16px; align-items: flex-end; justify-content: space-between; }
.cabecera p { margin: 8px 0 0; }
.busqueda { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)) auto; gap: 16px; align-items: end; }
.resumen { margin: 0 0 12px; font-size: 14px; }
.tabla-envoltura { overflow-x: auto; }
.tabla { width: 100%; border-collapse: collapse; }
.tabla th, .tabla td { text-align: left; padding: 12px 10px; border-bottom: 1px solid var(--color-borde); vertical-align: middle; }
.estado-activo, .estado-inactivo { display: inline-block; padding: 2px 8px; border-radius: 4px; font-size: 13px; font-weight: 600; }
.estado-activo { background: var(--color-exito-fondo); color: var(--color-exito); }
.estado-inactivo { background: var(--color-error-fondo); color: var(--color-error); }
.acciones-fila { display: flex; flex-wrap: wrap; gap: 8px; }
.boton-chico { min-height: 36px; padding: 0 12px; font-size: 14px; }
.paginacion { margin-top: 20px; display: flex; justify-content: center; align-items: center; gap: 16px; flex-wrap: wrap; }
@media (max-width: 720px) { .busqueda { grid-template-columns: minmax(0, 1fr); } }
</style>
