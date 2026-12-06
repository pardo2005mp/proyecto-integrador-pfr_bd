package utils

import java.time.LocalDate
import java.util.Objects
import scala.util.{Failure, Success, Try}

// Reglas para columnas simples (texto, números y fechas).
// Son funciones puras: no imprimen ni cambian nada afuera.
object Validaciones:

  // Estados de TMDB, sirven para completar los que vienen cortados ("Post Pro")
  val estadosConocidos: List[String] =
    List("Rumored", "Planned", "In Production", "Post Production", "Released", "Canceled")

  private val patronImdbId = "tt\\d{7,8}".r
  private val calificacionMinima = 0.0
  private val calificacionMaxima = 10.0

  // Quita los espacios; si viene null lo toma como vacío
  private def recortar(texto: String): String =
    Option(texto).map(_.trim).getOrElse("")

  // El id viene con espacios hasta completar 100 caracteres.
  // Either porque es la clave primaria y si falla queremos saber por qué.
  def validarId(texto: String): Either[String, Int] =
    val limpio = recortar(texto)
    if limpio.isEmpty then Left("id vacío")
    else
      limpio.toIntOption
        .toRight(s"id no numérico: '$limpio'")
        .filterOrElse(_ > 0, s"id no positivo: '$limpio'")

  // Try porque hacer trim sobre null lanza una excepción
  def normalizarTitulo(texto: String): Try[String] =
    Try(Objects.requireNonNull(texto, "título nulo").trim).flatMap { titulo =>
      if titulo.nonEmpty then Success(titulo)
      else Failure(IllegalArgumentException("título vacío"))
    }

  // En budget y revenue el 0 es dato faltante, no un monto real -> None (NULL)
  def limpiarBudget(texto: String): Option[Long] =
    limpiarMontoPositivo(texto)

  def limpiarRevenue(texto: String): Option[Long] =
    limpiarMontoPositivo(texto)

  private def limpiarMontoPositivo(texto: String): Option[Long] =
    recortar(texto).toLongOption.filter(_ > 0)

  // Either para diferenciar fecha vacía de formato incorrecto
  def validarFecha(texto: String): Either[String, LocalDate] =
    val limpio = recortar(texto)
    if limpio.isEmpty then Left("fecha vacía")
    else Try(LocalDate.parse(limpio)).toEither.left.map(_ => s"fecha inválida: '$limpio'")

  // runtime en 0 o vacío = no se sabe la duración.
  // No ponemos máximo porque hay miniseries reales de 877 minutos (id 150004).
  def validarDuracion(texto: String): Option[Int] =
    recortar(texto).toIntOption.filter(_ > 0)

  // Un 0 con 0 votos no es una nota real. Se devuelve Double para no perder decimales.
  def validarCalificacion(promedio: String, votos: String): Either[String, Double] =
    val promedioLimpio = recortar(promedio)
    val votosLimpios = recortar(votos)
    promedioLimpio.toDoubleOption
      .toRight(s"vote_average no numérico: '$promedioLimpio'")
      .flatMap { nota =>
        votosLimpios.toIntOption
          .toRight(s"vote_count no numérico: '$votosLimpios'")
          .filterOrElse(_ > 0, "sin votos: el 0 no es una calificación real")
          .map(_ => nota)
      }
      .filterOrElse(
        nota => nota >= calificacionMinima && nota <= calificacionMaxima,
        s"vote_average fuera de rango [0, 10]: '$promedioLimpio'"
      )

  // status viene cortado a 8 letras ("Post Pro", "In Produ").
  // Solo se completa si coincide con un único estado conocido.
  def normalizarEstado(texto: String): Either[String, String] =
    val limpio = recortar(texto)
    if limpio.isEmpty then Left("estado vacío")
    else
      estadosConocidos.filter(estado => estado.startsWith(limpio)) match
        case List(estado) => Right(estado)
        case Nil          => Left(s"estado desconocido: '$limpio'")
        case candidatos   => Left(s"estado ambiguo: '$limpio' (${candidatos.mkString(", ")})")

  // imdb_id vacío -> None; la película igual se identifica con su id de TMDB
  def validarImdbId(texto: String): Option[String] =
    Option(recortar(texto)).filter(patronImdbId.matches)

  // Si el id ya apareció antes, está repetido (se queda la primera aparición)
  def validarDuplicado(id: String, idsVistos: Set[String]): Either[String, String] =
    val limpio = recortar(id)
    if idsVistos.contains(limpio) then Left(s"id $limpio repetido") else Right(limpio)

  // Recorre los ids con foldLeft guardando los que ya vio.
  // La lista se arma al revés y al final se invierte.
  def marcarDuplicados(ids: List[String]): List[Either[String, String]] =
    val (_, resultadosInvertidos) =
      ids.foldLeft((Set.empty[String], List.empty[Either[String, String]])) {
        case ((idsVistos, resultados), id) =>
          (idsVistos + recortar(id), validarDuplicado(id, idsVistos) :: resultados)
      }
    resultadosInvertidos.reverse
