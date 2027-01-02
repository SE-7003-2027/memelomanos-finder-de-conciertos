import { createRouter, createWebHistory } from 'vue-router'
import ConciertosView from '../views/ConciertosView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  // /perfil#mi-musica baja directo a la seccion (enlace desde "Para ti").
  scrollBehavior(to, _from, guardada) {
    if (to.hash) return { el: to.hash }
    return guardada || undefined
  },
  routes: [
    {
      path: '/',
      name: 'conciertos',
      component: ConciertosView,
    },
    {
      path: '/conciertos/:id',
      name: 'concierto-detalle',
      component: () => import('../views/ConciertoDetalleView.vue'),
    },
    {
      path: '/para-ti',
      name: 'para-ti',
      component: () => import('../views/ParaTiView.vue'),
    },
    {
      path: '/registro',
      name: 'registro',
      component: () => import('../views/RegistroView.vue'),
    },
    {
      path: '/entrar',
      name: 'entrar',
      component: () => import('../views/EntrarView.vue'),
    },
    {
      path: '/perfil',
      name: 'perfil',
      component: () => import('../views/PerfilView.vue'),
    },
    {
  path: '/:pathMatch(.*)*',
  name: 'no-encontrado',
  component: () => import('../views/NoEncontradoView.vue'),
  },
  ],
})

export default router