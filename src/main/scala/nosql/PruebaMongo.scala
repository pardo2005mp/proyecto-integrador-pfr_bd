package nosql

import cats.effect.IO
import cats.syntax.all.*
import com.mongodb.client.{MongoClients, MongoCollection}
import doobie.*
import doobie.implicits.*
import models.{OperacionNoSql, ResultadoNoSql}
import org.bson.Document
import org.bson.json.JsonWriterSettings
import scala.jdk.CollectionConverters.*
import scala.util.{Try, Using}

// BD-11: prueba de concepto NoSQL con MongoDB (modelo documental).
// Lee las películas de peliculas_db (MySQL) y guarda cada una como un documento con sus géneros,
// directores, reparto principal y el resumen de sus calificaciones dentro, sin tablas aparte ni JOIN.
object PruebaMongo:

  // Datos de MongoDB en application.conf (mongodb.uri y mongodb.base)
  def leerConfiguracion(): Either[String, (String, String)] =
    Try {
      val config = com.typesafe.config.ConfigFactory.load().getConfig("mongodb")
      (config.getString("uri"), config.getString("base"))
    }.toEither.left.map(error => s"Falta un dato de MongoDB en application.conf: ${error.getMessage}")

  // ---------- Leer de MySQL ----------

  private type FilaPelicula = (Int, String, Option[Int], Option[BigDecimal], Int, Option[String])

  private val peliculas: ConnectionIO[List[FilaPelicula]] =
    sql"""SELECT p.id, p.title, YEAR(p.release_date), p.vote_average, p.vote_count, c.name
          FROM pelicula p LEFT JOIN coleccion c ON c.id = p.coleccion_id
          ORDER BY p.id""".query[FilaPelicula].to[List]

  private val generos: ConnectionIO[List[(Int, String)]] =
    sql"""SELECT pg.pelicula_id, g.name FROM pelicula_genero pg JOIN genero g ON g.id = pg.genero_id
          ORDER BY pg.pelicula_id, g.name""".query[(Int, String)].to[List]

  private val directores: ConnectionIO[List[(Int, String)]] =
    sql"""SELECT t.pelicula_id, pe.name FROM trabajo t JOIN persona pe ON pe.id = t.persona_id
          WHERE t.job = 'Director' ORDER BY t.pelicula_id, pe.name""".query[(Int, String)].to[List]

  // Reparto principal: los 5 primeros de los créditos
  private val reparto: ConnectionIO[List[(Int, Int, String, Option[String])]] =
    sql"""SELECT a.pelicula_id, a.cast_order, pe.name, a.character_name
          FROM actuacion a JOIN persona pe ON pe.id = a.persona_id
          WHERE a.cast_order < 5 ORDER BY a.pelicula_id, a.cast_order""".query[(Int, Int, String, Option[String])].to[List]

  private val calificaciones: ConnectionIO[List[(Int, Long, BigDecimal)]] =
    sql"""SELECT pelicula_id, COUNT(*), ROUND(AVG(rating), 2) FROM calificacion GROUP BY pelicula_id"""
      .query[(Int, Long, BigDecimal)].to[List]

  def leerDocumentos(xa: Transactor[IO]): IO[List[Document]] =
    (peliculas, generos, directores, reparto, calificaciones).tupled.transact(xa).map(armarDocumentos.tupled)

  // Un documento por película. Los datos que no existen no se guardan (en MongoDB no hace falta NULL)
  private def armarDocumentos(
      filas: List[FilaPelicula],
      generos: List[(Int, String)],
      directores: List[(Int, String)],
      reparto: List[(Int, Int, String, Option[String])],
      calificaciones: List[(Int, Long, BigDecimal)]
  ): List[Document] =
    val generosPor = generos.groupMap(_._1)(_._2)
    val directoresPor = directores.groupMap(_._1)(_._2)
    val repartoPor = reparto.groupMap(_._1)((_, orden, actor, personaje) => (orden, actor, personaje))
    val calificacionesPor = calificaciones.map((id, cantidad, promedio) => id -> (cantidad, promedio)).toMap
    filas.map { (id, titulo, anio, nota, votos, coleccion) =>
      // El driver de Java guarda objetos: los números van como Integer, Long o Double
      val actores = repartoPor.getOrElse(id, Nil).map { (orden, actor, personaje) =>
        Document("orden", Integer.valueOf(orden)).append("actor", actor).append("personaje", personaje.orNull)
      }
      val campos: List[(String, Option[AnyRef])] = List(
        "_id" -> Some(Integer.valueOf(id)),
        "titulo" -> Some(titulo),
        "anio" -> anio.map(Integer.valueOf),
        "coleccion" -> coleccion,
        "generos" -> Some(generosPor.getOrElse(id, Nil).asJava),
        "directores" -> Some(directoresPor.getOrElse(id, Nil).asJava),
        "reparto" -> Some(actores.asJava),
        "nota_tmdb" -> nota.map(valor => java.lang.Double.valueOf(valor.toDouble)),
        "votos_tmdb" -> Some(Integer.valueOf(votos)),
        "calificaciones" -> calificacionesPor.get(id).map { (cantidad, promedio) =>
          Document("cantidad", java.lang.Long.valueOf(cantidad)).append("promedio", java.lang.Double.valueOf(promedio.toDouble))
        }
      )
      // Document conserva el orden en que se agregan los campos
      campos.foldLeft(Document()) { case (documento, (campo, valor)) =>
        valor.fold(documento)(dato => documento.append(campo, dato))
      }
    }

  // ---------- Operaciones en MongoDB ----------

  private val compacto = JsonWriterSettings.builder().build()
  private val indentado = JsonWriterSettings.builder().indent(true).build()

  private def json(documento: Document): String = documento.toJson(compacto)

  // Corre las operaciones en orden. La colección se vacía al empezar para poder repetir la prueba.
  def ejecutar(uri: String, base: String, documentos: List[Document]): Either[String, ResultadoNoSql] =
    Try(Using.resource(MongoClients.create(uri)) { cliente =>
      val coleccion = cliente.getDatabase(base).getCollection("peliculas")
      coleccion.drop()
      val insercion = insertar(coleccion, documentos)
      val ejemplo = Option(coleccion.find(Document("_id", Integer.valueOf(155))).first()).map(_.toJson(indentado)).getOrElse("(no existe)")
      ResultadoNoSql(ejemplo, List(insercion, consultaGenero(coleccion), consultaActor(coleccion), agregacionGeneros(coleccion)))
    }).toEither.left.map(error => s"MongoDB en $uri no respondió: ${error.getMessage}")

  private def insertar(coleccion: MongoCollection[Document], documentos: List[Document]): OperacionNoSql =
    val resultado = coleccion.insertMany(documentos.asJava)
    coleccion.createIndex(Document("generos", 1))
    OperacionNoSql(
      1,
      "Inserción",
      s"db.peliculas.insertMany([ ...${documentos.size} documentos... ])\ndb.peliculas.createIndex({ generos: 1 })",
      List(
        s"insertedIds: ${resultado.getInsertedIds.size} documentos",
        s"db.peliculas.countDocuments() = ${coleccion.countDocuments()}",
        s"índices: ${coleccion.listIndexes().into(java.util.ArrayList[Document]()).asScala.map(_.getString("name")).mkString(", ")}"
      )
    )

  // Filtro sobre un arreglo (generos) y sobre números, con proyección, orden y límite
  private def consultaGenero(coleccion: MongoCollection[Document]): OperacionNoSql =
    val filtro = """{ "generos": "Science Fiction", "nota_tmdb": { "$gte": 7.5 }, "votos_tmdb": { "$gte": 1000 } }"""
    val proyeccion = """{ "_id": 0, "titulo": 1, "anio": 1, "nota_tmdb": 1, "votos_tmdb": 1 }"""
    val orden = """{ "nota_tmdb": -1, "votos_tmdb": -1 }"""
    val encontrados = coleccion
      .find(Document.parse(filtro))
      .projection(Document.parse(proyeccion))
      .sort(Document.parse(orden))
      .into(java.util.ArrayList[Document]())
      .asScala
      .toList
    OperacionNoSql(2, "Consulta", s"db.peliculas.find(\n  $filtro,\n  $proyeccion\n).sort($orden)", encontrados.map(json))

  // Búsqueda dentro de los documentos del reparto (no hace falta JOIN con persona ni actuacion)
  private def consultaActor(coleccion: MongoCollection[Document]): OperacionNoSql =
    val filtro = """{ "reparto.actor": "Tom Hanks" }"""
    val proyeccion = """{ "_id": 0, "titulo": 1, "anio": 1, "directores": 1 }"""
    val orden = """{ "anio": 1 }"""
    val encontrados = coleccion
      .find(Document.parse(filtro))
      .projection(Document.parse(proyeccion))
      .sort(Document.parse(orden))
      .into(java.util.ArrayList[Document]())
      .asScala
      .toList
    OperacionNoSql(3, "Consulta", s"db.peliculas.find(\n  $filtro,\n  $proyeccion\n).sort($orden)", encontrados.map(json))

  // Lo mismo que la consulta SQL de géneros (BD-11, consulta 3), pero sobre los documentos
  private def agregacionGeneros(coleccion: MongoCollection[Document]): OperacionNoSql =
    val etapas = List(
      """{ "$unwind": "$generos" }""",
      """{ "$group": { "_id": "$generos", "peliculas": { "$sum": 1 }, "nota_promedio": { "$avg": "$nota_tmdb" } } }""",
      """{ "$match": { "peliculas": { "$gte": 100 } } }""",
      """{ "$sort": { "peliculas": -1 } }""",
      """{ "$project": { "_id": 0, "genero": "$_id", "peliculas": 1, "nota_promedio": { "$round": ["$nota_promedio", 2] } } }"""
    )
    val resultado = coleccion
      .aggregate(etapas.map(Document.parse).asJava)
      .into(java.util.ArrayList[Document]())
      .asScala
      .toList
    OperacionNoSql(4, "Agregación", etapas.mkString("db.peliculas.aggregate([\n  ", ",\n  ", "\n])"), resultado.map(json))
