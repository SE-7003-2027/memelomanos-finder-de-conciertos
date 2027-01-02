import { createRouter, createWebHistory } from 'vue-router'
import { esAdmin, usuarioActual } from '@/stores/usuario'
import ConciertosView from '@/views/ConciertosView.vue'

export function verificarAccesoAdmin(destino) {
  if (esAdmin.value) return true
  if (!usuarioActual.usuario) {
    return { name: 'entrar', query: { volver: destino.fullPath } }
  }
  return { name: 'conciertos' }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'conciertos',
      component: ConciertosView,
    },
    {
      path: '/conciertos/:id',
      name: 'concierto-detalle',
      component: () => import('@/views/ConciertoDetalleView.vue'),
    },
    {
      path: '/registro',
      name: 'registro',
      component: () => import('@/views/RegistroView.vue'),
    },
    {
      path: '/entrar',
      name: 'entrar',
      component: () => import('@/views/EntrarView.vue'),
    },
    {
      path: '/perfil',
      name: 'perfil',
      component: () => import('@/views/PerfilView.vue'),
    },
    {
      path: '/admin/conciertos',
      name: 'admin-conciertos',
      beforeEnter: verificarAccesoAdmin,
      component: () => import('@/views/AdminConciertosView.vue'),
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'no-encontrado',
      component: () => import('@/views/NoEncontradoView.vue'),
    },
  ],
})

export default router