package basedatos

import cats.effect.IO
import cats.syntax.all.*
import doobie.*
import doobie.implicits.*
import models.{CalificacionUsuario, CalificacionesPorAnio, CreditoReparto, PasoDml, PeliculaValorada, ResumenColeccion}

// PFR-06: consultas a peliculas_db desde Scala con doobie. Cada una devuelve un ConnectionIO, que no hace
// nada hasta que se ejecuta con el pool de Conexion; el resultado se lee como tupla y se pasa a su case class.
// Complementan las de sql/03_consultas.sql (BD-11) con otras preguntas y con INSERT, UPDATE y DELETE.
object ConsultasPeliculas:

  // 1. SELECT con filtro y orden: mejor nota de TMDB entre las películas con suficientes votos
  def mejorValoradas(minimoVotos: Int, limite: Int): ConnectionIO[List[PeliculaValorada]] =
    sql"""SELECT id, title, YEAR(release_date), vote_average, vote_count
          FROM pelicula
          WHERE vote_count >= $minimoVotos AND vote_average IS NOT NULL
          ORDER BY vote_average DESC, vote_count DESC
          LIMIT $limite"""
      .query[(Int, String, Option[Int], BigDecimal, Int)]
      .map(PeliculaValorada.apply.tupled)
      .to[List]

  // 2. JOIN de tres tablas: reparto principal de una película, en el orden de los créditos
  def reparto(titulo: String, limite: Int): ConnectionIO[List[CreditoReparto]] =
    sql"""SELECT a.cast_order, pe.name, a.character_name
          FROM actuacion a
          JOIN persona pe ON pe.id = a.persona_id
          JOIN pelicula p ON p.id = a.pelicula_id
          WHERE p.title = $titulo
          ORDER BY a.cast_order
          LIMIT $limite"""
      .query[(Int, String, Option[String])]
      .map(CreditoReparto.apply.tupled)
      .to[List]

  // 3. Agregación: cuántas calificaciones hubo cada año y su promedio. timestamp son segundos desde
  // 1970-01-01 UTC: sumarlos a esa fecha da el año en UTC sin depender de la zona horaria de la sesión
  def calificacionesPorAnio: ConnectionIO[List[CalificacionesPorAnio]] =
    sql"""SELECT YEAR(DATE_ADD('1970-01-01', INTERVAL timestamp SECOND)) AS anio,
                 COUNT(*), ROUND(AVG(rating), 2)
          FROM calificacion
          GROUP BY anio
          ORDER BY anio"""
      .query[(Int, Long, BigDecimal)]
      .map(CalificacionesPorAnio.apply.tupled)
      .to[List]

  // 4. JOIN + GROUP BY + HAVING: sagas con más películas en el dataset
  def sagasConMasPeliculas(minimoPeliculas: Int): ConnectionIO[List[ResumenColeccion]] =
    sql"""SELECT c.name, COUNT(*), ROUND(AVG(p.vote_average), 2), MIN(YEAR(p.release_date))
          FROM coleccion c
          JOIN pelicula p ON p.coleccion_id = c.id
          GROUP BY c.id, c.name
          HAVING COUNT(*) >= $minimoPeliculas
          ORDER BY COUNT(*) DESC, c.name"""
      .query[(String, Long, Option[BigDecimal], Option[Int])]
      .map(ResumenColeccion.apply.tupled)
      .to[List]

  // ---------- 5, 6 y 7: INSERT, UPDATE y DELETE ----------
  // Un usuario de prueba califica una película, cambia su nota y después se borra todo:
  // la base queda como estaba. Va en una sola transacción (si un paso falla, se deshace todo).

  private def buscarCalificacion(peliculaId: Int, userId: Int): ConnectionIO[Option[CalificacionUsuario]] =
    sql"""SELECT pelicula_id, user_id, rating, timestamp FROM calificacion
          WHERE pelicula_id = $peliculaId AND user_id = $userId"""
      .query[(Int, Int, BigDecimal, Long)]
      .map(CalificacionUsuario.apply.tupled)
      .option

  def ejemploDml(nueva: CalificacionUsuario, notaCorregida: BigDecimal): ConnectionIO[List[PasoDml]] =
    val buscar = buscarCalificacion(nueva.peliculaId, nueva.userId)
    val sinConsulta = Option.empty[CalificacionUsuario].pure[ConnectionIO]
    // (texto que se muestra, sentencia, cómo queda la calificación después)
    val pasos: List[(String, ConnectionIO[Int], ConnectionIO[Option[CalificacionUsuario]])] = List(
      (s"INSERT INTO usuario (user_id) VALUES (${nueva.userId})",
        sql"INSERT INTO usuario (user_id) VALUES (${nueva.userId})".update.run, sinConsulta),
      (s"INSERT INTO calificacion VALUES (${nueva.peliculaId}, ${nueva.userId}, ${nueva.rating}, ${nueva.timestamp})",
        sql"""INSERT INTO calificacion (pelicula_id, user_id, rating, timestamp)
              VALUES (${nueva.peliculaId}, ${nueva.userId}, ${nueva.rating}, ${nueva.timestamp})""".update.run, buscar),
      (s"UPDATE calificacion SET rating = $notaCorregida",
        sql"""UPDATE calificacion SET rating = $notaCorregida
              WHERE pelicula_id = ${nueva.peliculaId} AND user_id = ${nueva.userId}""".update.run, buscar),
      ("DELETE FROM calificacion",
        sql"DELETE FROM calificacion WHERE pelicula_id = ${nueva.peliculaId} AND user_id = ${nueva.userId}".update.run, buscar),
      (s"DELETE FROM usuario WHERE user_id = ${nueva.userId}",
        sql"DELETE FROM usuario WHERE user_id = ${nueva.userId}".update.run, sinConsulta)
    )
    // traverse ejecuta los pasos en orden; mapN junta las filas afectadas con el estado que queda
    pasos.traverse { (texto, sentencia, estado) =>
      (sentencia, estado).mapN((filas, despues) => PasoDml(texto, filas, despues))
    }

  // Ejecuta una consulta con el pool. Either: un error de conexión o de SQL llega como Left con
  // un mensaje, en vez de una excepción que corte el programa
  def ejecutar[A](xa: Transactor[IO], consulta: ConnectionIO[A]): IO[Either[String, A]] =
    consulta.transact(xa).attempt.map(_.left.map(error => s"${error.getClass.getSimpleName}: ${error.getMessage}"))
