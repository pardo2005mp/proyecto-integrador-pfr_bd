package models

import scala.util.Try

// Una regla lista para aplicarse a toda la colección.
// evaluar devuelve un resultado por película: Right(valor limpio) o Left(motivo).
final case class ReglaValidacion(
    nombre: String,
    columna: String,
    tipo: String,
    evaluar: List[PeliculaCruda] => List[Either[String, String]]
)

// Reciben la regla como función y la pasan a un formato común
// para poder aplicar y contar todas las reglas de la misma forma.
object ReglaValidacion:

  def conEither[A](nombre: String, columna: String)(
      regla: PeliculaCruda => Either[String, A]
  ): ReglaValidacion =
    porRegistro(nombre, columna, "Either")(pelicula => regla(pelicula).map(_.toString))

  // None no trae motivo, por eso se pasa uno
  def conOption[A](nombre: String, columna: String, motivoAusencia: String)(
      regla: PeliculaCruda => Option[A]
  ): ReglaValidacion =
    porRegistro(nombre, columna, "Option")(pelicula => regla(pelicula).map(_.toString).toRight(motivoAusencia))

  // El motivo es el mensaje de la excepción
  def conTry[A](nombre: String, columna: String)(
      regla: PeliculaCruda => Try[A]
  ): ReglaValidacion =
    porRegistro(nombre, columna, "Try")(pelicula => regla(pelicula).toEither.left.map(_.getMessage).map(_.toString))

  // Para reglas que necesitan ver toda la colección (duplicados)
  def sobreColeccion(nombre: String, columna: String, tipo: String)(
      evaluar: List[PeliculaCruda] => List[Either[String, String]]
  ): ReglaValidacion =
    ReglaValidacion(nombre, columna, tipo, evaluar)

  // Aplica la regla a cada película con map
  private def porRegistro(nombre: String, columna: String, tipo: String)(
      regla: PeliculaCruda => Either[String, String]
  ): ReglaValidacion =
    ReglaValidacion(nombre, columna, tipo, coleccion => coleccion.map(regla))
