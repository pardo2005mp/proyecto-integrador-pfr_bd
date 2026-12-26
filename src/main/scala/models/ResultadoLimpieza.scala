package models

// Modelos del avance 2: lo que sale de leer el CSV y de limpiar cada película

// Fila que no se pudo usar: número de fila (sin contar el encabezado), regla, motivo y detalle
final case class FilaRota(numero: Int, regla: String, motivo: String, detalle: String)

// Lo que devuelve el lector: cuántas filas leyó, las completas y las rotas
final case class LecturaCsv(leidas: Int, filas: List[PeliculaCruda], rotas: List[FilaRota])

// Algo que corrigió una regla: motivo general (para la tabla) y el mensaje de la regla
final case class Correccion(regla: String, motivo: String, detalle: String)

// Película que pasó la limpieza. Sin correcciones = válida tal como venía.
final case class PeliculaLimpia(pelicula: Pelicula, correcciones: List[Correccion]):
  def fueCorregida: Boolean = correcciones.nonEmpty

// Película descartada: es lo que va dentro del Left
final case class Descarte(id: String, regla: String, motivo: String, detalle: String)

// En qué terminó el registro por ese motivo (sirve para agrupar la tabla de motivos)
enum Destino(val titulo: String):
  case Apartada   extends Destino("Filas rotas (se apartan al leer el CSV)")
  case Duplicada  extends Destino("Duplicados (mismo id, se queda la primera aparición)")
  case Descartada extends Destino("Descartados (Left con el motivo)")
  case Corregida  extends Destino("Corregidos (una película puede tener varias correcciones)")

// Una fila de la tabla de motivos
final case class Motivo(destino: Destino, motivo: String, regla: String, registros: Int, ejemplo: Option[String])

// Totales del resumen de ejecución
final case class ResumenEjecucion(
    archivo: String,
    leidos: Int,
    filasRotas: Int,
    duplicados: Int,
    validos: Int,
    corregidos: Int,
    descartados: Int
):
  // Los corregidos también se quedan: tienen el dato arreglado
  def validosFinales: Int = validos + corregidos

  // Lo que pide la guía: leídos = válidos finales + descartados + filas rotas + duplicados
  def cuadra: Boolean = leidos == validosFinales + descartados + filasRotas + duplicados

// Lo que el controlador le pasa a la vista: el resumen, la tabla de motivos,
// las películas que quedaron y el detalle de lo que se apartó o descartó
final case class ResultadoLimpieza(
    resumen: ResumenEjecucion,
    motivos: List[Motivo],
    peliculas: List[PeliculaLimpia],
    rotas: List[FilaRota],
    descartes: List[Descarte]
)
