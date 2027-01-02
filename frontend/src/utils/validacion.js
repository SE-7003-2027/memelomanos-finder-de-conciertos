// Validaciones basicas del lado del cliente. El backend sigue siendo la
// fuente de verdad (ADR-002); esto solo evita peticiones obviamente malas.

const PATRON_CORREO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export function esCorreoValido(correo) {
  return PATRON_CORREO.test(String(correo ?? '').trim())
}

/** Regresa un objeto con los errores por campo; vacio si todo esta bien. */
export function validarDatosUsuario({ nombre, correo }) {
  const errores = {}
  if (!String(nombre ?? '').trim()) {
    errores.nombre = 'Escribe tu nombre.'
  }
  if (!String(correo ?? '').trim()) {
    errores.correo = 'Escribe tu correo.'
  } else if (!esCorreoValido(correo)) {
    errores.correo = 'El correo no tiene un formato valido, por ejemplo nombre@correo.com.'
  }
  return errores
}

// Mismo minimo que pide el backend en RegistroRequest.
export const LARGO_MINIMO_PASSWORD = 8

/** Regresa el mensaje de error de la contraseña, o '' si esta bien. */
export function validarPassword(password) {
  if (!password) return 'Escribe una contraseña.'
  if (password.length < LARGO_MINIMO_PASSWORD) {
    return `La contraseña debe tener al menos ${LARGO_MINIMO_PASSWORD} caracteres.`
  }
  return ''
}

const PATRON_FECHA_ISO = /^\d{4}-\d{2}-\d{2}$/
// Misma regla que ConciertoRequest.soundcloudUrl en el backend (ADR-005).
const PATRON_SOUNDCLOUD_URL = /^https:\/\/(www\.|m\.)?soundcloud\.com\/\S+$/

/** Regresa un objeto con los errores por campo de un concierto; vacio si todo esta bien. */
export function validarDatosConcierto({ artista, fecha, ciudad, lugar, soundcloudUrl } = {}) {
  const errores = {}
  if (!String(artista ?? '').trim()) {
    errores.artista = 'Escribe el nombre del artista o banda.'
  }
  if (!PATRON_FECHA_ISO.test(String(fecha ?? '').trim())) {
    errores.fecha = 'Selecciona una fecha válida.'
  }
  if (!String(ciudad ?? '').trim()) {
    errores.ciudad = 'Escribe la ciudad.'
  }
  if (!String(lugar ?? '').trim()) {
    errores.lugar = 'Escribe el lugar del concierto.'
  }
  const url = String(soundcloudUrl ?? '').trim()
  if (url && !PATRON_SOUNDCLOUD_URL.test(url)) {
    errores.soundcloudUrl = 'Debe ser una URL de soundcloud.com que empiece con https://.'
  }
  return errores
}
