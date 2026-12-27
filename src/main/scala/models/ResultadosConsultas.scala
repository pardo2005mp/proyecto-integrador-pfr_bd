package models

// PFR-06: una case class por cada tipo de resultado de las consultas hechas desde Scala

// Película con su nota de TMDB (consulta 1)
final case class PeliculaValorada(id: Int, titulo: String, anio: Option[Int], nota: BigDecimal, votos: Int)

// Un crédito del reparto de una película (consulta 2)
final case class CreditoReparto(orden: Int, actor: String, personaje: Option[String])

// Calificaciones de los usuarios agrupadas por año (consulta 3)
final case class CalificacionesPorAnio(anio: Int, calificaciones: Long, notaPromedio: BigDecimal)

// Una saga con su número de películas y nota promedio (consulta 4)
final case class ResumenColeccion(coleccion: String, peliculas: Long, notaPromedio: Option[BigDecimal], estreno: Option[Int])

// Calificación de un usuario a una película (consultas 5, 6 y 7: INSERT, UPDATE y DELETE)
final case class CalificacionUsuario(peliculaId: Int, userId: Int, rating: BigDecimal, timestamp: Long)

// Lo que pasó en cada paso del ejemplo de INSERT, UPDATE y DELETE
final case class PasoDml(sentencia: String, filasAfectadas: Int, estado: Option[CalificacionUsuario])
